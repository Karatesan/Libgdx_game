package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;

/**
 * Stateless zero-GC player pose and recoil resolver shared by WeaponSystem, EntityFactory,
 * and RenderSystem so spawning, live muzzle flashes, and sprite rendering agree on the
 * exact same-frame region key and recoil kickback regardless of ECS system ordering.
 */
public final class PlayerPoseResolver {

    public static final int NUM_OCTANTS = 8;
    public static final int MAX_RUN_FRAMES = 12;
    public static final int MAX_SIEGE_SHOOT_FRAMES = 2;
    public static final float RUN_MOVE_THRESHOLD = 0.15f;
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

    public static String getRunFrameKey(int octant, int frameIdx) {
        int o = MathUtils.clamp(octant, 0, RUN_FRAME_KEYS.length - 1);
        int f = MathUtils.clamp(frameIdx, 0, MAX_RUN_FRAMES - 1);
        return RUN_FRAME_KEYS[o][f];
    }

    public static String getSiegeShootKey(int frameIdx) {
        int f = MathUtils.clamp(frameIdx, 0, SIEGE_SHOOT_KEYS.length - 1);
        return SIEGE_SHOOT_KEYS[f];
    }

    public static float computeMoveFactor(Entity entity) {
        VelocityComponent vel = Mappers.velocity.get(entity);
        MovementComponent mov = Mappers.movement.get(entity);
        if (vel == null || mov == null || mov.maxSpeed <= 1f) return 0f;
        float speedSq = vel.x * vel.x + vel.y * vel.y;
        if (speedSq < 9f) return 0f;
        return MathUtils.clamp((float) Math.sqrt(speedSq) / mov.maxSpeed, 0f, 1f);
    }

    /** Wraps any angle in degrees into (-180, 180]. */
    public static float normalizeSigned180(float deg) {
        float r = deg % 360f;
        if (r > 180f) r -= 360f;
        else if (r <= -180f) r += 360f;
        return r;
    }

    /**
     * Updates {@code visual.runOctant} using 5° hysteresis around each 45° octant boundary:
     * 0=F(0°), 1=FR(-45°), 2=R(-90°), 3=BR(-135°), 4=B(±180°), 5=BL(+135°), 6=L(+90°), 7=FL(+45°).
     */
    public static int updateRunOctant(VisualComponent visual, float velX, float velY, float aimDeg) {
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

    public static float computeBodyRecoilDist(Entity player, ProjectileTemplateComponent template) {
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
    public static void resolveDrawOffset(Entity player, TransformComponent transform, Vector2 out) {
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
    public static String resolveActiveRegionKey(Entity player, VisualComponent visual, SpriteBank spriteBank) {
        if (player == null || visual == null || spriteBank == null) return null;

        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        boolean isSiege = (siege != null && siege.deployed);
        WeaponStateComponent ws = Mappers.weaponState.get(player);

        if (isSiege) {
            Array<Array<TextureAtlas.AtlasRegion>> shootFrames = spriteBank.getPlayerSiegeShootFrames();
            if (ws != null && ws.recoilTimer > 0f && ws.recoilDuration > 0f && shootFrames.size > 0) {
                float rt = MathUtils.clamp(1f - ws.recoilTimer / ws.recoilDuration, 0f, 1f);
                int fIdx = MathUtils.clamp((int) (rt * shootFrames.size), 0, shootFrames.size - 1);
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
}
