package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.*;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.perks.OverchargeComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.systems.core.CameraSystem;
import com.karatesan.game.ecs.systems.render.IsoProjection;
import com.karatesan.game.ecs.systems.render.PlayerPoseResolver;
import com.karatesan.game.ecs.systems.render.SpriteBank;
import com.karatesan.game.ecs.systems.render.WorldEffectsLayer;
import com.karatesan.game.ecs.utility.PausableSystem;

public class WeaponSystem extends EntitySystem implements PausableSystem {

    private static final int MAX_SHOTS_PER_FRAME = 3;
    private static final Color PRISM_BULLET_COLOR = new Color(0.58f, 0.86f, 0.88f, 1f);
    private static final Color BASIC_FLASH_COLOR = new Color(1.0f, 0.84f, 0.36f, 1f);
    private static final Color MINIGUN_FLASH_COLOR = new Color(1.0f, 0.68f, 0.24f, 1f);
    private static final Color SHOTGUN_FLASH_COLOR = new Color(1.0f, 0.58f, 0.18f, 1f);
    private static final Color RAILGUN_FLASH_COLOR = new Color(0.32f, 0.94f, 1.0f, 1f);
    private static final Color SIEGE_FLASH_COLOR = new Color(1.0f, 0.50f, 0.14f, 1f);

    private final EntityFactory entityFactory;
    private final GameContext context;
    private final WorldEffectsLayer effectsLayer;
    private SpriteBank spriteBank;
    private CameraSystem cameraSystem;
    private final Vector2 tmpRecoil = new Vector2();
    private final Vector3 tmpMuzzle = new Vector3();

    public WeaponSystem(EntityFactory entityFactory, GameContext context) {
        this(entityFactory, context, null);
    }

    public WeaponSystem(EntityFactory entityFactory, GameContext context, WorldEffectsLayer effectsLayer) {
        this.entityFactory = entityFactory;
        this.context = context;
        this.effectsLayer = effectsLayer;
    }

    public void setSpriteBank(SpriteBank spriteBank) {
        this.spriteBank = spriteBank;
    }

