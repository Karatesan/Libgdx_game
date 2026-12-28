package com.karatesan.game.ecs.systems.render;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.render.WeaponVisualType;

/**
 * Shared true-isometric projection constants and zero-GC matrix helpers.
 * Gameplay simulation stays 1:1 in world space; only rendering and screen-to-world
 * input unprojection apply Y foreshortening.
 */
public final class IsoProjection {

    /** Vertical foreshortening matching a ~45-degree isometric camera pitch (sin 45° ≈ 0.71). */
    public static final float Y_SCALE = 0.72f;

    /** Camera zoom bringing characters ~33% closer while staying inside offscreen spawn margins. */
    public static final float CAMERA_ZOOM = 0.75f;

    /** Height above the player's ground contact where the standing/running held weapon sits and fires. */
    public static final float WEAPON_HOVER_Z = 36.0f;

    /** Height above the player's ground contact where the deployed Siege weapon barrel sits and fires. */
    public static final float SIEGE_WEAPON_HOVER_Z = 22.2f;

    /** World units corresponding to 1.0 baked Blender meter (~1.5x previous 38.67 scale). */
    public static final float WORLD_UNITS_PER_METER = 58.0f;

    /** Visual scale multiplier for character sprites when no baked pxPerMeter metadata applies. */
    public static final float CHAR_SPRITE_SCALE = 1.65f;

    /** Visual scale multiplier for player-attached ground rings so they frame the 1.5x hero cleanly. */
    public static final float PLAYER_VISUAL_RING_SCALE = 1.45f;

    /** Yaw correction aligning baked player_siege sprites to aim direction (0° after barrel-axis auto-align). */
    public static final float SIEGE_YAW_OFFSET_DEG = 0f;

    private IsoProjection() {}

    public static float weaponHandOrbit(WeaponVisualType type) {
        if (type == null) return 10.5f;
        return switch (type) {
            case SHOTGUN -> 12.5f;
            case MINIGUN -> 13.0f;
            case RAILGUN -> 13.5f;
            case SIEGE -> 0f;
            default -> 10.5f;
        };
    }

    public static float weaponMuzzleDistance(WeaponVisualType type, boolean siegeDeployed) {
        if (siegeDeployed || type == WeaponVisualType.SIEGE) return 28.5f;
        if (type == null) return 20.0f;
        return switch (type) {
            case SHOTGUN -> 25.0f;
            case MINIGUN -> 26.5f;
            case RAILGUN -> 29.5f;
            default -> 20.0f;
        };
    }

    public static float activeHoverZ(boolean siegeDeployed) {
        return siegeDeployed ? SIEGE_WEAPON_HOVER_Z : WEAPON_HOVER_Z;
    }

    public static float resolveTargetDispX(InputComponent input) {
        return input.hasMouseDisp ? input.mouseDispX : input.aimX;
    }

    public static float resolveTargetDispY(InputComponent input, boolean siegeDeployed) {
        return input.hasMouseDisp
            ? input.mouseDispY
            : worldToDisplayY(input.aimY) + activeHoverZ(siegeDeployed);
    }

    /** Minimum forward distance along aim before applying 3D cursor convergence. */
    static final float CONVERGED_AIM_MIN_FORWARD_DIST = 20f;

    /**
     * Converts a display-space muzzle -> target ray into the exact constant-muzzleZ world-space
     * firing angle so projectiles and sightlines pass straight through the cursor with zero parallax.
     */
    public static float resolveConvergedAimDeg(float playerRotDeg,
                                               float muzzleX, float muzzleY, float muzzleZ,
                                               float targetDispX, float targetDispY) {
        float muzzleDispY = worldToDisplayY(muzzleY) + muzzleZ;
        float rayWorldX = targetDispX - muzzleX;
        float rayWorldY = displayToWorldY(targetDispY - muzzleDispY);
        float forwardDist = rayWorldX * MathUtils.cosDeg(playerRotDeg)
            + rayWorldY * MathUtils.sinDeg(playerRotDeg);
        if (forwardDist > CONVERGED_AIM_MIN_FORWARD_DIST) {
            return MathUtils.atan2(rayWorldY, rayWorldX) * MathUtils.radiansToDegrees;
        }
        return playerRotDeg;
    }

    /**
     * Computes converged aim angle ({@code outAimAndDist.x}) and clamped world ray distance
     * ({@code outAimAndDist.y}) from the same display-space muzzle -> target ray.
     */
    static void resolveConvergedAimAndDist(float playerRotDeg,
                                           float muzzleX, float muzzleY, float muzzleZ,
                                           float targetDispX, float targetDispY,
                                           float defaultDist, float maxDist, Vector2 outAimAndDist) {
        float muzzleDispY = worldToDisplayY(muzzleY) + muzzleZ;
        float rayWorldX = targetDispX - muzzleX;
        float rayWorldY = displayToWorldY(targetDispY - muzzleDispY);
        float forwardDist = rayWorldX * MathUtils.cosDeg(playerRotDeg)
            + rayWorldY * MathUtils.sinDeg(playerRotDeg);
        if (forwardDist > CONVERGED_AIM_MIN_FORWARD_DIST) {
            outAimAndDist.set(
                MathUtils.atan2(rayWorldY, rayWorldX) * MathUtils.radiansToDegrees,
                Math.min((float) Math.sqrt(rayWorldX * rayWorldX + rayWorldY * rayWorldY), maxDist));
        } else {
            outAimAndDist.set(playerRotDeg, defaultDist);
        }
    }

    public static float worldToDisplayY(float worldY) {
        return worldY * Y_SCALE;
    }

    public static float displayToWorldY(float displayY) {
        return displayY / Y_SCALE;
    }

    /** Writes {@code combined * Scale(1, Y_SCALE, 1)} into {@code out} without allocating. */
    public static Matrix4 computeGroundMatrix(Matrix4 combined, Matrix4 out) {
        return out.set(combined).scale(1f, Y_SCALE, 1f);
    }

    /** Writes {@code combined * Translate(0, zOffset, 0) * Scale(1, Y_SCALE, 1)} into {@code out}. */
    public static Matrix4 computeElevatedGroundMatrix(Matrix4 combined, float zOffset, Matrix4 out) {
        return out.set(combined).translate(0f, zOffset, 0f).scale(1f, Y_SCALE, 1f);
    }
}
