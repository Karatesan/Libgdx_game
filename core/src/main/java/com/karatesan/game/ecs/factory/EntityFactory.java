package com.karatesan.game.ecs.factory;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.blueprints.EnemyBlueprint;
import com.karatesan.game.data.blueprints.PlayerBlueprint;
import com.karatesan.game.data.blueprints.WeaponBlueprint;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.ContactDamageComponent;
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.DelayedBoilerBlastComponent;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.projectile.*;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.economy.*;
import com.karatesan.game.ecs.components.perks.BulletTrailComponent;
import com.karatesan.game.ecs.components.perks.OverchargeComponent;
import com.karatesan.game.ecs.components.perks.PainEngineComponent;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.perks.ShrapnelBurstComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.FloatingTextComponent;
import com.karatesan.game.ecs.components.render.VfxComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.stats.DefenseStatsComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.stats.UtilityStatsComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.tag.PlayerComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.systems.render.IsoProjection;
import com.karatesan.game.ecs.systems.render.PlayerPoseResolver;
import com.karatesan.game.ecs.systems.render.SpriteBank;

public class EntityFactory {
    private static final float[] OFFSET_X = {-13f, 0f, 13f, -19f, 19f, -10f, 10f, 0f};
    private static final float[] OFFSET_Y = {15f, 20f, 15f, 5f, 5f, 30f, 30f, 5f};
    private static final Color EXPLOSION_COLOR = new Color(Color.ORANGE.r, Color.ORANGE.g, Color.ORANGE.b, 0.8f);
    private static final Color OVERCHARGE_COLOR = new Color(1f, 0.85f, 0.2f, 1f);
    private static final Color SHRAPNEL_COLOR = new Color(1f, 0.72f, 0.25f, 1f);
    private static final Color CANNON_FLASH_COLOR = new Color(1f, 0.62f, 0.18f, 1f);
    private static final int MAX_SHRAPNEL_PROC_DEPTH = 12;
    private static final float PRIMARY_HOMING_CONE_HALF_ANGLE_DEG = 55f;
    private ImmutableArray<Entity> anomalyZones;
    private int textOffsetIndex = 0;
    private int nextEnemyId = 1;

    private final PooledEngine engine;
    private final GameConfig config;
    private final BlueprintRegistry blueprints;
    private final GameContext context;
    private SpriteBank spriteBank;
    private final Vector2 tmpRecoil = new Vector2();
    private final Vector3 tmpMuzzle = new Vector3();


    public EntityFactory(PooledEngine engine, GameConfig config, BlueprintRegistry blueprints, GameContext context) {
        this.engine = engine;
        this.config = config;
        this.blueprints = blueprints;
        this.context = context;
    }

    public void setSpriteBank(SpriteBank spriteBank) {
        this.spriteBank = spriteBank;
    }

    public RunStatsComponent getRunStats() {
        return context != null ? context.getRunStats() : null;
    }

    public Entity createPlayer(float x, float y) {
        // Ask the engine for a clean, recycled Entity
        Entity player = engine.createEntity();
        PlayerBlueprint pb = blueprints.getPlayer();
        WeaponBlueprint wb = blueprints.getWeapon();

        // Ask the engine for clean, recycled Components
        TransformComponent transform = engine.createComponent(TransformComponent.class);
        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);
        InputComponent input = engine.createComponent(InputComponent.class);
        PlayerComponent playerTag = engine.createComponent(PlayerComponent.class);
        VisualComponent visual = engine.createComponent(VisualComponent.class);
        MovementComponent movement = engine.createComponent(MovementComponent.class);
        HealthComponent health = engine.createComponent(HealthComponent.class);
        HitboxComponent hitbox = engine.createComponent(HitboxComponent.class);
        PerkInventoryComponent inventory = engine.createComponent(PerkInventoryComponent.class);
        inventory.rerolls = config.startingRerolls;
        inventory.banishes = config.startingBanishes;
        WeaponStateComponent weaponState = engine.createComponent(WeaponStateComponent.class);
        OffensiveStatsComponent offensiveStats = engine.createComponent(OffensiveStatsComponent.class);
        DefenseStatsComponent defensiveComponent = engine.createComponent(DefenseStatsComponent.class);
        UtilityStatsComponent utilityComponent = engine.createComponent(UtilityStatsComponent.class);
        // Set the starting data
        transform.x = x;
        transform.y = y;
        transform.z = 1;
        transform.size = pb.size;
        // Velocity starts at 0, the InputSystem will change it!
        velocity.x = 0;
        velocity.y = 0;
        visual.id = VisualId.PLAYER;
        visual.tint = Color.BROWN;

