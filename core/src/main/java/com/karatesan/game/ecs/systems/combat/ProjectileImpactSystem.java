package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntFloatMap;
import com.badlogic.gdx.utils.ObjectSet;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileHitHistoryComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.stats.DefenseStatsComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.logic.combat.continuation.PierceContinuationRule;
import com.karatesan.game.ecs.logic.combat.continuation.ProjectileContinuationRule;
import com.karatesan.game.ecs.logic.combat.continuation.RicochetContinuationRule;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileTargetingHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;

/**
 * Owns projectile hit continuation rules (ricochet, pierce, damage decay, hit history, and termination)
 * before {@link CombatResolutionSystem} resolves damage and post-hit effects run.
 */
public final class ProjectileImpactSystem extends EntitySystem {

    private final Family hitEventFamily = Family.all(HitEventComponent.class)
        .exclude(ResolvedHitComponent.class)
        .get();

    private final Array<ProjectileContinuationRule> continuationRules = new Array<>();
    private final ProjectileImpactContext context = new ProjectileImpactContext();
    private final ProjectileTargetingHelper targetingHelper;
    private final GameConfig config;
    private final AudioService audio;

    private final ObjectSet<Entity> stoppedBullets = new ObjectSet<>();
    private final Array<Entity> cancelledEvents = new Array<>(16);
    private final IntFloatMap estimatedEnemyHp = new IntFloatMap(64);

    private ImmutableArray<Entity> hitEvents;

    public ProjectileImpactSystem(GameConfig config, EnemySpatialGrid grid, AudioService audio) {
        this.config = config;
        this.audio = audio != null ? audio : NoOpAudioService.INSTANCE;
        this.targetingHelper = new ProjectileTargetingHelper(grid);
        continuationRules.add(new RicochetContinuationRule(targetingHelper, config.ricochetMaxBounceRange, this.audio));
        continuationRules.add(new PierceContinuationRule(this.audio));
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        hitEvents = engine.getEntitiesFor(hitEventFamily);
    }

    @Override
    public void update(float deltaTime) {
        if (hitEvents.size() == 0) {
            return;
        }

        stoppedBullets.clear();
        cancelledEvents.clear();
        estimatedEnemyHp.clear();

        for (int i = 0; i < hitEvents.size(); i++) {
            Entity eventEntity = hitEvents.get(i);
            HitEventComponent hit = Mappers.hitEvent.get(eventEntity);

            if (hit.sourceType != HitSourceType.PROJECTILE) {
                continue;
            }

            Entity bullet = hit.source;
            if (bullet == null) {
                throw new IllegalStateException("Projectile hit has null source bullet.");
            }

            if (stoppedBullets.contains(bullet) || Mappers.pendingRemoval.has(bullet)) {
                cancelledEvents.add(eventEntity);
                continue;
            }

            if (hit.target == null || Mappers.pendingRemoval.has(hit.target) || Mappers.deathEvent.has(hit.target)) {
                cancelledEvents.add(eventEntity);
                continue;
            }

            HealthComponent targetHp = Mappers.health.get(hit.target);
            if (targetHp == null || targetHp.currentHp <= 0f) {
                cancelledEvents.add(eventEntity);
                continue;
            }

            EnemyComponent enemy = Mappers.enemy.get(hit.target);
            if (enemy != null && enemy.entityId != 0
                && estimatedEnemyHp.containsKey(enemy.entityId)
                && estimatedEnemyHp.get(enemy.entityId, 1f) <= 0f) {
                cancelledEvents.add(eventEntity);
                continue;
            }

            DamagePayloadComponent payload = Mappers.damage.get(bullet);
            if (payload == null) {
                throw new IllegalStateException("Projectile source has no DamagePayloadComponent.");
            }

            hit.rawDamage = payload.currentDamage;
            hit.finalDamage = payload.currentDamage;

            var bulletComp = Mappers.bullet.get(bullet);
            if (bulletComp != null && bulletComp.isSeekerMissile) {
                audio.playAt(bulletComp.armed ? SoundCue.SEEKER_IMPACT : SoundCue.SEEKER_DUD_IMPACT, hit.x, hit.y);
            } else if (bulletComp != null && bulletComp.origin == ProjectileOrigin.SOUL_HARVEST) {
                audio.playAt(SoundCue.PERK_SOUL_HARVEST_HIT, hit.x, hit.y);
            }
            if (bulletComp != null && !bulletComp.armed) {
                hit.rawDamage *= bulletComp.unarmedDamageMultiplier;
                hit.finalDamage *= bulletComp.unarmedDamageMultiplier;
            }

            if (enemy != null && enemy.entityId != 0) {
                DefenseStatsComponent def = Mappers.defense.get(hit.target);
                boolean canMiss = Mappers.invincibility.has(hit.target) || (def != null && def.dodgeChance > 0f);
                if (!canMiss) {
                    float guaranteedDmg = hit.rawDamage;
                    if (def != null && def.armor > 0f && config.armorConstant > 0f) {
                        guaranteedDmg *= config.armorConstant / (config.armorConstant + def.armor);
                    }
                    float rem = estimatedEnemyHp.get(enemy.entityId, targetHp.currentHp) - guaranteedDmg;
                    estimatedEnemyHp.put(enemy.entityId, rem);
                }
            }

            if (bulletComp != null) {
                hit.fromRicochet = bulletComp.isRicochet;
                hit.fromPierce = bulletComp.isPierce;
            }

            ProjectileHitHistoryComponent history = Mappers.hitHistory.get(bullet);
            if (history != null && enemy != null) {
                history.hitTargetIds.add(enemy.entityId);
            }

            context.set(getEngine(), eventEntity, hit, bullet, payload);

            boolean continued = false;
            for (int r = 0; r < continuationRules.size; r++) {
                if (continuationRules.get(r).tryContinue(context)) {
                    continued = true;
                    break;
                }
            }

            if (!continued) {
                killBullet(bullet);
                stoppedBullets.add(bullet);
            } else if (context.stopSameFrameHits) {
                stoppedBullets.add(bullet);
            }

            context.clear();
        }

        for (int i = 0; i < cancelledEvents.size; i++) {
            getEngine().removeEntity(cancelledEvents.get(i));
        }
    }

    private void killBullet(Entity bullet) {
        if (!Mappers.pendingRemoval.has(bullet)) {
            bullet.add(getEngine().createComponent(PendingRemovalComponent.class));
        }
    }
}
