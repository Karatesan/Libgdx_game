package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.*;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.perks.OverchargeComponent;
import com.karatesan.game.ecs.components.perks.PainEngineComponent;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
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
    private static final float SEEKER_SALVO_DELAY = 0.10f;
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

        processPendingSeekerSalvo(player, stats, weapon, transform, bulletData, weaponStateComponent, input, deltaTime);

        if (weaponStateComponent.barrelHeat > 0f || weaponStateComponent.overheated) {
            if (weapon.heatEnabled) {
                if (!weaponStateComponent.isShooting || weaponStateComponent.overheated) {
                    float coolRate = weaponStateComponent.overheated ? 0.55f : 0.48f;
                    weaponStateComponent.barrelHeat = Math.max(0f, weaponStateComponent.barrelHeat - deltaTime * coolRate);
                }
                if (weaponStateComponent.overheated && weaponStateComponent.barrelHeat <= 0.25f) {
                    weaponStateComponent.overheated = false;
                    context.getAudio().play(SoundCue.GATLING_COOLDOWN_READY);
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
        boolean prevRedline = weaponStateComponent.inRedline;
        weaponStateComponent.inRedline = weapon.heatEnabled
            && !weaponStateComponent.overheated
            && weaponStateComponent.barrelHeat >= weapon.redlineThreshold;
        if (!prevRedline && weaponStateComponent.inRedline) {
            context.getAudio().play(SoundCue.GATLING_REDLINE_WARN);
        }

        // ── Railgun Tech: hold-to-charge, release-to-fire (gated by fireCooldown) ──
        if (weapon.chargeEnabled) {
            float effectiveCooldown = weapon.fireCooldown;
            weaponStateComponent.shootTimer = Math.min(weaponStateComponent.shootTimer + deltaTime, effectiveCooldown);
            boolean readyToShoot = effectiveCooldown <= 0f || weaponStateComponent.shootTimer >= effectiveCooldown;

            if (weaponStateComponent.isShooting) {
                if (readyToShoot) {
                    boolean wasCharging = weaponStateComponent.isCharging;
                    weaponStateComponent.isCharging = true;
                    if (!wasCharging) {
                        context.getAudio().play(SoundCue.RAILGUN_CHARGE_ENGAGE);
                    }
                    float dur = Math.max(0.05f, weapon.chargeDuration);
                    float prevCharge = weaponStateComponent.chargeProgress;
                    weaponStateComponent.chargeProgress = Math.min(1f, prevCharge + deltaTime / dur);
                    if (prevCharge < 0.999f && weaponStateComponent.chargeProgress >= 0.999f) {
                        context.getAudio().play(SoundCue.RAILGUN_CHARGE_FULL);
                    }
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
                    0f, false, shotDamageMult, shotPierceOverride, shotBonusCrit, charge, fullCharge);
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

        // ── Wall of Lead: shell-by-shell interruptible reload (gated by fireCooldown + start delay) ──
        if (weapon.maxAmmo > 0) {
            if (!weaponStateComponent.ammoInitialized) {
                weaponStateComponent.currentAmmo = weapon.maxAmmo;
                weaponStateComponent.ammoInitialized = true;
            }
            weaponStateComponent.currentAmmo = MathUtils.clamp(weaponStateComponent.currentAmmo, 0, weapon.maxAmmo);
            if ((!weaponStateComponent.isShooting || weaponStateComponent.currentAmmo == 0)
                    && weaponStateComponent.currentAmmo < weapon.maxAmmo
                    && weapon.shellReloadInterval > 0f) {
                if (weaponStateComponent.shootTimer >= effectiveCooldown) {
                    float reloadDt = Math.min(deltaTime, weaponStateComponent.shootTimer - effectiveCooldown);
                    if (reloadDt > 0f) {
                        if (weaponStateComponent.reloadStartTimer < weapon.shellReloadStartDelay) {
                            float remainingDelay = weapon.shellReloadStartDelay - weaponStateComponent.reloadStartTimer;
                            if (reloadDt < remainingDelay) {
                                weaponStateComponent.reloadStartTimer += reloadDt;
                                reloadDt = 0f;
                            } else {
                                weaponStateComponent.reloadStartTimer = weapon.shellReloadStartDelay;
                                reloadDt -= remainingDelay;
                            }
                        }
                        if (reloadDt > 0f) {
                            weaponStateComponent.shellReloadTimer += reloadDt;
                            int loaded = 0;
                            while (weaponStateComponent.shellReloadTimer >= weapon.shellReloadInterval
                                    && weaponStateComponent.currentAmmo < weapon.maxAmmo) {
                                weaponStateComponent.shellReloadTimer -= weapon.shellReloadInterval;
                                weaponStateComponent.currentAmmo++;
                                loaded++;
                            }
                            if (loaded > 0) {
                                context.getAudio().play(SoundCue.SHOTGUN_SHELL_LOAD);
                            }
                            if (weaponStateComponent.currentAmmo >= weapon.maxAmmo) {
                                if (loaded > 0) {
                                    context.getAudio().play(SoundCue.SHOTGUN_RELOAD_COMPLETE);
                                }
                                weaponStateComponent.reloadStartTimer = 0f;
                                weaponStateComponent.shellReloadTimer = 0f;
                            }
                        }
                    }
                }
            } else {
                weaponStateComponent.reloadStartTimer = 0f;
                weaponStateComponent.shellReloadTimer = 0f;
            }
        } else {
            weaponStateComponent.ammoInitialized = false;
            weaponStateComponent.reloadStartTimer = 0f;
            weaponStateComponent.shellReloadTimer = 0f;
        }

        if (!weaponStateComponent.isShooting || (weapon.heatEnabled && weaponStateComponent.overheated)
                || (weapon.maxAmmo > 0 && weaponStateComponent.currentAmmo <= 0)) {
            if (weaponStateComponent.isShooting && !weaponStateComponent.wasShooting) {
                if (weapon.heatEnabled && weaponStateComponent.overheated) {
                    context.getAudio().play(SoundCue.GATLING_DRY_FIRE);
                } else if (weapon.maxAmmo > 0 && weaponStateComponent.currentAmmo <= 0) {
                    context.getAudio().play(SoundCue.SHOTGUN_DRY_FIRE);
                }
            }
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
                    leadDistance, true, 1f, -1, 0f, 1f, false);
                if (weapon.maxAmmo > 0) {
                    weaponStateComponent.currentAmmo--;
                    weaponStateComponent.reloadStartTimer = 0f;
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
                        context.getAudio().play(SoundCue.GATLING_OVERHEAT_TRIP);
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
                                float shotDamageMult, int shotPierceOverride, float shotBonusCrit,
                                float chargeProgress, boolean fullCharge) {
        RunStatsComponent runStats = context.getRunStats();
        OverchargeComponent triggeredOvercharge = null;
        OverchargeComponent overcharge = Mappers.overcharge.get(player);
        if (overcharge != null && overcharge.interval > 0) {
            overcharge.shotCounter++;
            if (overcharge.shotCounter >= overcharge.interval) {
                overcharge.shotCounter = 0;
                triggeredOvercharge = overcharge;
            } else if (overcharge.interval > 1 && overcharge.shotCounter == overcharge.interval - 1) {
                context.getAudio().play(SoundCue.PERK_OVERCHARGE_READY);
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
            context.getAudio().play(SoundCue.PERK_PAIN_ENGINE_FIRE);
        }
        // Set recoil timer BEFORE resolving muzzle so PlayerPoseResolver agrees on frame 1
        setRecoilTimer(player, weaponStateComponent, bulletData);
        boolean hasSpriteMuzzle = resolveMuzzlePos(player, transform, bulletData, tmpMuzzle);
        float muzzleX = tmpMuzzle.x;
        float muzzleY = tmpMuzzle.y;
        float muzzleZ = tmpMuzzle.z;
        // Converge bullets from off-center barrel tip onto the cursor aim point in display space
        SiegeProtocolComponent siegeShot = Mappers.siegeProtocol.get(player);
        boolean siegeDeployedShot = (siegeShot != null && siegeShot.deployed);
        float bulletBaseAngleDeg = resolveAimAngle(transform, input, siegeDeployedShot, muzzleX, muzzleY, muzzleZ);
        WeaponVisualType baseVisualShot = bulletData.weaponVisual != null ? bulletData.weaponVisual : WeaponVisualType.BASIC;
        WeaponVisualType effectiveVisualShot = siegeDeployedShot ? WeaponVisualType.SIEGE : baseVisualShot;
        weaponStateComponent.shotSequence++;
        if (legacyMinigunHeat && !weapon.heatEnabled && effectiveVisualShot == WeaponVisualType.MINIGUN) {
            weaponStateComponent.barrelHeat = Math.min(1f, weaponStateComponent.barrelHeat + 0.13f);
        }
        AudioService audio = context.getAudio();
        PerkInventoryComponent inv = Mappers.perks.get(player);
        boolean hasSeeker = inv != null && inv.getLevel("seeker_barrage") > 0;

        if (hasSeeker) {
            while (weaponStateComponent.salvoRemaining > 0) {
                fireNextSalvoMissile(player, stats, weapon, transform, bulletData, weaponStateComponent, input, false);
            }
            int totalMissiles = Math.max(1, weapon.projectileCount);
            int seedBase = weaponStateComponent.shotSequence;
            spawnPrimaryBullet(player, stats, weapon, transform, bulletData, 0, totalMissiles, true, true, leadDistance,
                0 == megaIndex ? triggeredOvercharge : null,
                0 == megaIndex ? triggeredPain : null,
                0 == megaIndex ? kineticCharge : 0f,
                bulletBaseAngleDeg, muzzleX, muzzleY, muzzleZ,
                seedBase, shotDamageMult, shotPierceOverride, shotBonusCrit);
            if (totalMissiles > 1) {
                weaponStateComponent.salvoRemaining = totalMissiles - 1;
                weaponStateComponent.salvoTotal = totalMissiles;
                weaponStateComponent.salvoNextIndex = 1;
                weaponStateComponent.salvoTimer = SEEKER_SALVO_DELAY;
                weaponStateComponent.salvoMegaIndex = megaIndex;
                weaponStateComponent.salvoVisualSeedBase = seedBase;
                weaponStateComponent.salvoDamageMult = shotDamageMult;
                weaponStateComponent.salvoPierceOverride = shotPierceOverride;
                weaponStateComponent.salvoBonusCrit = shotBonusCrit;
                weaponStateComponent.salvoOvercharge = triggeredOvercharge;
                weaponStateComponent.salvoPain = triggeredPain;
                weaponStateComponent.salvoKineticCharge = kineticCharge;
            }
        } else {
            for (int i = 0; i < weapon.projectileCount; i++) {
                boolean isCenter = (i == megaIndex);
                spawnPrimaryBullet(player, stats, weapon, transform, bulletData, i, weapon.projectileCount, false, false,
                    leadDistance,
                    isCenter ? triggeredOvercharge : null,
                    isCenter ? triggeredPain : null,
                    isCenter ? kineticCharge : 0f,
                    bulletBaseAngleDeg, muzzleX, muzzleY, muzzleZ,
                    weaponStateComponent.shotSequence + i,
                    shotDamageMult, shotPierceOverride, shotBonusCrit);
            }
        }
        triggerWeaponShotFeedback(player, transform, weaponStateComponent, bulletData,
            muzzleX, muzzleY, muzzleZ, bulletBaseAngleDeg, hasSpriteMuzzle);

        switch (effectiveVisualShot) {
            case SHOTGUN -> {
                int wolLevel = inv != null ? inv.getLevel("wall_of_lead") : 0;
                audio.play(SoundCue.SHOTGUN, 1f, -0.03f * Math.max(0, wolLevel - 1));
            }
            case MINIGUN -> {
                if (!audio.hasCue(SoundCue.MINIGUN_FIRE_LOOP)) {
                    audio.play(SoundCue.MINIGUN_SHOT, 1f, weaponStateComponent.inRedline ? 0.08f : 0f);
                }
            }
            case RAILGUN -> audio.playRailgunShot(chargeProgress, fullCharge);
            case SIEGE -> audio.play(SoundCue.SIEGE_SHOT);
            default -> {
                if (!hasSeeker) {
                    audio.play(SoundCue.BASIC_RIFLE);
                }
            }
        }
        if (triggeredOvercharge != null) {
            audio.play(SoundCue.PERK_OVERCHARGE);
        }

        fireOmegaPrismEchoes(player, transform, input);
    }

    private void processPendingSeekerSalvo(Entity player, OffensiveStatsComponent stats, WeaponComponent weapon,
                                           TransformComponent transform, ProjectileTemplateComponent bulletData,
                                           WeaponStateComponent ws, InputComponent input, float deltaTime) {
        if (ws.salvoRemaining <= 0) return;

        PerkInventoryComponent inv = Mappers.perks.get(player);
        if (inv == null || inv.getLevel("seeker_barrage") <= 0) {
            ws.resetSalvo();
            return;
        }

        ws.salvoTimer -= deltaTime;
        while (ws.salvoRemaining > 0 && ws.salvoTimer <= 0f) {
            ws.salvoTimer += SEEKER_SALVO_DELAY;
            fireNextSalvoMissile(player, stats, weapon, transform, bulletData, ws, input, true);
        }
    }

    private void fireNextSalvoMissile(Entity player, OffensiveStatsComponent stats, WeaponComponent weapon,
                                      TransformComponent transform, ProjectileTemplateComponent bulletData,
                                      WeaponStateComponent ws, InputComponent input, boolean triggerFeedback) {
        int idx = ws.salvoNextIndex++;
        ws.salvoRemaining--;
        int total = Math.max(1, ws.salvoTotal);
        boolean isCenter = (idx == ws.salvoMegaIndex);

        setRecoilTimer(player, ws, bulletData);
        boolean hasSpriteMuzzle = resolveMuzzlePos(player, transform, bulletData, tmpMuzzle);
        SiegeProtocolComponent siegeShot = Mappers.siegeProtocol.get(player);
        float bulletBaseAngleDeg = resolveAimAngle(transform, input, siegeShot != null && siegeShot.deployed,
            tmpMuzzle.x, tmpMuzzle.y, tmpMuzzle.z);

        spawnPrimaryBullet(player, stats, weapon, transform, bulletData, idx, total, true, triggerFeedback, 0f,
            isCenter ? ws.salvoOvercharge : null,
            isCenter ? ws.salvoPain : null,
            isCenter ? ws.salvoKineticCharge : 0f,
            bulletBaseAngleDeg, tmpMuzzle.x, tmpMuzzle.y, tmpMuzzle.z,
            ws.salvoVisualSeedBase + idx,
            ws.salvoDamageMult, ws.salvoPierceOverride, ws.salvoBonusCrit);

        if (triggerFeedback) {
            triggerWeaponShotFeedback(player, transform, ws, bulletData,
                tmpMuzzle.x, tmpMuzzle.y, tmpMuzzle.z, bulletBaseAngleDeg, hasSpriteMuzzle);
        }
        if (ws.salvoRemaining <= 0) {
            ws.resetSalvo();
        }
    }

    private float resolveAimAngle(TransformComponent transform, InputComponent input, boolean siegeDeployed,
                                  float muzzleX, float muzzleY, float muzzleZ) {
        if (input == null) return transform.rotation;
        return IsoProjection.resolveConvergedAimDeg(
            transform.rotation, muzzleX, muzzleY, muzzleZ,
            IsoProjection.resolveTargetDispX(input),
            IsoProjection.resolveTargetDispY(input, siegeDeployed));
    }

    private void spawnPrimaryBullet(Entity owner, OffensiveStatsComponent stats, WeaponComponent weapon,
                                    TransformComponent transform, ProjectileTemplateComponent bulletData,
                                    int index, int totalCount, boolean seekerMissile, boolean playLaunchAudio,
                                    float leadDistance,
                                    OverchargeComponent triggeredOvercharge, PainEngineComponent triggeredPain,
                                    float kineticCharge, float baseAngleDeg,
                                    float muzzleX, float muzzleY, float muzzleZ, int visualSeed,
                                    float shotDamageMult, int shotPierceOverride, float shotBonusCrit) {
        float angleOffset = totalCount > 1
            ? ((float) index / (totalCount - 1) - 0.5f) * weapon.spreadAngle
            : 0f;
        float drift = weapon.inaccuracy > 0f ? MathUtils.random(-weapon.inaccuracy, weapon.inaccuracy) : 0f;
        float finalAngle = baseAngleDeg + angleOffset + drift;

        RunStatsComponent runStats = context.getRunStats();
        if (runStats != null) {
            runStats.primaryBulletsSpawned++;
        }

        Entity bullet = entityFactory.projectiles().createBullet(owner, transform, weapon, bulletData, stats, finalAngle, leadDistance,
            triggeredOvercharge, triggeredPain, kineticCharge, muzzleX, muzzleY, muzzleZ, visualSeed,
            shotDamageMult, shotPierceOverride, shotBonusCrit);
        if (seekerMissile) {
            BulletComponent bc = Mappers.bullet.get(bullet);
            if (bc != null) {
                float stepOffset = totalCount > 1
                    ? MathUtils.lerp(-0.05f, 0.06f, (float) index / (totalCount - 1))
                    : 0f;
                bc.isSeekerMissile = true;
                if (playLaunchAudio) {
                    context.getAudio().play(SoundCue.SEEKER_LAUNCH, 1f, stepOffset);
                }
            }
        }
    }

    private boolean resolveMuzzlePos(Entity player, TransformComponent transform,
                                     ProjectileTemplateComponent bulletData, Vector3 out) {
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        boolean siegeDeployed = (siege != null && siege.deployed);
        WeaponVisualType baseType = bulletData.weaponVisual != null ? bulletData.weaponVisual : WeaponVisualType.BASIC;
        WeaponVisualType effectiveType = siegeDeployed ? WeaponVisualType.SIEGE : baseType;
        return PlayerPoseResolver.resolveMuzzlePos3D(
            spriteBank, player, transform, effectiveType, siegeDeployed, tmpRecoil, out);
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
                entityFactory.effects().createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
                    36f, 0.125f, SHOTGUN_FLASH_COLOR, 2, WeaponVisualType.SHOTGUN, followPlayerMuzzle);
                effectsLayer.spawnGroundLight(muzzleX, muzzleY, 92f, 1.0f, 0.58f, 0.18f, 0.58f, 0.095f);
                if (cameraSystem != null) cameraSystem.triggerRecoilKick(shotAngleDeg, 0.35f, 0.045f);
            }
            case MINIGUN -> {
                entityFactory.effects().createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
                    20f, 0.065f, MINIGUN_FLASH_COLOR, 1, WeaponVisualType.MINIGUN, followPlayerMuzzle);
                effectsLayer.spawnGroundLight(muzzleX, muzzleY, 50f, 1.0f, 0.68f, 0.24f, 0.42f, 0.045f);
                if (cameraSystem != null) cameraSystem.triggerRecoilKick(shotAngleDeg, 1.0f, 0.045f);
            }
            case RAILGUN -> {
                entityFactory.effects().createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
                    34f + tier * 3f, 0.120f, RAILGUN_FLASH_COLOR, tier, WeaponVisualType.RAILGUN, followPlayerMuzzle);
                effectsLayer.spawnGroundLight(muzzleX, muzzleY, 88f, 0.30f, 0.92f, 1.0f, 0.60f, 0.095f);
                if (cameraSystem != null) cameraSystem.triggerRecoilKick(shotAngleDeg, 0.40f, 0.05f);
            }
            case SIEGE -> {
                entityFactory.effects().createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
                    44f + tier * 3f, 0.155f, SIEGE_FLASH_COLOR, tier, WeaponVisualType.SIEGE, followPlayerMuzzle);
                effectsLayer.spawnGroundLight(muzzleX, muzzleY, 125f, 1.0f, 0.50f, 0.14f, 0.70f, 0.13f);
                if (cameraSystem != null) cameraSystem.triggerRecoilKick(shotAngleDeg, 7.5f, 0.15f);
            }
            default -> {
                entityFactory.effects().createMuzzleFlashVfx(muzzleX, muzzleY, muzzleZ, shotAngleDeg,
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
        context.getAudio().play(SoundCue.PERK_OMEGA_PRISM_FIRE);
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

            entityFactory.projectiles().createSecondaryBullet(player, px, py, aimDeg, omega.prismDamagePercent,
                1, omega.prismInheritCrit, false, 1.0f, PRISM_BULLET_COLOR, ProjectileOrigin.OMEGA_PRISM);
        }
    }
}
