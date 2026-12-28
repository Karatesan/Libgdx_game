package com.karatesan.game.ecs.factory;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.projectile.*;
import com.karatesan.game.ecs.components.perks.BulletTrailComponent;
import com.karatesan.game.ecs.components.perks.OverchargeComponent;
import com.karatesan.game.ecs.components.perks.PainEngineComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;

/**
 * Factory for primary, secondary, and enemy projectile entities.
 */
public final class ProjectileFactory {

    private static final Color OVERCHARGE_COLOR = new Color(1f, 0.85f, 0.2f, 1f);

    private final PooledEngine engine;
    private final GameConfig config;

    ProjectileFactory(PooledEngine engine, GameConfig config) {
        this.engine = engine;
        this.config = config;
    }

    public Entity createEnemyProjectile(float x, float y, float dirX, float dirY, float speed, float damage,
                                        float radius, float range, EnemyType sourceType, Entity sourceEnemy) {
        Entity proj = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;
        transform.prevX = x;
        transform.prevY = y;
        transform.size = radius * 2f;
        transform.rotation = MathUtils.atan2(dirY, dirX) * MathUtils.radiansToDegrees;

        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);
        velocity.x = dirX * speed;
        velocity.y = dirY * speed;

        HitboxComponent hitbox = engine.createComponent(HitboxComponent.class);
        hitbox.radius = radius;

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.ENEMY_BULLET_SLAG;
        visual.tint = Color.ORANGE;

        EnemyProjectileComponent ep = engine.createComponent(EnemyProjectileComponent.class);
        ep.damage = damage;
        ep.remainingRange = range;
        ep.sourceEnemyType = sourceType;
        ep.sourceEnemy = sourceEnemy;

