package com.karatesan.game.ecs.systems.render;

import com.badlogic.gdx.math.Matrix4;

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

    /** Height above the player's ground contact where the hovering weapon orbits and fires. */
    public static final float WEAPON_HOVER_Z = 18f;

    /** World-space orbit radius of the hovering weapon around the player center. */
    public static final float WEAPON_ORBIT_RADIUS = 24f;

    private IsoProjection() {}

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
