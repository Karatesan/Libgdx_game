package com.karatesan.game.ecs.systems.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Reusable-scratch zero-GC procedural renderer for weapon archetype barrel overlays, diegetic HUD indicators,
 * and missile arming indicators.
 */
final class WeaponOverlayRenderer {

    private final ShapeDrawer shapeDrawer;
    private final Color c1 = new Color();
    private final Color c2 = new Color();
    private final Color c3 = new Color();

    WeaponOverlayRenderer(ShapeDrawer shapeDrawer) {
        this.shapeDrawer = shapeDrawer;
    }

    /**
     * Renders bloomed archetype-specific barrel overlays anchored at the player's muzzle tip
     * so all 5 weapon archetypes read clearly on the single player sprite.
     */
    void renderWeaponArchetypeOverlay(PlayerPoseResolver.ElevatedMuzzleState muzzle, boolean emissivePass) {
        float mx = muzzle.x;
        float my = muzzle.y;
        float aimDeg = muzzle.aimDeg;
        float barrelHeat = muzzle.barrelHeat;
        float stateTime = muzzle.stateTime;
        boolean siegeDeployed = muzzle.siegeDeployed;
        float cursorDist = muzzle.cursorDist;
        boolean isCharging = muzzle.isCharging;
        float chargeProgress = muzzle.chargeProgress;
        WeaponVisualType wType = muzzle.type != null ? muzzle.type : WeaponVisualType.BASIC;
        float rad = aimDeg * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        switch (wType) {
            case SHOTGUN -> {
                float pulse = 0.85f + 0.15f * MathUtils.sin(stateTime * 9f);
                // Twin glowing fiery muzzle-brake vents
                c1.set(1.0f, 0.56f, 0.14f, (emissivePass ? 0.78f : 0.58f) * pulse);
                c2.set(1.0f, 0.28f, 0.04f, 0f);
                float vx = mx - cos * 3.5f;
                float vy = my - sin * 3.5f;
                shapeDrawer.filledEllipse(vx + px * 3.8f, vy + py * 3.8f, 3.6f, 2.0f, rad, c1, c2);
                shapeDrawer.filledEllipse(vx - px * 3.8f, vy - py * 3.8f, 3.6f, 2.0f, rad, c1, c2);
                // Faint short spread-cone aim ticks flaring forward from barrel
                float tickAlpha = (emissivePass ? 0.24f : 0.34f) * pulse;
                c1.set(1.0f, 0.72f, 0.28f, tickAlpha);
                c2.set(1.0f, 0.52f, 0.14f, 0f);
                float leftRad = rad + 14f * MathUtils.degreesToRadians;
                float rightRad = rad - 14f * MathUtils.degreesToRadians;
                shapeDrawer.line(mx + MathUtils.cos(leftRad) * 14f, my + MathUtils.sin(leftRad) * 14f,
                    mx + MathUtils.cos(leftRad) * 26f, my + MathUtils.sin(leftRad) * 26f, 1.5f, false, c1, c2);
                shapeDrawer.line(mx + MathUtils.cos(rightRad) * 14f, my + MathUtils.sin(rightRad) * 14f,
                    mx + MathUtils.cos(rightRad) * 26f, my + MathUtils.sin(rightRad) * 26f, 1.5f, false, c1, c2);
            }
            case MINIGUN -> {
                float heat = MathUtils.clamp(barrelHeat, 0f, 1f);
                // Subtle warm muzzle rim even at idle so archetype is readable before firing
                float baseGlow = Math.max(0.18f, heat);
                float r = MathUtils.lerp(0.95f, 1.0f, heat);
                float g = heat < 0.6f
                    ? MathUtils.lerp(0.30f, 0.62f, heat / 0.6f)
                    : MathUtils.lerp(0.62f, 0.94f, (heat - 0.6f) / 0.4f);
                float b = heat < 0.6f
                    ? MathUtils.lerp(0.08f, 0.16f, heat / 0.6f)
                    : MathUtils.lerp(0.16f, 0.75f, (heat - 0.6f) / 0.4f);

                float shroudLen = 9f + 12f * heat;
                float sx = mx - cos * shroudLen;
                float sy = my - sin * shroudLen;
                c1.set(r, g, b, (emissivePass ? 0.65f : 0.45f) * baseGlow);
                c2.set(r, g * 0.6f, b * 0.4f, 0f);
                shapeDrawer.line(sx, sy, mx, my, 4.8f + 4.0f * heat, false, c2, c1);
                shapeDrawer.filledEllipse(mx - cos * 1.5f, my - sin * 1.5f,
                    4.2f + 4.8f * heat, 3.0f + 3.2f * heat, rad, c1, c2);
                if (heat > 0.4f) {
                    float hot = (heat - 0.4f) / 0.6f;
                    c3.set(1f, 0.96f, 0.80f, 0.78f * hot);
                    shapeDrawer.setColor(c3);
                    shapeDrawer.filledCircle(mx, my, 1.8f + 2.0f * hot);
                }
            }
            case RAILGUN -> {
                float charge = isCharging ? MathUtils.clamp(chargeProgress, 0f, 1f) : 0f;
                boolean fullCharge = isCharging && charge >= 0.999f;
                float pulse = 0.82f + 0.18f * MathUtils.sin(stateTime * (fullCharge ? 24f : 11f));
                // Sleek cyan laser sight extending cleanly from barrel tip through cursor, thickening with charge
                float cursorLen = cursorDist > 12f ? cursorDist : 220f;
                float tailEnd = Math.max(220f, cursorLen + 180f);
                float laserR = MathUtils.lerp(0.28f, 0.92f, charge);
                float laserG = MathUtils.lerp(0.90f, 1.0f, charge);
                float laserB = 1.0f;
                float alphaBoost = MathUtils.lerp(1f, 2.3f, charge) * (fullCharge ? (0.85f + 0.15f * pulse) : 1f);
                float widthBoost = MathUtils.lerp(1f, 2.6f, charge);
                c1.set(laserR, laserG, laserB, Math.min(0.95f, (emissivePass ? 0.34f : 0.24f) * alphaBoost));
                c2.set(MathUtils.lerp(0.18f, 0.72f, charge), MathUtils.lerp(0.80f, 0.96f, charge), 1.0f,
                    Math.min(0.80f, (emissivePass ? 0.24f : 0.16f) * alphaBoost));
                shapeDrawer.line(mx + cos * 3f, my + sin * 3f,
                    mx + cos * cursorLen, my + sin * cursorLen,
                    (emissivePass ? 1.9f : 1.15f) * widthBoost, false, c1, c2);
                c3.set(0.12f, 0.72f, 1.0f, 0f);
                shapeDrawer.line(mx + cos * cursorLen, my + sin * cursorLen,
                    mx + cos * tailEnd, my + sin * tailEnd,
                    (emissivePass ? 1.6f : 1.0f) * widthBoost, false, c2, c3);
                if (cursorDist > 24f) {
                    c3.set(MathUtils.lerp(0.58f, 1f, charge), 0.98f, 1.0f, Math.min(1f, 0.55f + 0.45f * charge));
                    shapeDrawer.setColor(c3);
                    shapeDrawer.filledCircle(mx + cos * cursorLen, my + sin * cursorLen,
                        (emissivePass ? 2.4f : 1.5f) * MathUtils.lerp(1f, 1.8f, charge));
                }

                // Dual glowing parallel rail strips along barrel
                float railBack = 14f;
                float railOff = 2.6f;
                c1.set(laserR, laserG, laserB, Math.min(1f, (emissivePass ? 0.82f : 0.68f) * pulse * (1f + 0.4f * charge)));
                c2.set(0.08f, 0.55f, 1.0f, 0f);
                shapeDrawer.line(mx - cos * railBack + px * railOff, my - sin * railBack + py * railOff,
                    mx + px * railOff, my + py * railOff, 1.7f + charge * 0.9f, false, c2, c1);
                shapeDrawer.line(mx - cos * railBack - px * railOff, my - sin * railBack - py * railOff,
                    mx - px * railOff, my - py * railOff, 1.7f + charge * 0.9f, false, c2, c1);

                // Pulsing cyan capacitor orb at muzzle tip (grows with charge)
                float orbR = (4.2f * pulse + 1.4f) * MathUtils.lerp(1f, 1.9f, charge);
                c1.set(laserR, laserG, laserB, Math.min(1f, (emissivePass ? 0.85f : 0.62f) * (1f + 0.35f * charge)));
                c2.set(0.08f, 0.62f, 1.0f, 0f);
                shapeDrawer.filledEllipse(mx, my, orbR * 1.45f, orbR * 1.45f, 0f, c1, c2);
                c3.set(0.95f, 1f, 1f, 0.95f);
                shapeDrawer.setColor(c3);
                shapeDrawer.filledCircle(mx, my, 1.8f * pulse * MathUtils.lerp(1f, 1.7f, charge));

                // Barrel charge ring/arc when charging
                if (isCharging && charge > 0.02f) {
                    float arcR = 11f;
                    int segs = 12;
                    int litSegs = Math.max(1, Math.round(segs * charge));
                    float startAng = rad - 1.2f;
                    float stepAng = 2.4f / segs;
                    c1.set(fullCharge ? 0.95f : 0.35f, fullCharge ? 1f : 0.94f, 1f, fullCharge ? (0.8f + 0.2f * pulse) : 0.82f);
                    for (int s = 0; s < litSegs; s++) {
                        float a0 = startAng + s * stepAng;
                        float a1 = a0 + stepAng * 0.82f;
                        shapeDrawer.line(mx + MathUtils.cos(a0) * arcR, my + MathUtils.sin(a0) * arcR,
                            mx + MathUtils.cos(a1) * arcR, my + MathUtils.sin(a1) * arcR,
                            fullCharge ? 2.4f : 1.7f, false, c1, c1);
                    }
                }

                // Two subtle animated crackling electric micro-arcs
                float jitterA = MathUtils.sin(stateTime * (fullCharge ? 55f : 34f)) * (3.2f + charge * 2.5f);
                float jitterB = MathUtils.cos(stateTime * (fullCharge ? 49f : 29f) + 1.3f) * (3.2f + charge * 2.5f);
                c1.set(0.82f, 0.99f, 1f, Math.min(1f, 0.82f + 0.18f * charge));
                shapeDrawer.line(mx, my, mx - cos * 6f + px * (4.5f + jitterA * 0.4f),
                    my - sin * 6f + py * (4.5f + jitterA * 0.4f), 1.1f + 0.5f * charge, false, c1, c2);
                shapeDrawer.line(mx, my, mx - cos * 5f - px * (4.5f + jitterB * 0.4f),
                    my - sin * 5f - py * (4.5f + jitterB * 0.4f), 1.1f + 0.5f * charge, false, c1, c2);
            }
            case SIEGE -> {
                float pulse = 0.84f + 0.16f * MathUtils.sin(stateTime * (siegeDeployed ? 8f : 4.5f));
                float scale = siegeDeployed ? 1.35f : 1.0f;
                // Heavy molten-amber reactor glow
                float coreR = 4.6f * scale * pulse;
                c1.set(1.0f, 0.56f, 0.14f, (emissivePass ? 0.85f : 0.62f) * pulse);
                c2.set(1.0f, 0.25f, 0.04f, 0f);
                shapeDrawer.filledEllipse(mx, my, coreR * 1.9f, coreR * 1.9f, 0f, c1, c2);

                // Twin amber heat vent chevrons flanking barrel
                float vx = mx - cos * (5.5f * scale);
                float vy = my - sin * (5.5f * scale);
                float wing = 5.2f * scale;
                c1.set(1.0f, 0.78f, 0.28f, 0.80f * pulse);
                shapeDrawer.line(vx + px * wing, vy + py * wing, mx + px * 2.5f, my + py * 2.5f, 1.8f, false, c2, c1);
                shapeDrawer.line(vx - px * wing, vy - py * wing, mx - px * 2.5f, my - py * 2.5f, 1.8f, false, c2, c1);

                c3.set(1.0f, 0.92f, 0.68f, 0.94f);
                shapeDrawer.setColor(c3);
                shapeDrawer.filledCircle(mx, my, 2.0f * scale * pulse);
            }
            default -> {
                // BASIC: crisp subtle warm-gold barrel-tip glint diamond
                float pulse = 0.75f + 0.25f * MathUtils.sin(stateTime * 6f);
                float arm = 3.6f * pulse;
                c1.set(1.0f, 0.92f, 0.62f, (emissivePass ? 0.62f : 0.50f) * pulse);
                c2.set(1.0f, 0.78f, 0.28f, 0f);
                shapeDrawer.line(mx - arm, my, mx, my, 1.3f, false, c2, c1);
                shapeDrawer.line(mx, my, mx + arm, my, 1.3f, false, c1, c2);
                shapeDrawer.line(mx, my - arm, mx, my, 1.3f, false, c2, c1);
                shapeDrawer.line(mx, my, mx, my + arm, 1.3f, false, c1, c2);
            }
        }
    }

