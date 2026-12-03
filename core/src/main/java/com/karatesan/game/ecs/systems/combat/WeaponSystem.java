package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.*;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.utility.PausableSystem;

public class WeaponSystem extends EntitySystem implements PausableSystem {

    private static final int MAX_SHOTS_PER_FRAME = 3;
    private static final float MIN_SPREAD_PER_EXTRA_PROJ = 3f;
    private static final float MAX_FALLBACK_SPREAD = 15f;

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
                float leadDistance = multiShot ? weaponStateComponent.shootTimer * weapon.projectileSpeed : 0f;
                for (int i = 0; i < weapon.projectileCount; i++) {
                    shootAndCreateBullet(player, stats, weapon, transform, (float) i, bulletData, leadDistance);
                }
                shotsFired++;
            }
            weaponStateComponent.shootTimer = Math.min(weaponStateComponent.shootTimer, weapon.fireCooldown);
        }
    }

    private void shootAndCreateBullet(Entity owner, OffensiveStatsComponent stats, WeaponComponent weapon,
                                      TransformComponent transform, float i, ProjectileTemplateComponent bulletData,
                                      float leadDistance) {
        float baseAngleDeg = transform.rotation;
        float angleOffset = 0;

        if (weapon.projectileCount > 1) {
            float effectiveSpread = weapon.spreadAngle > 0f
                ? weapon.spreadAngle
                : Math.min(MAX_FALLBACK_SPREAD, (weapon.projectileCount - 1) * MIN_SPREAD_PER_EXTRA_PROJ);
            float fraction = i / (weapon.projectileCount - 1);
            angleOffset = (fraction - 0.5f) * effectiveSpread;
        }

        // Inaccuracy: random drift per bullet
        float drift = 0;
        if (weapon.inaccuracy > 0) {
            drift = MathUtils.random(-weapon.inaccuracy, weapon.inaccuracy);
        }

        float finalAngle = baseAngleDeg + angleOffset + drift;

        entityFactory.createBullet(owner, transform, weapon, bulletData, stats, finalAngle, leadDistance);
    }
}
