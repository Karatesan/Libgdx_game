package com.karatesan.game.ecs.factory;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.DelayedBoilerBlastComponent;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.projectile.*;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.perks.ChaosTheoryComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VfxComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;

/**
 * Factory for combat effects, hazards, hit events, explosions, trails, proximity mines, and anomaly zones.
 */
public final class CombatEffectFactory {

    private static final Color EXPLOSION_COLOR = new Color(Color.ORANGE.r, Color.ORANGE.g, Color.ORANGE.b, 0.8f);
    private static final float EXPLOSION_VISUAL_DURATION = 0.36f;

    private final PooledEngine engine;
    private final ImmutableArray<Entity> anomalyZones;

    CombatEffectFactory(PooledEngine engine) {
        this.engine = engine;
        this.anomalyZones = engine.getEntitiesFor(Family.all(AnomalyZoneComponent.class)
            .exclude(PendingRemovalComponent.class).get());
    }

    public Entity createDelayedBoilerBlast(float x, float y, float delay, float blastRadius, float playerDamage,
                                           float enemyDamage, int chainDepth, int excludedEnemyId,
                                           Entity creditAttacker) {
        Entity blast = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;
        transform.prevX = x;
        transform.prevY = y;
        transform.size = blastRadius * 2f;

        DelayedBoilerBlastComponent db = engine.createComponent(DelayedBoilerBlastComponent.class);
        db.delayTimer = Math.max(0f, delay);
        db.maxDelay = Math.max(0f, delay);
        db.blastRadius = blastRadius;
        db.playerDamage = playerDamage;
        db.enemyDamage = enemyDamage;
        db.chainDepth = chainDepth;
        db.excludedEnemyId = excludedEnemyId;
        db.creditAttacker = creditAttacker;

        blast.add(transform).add(db);
        engine.addEntity(blast);
        return blast;
    }

    public void createProximityMine(Entity owner, float x, float y, float triggerRadius, float blastRadius,
                                    float damage, float knockbackForce, float slowPercent, float slowDuration,
                                    float armDelay, float lifetime) {
        Entity mineEntity = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;
        transform.z = 0;
        transform.size = 16f;

        LifeTimeComponent life = engine.createComponent(LifeTimeComponent.class);
        life.timer = lifetime;
        life.maxTime = lifetime;

        ProximityMineComponent mine = engine.createComponent(ProximityMineComponent.class);
        mine.owner = owner;
        mine.triggerRadius = triggerRadius;
        mine.blastRadius = blastRadius;
        mine.damage = damage;
        mine.knockbackForce = knockbackForce;
        mine.slowPercent = slowPercent;
        mine.slowDuration = slowDuration;
        mine.armTimer = armDelay;

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.PROXIMITY_MINE;

        mineEntity.add(transform).add(life).add(mine).add(visual);
        engine.addEntity(mineEntity);
    }

    public Entity findOverlappingAnomaly(AnomalyZoneComponent.AnomalyType type, float x, float y, float newRadius) {
        Entity best = null;
        float bestDistSq = Float.MAX_VALUE;
        for (int i = 0; i < anomalyZones.size(); i++) {
            Entity existing = anomalyZones.get(i);
            AnomalyZoneComponent z = Mappers.anomalyZone.get(existing);
            TransformComponent t = Mappers.transform.get(existing);
            if (z == null || t == null || z.type != type) continue;
            float dx = t.x - x;
            float dy = t.y - y;
            float threshold = (z.radius + newRadius) * 0.85f;
            float distSq = dx * dx + dy * dy;
            if (distSq <= threshold * threshold && distSq < bestDistSq) {
                bestDistSq = distSq;
                best = existing;
            }
        }
        return best;
    }

