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
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.PierceStampComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.RadialPulseHelper;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.systems.core.CameraSystem;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Drives Chaos Theory's 2-pillar spacetime zones:
 * - Singularity: pulls enemies inward and collapses into an AoE implosion releasing absorbed damage.
 * - Chrono Rift: slows + applies vulnerability to enemies and Warp-Charges player bullets flying through it.
 * - Paradox Collapse: fusion build-up -> stun detonation -> delayed spacetime echo shockwave.
 */
public class AnomalyZoneSystem extends EntitySystem implements PausableSystem {

    private static final float TIME_BUBBLE_EFFECT_DURATION = 0.25f;
    private static final float PARADOX_STUN_IMMUNITY_SEC = 1.8f;
    private static final Color SINGULARITY_COLLAPSE_COLOR = new Color(0.84f, 0.34f, 1.0f, 1f);
    private static final Color PARADOX_WAVE1_COLOR = new Color(1.0f, 0.72f, 0.96f, 1f);
    private static final Color PARADOX_ECHO_COLOR = new Color(0.32f, 0.95f, 1.0f, 1f);
    private static final Color WARP_BULLET_TINT = new Color(0.45f, 0.96f, 1.0f, 1f);

    private final EntityFactory factory;
    private final EnemySpatialGrid enemyGrid;
    private final AudioService audio;
    private final CameraSystem cameraSystem;
    private final IntArray candidates = new IntArray(64);
    private ImmutableArray<Entity> zones;
    private ImmutableArray<Entity> bullets;

