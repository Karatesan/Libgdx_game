package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.InvincibilityComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.event.DeathEventComponent;
import com.karatesan.game.ecs.components.event.FatalDamageComponent;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.components.perks.AssassinsMarkComponent;
import com.karatesan.game.ecs.components.perks.ReactiveArmorComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.DefenseStatsComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;

/**
 * Resolves pending hits in order:
 * 1. Validity -> 2. Immunity -> 3. Dodge (grants i-frames) ->
 * 4. Crit (from payload) -> 5. Armor (hyperbolic) -> 6. Apply HP damage ->
 * 7. Lethal check (FatalDamage / DeathEvent) -> 8. I-frames (only if damage > 0).
 * Post-hit systems react to resolved hits; they do not mutate a hit in progress.
 */
public class CombatResolutionSystem extends IteratingSystem {

    private final GameConfig config;
    private ImmutableArray<Entity> anomalyZones;

    public CombatResolutionSystem(GameConfig config) {
        super(Family.all(HitEventComponent.class).exclude(ResolvedHitComponent.class).get());
        this.config = config;
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        anomalyZones = engine.getEntitiesFor(Family.all(AnomalyZoneComponent.class, TransformComponent.class)
            .exclude(PendingRemovalComponent.class).get());
    }

    @Override
    protected void processEntity(Entity eventEntity, float deltaTime) {
        HitEventComponent hit = Mappers.hitEvent.get(eventEntity);
        if (!isValid(hit)) {
            hit.outcome = HitOutcome.INVALID;
            markResolved(eventEntity);
            return;
        }

        if (Mappers.invincibility.has(hit.target)) {
            hit.finalDamage = 0f;
            hit.outcome = HitOutcome.IMMUNE;
            markResolved(eventEntity);
            return;
        }

        DefenseStatsComponent defense = Mappers.defense.get(hit.target);

        if (defense != null && defense.dodgeChance > 0f) {
            if (MathUtils.random() < defense.dodgeChance) {
                hit.finalDamage = 0f;
                hit.outcome = HitOutcome.DODGED;
                //without this when dodged player get instant hit by enemy
                if (Mappers.player.has(hit.target)) {
                    addInvincibility(hit.target);
                }
                markResolved(eventEntity);
                return;
            }
        }

        if (Mappers.player.has(hit.target)) {
            ReactiveArmorComponent reactive = Mappers.reactiveArmor.get(hit.target);
            if (reactive != null && reactive.currentPlates > 0) {
                boolean wasFull = reactive.currentPlates >= reactive.maxPlates;
                reactive.currentPlates--;
                if (wasFull) {
                    reactive.remainingCooldown = reactive.cooldown;
                    reactive.plateRechargeElapsed = 0f;
                }
                hit.finalDamage = 0f;
                hit.outcome = HitOutcome.BLOCKED;
                addInvincibility(hit.target);
                markResolved(eventEntity);
                return;
            }
        }

        applyCrit(hit);
        EnemyComponent targetEnemy = Mappers.enemy.get(hit.target);
        if (targetEnemy != null && targetEnemy.isVulnerable()) {
            hit.finalDamage *= (1f + targetEnemy.vulnerabilityBonus);
        }
        hit.damageBeforeArmor = hit.finalDamage;
        applyArmor(hit, defense);
        applyHealthDamage(hit);
        if (targetEnemy != null && hit.finalDamage > 0f && hit.sourceType != HitSourceType.CHAOS_IMPLOSION) {
            feedSingularityAbsorption(hit.x, hit.y, hit.finalDamage);
        }
        markResolved(eventEntity);
    }