        movement.maxSpeed = pb.moveSpeed;

        health.maxHp = pb.maxHp;
        health.permanentMaxHp = pb.maxHp;
        health.currentHp = pb.maxHp;
        health.hpRegen = pb.hpRegen;
        health.hpRegenMultiplier = pb.hpRegenMultiplier;

        hitbox.radius = pb.size / 2; // Half of size

        offensiveStats.critMultiplier = pb.critMultiplier;
        offensiveStats.critChance = pb.critChance;
        offensiveStats.damageMultiplier = pb.damageMultiplier;

        defensiveComponent.dodgeChance = pb.dodgeChance;
        defensiveComponent.armor = pb.armor;

        utilityComponent.luck = pb.luck;
        utilityComponent.pickupRadius = pb.pickupRadius;
        utilityComponent.xpMultiplier = pb.xpMultiplier;

        ProjectileTemplateComponent projectileTemplate = engine.createComponent(ProjectileTemplateComponent.class);
        projectileTemplate.explosionRadius = config.explosionRadius;
        projectileTemplate.explosionDamageRatio = config.explosionDamageRatio;
        projectileTemplate.ricochetDamageRetention = config.ricochetBaseRetention;
        projectileTemplate.pierceDamageRetention = config.pierceDamageRetention;

        LevelDataComponent levelComponent = engine.createComponent(LevelDataComponent.class);
        levelComponent.xpToNextLevel = config.xpThreshold(levelComponent.currentLevel);
        RuntimeStatBuffsComponent runtimeStats = engine.createComponent(RuntimeStatBuffsComponent.class);
        // Glue the components to the Entity
        player.add(transform);
        player.add(velocity);
        player.add(input);
        player.add(playerTag);
        player.add(visual);
        player.add(offensiveStats);
        player.add(defensiveComponent);
        player.add(utilityComponent);
        player.add(movement);
        player.add(health);
        player.add(hitbox);
        player.add(inventory);
        player.add(projectileTemplate);
        player.add(weaponState);
        player.add(levelComponent);
        player.add(runtimeStats);
        equipBasicWeapon(player, wb);

