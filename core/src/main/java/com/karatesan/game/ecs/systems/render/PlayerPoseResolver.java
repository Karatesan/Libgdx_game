package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.factory.EnemyType;

/**
 * Stateless zero-GC sprite pose and recoil resolver shared by WeaponSystem, ShadowRenderer,
 * UprightEntityRenderer, and RenderSystem so spawning, shadows, muzzle flashes, and sprites
 * agree on the exact same-frame region key, animation frame, and recoil kickback.
 */
public final class PlayerPoseResolver {

    static final int NUM_OCTANTS = 8;
    static final int MAX_RUN_FRAMES = 12;
    static final float RUN_MOVE_THRESHOLD = 0.15f;
    private static final float OCTANT_HYSTERESIS_DEG = 5.0f;
    private static final float OCTANT_HALF_BAND_DEG = 22.5f + OCTANT_HYSTERESIS_DEG;

    private static final String[][] RUN_FRAME_KEYS = buildRunFrameKeys();
    private static final String[] SIEGE_SHOOT_KEYS = {"player_siege_shoot_f00", "player_siege_shoot_f01"};

    private PlayerPoseResolver() {}

    private static String[][] buildRunFrameKeys() {
        String[] dirs = SpriteBank.RUN_OCTANT_KEYS;
        String[][] table = new String[dirs.length][MAX_RUN_FRAMES];
        for (int o = 0; o < dirs.length; o++) {
            for (int f = 0; f < MAX_RUN_FRAMES; f++) {
                table[o][f] = String.format(java.util.Locale.ROOT, "%s_f%02d", dirs[o], f);
            }
        }
        return table;
    }

    private static String getRunFrameKey(int octant, int frameIdx) {
        int o = MathUtils.clamp(octant, 0, RUN_FRAME_KEYS.length - 1);
        int f = MathUtils.clamp(frameIdx, 0, MAX_RUN_FRAMES - 1);
        return RUN_FRAME_KEYS[o][f];
    }

    static String getSiegeShootKey(int frameIdx) {
        int f = MathUtils.clamp(frameIdx, 0, SIEGE_SHOOT_KEYS.length - 1);
        return SIEGE_SHOOT_KEYS[f];
    }

    private static float computeMoveFactor(Entity entity) {
        VelocityComponent vel = Mappers.velocity.get(entity);
        MovementComponent mov = Mappers.movement.get(entity);
        if (vel == null || mov == null || mov.maxSpeed <= 1f) return 0f;
        float speedSq = vel.x * vel.x + vel.y * vel.y;
        if (speedSq < 9f) return 0f;
        return MathUtils.clamp((float) Math.sqrt(speedSq) / mov.maxSpeed, 0f, 1f);
    }

    /** Wraps any angle in degrees into (-180, 180]. */
    private static float normalizeSigned180(float deg) {
        float r = deg % 360f;
        if (r > 180f) r -= 360f;
        else if (r <= -180f) r += 360f;
        return r;
    }

    /**
     * Updates {@code visual.runOctant} using 5° hysteresis around each 45° octant boundary:
     * 0=F(0°), 1=FR(-45°), 2=R(-90°), 3=BR(-135°), 4=B(±180°), 5=BL(+135°), 6=L(+90°), 7=FL(+45°).
     */
    private static int updateRunOctant(VisualComponent visual, float velX, float velY, float aimDeg) {
        float moveAngleDeg = MathUtils.atan2(velY, velX) * MathUtils.radiansToDegrees;
        float relDeg = normalizeSigned180(moveAngleDeg - aimDeg);
        int cur = MathUtils.clamp(visual.runOctant, 0, NUM_OCTANTS - 1);
        float curCenter = -cur * 45f;
        if (Math.abs(normalizeSigned180(relDeg - curCenter)) <= OCTANT_HALF_BAND_DEG) {
            return cur;
        }
        int next = Math.floorMod(Math.round(-relDeg / 45f), NUM_OCTANTS);
        visual.runOctant = next;
        return next;
    }