    /**
     * Renders compact diegetic world-space gauges below the player (camera.combined space):
     * 6-shell magazine pips for Wall of Lead, and curved heat/Redline arc for Gatling Core.
     */
    void renderArchetypeDiegeticHud(float px, float dispY, WeaponComponent wpn,
                                    WeaponStateComponent ws, float stateTime) {
        if (wpn == null || ws == null) return;

        // Wall of Lead: 6-shell curved pip bar beneath player
        if (wpn.maxAmmo > 0 && ws.ammoInitialized) {
            int maxAmmo = wpn.maxAmmo;
            int loaded = MathUtils.clamp(ws.currentAmmo, 0, maxAmmo);
            float prepFrac = (loaded < maxAmmo && wpn.shellReloadStartDelay > 0f
                && ws.reloadStartTimer > 0f && ws.reloadStartTimer < wpn.shellReloadStartDelay)
                ? MathUtils.clamp(ws.reloadStartTimer / wpn.shellReloadStartDelay, 0f, 1f) : 0f;
            float reloadFrac = (loaded < maxAmmo && wpn.shellReloadInterval > 0f)
                ? MathUtils.clamp(ws.shellReloadTimer / wpn.shellReloadInterval, 0f, 1f) : 0f;
            float spacing = 6.2f;
            float startX = px - (maxAmmo - 1) * spacing * 0.5f;
            float baseY = dispY - 12f;
            for (int i = 0; i < maxAmmo; i++) {
                float norm = maxAmmo > 1 ? (i / (float) (maxAmmo - 1)) * 2f - 1f : 0f;
                float x = startX + i * spacing;
                float y = baseY - (1f - norm * norm) * 3.0f;
                // Dark backing pill
                c1.set(0.06f, 0.05f, 0.05f, 0.72f);
                shapeDrawer.setColor(c1);
                shapeDrawer.filledRectangle(x - 2.1f, y - 3.3f, 4.2f, 6.6f);
                if (i < loaded) {
                    c2.set(1.0f, 0.72f, 0.22f, 0.95f);
                    shapeDrawer.setColor(c2);
                    shapeDrawer.filledRectangle(x - 1.4f, y - 2.5f, 2.8f, 5.0f);
                } else if (i == loaded && reloadFrac > 0f) {
                    float h = 5.0f * reloadFrac;
                    c2.set(1.0f, 0.85f, 0.45f, 0.55f + 0.4f * reloadFrac);
                    shapeDrawer.setColor(c2);
                    shapeDrawer.filledRectangle(x - 1.4f, y - 2.5f, 2.8f, h);
                } else if (i == loaded && prepFrac > 0f) {
                    float w = 2.8f * prepFrac;
                    c2.set(0.95f, 0.58f, 0.20f, 0.45f + 0.35f * prepFrac);
                    shapeDrawer.setColor(c2);
                    shapeDrawer.filledRectangle(x - 1.4f, y - 2.5f, w, 1.3f);
                }
            }
        }

        // Gatling Core: curved heat gauge arc with crisp 65% Redline tick mark
        if (wpn.heatEnabled && (ws.barrelHeat > 0.01f || ws.overheated)) {
            float heat = MathUtils.clamp(ws.barrelHeat, 0f, 1f);
            float cx = px;
            float cy = dispY + 6f;
            float r = 24f;
            float startDeg = 225f;
            float sweepDeg = 90f;
            int segs = 18;

            // Backing arc
            c1.set(0.06f, 0.05f, 0.05f, 0.65f);
            for (int s = 0; s < segs; s++) {
                float a0 = (startDeg + (s / (float) segs) * sweepDeg) * MathUtils.degreesToRadians;
                float a1 = (startDeg + ((s + 1) / (float) segs) * sweepDeg) * MathUtils.degreesToRadians;
                shapeDrawer.line(cx + MathUtils.cos(a0) * r, cy + MathUtils.sin(a0) * r,
                    cx + MathUtils.cos(a1) * r, cy + MathUtils.sin(a1) * r, 4.4f, false, c1, c1);
            }

            // Filled heat arc
            int litSegs = Math.max(1, Math.round(segs * heat));
            float flash = ws.overheated ? (0.55f + 0.45f * MathUtils.sin(stateTime * 28f)) : 1f;
            float pulse = ws.inRedline ? (0.78f + 0.22f * MathUtils.sin(stateTime * 20f)) : 1f;
            if (ws.overheated) {
                c2.set(1.0f, 0.18f, 0.12f, 0.95f * flash);
            } else if (ws.inRedline) {
                c2.set(1.0f, 0.72f + 0.24f * pulse, 0.25f + 0.45f * pulse, 0.96f);
            } else {
                c2.set(1.0f, MathUtils.lerp(0.68f, 0.44f, heat), 0.16f, 0.90f);
            }
            for (int s = 0; s < litSegs; s++) {
                float a0 = (startDeg + (s / (float) segs) * sweepDeg) * MathUtils.degreesToRadians;
                float a1 = (startDeg + ((s + 1) / (float) segs) * sweepDeg) * MathUtils.degreesToRadians;
                shapeDrawer.line(cx + MathUtils.cos(a0) * r, cy + MathUtils.sin(a0) * r,
                    cx + MathUtils.cos(a1) * r, cy + MathUtils.sin(a1) * r, 2.8f, false, c2, c2);
            }

            // Crisp Redline threshold tick mark at 65%
            float tickAng = (startDeg + wpn.redlineThreshold * sweepDeg) * MathUtils.degreesToRadians;
            float tcos = MathUtils.cos(tickAng);
            float tsin = MathUtils.sin(tickAng);
            c3.set(1f, 0.95f, 0.85f, 0.85f);
            shapeDrawer.line(cx + tcos * (r - 3.6f), cy + tsin * (r - 3.6f),
                cx + tcos * (r + 3.6f), cy + tsin * (r + 3.6f), 1.4f, false, c3, c3);
        }
    }