    public void createAnomalyZone(Entity owner, AnomalyZoneComponent.AnomalyType type, float x, float y,
                                  ChaosTheoryComponent chaos, float carriedAbsorbedDamage) {
        if (chaos == null) return;
        float fallbackOffset = chaos.paradoxRadius * 0.42f;
        spawnAnomalyZone(owner, type, x, y, chaos, carriedAbsorbedDamage,
            -fallbackOffset, 0f, chaos.singularityRadius, chaos.timeBubbleRadius);
    }

    public void createParadoxCollapse(Entity owner, float x, float y, ChaosTheoryComponent chaos,
                                      float carriedAbsorbedDamage,
                                      float singOffsetX, float singOffsetY,
                                      float singStartRadius, float riftStartRadius) {
        if (chaos == null) return;
        spawnAnomalyZone(owner, AnomalyZoneComponent.AnomalyType.PARADOX_COLLAPSE, x, y, chaos,
            carriedAbsorbedDamage, singOffsetX, singOffsetY, singStartRadius, riftStartRadius);
    }

    private void spawnAnomalyZone(Entity owner, AnomalyZoneComponent.AnomalyType type, float x, float y,
                                  ChaosTheoryComponent chaos, float carriedAbsorbedDamage,
                                  float singOffsetX, float singOffsetY,
                                  float singStartRadius, float riftStartRadius) {

        int maxActiveOfType = (type == AnomalyZoneComponent.AnomalyType.PARADOX_COLLAPSE) ? 0 : chaos.maxZonesPerType;
        if (maxActiveOfType > 0) {
            int activeCount = 0;
            Entity oldest = null;
            float oldestTimer = Float.MAX_VALUE;
            for (int i = 0; i < anomalyZones.size(); i++) {
                Entity existing = anomalyZones.get(i);
                AnomalyZoneComponent z = Mappers.anomalyZone.get(existing);
                if (z == null || z.type != type) continue;
                activeCount++;
                LifeTimeComponent existingLife = Mappers.lifeTime.get(existing);
                float rem = existingLife != null ? existingLife.timer : 0f;
                if (rem < oldestTimer) {
                    oldestTimer = rem;
                    oldest = existing;
                }
            }
            if (activeCount >= maxActiveOfType && oldest != null && !Mappers.pendingRemoval.has(oldest)) {
                oldest.add(engine.createComponent(PendingRemovalComponent.class));
            }
        }

        float radius;
        float duration;
        switch (type) {
            case GRAVITY_WELL -> {
                radius = chaos.singularityRadius;
                duration = chaos.singularityDuration;
            }
            case TIME_BUBBLE -> {
                radius = chaos.timeBubbleRadius;
                duration = chaos.timeBubbleDuration;
            }
            case PARADOX_COLLAPSE -> {
                radius = chaos.paradoxRadius;
                duration = Math.max(0.05f, chaos.paradoxBuildUpDuration);
            }
            default -> {
                return;
            }
        }

        Entity zoneEntity = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;
        transform.z = -1;
        transform.size = radius * 2f;

        LifeTimeComponent life = engine.createComponent(LifeTimeComponent.class);
        life.timer = duration;
        life.maxTime = duration;

        AnomalyZoneComponent zone = engine.createComponent(AnomalyZoneComponent.class);
        zone.type = type;
        zone.owner = owner;
        zone.radius = radius;

        WeaponComponent wpn = owner != null ? Mappers.weapon.get(owner) : null;
        OffensiveStatsComponent off = owner != null ? Mappers.offense.get(owner) : null;
        float avgDmg = (wpn != null && off != null) ? WeaponComponent.averageDamage(wpn, off) : 0f;

        if (type == AnomalyZoneComponent.AnomalyType.GRAVITY_WELL) {
            zone.pullSpeed = chaos.singularityPullSpeed;
            zone.absorbRatio = chaos.singularityAbsorbRatio;
            zone.maxAbsorbedDamage = avgDmg * chaos.singularityMaxStoredMultiplier;
            zone.collapseDamagePercent = chaos.singularityBaseDamagePercent;
            zone.collapsePullImpulse = chaos.singularityCollapsePullImpulse;
        } else if (type == AnomalyZoneComponent.AnomalyType.TIME_BUBBLE) {
            zone.slowPercent = chaos.timeBubbleSlowPercent;
            zone.vulnerabilityBonus = chaos.timeBubbleVulnerability;
            zone.warpDamageBonus = chaos.warpDamageBonus;
            zone.warpSpeedBonus = chaos.warpSpeedBonus;
            zone.warpCritChanceBonus = chaos.warpCritChanceBonus;
            zone.warpBonusPierce = chaos.warpBonusPierce;
        } else {
            zone.pullSpeed = chaos.singularityPullSpeed * 1.45f;
            zone.absorbedDamage = Math.max(0f, carriedAbsorbedDamage);
            zone.maxAbsorbedDamage = Math.max(1f, avgDmg * chaos.singularityMaxStoredMultiplier * chaos.paradoxAbsorbMultiplier);
            zone.collapseDamagePercent = chaos.paradoxDamagePercent;
            zone.collapsePullImpulse = chaos.singularityCollapsePullImpulse * 1.25f;
            zone.paradoxStunDuration = chaos.paradoxStunDuration;
            zone.singStartOffsetX = singOffsetX;
            zone.singStartOffsetY = singOffsetY;
            zone.singStartRadius = singStartRadius > 0f ? singStartRadius : chaos.singularityRadius;
            zone.riftStartRadius = riftStartRadius > 0f ? riftStartRadius : chaos.timeBubbleRadius;
        }

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.ANOMALY_ZONE;

        zoneEntity.add(transform).add(life).add(zone).add(visual);
        engine.addEntity(zoneEntity);
    }