    static float computeBodyRecoilDist(Entity player, ProjectileTemplateComponent template) {
        WeaponStateComponent ws = Mappers.weaponState.get(player);
        if (ws == null || ws.recoilTimer <= 0f || ws.recoilDuration <= 0f) return 0f;
        float t = MathUtils.clamp(ws.recoilTimer / ws.recoilDuration, 0f, 1f);
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        boolean isSiege = (siege != null && siege.deployed);
        WeaponVisualType type = isSiege
            ? WeaponVisualType.SIEGE
            : ((template != null && template.weaponVisual != null) ? template.weaponVisual : WeaponVisualType.BASIC);
        float maxDist = switch (type) {
            case SIEGE -> 4.5f;
            case RAILGUN, SHOTGUN -> 3.2f;
            case MINIGUN -> 1.5f;
            default -> 2.2f;
        };
        return maxDist * t * t;
    }

    /** Writes screen-space body recoil kickback (drawOffsetX, drawOffsetY) into {@code out}. */
    private static void resolveDrawOffset(Entity player, TransformComponent transform, Vector2 out) {
        float kick = computeBodyRecoilDist(player, Mappers.template.get(player));
        if (kick <= 0f || transform == null) {
            out.set(0f, 0f);
            return;
        }
        float aimRad = transform.rotation * MathUtils.degreesToRadians;
        out.set(-MathUtils.cos(aimRad) * kick, -MathUtils.sin(aimRad) * kick * IsoProjection.Y_SCALE);
    }

    /**
     * Resolves the exact current-frame baked atlas region key for the player without mutating
     * {@code visual.runCyclePhase}. Updates {@code visual.runOctant} if moving.
     */
    private static String resolveActiveRegionKey(Entity player, VisualComponent visual, SpriteBank spriteBank) {
        if (player == null || visual == null || spriteBank == null) return null;

        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        boolean isSiege = (siege != null && siege.deployed);
        WeaponStateComponent ws = Mappers.weaponState.get(player);

        if (isSiege) {
            Array<Array<TextureAtlas.AtlasRegion>> shootFrames = spriteBank.getPlayerSiegeShootFrames();
            int fIdx = resolveSiegeShootFrameIndex(ws, shootFrames.size);
            if (fIdx >= 0) {
                return getSiegeShootKey(fIdx);
            }
            return "player_siege_idle";
        }

        if (computeMoveFactor(player) > RUN_MOVE_THRESHOLD) {
            VelocityComponent vel = Mappers.velocity.get(player);
            TransformComponent transform = Mappers.transform.get(player);
            if (vel != null && transform != null) {
                updateRunOctant(visual, vel.x, vel.y, transform.rotation);
            }
            Array<Array<TextureAtlas.AtlasRegion>> octFrames = spriteBank.getPlayerRunOctantFrames(visual.runOctant);
            if (octFrames != null && octFrames.size > 0) {
                int fIdx = MathUtils.clamp((int) (visual.runCyclePhase * octFrames.size), 0, octFrames.size - 1);
                return getRunFrameKey(visual.runOctant, fIdx);
            }
        }
        return "player_idle";
    }