    /**
     * Renders a subtle ground-plane dashed ring indicating Seeker Barrage's minimum arming distance.
     */
    void renderSeekerArmingRing(float px, float py, float armingDist, float stateTime) {
        if (armingDist <= 0f) return;
        int dashes = 32;
        float step = MathUtils.PI2 / dashes;
        float rot = stateTime * 0.18f;
        float alpha = 0.14f + 0.03f * MathUtils.sin(stateTime * 3f);
        c1.set(0.62f, 0.84f, 1.0f, alpha);
        for (int i = 0; i < dashes; i++) {
            float a0 = rot + i * step;
            float a1 = a0 + step * 0.48f;
            shapeDrawer.line(px + MathUtils.cos(a0) * armingDist, py + MathUtils.sin(a0) * armingDist,
                px + MathUtils.cos(a1) * armingDist, py + MathUtils.sin(a1) * armingDist, 1.3f, false, c1, c1);
        }
    }

    /**
     * Renders unarmed dud indicator and brief ignition flash when a Seeker missile arms.
     */
    void renderMissileArmingIndicator(TransformComponent transform, BulletComponent bullet,
                                      boolean emissivePass) {
        if (bullet == null || bullet.armingDistance <= 0f) return;
        if (!bullet.armed) {
            c1.set(0.55f, 0.72f, 0.88f, emissivePass ? 0.18f : 0.36f);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(transform.x, transform.y, Math.max(4.5f, transform.size * 0.72f), 1.1f);
        } else if (bullet.armFlashTimer > 0f) {
            float t = MathUtils.clamp(bullet.armFlashTimer / 0.16f, 0f, 1f);
            float r = (6f + (1f - t) * 10f);
            c1.set(1.0f, 0.82f, 0.36f, (emissivePass ? 0.85f : 0.70f) * t);
            c2.set(1.0f, 0.42f, 0.12f, 0f);
            shapeDrawer.filledEllipse(transform.x, transform.y, r * 1.4f, r * 1.4f, 0f, c1, c2);
        }
    }
}