        proj.add(transform).add(velocity).add(hitbox).add(visual).add(ep);
        engine.addEntity(proj);
        return proj;
    }

    // --- BULLET SPAWNER ---
    public Entity createBullet(Entity owner, TransformComponent playerTransform, WeaponComponent weapon,
                             ProjectileTemplateComponent projectileTemplate, OffensiveStatsComponent stats,
                             float angle, float leadDistance, OverchargeComponent overcharge,
                             PainEngineComponent painEngine, float kineticCharge,
                             float muzzleX, float muzzleY, float muzzleZ, int visualSeed,
                             float shotDamageMult, int pierceOverride, float bonusCritChance) {

        Entity bullet = engine.createEntity();

        float rolledDamage = MathUtils.random(weapon.minDamage, weapon.maxDamage);
        float baseDamage = rolledDamage * stats.damageMultiplier * shotDamageMult;

        float angleRad = angle * MathUtils.degreesToRadians;

        float sizeMult = Math.max(0.5f, projectileTemplate.projectileSizeMultiplier);

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = muzzleX + MathUtils.cos(angleRad) * leadDistance;
        transform.y = muzzleY + MathUtils.sin(angleRad) * leadDistance;
        transform.prevX = playerTransform.x;
        transform.prevY = playerTransform.y;
        transform.z = 2;
        transform.size = config.bulletSize * 2f * sizeMult;
        transform.rotation = angle;

        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);
        velocity.x = MathUtils.cos(angleRad) * weapon.projectileSpeed;
        velocity.y = MathUtils.sin(angleRad) * weapon.projectileSpeed;
        velocity.speed = weapon.projectileSpeed;

        BulletComponent bulletTag = engine.createComponent(BulletComponent.class);
        bulletTag.range = weapon.range;
        bulletTag.distanceTravelled = leadDistance;
        bulletTag.origin = (overcharge != null) ? ProjectileOrigin.OVERCHARGE : ProjectileOrigin.PRIMARY;
        bulletTag.spawnSweepPending = true;
        bulletTag.spawnVisualZ = muzzleZ;
        bulletTag.visualZAge = 0f;
        bulletTag.visualSeed = visualSeed;
        bulletTag.armingDistance = projectileTemplate.armingDistance;
        bulletTag.unarmedDamageMultiplier = projectileTemplate.unarmedDamageMultiplier;
        bulletTag.armed = projectileTemplate.armingDistance <= 0f || leadDistance >= projectileTemplate.armingDistance;
        bulletTag.armFlashTimer = 0f;

        DamagePayloadComponent payload = engine.createComponent(DamagePayloadComponent.class);
        payload.owner = owner;
        payload.baseDamage = baseDamage;
        payload.currentDamage = baseDamage;
        payload.critChance = Math.min(1f, stats.critChance + bonusCritChance);
        payload.critMultiplier = stats.critMultiplier;
        payload.procDepth = 0;

        HitboxComponent hitbox = engine.createComponent(HitboxComponent.class);
        hitbox.radius = config.bulletSize * sizeMult;

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = projectileTemplate.projectileVisual;
        visual.tint = Color.WHITE;
        visual.variant = Math.max(1, projectileTemplate.projectileVisualTier);

        int pierceCount = pierceOverride >= 0 ? pierceOverride : projectileTemplate.pierceCount;
        int ricochetCount = projectileTemplate.ricochetCount;
        float ricochetChance = projectileTemplate.ricochetChance;
        float explosionChance = projectileTemplate.explosionChance;
        float explosionRadius = projectileTemplate.explosionRadius;

        if (overcharge != null) {
            payload.baseDamage *= overcharge.damageMultiplier;
            payload.currentDamage = payload.baseDamage;
            transform.size *= overcharge.sizeMultiplier;
            hitbox.radius *= overcharge.sizeMultiplier;
            if (overcharge.bonusPierce > 0 && pierceCount < PierceStampComponent.INFINITE_PIERCE) {
                pierceCount += overcharge.bonusPierce;
            }
            if (overcharge.guaranteedCrit) {
                payload.critChance = 1f;
            }
            visual.tint = OVERCHARGE_COLOR;
        }

        if (painEngine != null && kineticCharge >= painEngine.minTriggerCharge) {
            float chargeRatio = painEngine.maxCharge > 0f
                ? MathUtils.clamp(kineticCharge / painEngine.maxCharge, 0f, 1f) : 1f;
            payload.baseDamage += kineticCharge * painEngine.chargeMultiplier;
            payload.currentDamage = payload.baseDamage;
            if (painEngine.bonusPierce > 0 && pierceCount < PierceStampComponent.INFINITE_PIERCE) {
                int scaledPierce = Math.max(1, Math.round(1f + chargeRatio * Math.max(0, painEngine.bonusPierce - 1)));
                pierceCount += scaledPierce;
            }
            float slugSizeMult = 1f + 0.5f * chargeRatio;
            transform.size *= slugSizeMult;
            hitbox.radius *= slugSizeMult;
            bulletTag.bonusKnockback += painEngine.bonusKnockback;
            bulletTag.painHealOnKill = kineticCharge * painEngine.healPercentPerKill;
            if (overcharge == null) {
                visual.tint = Color.CORAL;
            }
        }

        if (ricochetChance > 0f && ricochetCount > 0) {
            RicochetStampComponent ricochet = engine.createComponent(RicochetStampComponent.class);
            ricochet.remaining = ricochetCount;
            ricochet.chance = ricochetChance;
            ricochet.damageRetention = projectileTemplate.ricochetDamageRetention;
            bullet.add(ricochet);
        }

        if (pierceCount > 0) {
            PierceStampComponent pierce = engine.createComponent(PierceStampComponent.class);
            pierce.remaining = pierceCount;
            pierce.damageRetention = projectileTemplate.pierceDamageRetention;
            bullet.add(pierce);
        }

        if (explosionChance > 0f) {
            ExplosionStampComponent ex = engine.createComponent(ExplosionStampComponent.class);
            ex.explosionDamageRatio = projectileTemplate.explosionDamageRatio;
            ex.explosionRadius = explosionRadius;
            ex.explosionChance = explosionChance;
            bullet.add(ex);
        }

        if (projectileTemplate.homingLevel > 0 && projectileTemplate.homingRange > 0f) {
            HomingComponent homing = engine.createComponent(HomingComponent.class);
            homing.range = projectileTemplate.homingRange;
            homing.turnRateDeg = homingTurnRateForLevel(projectileTemplate.homingLevel);
            homing.coneHalfAngleDeg = projectileTemplate.homingConeHalfAngleDeg;
            bullet.add(homing);
        }

        BulletTrailComponent trail = Mappers.bulletTrail.get(owner);
        if (trail != null && trail.trailDuration > 0f && trail.trailDamagePercent > 0f) {
            float avgHit = WeaponComponent.averageDamage(weapon, stats);
            float weaponDps = avgHit / Math.max(0.01f, weapon.fireCooldown);
            TrailEmitterComponent emitter = engine.createComponent(TrailEmitterComponent.class);
            emitter.duration = trail.trailDuration;
            emitter.dps = weaponDps * trail.trailDamagePercent;
            emitter.slowPercent = trail.trailSlowPercent;
            emitter.lastEmitX = transform.x;
            emitter.lastEmitY = transform.y;
            bullet.add(emitter);
        }

        bullet.add(transform);
        bullet.add(velocity);
        bullet.add(visual);
        bullet.add(bulletTag);
        bullet.add(payload);
        bullet.add(hitbox);
        bullet.add(engine.createComponent(ProjectileHitHistoryComponent.class));

        engine.addEntity(bullet);
        return bullet;
    }


    public Entity createSecondaryBullet(Entity owner, float x, float y, float angleDeg, float damagePercent,
                                        int procDepth, boolean inheritCrit, boolean inheritPierce,
                                        float rangeMultiplier, Color tint, ProjectileOrigin origin) {
        return createSecondaryBullet(owner, x, y, angleDeg, damagePercent, procDepth, inheritCrit, inheritPierce,
            rangeMultiplier, tint, 0f, 0f, 0f, 0f, VisualId.BULLET_BASIC, origin);
    }

    public Entity createSecondaryBullet(Entity owner, float x, float y, float angleDeg, float damagePercent,
                                        int procDepth, boolean inheritCrit, boolean inheritPierce,
                                        float rangeMultiplier, Color tint,
                                        float homingRange, float homingTurnRateDeg,
                                        float speedOverride, float minRange, VisualId visualId,
                                        ProjectileOrigin origin) {
        return createSecondaryBullet(owner, x, y, angleDeg, damagePercent, 0f, procDepth, inheritCrit, inheritPierce,
            false, rangeMultiplier, tint, homingRange, homingTurnRateDeg, speedOverride, minRange, visualId, origin);
    }

    public Entity createFlatSecondaryBullet(Entity owner, float x, float y, float angleDeg, float flatDamage,
                                            int procDepth, boolean inheritCrit, boolean inheritPierce,
                                            boolean inheritWeaponEffects, float rangeMultiplier, Color tint,
                                            ProjectileOrigin origin) {
        return createSecondaryBullet(owner, x, y, angleDeg, 0f, flatDamage, procDepth, inheritCrit, inheritPierce,
            inheritWeaponEffects, rangeMultiplier, tint, 0f, 0f, 0f, 0f, VisualId.BULLET_BASIC, origin);
    }

    private Entity createSecondaryBullet(Entity owner, float x, float y, float angleDeg, float damagePercent,
                                         float flatDamageOverride, int procDepth, boolean inheritCrit,
                                         boolean inheritPierce, boolean inheritWeaponEffects,
                                         float rangeMultiplier, Color tint,
                                         float homingRange, float homingTurnRateDeg,
                                         float speedOverride, float minRange, VisualId visualId,
                                         ProjectileOrigin origin) {
        WeaponComponent weapon = Mappers.weapon.get(owner);
        OffensiveStatsComponent stats = Mappers.offense.get(owner);
        if (weapon == null || stats == null) {
            return null;
        }
        ProjectileTemplateComponent tmpl = Mappers.template.get(owner);

        Entity bullet = engine.createEntity();
        float baseDamage;
        if (flatDamageOverride > 0f) {
            baseDamage = flatDamageOverride;
        } else {
            float rolledDamage = MathUtils.random(weapon.minDamage, weapon.maxDamage);
            baseDamage = rolledDamage * stats.damageMultiplier * damagePercent;
        }
        float angleRad = angleDeg * MathUtils.degreesToRadians;

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;
        transform.prevX = x;
        transform.prevY = y;
        transform.z = 2;
        transform.size = config.bulletSize * 1.8f;
        transform.rotation = angleDeg;

        float speed = speedOverride > 0f ? speedOverride : weapon.projectileSpeed;
        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);
        velocity.x = MathUtils.cos(angleRad) * speed;
        velocity.y = MathUtils.sin(angleRad) * speed;
        velocity.speed = speed;

        BulletComponent bulletTag = engine.createComponent(BulletComponent.class);
        bulletTag.range = Math.max(minRange, weapon.range * rangeMultiplier);
        bulletTag.distanceTravelled = 0f;
        bulletTag.origin = origin != null ? origin : ProjectileOrigin.PRIMARY;

        DamagePayloadComponent payload = engine.createComponent(DamagePayloadComponent.class);
        payload.owner = owner;
        payload.baseDamage = baseDamage;
        payload.currentDamage = baseDamage;
        payload.critChance = inheritCrit ? stats.critChance : 0f;
        payload.critMultiplier = inheritCrit ? stats.critMultiplier : 1f;
        payload.procDepth = Math.max(1, procDepth);

        if (inheritPierce && tmpl != null && tmpl.pierceCount > 0) {
            PierceStampComponent pierce = engine.createComponent(PierceStampComponent.class);
            pierce.remaining = tmpl.pierceCount;
            pierce.damageRetention = tmpl.pierceDamageRetention;
            bullet.add(pierce);
        }

        if (inheritWeaponEffects && tmpl != null) {
            if (tmpl.ricochetChance > 0f && tmpl.ricochetCount > 0) {
                RicochetStampComponent ricochet = engine.createComponent(RicochetStampComponent.class);
                ricochet.remaining = tmpl.ricochetCount;
                ricochet.chance = tmpl.ricochetChance;
                ricochet.damageRetention = tmpl.ricochetDamageRetention;
                bullet.add(ricochet);
            }
            if (tmpl.explosionChance > 0f) {
                ExplosionStampComponent ex = engine.createComponent(ExplosionStampComponent.class);
                ex.explosionDamageRatio = tmpl.explosionDamageRatio;
                ex.explosionRadius = tmpl.explosionRadius;
                ex.explosionChance = tmpl.explosionChance;
                bullet.add(ex);
            }
        }

        if (homingRange > 0f && homingTurnRateDeg > 0f) {
            HomingComponent homing = engine.createComponent(HomingComponent.class);
            homing.range = homingRange;
            homing.turnRateDeg = homingTurnRateDeg;
            bullet.add(homing);
        }

        HitboxComponent hitbox = engine.createComponent(HitboxComponent.class);
        hitbox.radius = config.bulletSize * 0.9f;

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = visualId != null ? visualId : VisualId.BULLET_BASIC;
        visual.tint = tint != null ? tint : Color.WHITE;
        visual.variant = 1;

        bullet.add(transform);
        bullet.add(velocity);
        bullet.add(visual);
        bullet.add(bulletTag);
        bullet.add(payload);
        bullet.add(hitbox);
        bullet.add(engine.createComponent(ProjectileHitHistoryComponent.class));

        engine.addEntity(bullet);
        return bullet;
    }

    private static float homingTurnRateForLevel(int level) {
        return switch (level) {
            case 1 -> 420f;
            case 2 -> 620f;
            default -> 880f + Math.max(0, level - 3) * 180f;
        };
    }

}