    public void setCameraSystem(CameraSystem cameraSystem) {
        this.cameraSystem = cameraSystem;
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

        if (weaponStateComponent.barrelHeat > 0f || weaponStateComponent.overheated) {
            if (weapon.heatEnabled) {
                if (!weaponStateComponent.isShooting || weaponStateComponent.overheated) {
                    float coolRate = weaponStateComponent.overheated ? 0.55f : 0.48f;
                    weaponStateComponent.barrelHeat = Math.max(0f, weaponStateComponent.barrelHeat - deltaTime * coolRate);
                }
                if (weaponStateComponent.overheated && weaponStateComponent.barrelHeat <= 0.25f) {
                    weaponStateComponent.overheated = false;
                }
                if (bulletData.weaponVisual == WeaponVisualType.MINIGUN
                        && (weaponStateComponent.overheated || (weaponStateComponent.barrelHeat > 0.35f && !weaponStateComponent.isShooting))
                        && effectsLayer != null) {
                    weaponStateComponent.coolSmokeTimer -= deltaTime;
                    if (weaponStateComponent.coolSmokeTimer <= 0f) {
                        weaponStateComponent.coolSmokeTimer = weaponStateComponent.overheated ? 0.06f : 0.11f;
                        resolveMuzzlePos(player, transform, bulletData, tmpMuzzle);
                        effectsLayer.spawnHeatWisp(tmpMuzzle.x, tmpMuzzle.y, tmpMuzzle.z);
                    }
                } else {
                    weaponStateComponent.coolSmokeTimer = 0f;
                }
            } else {
                weaponStateComponent.barrelHeat = Math.max(0f, weaponStateComponent.barrelHeat - deltaTime * 0.42f);
                weaponStateComponent.overheated = false;
                weaponStateComponent.inRedline = false;
                if (bulletData.weaponVisual == WeaponVisualType.MINIGUN
                        && weaponStateComponent.barrelHeat > 0.35f
                        && !weaponStateComponent.isShooting
                        && effectsLayer != null) {
                    weaponStateComponent.coolSmokeTimer -= deltaTime;
                    if (weaponStateComponent.coolSmokeTimer <= 0f) {
                        weaponStateComponent.coolSmokeTimer = 0.11f;
                        resolveMuzzlePos(player, transform, bulletData, tmpMuzzle);
                        effectsLayer.spawnHeatWisp(tmpMuzzle.x, tmpMuzzle.y, tmpMuzzle.z);
                    }
                } else {
                    weaponStateComponent.coolSmokeTimer = 0f;
                }
            }
        }
        weaponStateComponent.inRedline = weapon.heatEnabled
            && !weaponStateComponent.overheated
            && weaponStateComponent.barrelHeat >= weapon.redlineThreshold;

        // ── Wall of Lead: shell-by-shell interruptible auto-reload ──
        if (weapon.maxAmmo > 0) {
            if (!weaponStateComponent.ammoInitialized) {
                weaponStateComponent.currentAmmo = weapon.maxAmmo;
                weaponStateComponent.ammoInitialized = true;
            }
            weaponStateComponent.currentAmmo = MathUtils.clamp(weaponStateComponent.currentAmmo, 0, weapon.maxAmmo);
            if ((!weaponStateComponent.isShooting || weaponStateComponent.currentAmmo == 0)
                    && weaponStateComponent.currentAmmo < weapon.maxAmmo
                    && weapon.shellReloadInterval > 0f) {
                weaponStateComponent.shellReloadTimer += deltaTime;
                while (weaponStateComponent.shellReloadTimer >= weapon.shellReloadInterval
                        && weaponStateComponent.currentAmmo < weapon.maxAmmo) {
                    weaponStateComponent.shellReloadTimer -= weapon.shellReloadInterval;
                    weaponStateComponent.currentAmmo++;
                }
            } else if (weaponStateComponent.currentAmmo >= weapon.maxAmmo) {
                weaponStateComponent.shellReloadTimer = 0f;
            }
        } else {
            weaponStateComponent.ammoInitialized = false;
            weaponStateComponent.shellReloadTimer = 0f;
        }

        // ── Railgun Tech: hold-to-charge, release-to-fire (gated by fireCooldown) ──
        if (weapon.chargeEnabled) {
            float effectiveCooldown = weapon.fireCooldown;
            weaponStateComponent.shootTimer = Math.min(weaponStateComponent.shootTimer + deltaTime, effectiveCooldown);
            boolean readyToShoot = effectiveCooldown <= 0f || weaponStateComponent.shootTimer >= effectiveCooldown;

            if (weaponStateComponent.isShooting) {
                if (readyToShoot) {
                    weaponStateComponent.isCharging = true;
                    float dur = Math.max(0.05f, weapon.chargeDuration);
                    weaponStateComponent.chargeProgress = Math.min(1f, weaponStateComponent.chargeProgress + deltaTime / dur);
                }
                weaponStateComponent.wasShooting = true;
                return;
            }
            if (weaponStateComponent.wasShooting && weaponStateComponent.isCharging) {
                float charge = weaponStateComponent.chargeProgress;
                weaponStateComponent.chargeProgress = 0f;
                weaponStateComponent.isCharging = false;
                weaponStateComponent.wasShooting = false;
                weaponStateComponent.shootTimer = 0f;

                boolean fullCharge = charge >= 0.999f;
                float shotDamageMult = fullCharge
                    ? weapon.fullChargeDamageMultiplier
                    : MathUtils.lerp(0.45f, 1.0f, charge);
                int shotPierceOverride = fullCharge
                    ? bulletData.pierceCount
                    : Math.max(0, Math.round(bulletData.pierceCount * MathUtils.lerp(0.25f, 1.0f, charge)));
                float shotBonusCrit = fullCharge ? 0.15f : 0f;

                fireSingleShot(player, stats, weapon, transform, bulletData, weaponStateComponent, input,
                    0f, false, shotDamageMult, shotPierceOverride, shotBonusCrit);
                return;
            }
            weaponStateComponent.isCharging = false;
            weaponStateComponent.chargeProgress = 0f;
            weaponStateComponent.wasShooting = false;
            return;
        } else {
            weaponStateComponent.isCharging = false;
            weaponStateComponent.chargeProgress = 0f;
        }

        float effectiveCooldown = weapon.fireCooldown;
        if (weapon.heatEnabled && weaponStateComponent.inRedline) {
            effectiveCooldown = Math.max(0.055f, weapon.fireCooldown / (1f + weapon.redlineFireRateBonus));
        }

        weaponStateComponent.shootTimer += deltaTime;

        if (!weaponStateComponent.isShooting || (weapon.heatEnabled && weaponStateComponent.overheated)
                || (weapon.maxAmmo > 0 && weaponStateComponent.currentAmmo <= 0)) {
            weaponStateComponent.shootTimer = Math.min(weaponStateComponent.shootTimer, effectiveCooldown);
            weaponStateComponent.wasShooting = weaponStateComponent.isShooting;
            return;
        }

        if (effectiveCooldown > 0f && weaponStateComponent.shootTimer >= effectiveCooldown) {
            boolean multiShot = weaponStateComponent.shootTimer >= effectiveCooldown * 2f;
            int shotsFired = 0;
            while (weaponStateComponent.shootTimer >= effectiveCooldown && shotsFired < MAX_SHOTS_PER_FRAME) {
                if (weapon.maxAmmo > 0 && weaponStateComponent.currentAmmo <= 0) {
                    break;
                }
                if (weapon.heatEnabled && weaponStateComponent.overheated) {
                    break;
                }
                weaponStateComponent.shootTimer -= effectiveCooldown;
                float leadDistance = multiShot ? weaponStateComponent.shootTimer * weapon.projectileSpeed : 0f;
                fireSingleShot(player, stats, weapon, transform, bulletData, weaponStateComponent, input,
                    leadDistance, true, 1f, -1, 0f);
                if (weapon.maxAmmo > 0) {
                    weaponStateComponent.currentAmmo--;
                    weaponStateComponent.shellReloadTimer = 0f;
                    if (weaponStateComponent.currentAmmo <= 0) {
                        shotsFired++;
                        break;
                    }
                }
                if (weapon.heatEnabled) {
                    weaponStateComponent.barrelHeat = Math.min(1f, weaponStateComponent.barrelHeat + weapon.heatPerShot);
                    if (weaponStateComponent.barrelHeat >= 1f) {
                        weaponStateComponent.overheated = true;
                        weaponStateComponent.inRedline = false;
                        shotsFired++;
                        break;
                    }
                }
                shotsFired++;
            }
            weaponStateComponent.shootTimer = Math.min(weaponStateComponent.shootTimer, effectiveCooldown);
        }
        weaponStateComponent.wasShooting = weaponStateComponent.isShooting;
    }

