package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.RadialPulseHelper;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.systems.core.CameraSystem;
import com.karatesan.game.ecs.systems.render.WorldEffectsLayer;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Drives anomaly zones:
 * - Gravity Well: pulls enemies inward and collapses into an AoE implosion releasing absorbed damage.
 * - Frost Ring: chills/slows enemies inside the ring (lingers after leaving, enabling Cryo Shatter).
 * - Paradox Collapse (Cryo Singularity): fusion build-up -> stun detonation.
 */
public class AnomalyZoneSystem extends EntitySystem implements PausableSystem {

    private static final float PARADOX_STUN_IMMUNITY_SEC = 1.8f;
    private static final Color SINGULARITY_COLLAPSE_COLOR = new Color(0.72f, 0.36f, 0.94f, 1f);
    private static final Color PARADOX_BLAST_COLOR = new Color(0.96f, 0.84f, 1.00f, 1f);

    private final EntityFactory factory;
    private final EnemySpatialGrid enemyGrid;
    private final AudioService audio;
    private final CameraSystem cameraSystem;
    private final WorldEffectsLayer effectsLayer;
    private final IntArray candidates = new IntArray(64);
    private ImmutableArray<Entity> zones;

    public AnomalyZoneSystem(EntityFactory factory, GameContext context, EnemySpatialGrid enemyGrid,
                             CameraSystem cameraSystem) {
        this(factory, context, enemyGrid, cameraSystem, null);
    }

    public AnomalyZoneSystem(EntityFactory factory, GameContext context, EnemySpatialGrid enemyGrid,
                             CameraSystem cameraSystem, WorldEffectsLayer effectsLayer) {
        this.factory = factory;
        this.enemyGrid = enemyGrid;
        this.audio = (context != null && context.getAudio() != null) ? context.getAudio() : NoOpAudioService.INSTANCE;
        this.cameraSystem = cameraSystem;
        this.effectsLayer = effectsLayer;
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        zones = engine.getEntitiesFor(Family.all(AnomalyZoneComponent.class, TransformComponent.class)
            .exclude(PendingRemovalComponent.class).get());
    }

    @Override
    public void update(float deltaTime) {
        if (zones == null || zones.size() == 0) {
            return;
        }

        for (int i = 0; i < zones.size(); i++) {
            Entity zoneEntity = zones.get(i);
            AnomalyZoneComponent zone = Mappers.anomalyZone.get(zoneEntity);
            TransformComponent zt = Mappers.transform.get(zoneEntity);
            if (zone == null || zt == null || zone.radius <= 0f) continue;

            LifeTimeComponent life = Mappers.lifeTime.get(zoneEntity);
            boolean expiringThisTick = (life != null && life.timer <= deltaTime);

            switch (zone.type) {
                case GRAVITY_WELL -> {
                    applyGravityPull(zt.x, zt.y, zone.radius, zone.pullSpeed, deltaTime);
                    if (expiringThisTick) {
                        detonateSingularity(zone, zt);
                    }
                }
                case FROST_RING -> applyFrostRingChill(zt.x, zt.y, zone);
                case PARADOX_COLLAPSE -> {
                    applyGravityPull(zt.x, zt.y, zone.radius, zone.pullSpeed, deltaTime);
                    if (expiringThisTick) {
                        detonateParadox(zone, zt);
                    }
                }
            }
        }
    }

    private void applyGravityPull(float cx, float cy, float radius, float pullSpeed, float deltaTime) {
        if (enemyGrid == null || enemyGrid.size == 0 || pullSpeed <= 0f) return;
        int hitCount = RadialPulseHelper.collectInCircle(enemyGrid, cx, cy, radius, 0, candidates);
        for (int k = 0; k < hitCount; k++) {
            int idx = candidates.get(k);
            EnemyComponent enemy = Mappers.enemy.get(enemyGrid.entities[idx]);
            if (enemy == null) continue;
            StatusEffectHelper.applyPullToward(enemy, cx, cy,
                enemyGrid.posX[idx], enemyGrid.posY[idx], pullSpeed, deltaTime);
        }
    }

