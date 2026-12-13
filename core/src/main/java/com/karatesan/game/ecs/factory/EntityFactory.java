package com.karatesan.game.ecs.factory;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.data.blueprints.EnemyBlueprint;
import com.karatesan.game.data.blueprints.PlayerBlueprint;
import com.karatesan.game.data.blueprints.WeaponBlueprint;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.ContactDamageComponent;
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.projectile.*;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.economy.*;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.FloatingTextComponent;
import com.karatesan.game.ecs.components.render.VfxComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.stats.DefenseStatsComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.stats.UtilityStatsComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PlayerComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;

public class EntityFactory {
    private static final float[] OFFSET_X = {-13f, 0f, 13f, -19f, 19f, -10f, 10f, 0f};
    private static final float[] OFFSET_Y = {15f, 20f, 15f, 5f, 5f, 30f, 30f, 5f};
    private static final Color EXPLOSION_COLOR = new Color(Color.ORANGE.r, Color.ORANGE.g, Color.ORANGE.b, 0.8f);
    private int textOffsetIndex = 0;
    private int nextEnemyId = 1;

    private final PooledEngine engine;
    private final GameConfig config;
    private final BlueprintRegistry blueprints;


    public EntityFactory(PooledEngine engine, GameConfig config, BlueprintRegistry blueprints) {
        this.engine = engine;
        this.config = config;
        this.blueprints = blueprints;
    }

    public Entity createPlayer(float x, float y) {
        // Ask the engine for a clean, recycled Entity
        Entity player = engine.createEntity();
        PlayerBlueprint pb = blueprints.getPlayer();
        WeaponBlueprint wb = blueprints.getWeapon();

        // Ask the engine for clean, recycled Components
        TransformComponent transform = engine.createComponent(TransformComponent.class);
        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);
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
        if (type != EnemyType.TANK && MathUtils.randomBoolean(0.30f)) {
            enemyComp.leadFactor = MathUtils.random(0.4f, 0.8f);
        }

