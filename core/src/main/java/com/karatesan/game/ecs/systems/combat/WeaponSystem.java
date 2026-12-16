package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.*;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.FocusFireComponent;
import com.karatesan.game.ecs.components.perks.OverchargeComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.systems.perks.FocusFireSystem;
import com.karatesan.game.ecs.systems.perks.RuntimeBuffHelper;
import com.karatesan.game.ecs.utility.PausableSystem;

public class WeaponSystem extends EntitySystem implements PausableSystem {

    private static final int MAX_SHOTS_PER_FRAME = 3;

    private final EntityFactory entityFactory;
    private final GameContext context;

    public WeaponSystem(EntityFactory entityFactory, GameContext context) {
        this.entityFactory = entityFactory;
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        TransformComponent transform = Mappers.transform.get(player);
        OffensiveStatsComponent stats = Mappers.offense.get(player);
        WeaponComponent weapon = Mappers.weapon.get(player);
        ProjectileTemplateComponent bulletData = Mappers.template.get(player);
        WeaponStateComponent weaponStateComponent = Mappers.weaponState.get(player);

        if (transform == null || stats == null || weapon == null || bulletData == null || weaponStateComponent == null) {
            return;
        }

        InputComponent input = Mappers.input.get(player);
        if (input != null) {
            float angleInRadians = MathUtils.atan2(input.aimY - transform.y, input.aimX - transform.x);
            transform.rotation = angleInRadians * MathUtils.radiansToDegrees;
            weaponStateComponent.isShooting = input.shooting;
        }

        weaponStateComponent.shootTimer += deltaTime;

        if (!weaponStateComponent.isShooting) {
            weaponStateComponent.shootTimer = Math.min(weaponStateComponent.shootTimer, weapon.fireCooldown);
            return;
        }

        if (weapon.fireCooldown > 0f && weaponStateComponent.shootTimer >= weapon.fireCooldown) {
            boolean multiShot = weaponStateComponent.shootTimer >= weapon.fireCooldown * 2f;
            int shotsFired = 0;
            while (weaponStateComponent.shootTimer >= weapon.fireCooldown && shotsFired < MAX_SHOTS_PER_FRAME) {
                weaponStateComponent.shootTimer -= weapon.fireCooldown;
                RunStatsComponent runStats = context.getRunStats();
                OverchargeComponent triggeredOvercharge = null;
                OverchargeComponent overcharge = Mappers.overcharge.get(player);
                if (overcharge != null && overcharge.interval > 0) {
                    overcharge.shotCounter++;
                    if (overcharge.shotCounter >= overcharge.interval) {
                        overcharge.shotCounter = 0;
                        triggeredOvercharge = overcharge;
                    }
                }
                if (runStats != null) {
                    runStats.shotsFired++;
                    if (triggeredOvercharge != null) {
                        runStats.overchargeProcs++;
                    }
                }
                float leadDistance = multiShot ? weaponStateComponent.shootTimer * weapon.projectileSpeed : 0f;
                int megaIndex = weapon.projectileCount / 2;
                for (int i = 0; i < weapon.projectileCount; i++) {
                    shootAndCreateBullet(player, stats, weapon, transform, (float) i, bulletData, leadDistance,
                        (i == megaIndex) ? triggeredOvercharge : null);
                }
                FocusFireComponent focus = Mappers.focusFire.get(player);
                if (focus != null && focus.movingWithRetainedStacks && focus.currentStacks > 0) {
                    focus.retainedShotsRemaining--;
                    if (focus.retainedShotsRemaining <= 0) {
                        focus.currentStacks = 0;
                        focus.movingWithRetainedStacks = false;
                        focus.retainedShotsRemaining = 0;
                        FocusFireSystem.syncBuffs(player, focus, getEngine());
                        RuntimeBuffHelper.flushRecalc(player, getEngine());
                    }
                }
                shotsFired++;
            }
            weaponStateComponent.shootTimer = Math.min(weaponStateComponent.shootTimer, weapon.fireCooldown);
        }
    }

    private void shootAndCreateBullet(Entity owner, OffensiveStatsComponent stats, WeaponComponent weapon,
                                      TransformComponent transform, float i, ProjectileTemplateComponent bulletData,
                                      float leadDistance, OverchargeComponent triggeredOvercharge) {
        float baseAngleDeg = transform.rotation;
        float angleOffset = 0;

        if (weapon.projectileCount > 1) {
            float fraction = i / (weapon.projectileCount - 1);
            angleOffset = (fraction - 0.5f) * weapon.spreadAngle;
        }

        // Inaccuracy: random drift per bullet
        float drift = 0;
        if (weapon.inaccuracy > 0) {
            drift = MathUtils.random(-weapon.inaccuracy, weapon.inaccuracy);
        }

        float finalAngle = baseAngleDeg + angleOffset + drift;

        RunStatsComponent runStats = context.getRunStats();
        if (runStats != null) {
            runStats.primaryBulletsSpawned++;
        }

        entityFactory.createBullet(owner, transform, weapon, bulletData, stats, finalAngle, leadDistance,
            triggeredOvercharge);
    }
}