    private void applyFrostRingChill(float cx, float cy, AnomalyZoneComponent zone) {
        if (enemyGrid == null || enemyGrid.size == 0 || zone.chillDuration <= 0f) return;
        int hitCount = RadialPulseHelper.collectInCircle(enemyGrid, cx, cy, zone.radius, 0, candidates);
        for (int k = 0; k < hitCount; k++) {
            int idx = candidates.get(k);
            EnemyComponent enemy = Mappers.enemy.get(enemyGrid.entities[idx]);
            if (enemy == null) continue;
            StatusEffectHelper.applyChill(enemy, zone.slowPercent, zone.chillDuration);
        }
    }

    private void detonateSingularity(AnomalyZoneComponent zone, TransformComponent zt) {
        if (factory == null || zone.owner == null) return;
        float dmg = computeCollapseDamage(zone);

        candidates.clear();
        if (dmg > 0f) {
            RadialPulseHelper.emitShockwave(factory, enemyGrid, candidates, zone.owner,
                zt.x, zt.y, zone.radius, dmg, 0f,
                HitSourceType.CHAOS_IMPLOSION, 1, 0, SINGULARITY_COLLAPSE_COLOR, 0.30f);
        } else if (enemyGrid != null) {
            RadialPulseHelper.collectInCircle(enemyGrid, zt.x, zt.y, zone.radius, 0, candidates);
        }

        if (zone.collapsePullImpulse > 0f && enemyGrid != null) {
            for (int k = 0; k < candidates.size; k++) {
                int idx = candidates.get(k);
                StatusEffectHelper.applyPullImpulse(Mappers.enemy.get(enemyGrid.entities[idx]),
                    zt.x, zt.y, enemyGrid.posX[idx], enemyGrid.posY[idx], zone.collapsePullImpulse);
            }
        }

        if (effectsLayer != null) {
            effectsLayer.spawnSingularityCollapseBurst(zt.x, zt.y, zone.radius);
        }
        audio.playAt(SoundCue.PERK_CHAOS_COLLAPSE, zt.x, zt.y);
        if (cameraSystem != null) {
            cameraSystem.triggerShake(0.09f, 1.8f + 1.6f * zone.getChargeRatio());
        }
    }

    private void detonateParadox(AnomalyZoneComponent zone, TransformComponent zt) {
        if (factory == null || zone.owner == null) return;
        float dmg = computeCollapseDamage(zone);

        candidates.clear();
        if (dmg > 0f) {
            RadialPulseHelper.emitShockwave(factory, enemyGrid, candidates, zone.owner,
                zt.x, zt.y, zone.radius, dmg, 0f,
                HitSourceType.CHAOS_IMPLOSION, 1, 0, PARADOX_BLAST_COLOR, 0.36f);
        } else if (enemyGrid != null) {
            RadialPulseHelper.collectInCircle(enemyGrid, zt.x, zt.y, zone.radius, 0, candidates);
        }

        if (enemyGrid != null) {
            for (int k = 0; k < candidates.size; k++) {
                int idx = candidates.get(k);
                EnemyComponent enemy = Mappers.enemy.get(enemyGrid.entities[idx]);
                if (enemy == null) continue;
                if (zone.collapsePullImpulse > 0f) {
                    StatusEffectHelper.applyPullImpulse(enemy, zt.x, zt.y,
                        enemyGrid.posX[idx], enemyGrid.posY[idx], zone.collapsePullImpulse);
                }
                if (zone.paradoxStunDuration > 0f) {
                    StatusEffectHelper.applyStun(enemy, zone.paradoxStunDuration, PARADOX_STUN_IMMUNITY_SEC);
                }
            }
        }

        if (effectsLayer != null) {
            effectsLayer.spawnParadoxBurst(zt.x, zt.y, zone.radius);
        }
        // PERK_CHAOS_PARADOX plays at fusion spawn so its 1.20s build-up peaks on detonation.
        if (cameraSystem != null) {
            cameraSystem.triggerShake(0.16f, 5.2f);
        }
    }

    private static float computeCollapseDamage(AnomalyZoneComponent zone) {
        WeaponComponent wpn = Mappers.weapon.get(zone.owner);
        OffensiveStatsComponent off = Mappers.offense.get(zone.owner);
        float baseDmg = (wpn != null && off != null)
            ? WeaponComponent.averageDamage(wpn, off) * zone.collapseDamagePercent
            : 0f;
        return baseDmg + zone.absorbedDamage;
    }
}
