package com.karatesan.game.ecs.factory;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.blueprints.EnemyBlueprint;
import com.karatesan.game.data.blueprints.PlayerBlueprint;
import com.karatesan.game.data.blueprints.WeaponBlueprint;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.ContactDamageComponent;
import com.karatesan.game.ecs.components.combat.projectile.*;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.economy.*;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.FloatingTextComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.stats.DefenseStatsComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.stats.UtilityStatsComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.tag.PlayerComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;

/**
 * Primary entity creation hub. Owns actors, session, floating text, and XP drops directly, and exposes
 * {@link #projectiles()} ({@link ProjectileFactory}) and {@link #effects()} ({@link CombatEffectFactory}).
 */
public class EntityFactory {
    private static final float[] OFFSET_X = {-13f, 0f, 13f, -19f, 19f, -10f, 10f, 0f};
    private static final float[] OFFSET_Y = {15f, 20f, 15f, 5f, 5f, 30f, 30f, 5f};
    private int textOffsetIndex = 0;
    private int nextEnemyId = 1;

    private final PooledEngine engine;
    private final GameConfig config;
    private final BlueprintRegistry blueprints;
    private final GameContext context;
    private final ProjectileFactory projectileFactory;
    private final CombatEffectFactory combatEffectFactory;

    public EntityFactory(PooledEngine engine, GameConfig config, BlueprintRegistry blueprints, GameContext context) {
        this.engine = engine;
        this.config = config;
        this.blueprints = blueprints;
        this.context = context;
        this.projectileFactory = new ProjectileFactory(engine, config);
        this.combatEffectFactory = new CombatEffectFactory(engine);
    }

    public ProjectileFactory projectiles() {
        return projectileFactory;
    }

    public CombatEffectFactory effects() {
        return combatEffectFactory;
    }

    public RunStatsComponent getRunStats() {
        return context != null ? context.getRunStats() : null;
    }

    public void markPendingRemoval(Entity entity) {
        if (entity != null && !Mappers.pendingRemoval.has(entity)) {
            entity.add(engine.createComponent(PendingRemovalComponent.class));
        }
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

    public void createSession() {
        Entity sessionEntity = engine.createEntity();
        SessionComponent sessionData = engine.createComponent(SessionComponent.class);
        sessionEntity.add(sessionData);
        sessionEntity.add(new RunStatsComponent());
        engine.addEntity(sessionEntity);
    }

    public void createDamageText(float x, float y, float damage, FloatingTextStyle floatingTextStyle, float zOffset) {
        createFloatingTextEntity(x, y, floatingTextStyle, MathUtils.round(damage), null, zOffset);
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