    public void createMuzzleFlashVfx(float x, float y, float visualZ, float rotationDeg, float size, float duration,
                                     Color color, int tier, WeaponVisualType weaponVisual,
                                     boolean followPlayerMuzzle) {
        Entity vfxEntity = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;
        transform.z = 2;
        transform.rotation = rotationDeg;
        transform.size = size;

        LifeTimeComponent life = engine.createComponent(LifeTimeComponent.class);
        life.timer = duration;
        life.maxTime = duration;

        VfxComponent vfx = engine.createComponent(VfxComponent.class);
        vfx.type = VfxType.MUZZLE_FLASH;
        vfx.color = color;
        vfx.size = size;
        vfx.tier = tier;
        vfx.seed = MathUtils.random(1000f);
        vfx.weaponVisual = weaponVisual != null ? weaponVisual : WeaponVisualType.BASIC;
        vfx.visualZ = visualZ;
        vfx.followPlayerMuzzle = followPlayerMuzzle;

        vfxEntity.add(transform).add(life).add(vfx);
        engine.addEntity(vfxEntity);
    }

    public void createVfx(VfxType type, float x, float y, float rotationDeg, float size, float duration, Color color,
                          int tier) {
        Entity vfxEntity = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;
        transform.z = 2;
        transform.rotation = rotationDeg;
        transform.size = size;

        LifeTimeComponent life = engine.createComponent(LifeTimeComponent.class);
        life.timer = duration;
        life.maxTime = duration;

        VfxComponent vfx = engine.createComponent(VfxComponent.class);
        vfx.type = type;
        vfx.color = color;
        vfx.size = size;
        vfx.tier = tier;
        vfx.seed = MathUtils.random(1000f);

        vfxEntity.add(transform).add(life).add(vfx);
        engine.addEntity(vfxEntity);
    }