    private void fireSingleShot(Entity player, OffensiveStatsComponent stats, WeaponComponent weapon,
                                TransformComponent transform, ProjectileTemplateComponent bulletData,
                                WeaponStateComponent weaponStateComponent, InputComponent input,
                                float leadDistance, boolean legacyMinigunHeat,
                                float shotDamageMult, int shotPierceOverride, float shotBonusCrit) {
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
        int megaIndex = weapon.projectileCount / 2;
        var pain = Mappers.painEngine.get(player);
        var triggeredPain = (pain != null && pain.storedCharge >= pain.minTriggerCharge) ? pain : null;
        float kineticCharge = 0f;
        if (triggeredPain != null) {
            kineticCharge = triggeredPain.storedCharge;
            triggeredPain.storedCharge = 0f;
        }
        // Set recoil timer BEFORE resolving muzzle so PlayerPoseResolver agrees on frame 1
        setRecoilTimer(player, weaponStateComponent, bulletData);
        boolean hasSpriteMuzzle = resolveMuzzlePos(player, transform, bulletData, tmpMuzzle);
        float muzzleX = tmpMuzzle.x;
        float muzzleY = tmpMuzzle.y;
        float muzzleZ = tmpMuzzle.z;
        SiegeProtocolComponent siegeShot = Mappers.siegeProtocol.get(player);
        boolean siegeDeployedShot = (siegeShot != null && siegeShot.deployed);
        // Converge bullets from off-center barrel tip onto the cursor aim point in display space
        float bulletBaseAngleDeg = transform.rotation;
        if (input != null) {
            float targetDispX = input.hasMouseDisp ? input.mouseDispX : input.aimX;
            float targetDispY = input.hasMouseDisp
                ? input.mouseDispY
                : IsoProjection.worldToDisplayY(input.aimY) + IsoProjection.activeHoverZ(siegeDeployedShot);
            bulletBaseAngleDeg = IsoProjection.resolveConvergedAimDeg(
                transform.rotation, muzzleX, muzzleY, muzzleZ, targetDispX, targetDispY);
        }
        WeaponVisualType baseVisualShot = bulletData.weaponVisual != null ? bulletData.weaponVisual : WeaponVisualType.BASIC;
        WeaponVisualType effectiveVisualShot = siegeDeployedShot ? WeaponVisualType.SIEGE : baseVisualShot;
        weaponStateComponent.shotSequence++;
        if (legacyMinigunHeat && !weapon.heatEnabled && effectiveVisualShot == WeaponVisualType.MINIGUN) {
            weaponStateComponent.barrelHeat = Math.min(1f, weaponStateComponent.barrelHeat + 0.13f);
        }
        for (int i = 0; i < weapon.projectileCount; i++) {
            boolean isCenter = (i == megaIndex);
            shootAndCreateBullet(player, stats, weapon, transform, (float) i, bulletData, leadDistance,
                isCenter ? triggeredOvercharge : null,
                isCenter ? triggeredPain : null,
                isCenter ? kineticCharge : 0f,
                bulletBaseAngleDeg, muzzleX, muzzleY, muzzleZ,
                weaponStateComponent.shotSequence + i,
                shotDamageMult, shotPierceOverride, shotBonusCrit);
        }
        triggerWeaponShotFeedback(player, transform, weaponStateComponent, bulletData,
            muzzleX, muzzleY, muzzleZ, bulletBaseAngleDeg, hasSpriteMuzzle);
        fireOmegaPrismEchoes(player, transform, input);
    }