    /**
     * Resolves the player's current-frame 3D muzzle coordinates into {@code out} (world X, world Y, hover Z),
     * preferring baked sprite muzzle anchors when available and falling back to analytic orbit math.
     *
     * @return {@code true} if resolved from a baked sprite muzzle anchor, {@code false} if fallback math was used.
     */
    public static boolean resolveMuzzlePos3D(SpriteBank spriteBank, Entity player, TransformComponent transform,
                                             WeaponVisualType effectiveType, boolean siegeDeployed,
                                             Vector2 tmpRecoil, Vector3 out) {
        VisualComponent visual = Mappers.visual.get(player);
        String regionKey = (spriteBank != null && visual != null)
            ? resolveActiveRegionKey(player, visual, spriteBank)
            : null;
        if (regionKey != null) {
            resolveDrawOffset(player, transform, tmpRecoil);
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

    static final class ElevatedMuzzleState {
        boolean valid;
        float x;
        float y;
        float aimDeg;
        WeaponVisualType type = WeaponVisualType.BASIC;
        float barrelHeat;
        float stateTime;
        boolean siegeDeployed;
        float cursorDist = 220f;
        boolean isCharging;
        float chargeProgress;
    }

    static void resolveElevatedMuzzle(SpriteBank spriteBank, Entity player,
                                      Vector2 tmpRecoil, Vector3 tmpMuzzle,
                                      ElevatedMuzzleState out) {
        out.valid = false;
        if (player == null) return;
        TransformComponent pt = Mappers.transform.get(player);
        VisualComponent pv = Mappers.visual.get(player);
        if (pt == null || pv == null) return;

        ProjectileTemplateComponent template = Mappers.template.get(player);
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        boolean siegeDeployed = (siege != null && siege.deployed);
        WeaponVisualType baseType = (template != null && template.weaponVisual != null)
            ? template.weaponVisual : WeaponVisualType.BASIC;
        WeaponVisualType effectiveType = siegeDeployed ? WeaponVisualType.SIEGE : baseType;
        WeaponStateComponent ws = Mappers.weaponState.get(player);

        out.aimDeg = pt.rotation;
        out.type = effectiveType;
        out.barrelHeat = ws != null ? ws.barrelHeat : 0f;
        out.isCharging = ws != null && ws.isCharging;
        out.chargeProgress = ws != null ? ws.chargeProgress : 0f;
        out.stateTime = pv.stateTime;
        out.siegeDeployed = siegeDeployed;
        out.cursorDist = 220f;

        resolveMuzzlePos3D(spriteBank, player, pt, effectiveType, siegeDeployed, tmpRecoil, tmpMuzzle);
        float muzzleX = tmpMuzzle.x;
        float muzzleY = tmpMuzzle.y;
        float muzzleZ = tmpMuzzle.z;

        InputComponent input = Mappers.input.get(player);
        if (input != null) {
            float targetDispX = IsoProjection.resolveTargetDispX(input);
            float targetDispY = IsoProjection.resolveTargetDispY(input, siegeDeployed);
            IsoProjection.resolveConvergedAimAndDist(
                pt.rotation, muzzleX, muzzleY, muzzleZ, targetDispX, targetDispY,
                220f, 900f, tmpRecoil);
            out.aimDeg = tmpRecoil.x;
            out.cursorDist = tmpRecoil.y;
        }

        out.x = muzzleX;
        out.y = muzzleY + (muzzleZ - IsoProjection.WEAPON_HOVER_Z) / IsoProjection.Y_SCALE;
        out.valid = true;
    }

    /** Advances visual timers, enemy walk cycles, and player 8-octant run phase once per frame. */
    static void advanceVisualAnimation(SpriteBank spriteBank, Entity entity,
                                       VisualComponent visual, float deltaTime) {
        visual.stateTime += deltaTime;
        if (visual.hitFlashTimer > 0f) {
            visual.hitFlashTimer = Math.max(0f, visual.hitFlashTimer - deltaTime);
        }
        if (visual.hitSqueezeTimer > 0f) {
            visual.hitSqueezeTimer = Math.max(0f, visual.hitSqueezeTimer - deltaTime);
        }
        if (visual.id == VisualId.ENEMY) {
            EnemyComponent enemy = Mappers.enemy.get(entity);
            EnemyType type = enemy != null ? enemy.type : EnemyType.STANDARD;
            Array<Array<TextureAtlas.AtlasRegion>> moveFrames = spriteBank.getEnemyMoveFrames(type);
            if (moveFrames != null && moveFrames.size > 0) {
                float moveFactor = computeMoveFactor(entity);
                float cyclesPerSec = switch (type) {
                    case SWARMER -> 2.15f;
                    case TANK -> 0.95f;
                    case BOILER -> 1.65f;
                    case GUNNER -> 1.15f;
                    case CHARGER -> (enemy != null && enemy.isChargerDashing()) ? 2.6f : 1.05f;
                    default -> 1.35f;
                };
                visual.runCyclePhase = (visual.runCyclePhase
                    + deltaTime * cyclesPerSec * MathUtils.lerp(0.35f, 1.05f, moveFactor)) % 1f;
            }
        } else if (visual.id == VisualId.PLAYER) {
            SiegeProtocolComponent siege = Mappers.siegeProtocol.get(entity);
            if (siege != null && siege.deployed) {
                visual.runCyclePhase = 0f;
            } else {
                float moveFactor = computeMoveFactor(entity);
                if (moveFactor > RUN_MOVE_THRESHOLD) {
                    VelocityComponent vel = Mappers.velocity.get(entity);
                    TransformComponent transform = Mappers.transform.get(entity);
                    if (vel != null && transform != null) {
                        updateRunOctant(visual, vel.x, vel.y, transform.rotation);
                    }
                    float cyclesPerSec = 1.45f * MathUtils.lerp(0.65f, 1.05f, moveFactor);
                    visual.runCyclePhase = (visual.runCyclePhase + deltaTime * cyclesPerSec) % 1f;
                } else {
                    visual.runCyclePhase = 0f;
                }
            }
        }
    }

    static boolean resolvePlayerSiegePose(SpriteBank spriteBank, Entity entity,
                                          TransformComponent transform, VisualComponent visual,
                                          SiegeProtocolComponent siege, float dispY,
                                          Vector2 tmpRecoil, SpritePose out) {
        float breath = 1f + MathUtils.sin(visual.stateTime * 2.4f) * 0.015f;
        float scaleX = breath;
        float scaleY = 2f - breath;
        if (visual.hitSqueezeTimer > 0f && visual.hitSqueezeDuration > 0f) {
            float s = MathUtils.clamp(visual.hitSqueezeTimer / visual.hitSqueezeDuration, 0f, 1f);
            float sq = s * s;
            scaleX *= 1f + 0.22f * sq;
            scaleY *= 1f - 0.20f * sq;
        }
        WeaponStateComponent ws = Mappers.weaponState.get(entity);
        if (ws != null && ws.recoilTimer > 0f && ws.recoilDuration > 0f) {
            float rt = MathUtils.clamp(ws.recoilTimer / ws.recoilDuration, 0f, 1f);
            scaleX *= 1f + 0.05f * rt;
            scaleY *= 1f - 0.05f * rt;
        }
        float comp = computeSiegeDeployCompression(siege);
        if (comp != 0f) {
            scaleY *= 1f - 0.34f * comp;
            scaleX *= 1f + 0.26f * comp;
        }

        resolveDrawOffset(entity, transform, tmpRecoil);
        out.drawX = transform.x + tmpRecoil.x;
        out.drawY = dispY + tmpRecoil.y;
        out.scaleX = scaleX;
        out.scaleY = scaleY;
        out.hopY = 0f;

        Array<TextureAtlas.AtlasRegion> siegeFrames = spriteBank.getPlayerSiegeFrames();
        Array<Array<TextureAtlas.AtlasRegion>> siegeShootFrames = spriteBank.getPlayerSiegeShootFrames();
        int shootIdx = resolveSiegeShootFrameIndex(ws, siegeShootFrames.size);
        String siegeRegionKey = "player_siege_idle";
        if (shootIdx >= 0) {
            siegeFrames = siegeShootFrames.get(shootIdx);
            siegeRegionKey = getSiegeShootKey(shootIdx);
        }
        boolean hasSiegeSprite = (siegeFrames != null && siegeFrames.size > 0);
        if (hasSiegeSprite) {
            TextureAtlas.AtlasRegion region = SpriteBank.selectRegion(
                siegeFrames, transform.rotation + IsoProjection.SIEGE_YAW_OFFSET_DEG);
            out.region = region;
            out.anchorNormY = spriteBank.isPlayerSiegeCharMode() ? 0.20f : 0.28f;
            if (spriteBank.isPlayerSiegeCharMode()) {
                float origMax = Math.max(
                    region.originalWidth > 0 ? region.originalWidth : region.getRegionWidth(),
                    region.originalHeight > 0 ? region.originalHeight : region.getRegionHeight());
                float pxPerM = spriteBank.getRegionPxPerMeter(siegeRegionKey);
                out.targetSize = origMax * (IsoProjection.WORLD_UNITS_PER_METER / pxPerM);
            } else {
                out.targetSize = transform.size * IsoProjection.CHAR_SPRITE_SCALE * 1.10f;
            }
        } else {
            out.region = null;
        }
        out.hasSprite = hasSiegeSprite;
        return hasSiegeSprite;
    }

    static final class SpritePose {
        boolean hasSprite;
        TextureAtlas.AtlasRegion region;
        float drawX;
        float drawY;
        float targetSize;
        float anchorNormY;
        float scaleX;
        float scaleY;
        float hopY;
    }

    static float computeSiegeDeployCompression(SiegeProtocolComponent siege) {
        if (siege == null || siege.deployAnimDuration <= 0f || siege.deployAnimTimer <= 0f) {
            return 0f;
        }
        float progress = MathUtils.clamp(1f - siege.deployAnimTimer / siege.deployAnimDuration, 0f, 1f);
        if (progress < 0.26f) {
            float p = progress / 0.26f;
            return 1f - (1f - p) * (1f - p);
        }
        float r = (progress - 0.26f) / 0.74f;
        float relax = 1f - (1f - r) * (1f - r) * (1f - r);
        float settle = MathUtils.sin(r * MathUtils.PI) * 0.03f * (1f - r);
        return (1f - relax) - settle;
    }

    static int resolveSiegeShootFrameIndex(WeaponStateComponent ws, int shootFrameCount) {
        if (ws == null || ws.recoilTimer <= 0f || ws.recoilDuration <= 0f || shootFrameCount <= 0) {
            return -1;
        }
        float rt = MathUtils.clamp(1f - ws.recoilTimer / ws.recoilDuration, 0f, 1f);
        return MathUtils.clamp((int) (rt * shootFrameCount), 0, shootFrameCount - 1);
    }

    static boolean resolveEnemyPose(SpriteBank spriteBank, Entity entity, TransformComponent transform,
                                    VisualComponent visual, EnemyComponent enemy, EnemyType type,
                                    float dispY, SpritePose out) {
        float walkFreq;
        float hopHeight;
        switch (type) {
            case SWARMER -> { walkFreq = 14f; hopHeight = 2.0f; }
            case TANK -> { walkFreq = 6.0f; hopHeight = 1.2f; }
            case BOILER -> { walkFreq = 11.5f; hopHeight = 1.9f; }
            case GUNNER -> { walkFreq = 8.0f; hopHeight = 1.3f; }
            case CHARGER -> {
                boolean dashing = enemy != null && enemy.isChargerDashing();
                walkFreq = dashing ? 18f : 7.5f;
                hopHeight = dashing ? 0.6f : 1.5f;
            }
            default -> { walkFreq = 9.5f; hopHeight = 1.6f; }
        }
        if (enemy != null && (enemy.isTelegraphing() || enemy.isRecovering())) {
            hopHeight = 0f;
        }

        float moveFactor = computeMoveFactor(entity);
        Array<Array<TextureAtlas.AtlasRegion>> moveFrames = spriteBank.getEnemyMoveFrames(type);
        Array<TextureAtlas.AtlasRegion> frames = spriteBank.getEnemyFrames(type);
        boolean hasMoveAnim = (moveFrames != null && moveFrames.size > 0);
        if (hasMoveAnim) {
            float seed = (enemy != null) ? ((enemy.entityId * 0.37f) % 1f) : 0f;
            float p = (visual.runCyclePhase + seed) % 1f;
            int fIdx = MathUtils.clamp((int) (p * moveFrames.size), 0, moveFrames.size - 1);
            frames = moveFrames.get(fIdx);
        }
        boolean hasSprite = (frames != null && frames.size > 0);

        float phase = visual.stateTime * walkFreq + (enemy != null ? enemy.entityId * 0.7f : 0f);
        float sinAbs = Math.abs(MathUtils.sin(phase));
        float hopY = hasMoveAnim ? 0f : sinAbs * hopHeight * moveFactor;
        float plant = 1f - sinAbs;
        float strideSquash = hasMoveAnim ? 0f : plant * plant * 0.03f * moveFactor;
        float breath = 1f + MathUtils.sin(visual.stateTime * 3.0f)
            * (hasMoveAnim ? 0.012f : 0.018f) * (1f - moveFactor);

        float scaleX = breath * (1f + strideSquash);
        float scaleY = (2f - breath) * (1f - strideSquash);
        if (visual.hitSqueezeTimer > 0f && visual.hitSqueezeDuration > 0f) {
            float s = MathUtils.clamp(visual.hitSqueezeTimer / visual.hitSqueezeDuration, 0f, 1f);
            float sq = s * s;
            scaleX *= 1f + 0.24f * sq;
            scaleY *= 1f - 0.22f * sq;
        }

        out.hopY = hopY;
        out.scaleX = scaleX;
        out.scaleY = scaleY;
        out.drawX = transform.x;
        out.drawY = dispY;

        if (hasSprite) {
            TextureAtlas.AtlasRegion region = SpriteBank.selectRegion(frames, transform.rotation);
            out.region = region;
            if (hasMoveAnim) {
                float origMax = Math.max(
                    region.originalWidth > 0 ? region.originalWidth : region.getRegionWidth(),
                    region.originalHeight > 0 ? region.originalHeight : region.getRegionHeight());
                out.targetSize = origMax * (IsoProjection.WORLD_UNITS_PER_METER / spriteBank.getDefaultPxPerMeter());
                out.anchorNormY = 0.20f;
            } else {
                out.targetSize = transform.size * IsoProjection.CHAR_SPRITE_SCALE;
                out.anchorNormY = 0.18f;
            }
        } else {
            out.region = null;
        }
        out.hasSprite = hasSprite;
        return hasSprite;
    }

    static boolean resolvePlayerNormalPose(SpriteBank spriteBank, Entity entity,
                                           TransformComponent transform, VisualComponent visual,
                                           float dispY, Vector2 tmpRecoil, SpritePose out) {
        float moveFactor = computeMoveFactor(entity);
        boolean bakedWithWeapon = spriteBank.isPlayerBakedWithWeapon();
        WeaponStateComponent ws = Mappers.weaponState.get(entity);
        boolean isFiring = ws != null && (ws.isShooting || ws.recoilTimer > 0f);

        Array<TextureAtlas.AtlasRegion> frames = spriteBank.getPlayerFrames();
        String activeRegionKey = "player_idle";
        boolean playingRunAnim = false;
        if (moveFactor > RUN_MOVE_THRESHOLD) {
            Array<Array<TextureAtlas.AtlasRegion>> activeRun = spriteBank.hasPlayerRunOctants()
                ? spriteBank.getPlayerRunOctantFrames(visual.runOctant)
                : ((isFiring && spriteBank.getPlayerRunShootFrames().size > 0)
                    ? spriteBank.getPlayerRunShootFrames()
                    : spriteBank.getPlayerRunFrames());
            if (activeRun != null && activeRun.size > 0) {
                int fIdx = MathUtils.clamp((int) (visual.runCyclePhase * activeRun.size), 0, activeRun.size - 1);
                frames = activeRun.get(fIdx);
                activeRegionKey = getRunFrameKey(visual.runOctant, fIdx);
                playingRunAnim = true;
            }
        }

        float phase = visual.stateTime * 10.5f;
        float sinAbs = Math.abs(MathUtils.sin(phase));
        float hopY = playingRunAnim ? 0f : sinAbs * 1.8f * moveFactor;
        float plant = 1f - sinAbs;
        float strideSquash = playingRunAnim ? 0f : plant * plant * 0.025f * moveFactor;
        float breath = 1f + MathUtils.sin(visual.stateTime * 3.0f) * 0.018f * (1f - moveFactor);

        float scaleX = breath * (1f + strideSquash);
        float scaleY = (2f - breath) * (1f - strideSquash);
        if (ws != null && ws.recoilTimer > 0f && ws.recoilDuration > 0f) {
            float rt = MathUtils.clamp(ws.recoilTimer / ws.recoilDuration, 0f, 1f);
            scaleX *= 1f + 0.035f * rt;
            scaleY *= 1f - 0.035f * rt;
        }
        if (visual.hitSqueezeTimer > 0f && visual.hitSqueezeDuration > 0f) {
            float s = MathUtils.clamp(visual.hitSqueezeTimer / visual.hitSqueezeDuration, 0f, 1f);
            float sq = s * s;
            scaleX *= 1f + 0.22f * sq;
            scaleY *= 1f - 0.20f * sq;
        }

        out.hopY = hopY;
        out.scaleX = scaleX;
        out.scaleY = scaleY;

        boolean hasSprite = (frames != null && frames.size > 0);
        if (hasSprite) {
            resolveDrawOffset(entity, transform, tmpRecoil);
            TextureAtlas.AtlasRegion region = SpriteBank.selectRegion(frames, transform.rotation);
            out.region = region;
            out.drawX = transform.x + tmpRecoil.x;
            out.drawY = dispY + tmpRecoil.y;
            if (bakedWithWeapon) {
                float origMax = Math.max(
                    region.originalWidth > 0 ? region.originalWidth : region.getRegionWidth(),
                    region.originalHeight > 0 ? region.originalHeight : region.getRegionHeight());
                float pxPerM = spriteBank.getRegionPxPerMeter(activeRegionKey);
                out.targetSize = origMax * (IsoProjection.WORLD_UNITS_PER_METER / pxPerM);
                out.anchorNormY = 0.20f;
            } else {
                out.targetSize = transform.size * IsoProjection.CHAR_SPRITE_SCALE;
                out.anchorNormY = 0.18f;
            }
        } else {
            out.region = null;
            out.drawX = transform.x;
            out.drawY = dispY;
        }
        out.hasSprite = hasSprite;
        return hasSprite;
    }

}