    public AnomalyZoneSystem(EntityFactory factory, GameContext context, EnemySpatialGrid enemyGrid,
                             CameraSystem cameraSystem) {
        this.factory = factory;
        this.enemyGrid = enemyGrid;
        this.audio = (context != null && context.getAudio() != null) ? context.getAudio() : NoOpAudioService.INSTANCE;
        this.cameraSystem = cameraSystem;
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        zones = engine.getEntitiesFor(Family.all(AnomalyZoneComponent.class, TransformComponent.class)
            .exclude(PendingRemovalComponent.class).get());
        bullets = engine.getEntitiesFor(Family.all(BulletComponent.class, TransformComponent.class,
                DamagePayloadComponent.class).exclude(PendingRemovalComponent.class).get());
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

            if (zone.warpFlashTimer > 0f) {
                zone.warpFlashTimer = Math.max(0f, zone.warpFlashTimer - deltaTime);
            }

            LifeTimeComponent life = Mappers.lifeTime.get(zoneEntity);
            boolean expiringThisTick = (life != null && life.timer <= deltaTime);

            switch (zone.type) {
                case GRAVITY_WELL -> {
                    applyGravityPull(zt.x, zt.y, zone.radius, zone.pullSpeed, deltaTime);
                    if (expiringThisTick) {
                        detonateSingularity(zone, zt);
                    }
                }
                case TIME_BUBBLE -> {
                    applyChronoRiftDebuffs(zt.x, zt.y, zone);
                    applyWarpChargeToBullets(zt.x, zt.y, zone);
                }
                case PARADOX_COLLAPSE -> {
                    if (!zone.echoPending) {
                        applyGravityPull(zt.x, zt.y, zone.radius, zone.pullSpeed, deltaTime);
                        if (expiringThisTick) {
                            detonateParadoxWave1(zone, zt, life, deltaTime);
                        }
                    } else if (expiringThisTick) {
                        detonateParadoxEcho(zone, zt);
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

    private void applyChronoRiftDebuffs(float cx, float cy, AnomalyZoneComponent zone) {
        if (enemyGrid == null || enemyGrid.size == 0) return;
        int hitCount = RadialPulseHelper.collectInCircle(enemyGrid, cx, cy, zone.radius, 0, candidates);
        for (int k = 0; k < hitCount; k++) {
            int idx = candidates.get(k);
            EnemyComponent enemy = Mappers.enemy.get(enemyGrid.entities[idx]);
            if (enemy == null) continue;
            StatusEffectHelper.applySlow(enemy, zone.slowPercent, TIME_BUBBLE_EFFECT_DURATION);
            StatusEffectHelper.applyVulnerability(enemy, zone.vulnerabilityBonus, TIME_BUBBLE_EFFECT_DURATION);
        }
    }

    private void applyWarpChargeToBullets(float cx, float cy, AnomalyZoneComponent zone) {
        if (bullets == null || bullets.size() == 0 || zone.warpDamageBonus <= 0f) return;
        float rSq = zone.radius * zone.radius;
        for (int i = 0; i < bullets.size(); i++) {
            Entity bulletEntity = bullets.get(i);
            BulletComponent bullet = Mappers.bullet.get(bulletEntity);
            if (bullet == null || bullet.warpCharged) continue;

            DamagePayloadComponent payload = Mappers.damage.get(bulletEntity);
            if (payload == null || payload.owner == null || !Mappers.player.has(payload.owner)) continue;

            TransformComponent bt = Mappers.transform.get(bulletEntity);
            if (bt == null) continue;
            if (!segmentIntersectsCircle(bt.prevX, bt.prevY, bt.x, bt.y, cx, cy, rSq)) continue;

            bullet.warpCharged = true;
            float dmgMult = 1f + zone.warpDamageBonus;
            payload.baseDamage *= dmgMult;
            payload.currentDamage *= dmgMult;
            if (zone.warpCritChanceBonus > 0f) {
                payload.critChance = Math.min(1f, payload.critChance + zone.warpCritChanceBonus);
            }

            VelocityComponent vel = Mappers.velocity.get(bulletEntity);
            if (vel != null && zone.warpSpeedBonus > 0f) {
                float speedMult = 1f + zone.warpSpeedBonus;
                vel.x *= speedMult;
                vel.y *= speedMult;
                vel.speed *= speedMult;
            }

            if (zone.warpBonusPierce > 0) {
                PierceStampComponent pierce = Mappers.pierce.get(bulletEntity);
                if (pierce == null) {
                    pierce = getEngine().createComponent(PierceStampComponent.class);
                    ProjectileTemplateComponent tmpl = Mappers.template.get(payload.owner);
                    pierce.remaining = zone.warpBonusPierce;
                    pierce.damageRetention = tmpl != null ? tmpl.pierceDamageRetention : 1f;
                    bulletEntity.add(pierce);
                } else if (pierce.remaining < PierceStampComponent.INFINITE_PIERCE) {
                    pierce.remaining += zone.warpBonusPierce;
                }
            }

            VisualComponent vis = Mappers.visual.get(bulletEntity);
            if (vis != null) {
                vis.tint = WARP_BULLET_TINT;
            }

            zone.warpFlashTimer = 0.22f;
            audio.playAt(SoundCue.PERK_CHAOS_WARP, bt.x, bt.y);
        }
    }

    private void detonateSingularity(AnomalyZoneComponent zone, TransformComponent zt) {
        if (factory == null || zone.owner == null) return;
        float dmg = computeCollapseDamage(zone);
        if (dmg <= 0f) return;

        candidates.clear();
        RadialPulseHelper.emitShockwave(factory, enemyGrid, candidates, zone.owner,
            zt.x, zt.y, zone.radius, dmg, 0f,
            HitSourceType.CHAOS_IMPLOSION, 1, 0, SINGULARITY_COLLAPSE_COLOR, 0.30f);

        if (zone.collapsePullImpulse > 0f && enemyGrid != null) {
            for (int k = 0; k < candidates.size; k++) {
                int idx = candidates.get(k);
                StatusEffectHelper.applyPullImpulse(Mappers.enemy.get(enemyGrid.entities[idx]),
                    zt.x, zt.y, enemyGrid.posX[idx], enemyGrid.posY[idx], zone.collapsePullImpulse);
            }
        }

        audio.playAt(SoundCue.PERK_CHAOS_COLLAPSE, zt.x, zt.y);
        if (cameraSystem != null) {
            cameraSystem.triggerShake(0.09f, 1.8f + 1.6f * zone.getChargeRatio());
        }
    }

    private void detonateParadoxWave1(AnomalyZoneComponent zone, TransformComponent zt,
                                      LifeTimeComponent life, float deltaTime) {
        if (factory == null || zone.owner == null) return;
        float dmg = computeCollapseDamage(zone);
        if (dmg <= 0f) return;

        candidates.clear();
        RadialPulseHelper.emitShockwave(factory, enemyGrid, candidates, zone.owner,
            zt.x, zt.y, zone.radius, dmg, 0f,
            HitSourceType.CHAOS_IMPLOSION, 1, 0, PARADOX_WAVE1_COLOR, 0.36f);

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

        if (cameraSystem != null) {
            cameraSystem.triggerShake(0.16f, 5.2f);
        }

        if (zone.paradoxEchoDelay > 0f && zone.paradoxEchoDamageRatio > 0f && life != null) {
            zone.echoPending = true;
            zone.echoDamage = dmg * zone.paradoxEchoDamageRatio;
            life.timer = zone.paradoxEchoDelay + deltaTime;
            life.maxTime = zone.paradoxEchoDelay;
        }
    }

    private void detonateParadoxEcho(AnomalyZoneComponent zone, TransformComponent zt) {
        if (factory == null || zone.owner == null || zone.echoDamage <= 0f) return;
        candidates.clear();
        RadialPulseHelper.emitShockwave(factory, enemyGrid, candidates, zone.owner,
            zt.x, zt.y, zone.radius * 1.08f, zone.echoDamage, 0f,
            HitSourceType.CHAOS_IMPLOSION, 1, 0, PARADOX_ECHO_COLOR, 0.28f);
        if (cameraSystem != null) {
            cameraSystem.triggerShake(0.08f, 2.6f);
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

    private static boolean segmentIntersectsCircle(float x0, float y0, float x1, float y1,
                                                   float cx, float cy, float rSq) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float lenSq = dx * dx + dy * dy;
        float px, py;
        if (lenSq <= 1e-6f) {
            px = x1;
            py = y1;
        } else {
            float t = ((cx - x0) * dx + (cy - y0) * dy) / lenSq;
            if (t < 0f) t = 0f;
            else if (t > 1f) t = 1f;
            px = x0 + dx * t;
            py = y0 + dy * t;
        }
        float ex = cx - px;
        float ey = cy - py;
        return ex * ex + ey * ey <= rSq;
    }
}