    private void feedSingularityAbsorption(float hitX, float hitY, float damage) {
        if (anomalyZones == null || anomalyZones.size() == 0) return;
        for (int i = 0; i < anomalyZones.size(); i++) {
            Entity ze = anomalyZones.get(i);
            AnomalyZoneComponent zone = Mappers.anomalyZone.get(ze);
            if (zone == null || zone.type != AnomalyZoneComponent.AnomalyType.GRAVITY_WELL || zone.absorbRatio <= 0f) {
                continue;
            }
            TransformComponent zt = Mappers.transform.get(ze);
            if (zt == null) continue;
            float dx = hitX - zt.x;
            float dy = hitY - zt.y;
            float r = zone.radius + 14f;
            if (dx * dx + dy * dy <= r * r) {
                float added = damage * zone.absorbRatio;
                zone.absorbedDamage = Math.min(zone.maxAbsorbedDamage, zone.absorbedDamage + added);
            }
        }
    }

    private boolean isValid(HitEventComponent hit) {
        if (hit.target == null || Mappers.pendingRemoval.has(hit.target) || Mappers.deathEvent.has(
            hit.target) || Mappers.fatalDamage.has(hit.target)) {
            return false;
        }
        HealthComponent health = Mappers.health.get(hit.target);
        return health != null && health.currentHp > 0f;
    }

    private void applyCrit(HitEventComponent hit) {
        DamagePayloadComponent payload = hit.source != null ? Mappers.damage.get(hit.source) : null;
        float critChance = payload != null ? payload.critChance : hit.critChance;
        float critMult = payload != null ? payload.critMultiplier : hit.critMultiplier;
        if (critChance <= 0f) {
            return;
        }
        EnemyComponent targetEnemy = Mappers.enemy.get(hit.target);
        if (targetEnemy != null && targetEnemy.isAssassinsMarked && hit.attacker != null) {
            AssassinsMarkComponent mark = Mappers.assassinsMark.get(hit.attacker);
            if (mark != null) {
                critChance = Math.min(1.0f, critChance + mark.markBonusCritChance);
                critMult += mark.markBonusCritMult;
            }
        }

        if (critChance >= 1.0f || MathUtils.random() < critChance) {
            hit.crit = true;
            if (targetEnemy != null && targetEnemy.isFrozen()) {
                critMult += targetEnemy.frozenCritMultBonus;
            }
            hit.finalDamage *= critMult;
        }
    }

    private void applyArmor(HitEventComponent hit, DefenseStatsComponent defense) {
        if (defense == null || defense.armor <= 0f || config.armorConstant <= 0f) {
            return;
        }
        hit.finalDamage *= config.armorConstant / (config.armorConstant + defense.armor);
    }

    private void applyHealthDamage(HitEventComponent hit) {
        HealthComponent health = Mappers.health.get(hit.target);
        boolean isPlayer = Mappers.player.has(hit.target);
        if (isPlayer && hit.finalDamage > 0f) {
            DefenseStatsComponent def = Mappers.defense.get(hit.target);
            if (def != null && def.maxHitDamageCapPercent > 0f) {
                float cap = health.maxHp * def.maxHitDamageCapPercent;
                if (hit.finalDamage > cap) {
                    hit.finalDamage = cap;
                }
            }
        }
        hit.hpBeforeHit = health.currentHp;
        health.currentHp -= hit.finalDamage;

        if (health.currentHp <= 0f) {
            hit.lethal = true;
            hit.outcome = HitOutcome.KILLED;

            if (isPlayer) {
                FatalDamageComponent fatal = getEngine().createComponent(FatalDamageComponent.class);
                hit.target.add(fatal);
            } else {
                DeathEventComponent death = getEngine().createComponent(DeathEventComponent.class);
                death.killer = hit.attacker;
                death.source = hit.source;
                death.sourceType = hit.sourceType;
                death.x = hit.x;
                death.y = hit.y;
                death.procDepth = hit.procDepth;
                hit.target.add(death);
            }
        } else {
            if (isPlayer && hit.finalDamage > 0f) {
                addInvincibility(hit.target);
            }
            hit.outcome = HitOutcome.DAMAGED;
        }
    }

    private void markResolved(Entity eventEntity) {
        eventEntity.add(getEngine().createComponent(ResolvedHitComponent.class));
    }

    private void addInvincibility(Entity player) {
        InvincibilityComponent invincibility = getEngine().createComponent(InvincibilityComponent.class);
        invincibility.timer = config.iFramesDuration;
        player.add(invincibility);
    }
}