        health.maxHp = eb.maxHp * currentHpScale;
        health.currentHp = health.maxHp;
        float speedScale = 1f + MathUtils.random(-config.enemySpeedVariance, config.enemySpeedVariance);
        movement.maxSpeed = eb.moveSpeed * speedScale;
        hitbox.radius = eb.hitboxRadius;
        transform.size = eb.visualSize;
        visual.id = VisualId.ENEMY;
        visual.tint = eb.parsedColor;
        xpDrop.xpValue = (int) eb.xpDrop;
        contactDamage.damage = eb.contactDamage * currentDamageScale;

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
                             float angle, float leadDistance) {

        Entity bullet = engine.createEntity();

        float rolledDamage = MathUtils.random(weapon.minDamage, weapon.maxDamage);
        float baseDamage = rolledDamage * stats.damageMultiplier;

        float angleRad = angle * MathUtils.degreesToRadians;

        TransformComponent transform = engine.createComponent(TransformComponent.class);
        transform.x = playerTransform.x + MathUtils.cos(angleRad) * leadDistance;
        transform.y = playerTransform.y + MathUtils.sin(angleRad) * leadDistance;
        transform.prevX = transform.x;
        transform.prevY = transform.y;
        transform.z = 2;
        transform.size = config.bulletSize * 2f;
        transform.rotation = angle;

        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);
        velocity.x = MathUtils.cos(angleRad) * weapon.projectileSpeed;
        velocity.y = MathUtils.sin(angleRad) * weapon.projectileSpeed;
        velocity.speed = weapon.projectileSpeed;

        BulletComponent bulletTag = engine.createComponent(BulletComponent.class);
        bulletTag.range = weapon.range;
        bulletTag.distanceTravelled = leadDistance;

        DamagePayloadComponent payload = engine.createComponent(DamagePayloadComponent.class);
        payload.owner = owner;
        payload.baseDamage = baseDamage;
        payload.currentDamage = baseDamage;
        payload.critChance = stats.critChance;
        payload.critMultiplier = stats.critMultiplier;
        payload.procDepth = 0;

        if (projectileTemplate.ricochetChance > 0f && projectileTemplate.ricochetCount > 0) {
            RicochetStampComponent ricochet = engine.createComponent(RicochetStampComponent.class);
            ricochet.remaining = projectileTemplate.ricochetCount;
            ricochet.chance = projectileTemplate.ricochetChance;
            ricochet.damageRetention = projectileTemplate.ricochetDamageRetention;
            bullet.add(ricochet);
        }

        if (projectileTemplate.pierceCount > 0) {
            PierceStampComponent pierce = engine.createComponent(PierceStampComponent.class);
            pierce.remaining = projectileTemplate.pierceCount;
            pierce.damageRetention = projectileTemplate.pierceDamageRetention;
            bullet.add(pierce);
        }

        if (projectileTemplate.explosionChance > 0) {
            ExplosionStampComponent ex = engine.createComponent(ExplosionStampComponent.class);
            ex.explosionDamageRatio = projectileTemplate.explosionDamageRatio;
            ex.explosionRadius = projectileTemplate.explosionRadius;
            ex.explosionChance = projectileTemplate.explosionChance;
            bullet.add(ex);
        }

        HitboxComponent hitbox = engine.createComponent(HitboxComponent.class);
        hitbox.radius = config.bulletSize;

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = projectileTemplate.projectileVisual;
        visual.tint = Color.WHITE;
        visual.variant = Math.max(1, projectileTemplate.projectileVisualTier);

        bullet.add(transform);
        bullet.add(velocity);
        bullet.add(visual);
        bullet.add(bulletTag);
        bullet.add(payload);
        bullet.add(hitbox);
        bullet.add(engine.createComponent(ProjectileHitHistoryComponent.class));

        engine.addEntity(bullet);

        if (projectileTemplate.projectileVisual == VisualId.BULLET_RAILGUN) {
            int tier = Math.max(1, projectileTemplate.projectileVisualTier);
            float muzzleDist = playerTransform.size;
            float muzzleX = playerTransform.x + MathUtils.cos(angleRad) * muzzleDist;
            float muzzleY = playerTransform.y + MathUtils.sin(angleRad) * muzzleDist;
            createVfx(VfxType.MUZZLE_FLASH, muzzleX, muzzleY, angle, 12f + tier * 2f, 0.09f + tier * 0.01f, Color.CYAN,
                tier);
        }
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

        vfxEntity.add(transform).add(life).add(vfx);
        engine.addEntity(vfxEntity);
    }

    public void createExplosion(float x, float y, float radius, float damage, Entity owner, int parentProcDepth) {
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

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.EXPLOSION;
        visual.tint = EXPLOSION_COLOR;

        explosion.add(payload).add(lifetime).add(transform).add(visual).add(hitbox).add(explosionComponent);
        engine.addEntity(explosion);
    }

    public void createSession() {
        Entity sessionEntity = engine.createEntity();
        SessionComponent sessionData = engine.createComponent(SessionComponent.class);
        sessionEntity.add(sessionData);
        engine.addEntity(sessionEntity);
    }

    public void createDamageText(float x, float y, float damage, FloatingTextStyle floatingTextStyle) {
        createFloatingTextEntity(x, y, floatingTextStyle, MathUtils.round(damage), null);
    }

    public void createFloatingText(float x, float y, String text, FloatingTextStyle type) {
        createFloatingTextEntity(x, y, type, 0, text);
    }

    private void createFloatingTextEntity(float x, float y, FloatingTextStyle style, int damageValue, String text) {
        Entity textEntity = engine.createEntity();

        LifeTimeComponent lifetime = engine.createComponent(LifeTimeComponent.class);
        lifetime.timer = style.lifetime;
        lifetime.maxTime = style.lifetime;

        FloatingTextComponent floatingText = engine.createComponent(FloatingTextComponent.class);
        floatingText.damageValue = damageValue;
        floatingText.text = text;
        floatingText.color = style.color;
        floatingText.scale = style.scale;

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
        // A 1 XP crystal is small (8.5f). A 15 XP crystal from a Tank is large (15.5f)!
        transform.size = 8f + (value * 0.5f);

        XpComponent xpComp = engine.createComponent(XpComponent.class);
        xpComp.value = value;

        HitboxComponent hitbox = engine.createComponent(HitboxComponent.class);
        hitbox.radius = transform.size / 2f;

        VisualComponent visual = engine.createComponent(VisualComponent.class);
        visual.id = VisualId.XP_CRYSTAL;
        visual.tint = com.badlogic.gdx.graphics.Color.CYAN; // Classic glowing XP color

        // We add velocity so the MagnetSystem can pull it later
        VelocityComponent velocity = engine.createComponent(VelocityComponent.class);

        xp.add(engine.createComponent(PullableComponent.class));
        xp.add(engine.createComponent(CollectibleComponent.class));
        xp.add(transform).add(xpComp).add(hitbox).add(visual).add(velocity);
        engine.addEntity(xp);
    }
}
