package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.perks.PainEngineComponent;
import com.karatesan.game.ecs.components.perks.ReactiveArmorComponent;
import com.karatesan.game.ecs.components.perks.ShrapnelCarapaceComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.DefenseStatsComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.RadialPulseHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Ticks Iron Plates recharge & Shrapnel Carapace cooldowns, emits knockback pulses
 * when Iron Plates blocks a hit, fires Shrapnel Aegis bursts, and charges Pain Engine.
 */
public class RetaliationSystem extends IteratingSystem implements PausableSystem {

    private static final Color IRON_PLATES_COLOR = new Color(0.55f, 0.85f, 1f, 0.95f);
    private static final Color SHRAPNEL_COLOR = new Color(1f, 0.62f, 0.25f, 1f);

    private final EntityFactory factory;
    private final GameContext context;
    private final EnemySpatialGrid enemyGrid;
    private final IntArray candidates = new IntArray(64);

    public RetaliationSystem(EntityFactory factory, GameContext context, EnemySpatialGrid enemyGrid) {
        super(Family.all(HitEventComponent.class, ResolvedHitComponent.class).get());
        this.factory = factory;
        this.context = context;
        this.enemyGrid = enemyGrid;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context != null ? context.getPlayer() : null;
        if (player == null) return;

        ReactiveArmorComponent reactive = Mappers.reactiveArmor.get(player);
        PainEngineComponent pain = Mappers.painEngine.get(player);
        ShrapnelCarapaceComponent carapace = Mappers.shrapnelCarapace.get(player);
        if (reactive == null && pain == null && carapace == null) return;

        if (reactive != null && reactive.currentPlates < reactive.maxPlates && reactive.cooldown > 0f) {
            reactive.plateRechargeElapsed += deltaTime;
            reactive.remainingCooldown -= deltaTime;
            if (reactive.remainingCooldown <= 0f) {
                reactive.currentPlates++;
                if (reactive.currentPlates < reactive.maxPlates) {
                    reactive.remainingCooldown = reactive.cooldown;
                    reactive.plateRechargeElapsed = 0f;
                } else {
                    reactive.remainingCooldown = 0f;
                    reactive.plateRechargeElapsed = 0f;
                }
            }
        }

        if (carapace != null && carapace.cooldownTimer > 0f) {
            carapace.cooldownTimer = Math.max(0f, carapace.cooldownTimer - deltaTime);
        }

        super.update(deltaTime);
    }

    @Override
    protected void processEntity(Entity eventEntity, float deltaTime) {
        Entity player = context != null ? context.getPlayer() : null;
        if (player == null) return;

        HitEventComponent hit = Mappers.hitEvent.get(eventEntity);
        if (hit.target != player) return;

        boolean isBlocked = (hit.outcome == HitOutcome.BLOCKED);
        boolean isDamaged = hit.finalDamage > 0f
            && (hit.outcome == HitOutcome.DAMAGED
                || (hit.outcome == HitOutcome.KILLED && !Mappers.fatalDamage.has(player)));
        if (!isBlocked && !isDamaged) return;

        if (isBlocked) {
            ReactiveArmorComponent reactive = Mappers.reactiveArmor.get(player);
            if (reactive != null && reactive.shockwaveRadius > 0f) {
                emitKnockbackPulse(player, reactive.shockwaveRadius, reactive.shockwaveKnockback);
            }
        }

        ShrapnelCarapaceComponent carapace = Mappers.shrapnelCarapace.get(player);
        if (carapace != null && carapace.projectileCount > 0 && carapace.cooldownTimer <= 0f) {
            carapace.cooldownTimer = carapace.internalCooldown;
            fireShrapnelAegis(player, carapace);
        }

        PainEngineComponent pain = Mappers.painEngine.get(player);
        if (pain != null && pain.maxCharge > 0f) {
            float absorbed = 0f;
            if (isBlocked) {
                absorbed = Math.max(0f, hit.rawDamage);
            } else if (isDamaged) {
                absorbed = Math.max(0f, hit.damageBeforeArmor - hit.finalDamage);
            }
            if (absorbed > 0f) {
                pain.storedCharge = Math.min(pain.maxCharge, pain.storedCharge + absorbed);
            }
        }
    }

    private void fireShrapnelAegis(Entity player, ShrapnelCarapaceComponent carapace) {
        TransformComponent playerPos = Mappers.transform.get(player);
        if (playerPos == null) return;

        DefenseStatsComponent def = Mappers.defense.get(player);
        float armor = def != null ? Math.max(0f, def.armor) : 0f;
        float damage = carapace.baseDamage + armor * carapace.armorScaling;
        if (damage <= 0f) return;

        int count = carapace.projectileCount;
        float baseAngle = MathUtils.random(0f, 360f);
        float step = 360f / count;
        for (int i = 0; i < count; i++) {
            float angle = baseAngle + i * step;
            factory.createFlatSecondaryBullet(player, playerPos.x, playerPos.y, angle, damage,
                carapace.procDepth, true, true, true, 0.85f, SHRAPNEL_COLOR, ProjectileOrigin.SHRAPNEL);
        }
    }

    private void emitKnockbackPulse(Entity player, float radius, float knockbackForce) {
        TransformComponent playerPos = Mappers.transform.get(player);
        if (playerPos == null) return;

        RadialPulseHelper.emitShockwave(factory, enemyGrid, candidates, player, playerPos.x, playerPos.y,
            radius, 0f, knockbackForce, HitSourceType.SHOCKWAVE, 1, 0, IRON_PLATES_COLOR, 0.24f);
    }
}