    public void createLineVfx(VfxType type, float x1, float y1, float x2, float y2, float thickness, float duration,
                              Color color, int tier) {
        Entity vfxEntity = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x1;
        transform.y = y1;
        transform.z = 2;
        transform.size = thickness;

        LifeTimeComponent life = engine.createComponent(LifeTimeComponent.class);
        life.timer = duration;
        life.maxTime = duration;

        VfxComponent vfx = engine.createComponent(VfxComponent.class);
        vfx.type = type;
        vfx.color = color;
        vfx.endX = x2;
        vfx.endY = y2;
        vfx.size = thickness;
        vfx.tier = tier;
        vfx.seed = MathUtils.random(1000f);

        vfxEntity.add(transform).add(life).add(vfx);
        engine.addEntity(vfxEntity);
    }

    public void createTrailSegment(Entity owner, float x1, float y1, float x2, float y2,
                                   float radius, float duration, float dps, float slowPercent) {
        Entity segment = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = (x1 + x2) * 0.5f;
        transform.y = (y1 + y2) * 0.5f;
        transform.z = -1;
        transform.size = radius * 2f;

        LifeTimeComponent life = engine.createComponent(LifeTimeComponent.class);
        life.timer = duration;
        life.maxTime = duration;

        TrailSegmentComponent seg = engine.createComponent(TrailSegmentComponent.class);
        seg.owner = owner;
        seg.x1 = x1;
        seg.y1 = y1;
        seg.x2 = x2;
        seg.y2 = y2;
        seg.radius = radius;
        seg.dps = dps;
        seg.slowPercent = slowPercent;

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.BULLET_TRAIL;
        visual.tint = Color.ORANGE;

        segment.add(transform).add(life).add(seg).add(visual);
        engine.addEntity(segment);
    }

    public HitEventComponent createHitEvent(Entity target, Entity source, Entity attacker, HitSourceType sourceType,
                                            float damage, float x, float y, int procDepth) {
        Entity eventEntity = engine.createEntity();
        HitEventComponent hit = engine.createComponent(HitEventComponent.class);
        hit.target = target;
        hit.source = source;
        hit.attacker = attacker;
        hit.sourceType = sourceType;
        hit.rawDamage = damage;
        hit.finalDamage = damage;
        hit.x = x;
        hit.y = y;
        hit.procDepth = procDepth;
        eventEntity.add(hit);
        engine.addEntity(eventEntity);
        return hit;
    }

    public void createExplosion(float x, float y, float radius, float damage, Entity owner, int parentProcDepth) {
        createExplosion(x, y, radius, damage, owner, parentProcDepth, null);
    }

    public void createExplosion(float x, float y, float radius, float damage, Entity owner, int parentProcDepth,
                                Entity excludedTarget) {
        Entity explosion = engine.createEntity();
        LifeTimeComponent lifetime = engine.createComponent(LifeTimeComponent.class);

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;
        transform.z = 2;
        transform.size = radius * 2f;
        transform.rotation = 0;

        HitboxComponent hitbox = engine.createComponent(HitboxComponent.class);
        hitbox.radius = radius;

        lifetime.timer = EXPLOSION_VISUAL_DURATION;
        lifetime.maxTime = EXPLOSION_VISUAL_DURATION;

        DamagePayloadComponent payload = engine.createComponent(DamagePayloadComponent.class);
        payload.owner = owner;
        payload.baseDamage = damage;
        payload.currentDamage = damage;
        payload.critChance = 0f;
        payload.critMultiplier = 1f;
        payload.procDepth = parentProcDepth + 1;

        ExplosionComponent explosionComponent = engine.createComponent(ExplosionComponent.class);
        EnemyComponent excludedEnemy = excludedTarget != null ? Mappers.enemy.get(excludedTarget) : null;
        explosionComponent.excludedTargetId = excludedEnemy != null ? excludedEnemy.entityId : 0;
        explosionComponent.seed = MathUtils.random(1000f);
        explosionComponent.procDepth = parentProcDepth + 1;
        explosionComponent.visualBurstSpawned = false;

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.EXPLOSION;
        visual.tint = EXPLOSION_COLOR;

        explosion.add(payload).add(lifetime).add(transform).add(visual).add(hitbox).add(explosionComponent);
        engine.addEntity(explosion);

    }

}