    private void shootAndCreateBullet(Entity owner, OffensiveStatsComponent stats, WeaponComponent weapon,
                                      TransformComponent transform, float i, ProjectileTemplateComponent bulletData,
                                      float leadDistance, OverchargeComponent triggeredOvercharge,
                                      com.karatesan.game.ecs.components.perks.PainEngineComponent triggeredPain,
                                      float kineticCharge,
                                      float baseAngleDeg, float muzzleX, float muzzleY, float muzzleZ,
                                      int visualSeed, float shotDamageMult, int shotPierceOverride, float shotBonusCrit) {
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
            triggeredOvercharge, triggeredPain, kineticCharge, muzzleX, muzzleY, muzzleZ, visualSeed,
            shotDamageMult, shotPierceOverride, shotBonusCrit);
    }

    private boolean resolveMuzzlePos(Entity player, TransformComponent transform,
                                     ProjectileTemplateComponent bulletData, Vector3 out) {
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        boolean siegeDeployed = (siege != null && siege.deployed);
        WeaponVisualType baseType = bulletData.weaponVisual != null ? bulletData.weaponVisual : WeaponVisualType.BASIC;
        WeaponVisualType effectiveType = siegeDeployed ? WeaponVisualType.SIEGE : baseType;

        VisualComponent visual = Mappers.visual.get(player);
        String regionKey = (spriteBank != null && visual != null)
            ? PlayerPoseResolver.resolveActiveRegionKey(player, visual, spriteBank)
            : null;
        if (regionKey != null) {
            PlayerPoseResolver.resolveDrawOffset(player, transform, tmpRecoil);
            if (spriteBank.computeMuzzlePos3D(
                    regionKey, transform.rotation,
                    transform.x, transform.y,
                    tmpRecoil.x, tmpRecoil.y, out)) {
                return true;
            }
        }
        float muzzleDist = IsoProjection.weaponMuzzleDistance(effectiveType, siegeDeployed);
        float aimRad = transform.rotation * MathUtils.degreesToRadians;
        out.set(
            transform.x + MathUtils.cos(aimRad) * muzzleDist,
            transform.y + MathUtils.sin(aimRad) * muzzleDist,
            IsoProjection.activeHoverZ(siegeDeployed));
        return false;
    }

    private void setRecoilTimer(Entity player, WeaponStateComponent weaponState,
                                ProjectileTemplateComponent bulletData) {
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        boolean siegeDeployed = (siege != null && siege.deployed);
        WeaponVisualType baseType = bulletData.weaponVisual != null ? bulletData.weaponVisual : WeaponVisualType.BASIC;
        WeaponVisualType effectiveType = siegeDeployed ? WeaponVisualType.SIEGE : baseType;

        float recoilDur = switch (effectiveType) {
            case MINIGUN -> 0.055f;
            case SHOTGUN, RAILGUN, SIEGE -> 0.13f;
            default -> 0.09f;
        };
        weaponState.recoilDuration = recoilDur;
        weaponState.recoilTimer = recoilDur;
    }

    private void triggerWeaponShotFeedback(Entity player, TransformComponent transform, WeaponStateComponent weaponState,
                                           ProjectileTemplateComponent bulletData,
                                           float muzzleX, float muzzleY, float muzzleZ, float shotAngleDeg,
                                           boolean followPlayerMuzzle) {
        if (effectsLayer == null) return;

        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        boolean siegeDeployed = (siege != null && siege.deployed);
        WeaponVisualType baseType = bulletData.weaponVisual != null ? bulletData.weaponVisual : WeaponVisualType.BASIC;
        WeaponVisualType effectiveType = siegeDeployed ? WeaponVisualType.SIEGE : baseType;

        effectsLayer.spawnMuzzleSmoke(muzzleX, muzzleY, muzzleZ, shotAngleDeg, effectiveType);
        effectsLayer.spawnMuzzleSparks(muzzleX, muzzleY, muzzleZ, shotAngleDeg, effectiveType);
        effectsLayer.spawnShellCasing(muzzleX, muzzleY, muzzleZ, shotAngleDeg, effectiveType);

        int tier = Math.max(1, bulletData.projectileVisualTier);
        switch (effectiveType) {
            case SHOTGUN -> {
                entityFactory.createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
                    36f, 0.125f, SHOTGUN_FLASH_COLOR, 2, WeaponVisualType.SHOTGUN, followPlayerMuzzle);
                effectsLayer.spawnGroundLight(muzzleX, muzzleY, 92f, 1.0f, 0.58f, 0.18f, 0.58f, 0.095f);
                if (cameraSystem != null) cameraSystem.triggerRecoilKick(shotAngleDeg, 0.35f, 0.045f);
            }
            case MINIGUN -> {
                entityFactory.createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
                    20f, 0.065f, MINIGUN_FLASH_COLOR, 1, WeaponVisualType.MINIGUN, followPlayerMuzzle);
                effectsLayer.spawnGroundLight(muzzleX, muzzleY, 50f, 1.0f, 0.68f, 0.24f, 0.42f, 0.045f);
                if (cameraSystem != null) cameraSystem.triggerRecoilKick(shotAngleDeg, 1.0f, 0.045f);
            }
            case RAILGUN -> {
                entityFactory.createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
                    34f + tier * 3f, 0.120f, RAILGUN_FLASH_COLOR, tier, WeaponVisualType.RAILGUN, followPlayerMuzzle);
                effectsLayer.spawnGroundLight(muzzleX, muzzleY, 88f, 0.30f, 0.92f, 1.0f, 0.60f, 0.095f);
                if (cameraSystem != null) cameraSystem.triggerRecoilKick(shotAngleDeg, 0.40f, 0.05f);
            }
            case SIEGE -> {
                entityFactory.createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
                    44f + tier * 3f, 0.155f, SIEGE_FLASH_COLOR, tier, WeaponVisualType.SIEGE, followPlayerMuzzle);
                effectsLayer.spawnGroundLight(muzzleX, muzzleY, 125f, 1.0f, 0.50f, 0.14f, 0.70f, 0.13f);
                if (cameraSystem != null) cameraSystem.triggerRecoilKick(shotAngleDeg, 7.5f, 0.15f);
            }
            default -> {
                entityFactory.createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
                    23f, 0.090f, BASIC_FLASH_COLOR, 1, WeaponVisualType.BASIC, followPlayerMuzzle);
                effectsLayer.spawnGroundLight(muzzleX, muzzleY, 58f, 1.0f, 0.84f, 0.36f, 0.45f, 0.060f);
                if (cameraSystem != null) cameraSystem.triggerRecoilKick(shotAngleDeg, 1.2f, 0.055f);
            }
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