        // Add the finished Entity to the Engine
        engine.addEntity(player);
        return player;
    }

    public EnemyBlueprint getEnemyBlueprint(EnemyType type) {
        return blueprints.getEnemy(type);
    }

    public Entity createEnemy(float x, float y, EnemyType type, float currentHpScale, float currentDamageScale) {
        Entity enemy = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;
        transform.prevX = x;
        transform.prevY = y;

        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);

        // 2. Variable Components (These change based on the type!)
        HealthComponent health = engine.createComponent(HealthComponent.class);
        MovementComponent movement = engine.createComponent(MovementComponent.class);
        HitboxComponent hitbox = engine.createComponent(HitboxComponent.class);
        VisualComponent visual = engine.createComponent(VisualComponent.class);

        //Defense
        DefenseStatsComponent defense = engine.createComponent(DefenseStatsComponent.class);

        // 1. Base Components (Every enemy gets these)
        EnemyComponent enemyComp = engine.createComponent(EnemyComponent.class);
        LootDropComponent xpDrop = engine.createComponent(LootDropComponent.class);
        ContactDamageComponent contactDamage = engine.createComponent(ContactDamageComponent.class);

        EnemyBlueprint eb = blueprints.getEnemy(type);
        if (eb == null) {
            throw new IllegalArgumentException("Missing enemy blueprint for type: " + type);
        }
        enemyComp.type = type;
        enemyComp.entityId = nextEnemyId++;
        if (nextEnemyId <= 0) nextEnemyId = 1;
        if ((type == EnemyType.STANDARD || type == EnemyType.SWARMER) && MathUtils.randomBoolean(0.30f)) {
            enemyComp.leadFactor = MathUtils.random(0.4f, 0.8f);
        }

        enemyComp.damageScale = currentDamageScale;
        enemyComp.baseContactDamage = eb.contactDamage * currentDamageScale;
        enemyComp.dashContactDamage = eb.chargeDamage * currentDamageScale;
        if (type == EnemyType.GUNNER) {
            enemyComp.actionCooldown = MathUtils.random(0.4f, 1.4f);
        } else if (type == EnemyType.CHARGER) {
            enemyComp.actionCooldown = MathUtils.random(0.5f, 1.3f);
        }

        health.maxHp = eb.maxHp * currentHpScale;
        health.currentHp = health.maxHp;
        float speedScale = 1f + MathUtils.random(-config.enemySpeedVariance, config.enemySpeedVariance);
        movement.maxSpeed = eb.moveSpeed * speedScale;
        hitbox.radius = eb.hitboxRadius;
        hitbox.bodyRadius = eb.bodyHitRadius > 0f ? eb.bodyHitRadius : eb.hitboxRadius;
        if (eb.bodyMaxZ > eb.bodyMinZ) {
            hitbox.bodyMinZ = eb.bodyMinZ;
            hitbox.bodyMaxZ = eb.bodyMaxZ;
        } else {
            hitbox.bodyMinZ = 0f;
            hitbox.bodyMaxZ = eb.visualSize * 1.15f;
        }
        transform.size = eb.visualSize;
        visual.id = VisualId.ENEMY;
        visual.tint = eb.parsedColor;
        xpDrop.xpValue = (int) eb.xpDrop;
        contactDamage.damage = enemyComp.baseContactDamage;

        enemy.add(transform).add(velocity).add(health).add(movement).add(hitbox).add(visual).add(enemyComp).add(
            contactDamage).add(xpDrop).add(defense);

        engine.addEntity(enemy);
        return enemy;
    }

    public Entity createStampedeEnemy(float x, float y, EnemyType type, float hpScale, float damageScale,
                                      float dirX, float dirY, float lifetime) {
        Entity enemy = createEnemy(x, y, type, hpScale, damageScale);
        EnemyComponent ec = Mappers.enemy.get(enemy);
        ec.isStampede = true;
        ec.stampedeDirX = dirX;
        ec.stampedeDirY = dirY;
        ec.leadFactor = 0f;

        LifeTimeComponent life = engine.createComponent(LifeTimeComponent.class);
        life.timer = lifetime;
        life.maxTime = lifetime;
        enemy.add(life);
        return enemy;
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

    // --- WEAPON CONFIGURATORS ---
    public void equipBasicWeapon(Entity player, WeaponBlueprint wb) {
        player.remove(WeaponComponent.class);
        WeaponComponent weapon = engine.createComponent(WeaponComponent.class);
        weapon.minDamage = wb.minDamage;
        weapon.maxDamage = wb.maxDamage;
        weapon.fireCooldown = wb.fireCooldown;
        weapon.projectileCount = wb.projectileCount;
        weapon.spreadAngle = wb.spreadAngle;
        weapon.inaccuracy = wb.inaccuracy;
        weapon.projectileSpeed = wb.projectileSpeed;
        weapon.range = wb.range;

        player.add(weapon);
    }

    // --- BULLET SPAWNER ---
    public void createBullet(Entity owner, TransformComponent playerTransform, WeaponComponent weapon,
                             ProjectileTemplateComponent projectileTemplate, OffensiveStatsComponent stats,
                             float angle, float leadDistance, OverchargeComponent overcharge,
                             PainEngineComponent painEngine, float kineticCharge) {
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(owner);
        boolean siegeDeployed = (siege != null && siege.deployed);
        float muzzleX;
        float muzzleY;
        float muzzleZ;
        VisualComponent ownerVisual = Mappers.visual.get(owner);
        String regionKey = (spriteBank != null && ownerVisual != null)
            ? PlayerPoseResolver.resolveActiveRegionKey(owner, ownerVisual, spriteBank)
            : null;
        if (regionKey != null) {
            PlayerPoseResolver.resolveDrawOffset(owner, playerTransform, tmpRecoil);
        }
        if (regionKey != null && spriteBank.computeMuzzlePos3D(
                regionKey, playerTransform.rotation,
                playerTransform.x, playerTransform.y,
                tmpRecoil.x, tmpRecoil.y, tmpMuzzle)) {
            muzzleX = tmpMuzzle.x;
            muzzleY = tmpMuzzle.y;
            muzzleZ = tmpMuzzle.z;
        } else {
            float muzzleDist = IsoProjection.weaponMuzzleDistance(projectileTemplate.weaponVisual, siegeDeployed);
            float aimRad = playerTransform.rotation * MathUtils.degreesToRadians;
            muzzleX = playerTransform.x + MathUtils.cos(aimRad) * muzzleDist;
            muzzleY = playerTransform.y + MathUtils.sin(aimRad) * muzzleDist;
            muzzleZ = IsoProjection.activeHoverZ(siegeDeployed);
        }
        createBullet(owner, playerTransform, weapon, projectileTemplate, stats, angle, leadDistance,
            overcharge, painEngine, kineticCharge, muzzleX, muzzleY, muzzleZ);
    }

    public void createBullet(Entity owner, TransformComponent playerTransform, WeaponComponent weapon,
                             ProjectileTemplateComponent projectileTemplate, OffensiveStatsComponent stats,
                             float angle, float leadDistance, OverchargeComponent overcharge,
                             PainEngineComponent painEngine, float kineticCharge,
                             float muzzleX, float muzzleY, float muzzleZ) {
        createBullet(owner, playerTransform, weapon, projectileTemplate, stats, angle, leadDistance,
            overcharge, painEngine, kineticCharge, muzzleX, muzzleY, muzzleZ, 0);
    }

    public void createBullet(Entity owner, TransformComponent playerTransform, WeaponComponent weapon,
                             ProjectileTemplateComponent projectileTemplate, OffensiveStatsComponent stats,
                             float angle, float leadDistance, OverchargeComponent overcharge,
                             PainEngineComponent painEngine, float kineticCharge,
                             float muzzleX, float muzzleY, float muzzleZ, int visualSeed) {
        createBullet(owner, playerTransform, weapon, projectileTemplate, stats, angle, leadDistance,
            overcharge, painEngine, kineticCharge, muzzleX, muzzleY, muzzleZ, visualSeed, 1f, -1, 0f);
    }

    public void createBullet(Entity owner, TransformComponent playerTransform, WeaponComponent weapon,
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
            homing.coneHalfAngleDeg = PRIMARY_HOMING_CONE_HALF_ANGLE_DEG;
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

    public void createAnomalyZone(AnomalyZoneComponent.AnomalyType type, float x, float y, float radius,
                                  float duration, float pullSpeed, float slowPercent, float vulnerabilityBonus,
                                  int maxActiveOfType) {
        if (maxActiveOfType > 0) {
            if (anomalyZones == null) {
                anomalyZones = engine.getEntitiesFor(Family.all(AnomalyZoneComponent.class)
                    .exclude(PendingRemovalComponent.class).get());
            }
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
            if (activeCount >= maxActiveOfType && oldest != null) {
                oldest.add(engine.createComponent(PendingRemovalComponent.class));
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
        zone.radius = radius;
        zone.pullSpeed = pullSpeed;
        zone.slowPercent = slowPercent;
        zone.vulnerabilityBonus = vulnerabilityBonus;

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.ANOMALY_ZONE;

        zoneEntity.add(transform).add(life).add(zone).add(visual);
        engine.addEntity(zoneEntity);
    }

    public void createMuzzleFlashVfx(float x, float y, float rotationDeg, float size, float duration, Color color,
                                     int tier, WeaponVisualType weaponVisual) {
        createMuzzleFlashVfx(x, y, IsoProjection.WEAPON_HOVER_Z, rotationDeg, size, duration, color, tier,
            weaponVisual, false);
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

        lifetime.timer = 1;
        lifetime.maxTime = 1;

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

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.EXPLOSION;
        visual.tint = EXPLOSION_COLOR;

        explosion.add(payload).add(lifetime).add(transform).add(visual).add(hitbox).add(explosionComponent);
        engine.addEntity(explosion);

        if (owner != null && parentProcDepth <= MAX_SHRAPNEL_PROC_DEPTH) {
            ShrapnelBurstComponent shrapnel = Mappers.shrapnelBurst.get(owner);
            if (shrapnel != null && shrapnel.fragmentCount > 0) {
                RunStatsComponent stats = context != null ? context.getRunStats() : null;
                if (stats != null) {
                    stats.shrapnelProcs++;
                }
                float baseAngle = MathUtils.random(360f);
                float step = 360f / shrapnel.fragmentCount;
                int fragProcDepth = parentProcDepth + 1;
                for (int i = 0; i < shrapnel.fragmentCount; i++) {
                    Entity fragment = createSecondaryBullet(owner, x, y, baseAngle + i * step,
                        shrapnel.fragmentDamagePercent, fragProcDepth,
                        shrapnel.inheritCrit, shrapnel.inheritPierce, 0.7f, SHRAPNEL_COLOR,
                        ProjectileOrigin.SHRAPNEL);
                    if (fragment != null && excludedEnemy != null) {
                        ProjectileHitHistoryComponent history = Mappers.hitHistory.get(fragment);
                        if (history != null) {
                            history.hitTargetIds.add(excludedEnemy.entityId);
                        }
                    }
                }
            }
        }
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

    public void createSession() {
        Entity sessionEntity = engine.createEntity();
        SessionComponent sessionData = engine.createComponent(SessionComponent.class);
        sessionEntity.add(sessionData);
        sessionEntity.add(new RunStatsComponent());
        engine.addEntity(sessionEntity);
    }

    public void createDamageText(float x, float y, float damage, FloatingTextStyle floatingTextStyle) {
        createFloatingTextEntity(x, y, floatingTextStyle, MathUtils.round(damage), null, 26f);
    }

    public void createDamageText(float x, float y, float damage, FloatingTextStyle floatingTextStyle, float zOffset) {
        createFloatingTextEntity(x, y, floatingTextStyle, MathUtils.round(damage), null, zOffset);
    }

    public void createFloatingText(float x, float y, String text, FloatingTextStyle type) {
        createFloatingTextEntity(x, y, type, 0, text, 26f);
    }

    public void createFloatingText(float x, float y, String text, FloatingTextStyle type, float zOffset) {
        createFloatingTextEntity(x, y, type, 0, text, zOffset);
    }

    private void createFloatingTextEntity(float x, float y, FloatingTextStyle style, int damageValue, String text,
                                          float zOffset) {
        Entity textEntity = engine.createEntity();

        LifeTimeComponent lifetime = engine.createComponent(LifeTimeComponent.class);
        lifetime.timer = style.lifetime;
        lifetime.maxTime = style.lifetime;

        FloatingTextComponent floatingText = engine.createComponent(FloatingTextComponent.class);
        floatingText.damageValue = damageValue;
        floatingText.text = text;
        floatingText.color = style.color;
        floatingText.scale = style.scale;
        floatingText.zOffset = zOffset;

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x + OFFSET_X[textOffsetIndex];
        transform.y = y + OFFSET_Y[textOffsetIndex];
        transform.z = 3;

        // Fountain drift scales outward from spawn offset so concurrent numbers separate visually
        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);
        velocity.x = OFFSET_X[textOffsetIndex] * 0.35f;
        velocity.y = 10f + (OFFSET_Y[textOffsetIndex] * 0.27f);

        textOffsetIndex = (textOffsetIndex + 1) % OFFSET_X.length;

        textEntity.add(lifetime).add(floatingText).add(transform).add(velocity);
        engine.addEntity(textEntity);
    }

    public void createXpDrop(float x, float y, int value) {
        Entity xp = engine.createEntity();

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = x;
        transform.y = y;

        XpComponent xpComp = engine.createComponent(XpComponent.class);
        xpComp.value = value;

        HitboxComponent hitbox = engine.createComponent(HitboxComponent.class);
        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.XP_CRYSTAL;
        applyXpVisuals(value, transform, hitbox, visual);

        // We add velocity so the MagnetSystem can pull it later
        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);

        xp.add(engine.createComponent(PullableComponent.class));
        xp.add(engine.createComponent(CollectibleComponent.class));
        xp.add(transform).add(xpComp).add(hitbox).add(visual).add(velocity);
        engine.addEntity(xp);
    }

    public static void applyXpVisuals(int value, TransformComponent transform, HitboxComponent hitbox,
                                      VisualComponent visual) {
        float size = Math.min(24f, 8f + (float) Math.sqrt(Math.max(1, value)) * 1.8f);
        transform.size = size;
        hitbox.radius = size * 0.5f;
        if (value < 15) {
            visual.tint = Color.CYAN;
        } else if (value < 60) {
            visual.tint = Color.LIME;
        } else if (value < 200) {
            visual.tint = Color.GOLD;
        } else {
            visual.tint = Color.MAGENTA;
        }
    }
}
