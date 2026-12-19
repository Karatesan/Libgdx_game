package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.*;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.perks.OverchargeComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.systems.render.IsoProjection;
import com.karatesan.game.ecs.systems.render.WorldEffectsLayer;
import com.karatesan.game.ecs.utility.PausableSystem;

public class WeaponSystem extends EntitySystem implements PausableSystem {

    private static final int MAX_SHOTS_PER_FRAME = 3;
    private static final Color PRISM_BULLET_COLOR = new Color(0.35f, 0.95f, 1f, 1f);
    private static final Color BASIC_FLASH_COLOR = new Color(1.0f, 0.88f, 0.58f, 1f);
    private static final Color SHOTGUN_FLASH_COLOR = new Color(1.0f, 0.78f, 0.42f, 1f);

    private final EntityFactory entityFactory;
    private final GameContext context;
    private final WorldEffectsLayer effectsLayer;

    public WeaponSystem(EntityFactory entityFactory, GameContext context) {
        this(entityFactory, context, null);
    }

    public WeaponSystem(EntityFactory entityFactory, GameContext context, WorldEffectsLayer effectsLayer) {
        this.entityFactory = entityFactory;
        this.context = context;
        this.effectsLayer = effectsLayer;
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

        InputComponent input = Mappers.input.get(player);
        if (input != null) {
            float angleInRadians = MathUtils.atan2(input.aimY - transform.y, input.aimX - transform.x);
            transform.rotation = angleInRadians * MathUtils.radiansToDegrees;
            weaponStateComponent.isShooting = input.shooting;
        }

        if (weaponStateComponent.recoilTimer > 0f) {
            weaponStateComponent.recoilTimer = Math.max(0f, weaponStateComponent.recoilTimer - deltaTime);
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
                RunStatsComponent runStats = context.getRunStats();
                OverchargeComponent triggeredOvercharge = null;
                OverchargeComponent overcharge = Mappers.overcharge.get(player);
                if (overcharge != null && overcharge.interval > 0) {
                    overcharge.shotCounter++;
                    if (overcharge.shotCounter >= overcharge.interval) {
                        overcharge.shotCounter = 0;
                        triggeredOvercharge = overcharge;
                    }
                }
                if (runStats != null) {
                    runStats.shotsFired++;
                    if (triggeredOvercharge != null) {
                        runStats.overchargeProcs++;
                    }
                }
                float leadDistance = multiShot ? weaponStateComponent.shootTimer * weapon.projectileSpeed : 0f;
                int megaIndex = weapon.projectileCount / 2;
                var pain = Mappers.painEngine.get(player);
                var triggeredPain = (pain != null && pain.storedCharge >= pain.minTriggerCharge) ? pain : null;
                float kineticCharge = 0f;
                if (triggeredPain != null) {
                    kineticCharge = triggeredPain.storedCharge;
                    triggeredPain.storedCharge = 0f;
                }
                for (int i = 0; i < weapon.projectileCount; i++) {
                    boolean isCenter = (i == megaIndex);
                    shootAndCreateBullet(player, stats, weapon, transform, (float) i, bulletData, leadDistance,
                        isCenter ? triggeredOvercharge : null,
                        isCenter ? triggeredPain : null,
                        isCenter ? kineticCharge : 0f);
                }
                triggerWeaponShotFeedback(transform, weaponStateComponent, bulletData.weaponVisual);
                fireOmegaPrismEchoes(player, transform, input);
                shotsFired++;
            }
            weaponStateComponent.shootTimer = Math.min(weaponStateComponent.shootTimer, weapon.fireCooldown);
        }
    }

    private void shootAndCreateBullet(Entity owner, OffensiveStatsComponent stats, WeaponComponent weapon,
                                      TransformComponent transform, float i, ProjectileTemplateComponent bulletData,
                                      float leadDistance, OverchargeComponent triggeredOvercharge,
                                      com.karatesan.game.ecs.components.perks.PainEngineComponent triggeredPain,
                                      float kineticCharge) {
        float baseAngleDeg = transform.rotation;
        float angleOffset = 0;

        if (weapon.projectileCount > 1) {
            float fraction = i / (weapon.projectileCount - 1);
            angleOffset = (fraction - 0.5f) * weapon.spreadAngle;
        }

        // Inaccuracy: random drift per bullet
        float drift = 0;
        if (weapon.inaccuracy > 0) {
            drift = MathUtils.random(-weapon.inaccuracy, weapon.inaccuracy);
        }

        float finalAngle = baseAngleDeg + angleOffset + drift;

        RunStatsComponent runStats = context.getRunStats();
        if (runStats != null) {
            runStats.primaryBulletsSpawned++;
        }

        entityFactory.createBullet(owner, transform, weapon, bulletData, stats, finalAngle, leadDistance,
            triggeredOvercharge, triggeredPain, kineticCharge);
    }

    private void triggerWeaponShotFeedback(TransformComponent transform, WeaponStateComponent weaponState,
                                           WeaponVisualType type) {
        float recoilDur = switch (type) {
            case MINIGUN -> 0.055f;
            case SHOTGUN, RAILGUN, SIEGE -> 0.13f;
            default -> 0.09f;
        };
        weaponState.recoilDuration = recoilDur;
        weaponState.recoilTimer = recoilDur;

        if (effectsLayer == null) return;

        float muzzleDist = IsoProjection.WEAPON_ORBIT_RADIUS + 14f;
        float aimRad = transform.rotation * MathUtils.degreesToRadians;
        float muzzleX = transform.x + MathUtils.cos(aimRad) * muzzleDist;
        float muzzleY = transform.y + MathUtils.sin(aimRad) * muzzleDist;
        effectsLayer.spawnMuzzleSmoke(muzzleX, muzzleY, IsoProjection.WEAPON_HOVER_Z, transform.rotation, type);

        if (type == WeaponVisualType.BASIC) {
            entityFactory.createVfx(VfxType.MUZZLE_FLASH, muzzleX, muzzleY, transform.rotation,
                9f, 0.065f, BASIC_FLASH_COLOR, 1);
        } else if (type == WeaponVisualType.SHOTGUN) {
            entityFactory.createVfx(VfxType.MUZZLE_FLASH, muzzleX, muzzleY, transform.rotation,
                14f, 0.09f, SHOTGUN_FLASH_COLOR, 2);
        } else if (type == WeaponVisualType.MINIGUN) {
            entityFactory.createVfx(VfxType.MUZZLE_FLASH, muzzleX, muzzleY, transform.rotation,
                8f, 0.05f, BASIC_FLASH_COLOR, 1);
        }
    }

    private void fireOmegaPrismEchoes(Entity player, TransformComponent transform, InputComponent input) {
        OmegaProtocolComponent omega = Mappers.omegaProtocol.get(player);
        if (omega == null || !omega.active || omega.currentMode != OmegaProtocolComponent.OmegaMode.PRISM
            || omega.prismCount <= 0) {
            return;
        }
        boolean aimAtCursor = false;
        if (input != null) {
            float pdx = input.aimX - transform.x;
            float pdy = input.aimY - transform.y;
            aimAtCursor = pdx * pdx + pdy * pdy
                > OmegaProtocolComponent.PRISM_ORBIT_RADIUS * OmegaProtocolComponent.PRISM_ORBIT_RADIUS;
        }
        for (int p = 0; p < omega.prismCount; p++) {
            float angle = omega.prismAngle(p);
            float px = transform.x + MathUtils.cos(angle) * OmegaProtocolComponent.PRISM_ORBIT_RADIUS;
            float py = transform.y + MathUtils.sin(angle) * OmegaProtocolComponent.PRISM_ORBIT_RADIUS;

            float aimDeg = transform.rotation;
            if (aimAtCursor) {
                float dx = input.aimX - px;
                float dy = input.aimY - py;
                if (dx * dx + dy * dy > 256f) {
                    aimDeg = MathUtils.atan2(dy, dx) * MathUtils.radiansToDegrees;
                }
            }

            entityFactory.createSecondaryBullet(player, px, py, aimDeg, omega.prismDamagePercent,
                1, omega.prismInheritCrit, false, 1.0f, PRISM_BULLET_COLOR, ProjectileOrigin.OMEGA_PRISM);
        }
    }
}
