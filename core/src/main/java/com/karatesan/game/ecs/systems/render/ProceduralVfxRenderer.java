package com.karatesan.game.ecs.systems.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProximityMineComponent;
import com.karatesan.game.ecs.components.combat.projectile.TrailSegmentComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VfxComponent;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Stateless zero-GC procedural shape renderer for VFX entities and stylized weapon/projectile effects.
 */
public class ProceduralVfxRenderer {

    private final ShapeDrawer shapeDrawer;
    private final Color c1 = new Color();
    private final Color c2 = new Color();
    private final Color c3 = new Color();

    public ProceduralVfxRenderer(ShapeDrawer shapeDrawer) {
        this.shapeDrawer = shapeDrawer;
    }

    public void renderVfx(TransformComponent transform, VfxComponent vfx, float progress) {
        switch (vfx.type) {
            case MUZZLE_FLASH -> renderMuzzleFlash(transform, vfx, progress);
            case SHOCKWAVE_RING -> renderShockwaveRing(transform, vfx, progress);
            case LIGHTNING_ARC -> renderLightningArc(transform, vfx, progress);
            case CRYO_SHATTER -> renderCryoShatter(transform, vfx, progress);
            case OMEGA_LANCE_BEAM -> renderOmegaLanceBeam(transform, vfx, progress);
            case ENEMY_DEATH -> renderEnemyDeath(transform, vfx, progress);
        }
    }

    private void renderMuzzleFlash(TransformComponent transform, VfxComponent vfx, float progress) {
        float flash = MathUtils.clamp(1f - progress * progress, 0f, 1f);
        if (flash <= 0.005f) return;

        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        WeaponVisualType wType = vfx.weaponVisual != null ? vfx.weaponVisual : WeaponVisualType.BASIC;
        float seed = vfx.seed;
        float h1 = 0.5f + 0.5f * MathUtils.sin(seed * 1.37f + 0.4f);
        float h2 = 0.5f + 0.5f * MathUtils.sin(seed * 2.91f + 1.7f);
        float h3 = 0.5f + 0.5f * MathUtils.sin(seed * 4.13f + 2.5f);
        float h4 = 0.5f + 0.5f * MathUtils.sin(seed * 5.71f + 0.9f);
        float h5 = 0.5f + 0.5f * MathUtils.sin(seed * 7.23f + 3.1f);
        float h6 = 0.5f + 0.5f * MathUtils.sin(seed * 8.87f + 1.2f);
        float h7 = 0.5f + 0.5f * MathUtils.sin(seed * 11.13f + 4.4f);

        float baseLen = (vfx.size > 0f ? vfx.size : 24f) * (0.86f + 0.28f * h1) * (0.42f + 0.58f * flash);
        float coneHalfW = switch (wType) {
            case SHOTGUN -> baseLen * 0.46f;
            case SIEGE -> baseLen * 0.50f;
            case MINIGUN -> baseLen * 0.30f;
            case RAILGUN -> baseLen * 0.24f;
            default -> baseLen * 0.34f;
        };

        float x = transform.x;
        float y = transform.y;
        float tilt = (h2 - 0.5f) * (wType == WeaponVisualType.MINIGUN ? 0.32f : 0.16f);
        float mCos = MathUtils.cos(rad + tilt);
        float mSin = MathUtils.sin(rad + tilt);
        float mPx = -mSin;
        float mPy = mCos;

        // 1. Wide luminous radial barrel-mouth halo (drives rich bloom)
        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.55f * flash);
        c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0f);
        float glowR = baseLen * (wType == WeaponVisualType.SIEGE ? 0.72f : 0.62f);
        shapeDrawer.filledEllipse(x + cos * glowR * 0.22f, y + sin * glowR * 0.22f, glowR, glowR * 0.82f, rad, c1, c2);

        // 2. Archetype-shaped multi-lobe starburst petals
        if (wType == WeaponVisualType.SHOTGUN) {
            // Massive roaring 5-petal blast crown
            drawFlamePetal(x, y, rad + tilt, baseLen * (0.95f + 0.20f * h3), coneHalfW * 0.62f, vfx.color, flash * 0.96f);
            drawFlamePetal(x, y, rad + (0.28f + 0.14f * h4), baseLen * (0.72f + 0.18f * h5), coneHalfW * 0.38f, vfx.color, flash * 0.88f);
            drawFlamePetal(x, y, rad - (0.28f + 0.14f * h6), baseLen * (0.72f + 0.18f * h7), coneHalfW * 0.38f, vfx.color, flash * 0.88f);
            drawFlamePetal(x, y, rad + MathUtils.lerp(0.85f, 1.25f, h2), baseLen * (0.48f + 0.18f * h1), coneHalfW * 0.28f, vfx.color, flash * 0.76f);
            drawFlamePetal(x, y, rad - MathUtils.lerp(0.85f, 1.25f, h3), baseLen * (0.48f + 0.18f * h4), coneHalfW * 0.28f, vfx.color, flash * 0.76f);
        } else if (wType == WeaponVisualType.SIEGE) {
            // Huge molten fireball + wide directional blast petals
            c1.set(1f, 0.74f, 0.26f, 0.85f * flash);
            c2.set(1f, 0.35f, 0.06f, 0f);
            float fbR = baseLen * 0.56f;
            shapeDrawer.filledEllipse(x + cos * fbR * 0.38f, y + sin * fbR * 0.38f, fbR, fbR * 0.86f, rad, c1, c2);
            drawFlamePetal(x, y, rad + tilt, baseLen * 1.12f, coneHalfW * 0.65f, vfx.color, flash);
            drawFlamePetal(x, y, rad + 0.48f + (h4 - 0.5f) * 0.18f, baseLen * (0.78f + 0.18f * h5), coneHalfW * 0.42f, vfx.color, flash * 0.90f);
            drawFlamePetal(x, y, rad - 0.48f + (h6 - 0.5f) * 0.18f, baseLen * (0.78f + 0.18f * h7), coneHalfW * 0.42f, vfx.color, flash * 0.90f);
            drawFlamePetal(x, y, rad + 1.22f, baseLen * 0.52f, coneHalfW * 0.30f, vfx.color, flash * 0.78f);
            drawFlamePetal(x, y, rad - 1.22f, baseLen * 0.52f, coneHalfW * 0.30f, vfx.color, flash * 0.78f);
        } else if (wType == WeaponVisualType.MINIGUN) {
            // Punchy flickering strobe-star snapping aggressively per shot
            float spin = (h4 - 0.5f) * 0.55f;
            drawFlamePetal(x, y, rad + tilt, baseLen * (0.90f + 0.26f * h5), coneHalfW * 0.58f, vfx.color, flash * 0.96f);
            drawFlamePetal(x, y, rad + 0.72f + spin, baseLen * (0.45f + 0.28f * h6), coneHalfW * 0.34f, vfx.color, flash * 0.85f);
            drawFlamePetal(x, y, rad - 0.72f + spin, baseLen * (0.45f + 0.28f * h7), coneHalfW * 0.34f, vfx.color, flash * 0.85f);
            drawFlamePetal(x, y, rad + 1.52f + spin * 0.7f, baseLen * (0.34f + 0.18f * h2), coneHalfW * 0.26f, vfx.color, flash * 0.72f);
            drawFlamePetal(x, y, rad - 1.52f + spin * 0.7f, baseLen * (0.34f + 0.18f * h3), coneHalfW * 0.26f, vfx.color, flash * 0.72f);
        } else if (wType == WeaponVisualType.RAILGUN) {
            // Bright cyan plasma shock ring + forward electric lance + jagged lightning prongs
            float ringR = baseLen * (0.26f + 0.42f * progress);
            c1.set(0.45f, 0.96f, 1.0f, 0.92f * flash);
            shapeDrawer.setColor(c1);
            shapeDrawer.ellipse(x + cos * 3f, y + sin * 3f, ringR * 0.45f, ringR, rad, 2.2f * flash + 0.8f);

            drawFlamePetal(x, y, rad, baseLen * 1.28f, coneHalfW * 0.44f, vfx.color, flash);

            c1.set(0.92f, 1f, 1f, 0.98f * flash);
            c2.set(0.18f, 0.85f, 1f, 0f);
            float spreadA = MathUtils.lerp(36f, 62f, h2) * MathUtils.degreesToRadians;
            float spreadB = MathUtils.lerp(36f, 62f, h3) * MathUtils.degreesToRadians;
            float prongLenA = baseLen * (0.62f + 0.30f * h4);
            float prongLenB = baseLen * (0.62f + 0.30f * h5);
            shapeDrawer.line(x, y, x + MathUtils.cos(rad + spreadA) * prongLenA,
                y + MathUtils.sin(rad + spreadA) * prongLenA, 2.2f * flash + 0.6f, false, c1, c2);
            shapeDrawer.line(x, y, x + MathUtils.cos(rad - spreadB) * prongLenB,
                y + MathUtils.sin(rad - spreadB) * prongLenB, 2.2f * flash + 0.6f, false, c1, c2);
            // Forward center hypersonic lance streak
            shapeDrawer.line(x, y, x + cos * (baseLen * 1.55f), y + sin * (baseLen * 1.55f),
                2.5f * flash + 0.8f, false, c1, c2);
        } else {
            // BASIC: crisp 3-petal directional starburst + sharp side compensator vents
            drawFlamePetal(x, y, rad + tilt, baseLen * (0.98f + 0.16f * h4), coneHalfW * 0.62f, vfx.color, flash * 0.98f);
            drawFlamePetal(x, y, rad + MathUtils.lerp(0.58f, 0.88f, h2), baseLen * (0.50f + 0.18f * h5), coneHalfW * 0.34f, vfx.color, flash * 0.84f);
            drawFlamePetal(x, y, rad - MathUtils.lerp(0.58f, 0.88f, h3), baseLen * (0.50f + 0.18f * h6), coneHalfW * 0.34f, vfx.color, flash * 0.84f);
        }

        // 3. Sharp perpendicular cross-flare glint for crisp bloom star punch
        float flareSpan = baseLen * (wType == WeaponVisualType.SIEGE ? 0.68f : 0.50f) * (0.55f + 0.45f * flash);
        c1.set(1f, 0.98f, 0.90f, 0.88f * flash);
        c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0f);
        shapeDrawer.line(x - px * flareSpan, y - py * flareSpan, x, y, 2.1f * flash + 0.6f, false, c2, c1);
        shapeDrawer.line(x, y, x + px * flareSpan, y + py * flareSpan, 2.1f * flash + 0.6f, false, c1, c2);

        // 4. White-hot incandescent inner flame tongue + tight muzzle-exit core
        float coreLen = baseLen * 0.62f;
        float coreHalfW = coneHalfW * 0.54f;
        float cTipX = x + mCos * coreLen;
        float cTipY = y + mSin * coreLen;
        float cSh = coreLen * 0.28f;
        float cLx = x + mCos * cSh + mPx * coreHalfW;
        float cLy = y + mSin * cSh + mPy * coreHalfW;
        float cRx = x + mCos * cSh - mPx * coreHalfW;
        float cRy = y + mSin * cSh - mPy * coreHalfW;

        c1.set(1f, 1f, 0.96f, 1f * flash);
        c2.set(1f, 0.96f, 0.84f, 0f);
        shapeDrawer.filledTriangle(x, y, cLx, cLy, cTipX, cTipY, c1, c1, c2);
        shapeDrawer.filledTriangle(x, y, cRx, cRy, cTipX, cTipY, c1, c1, c2);

        c3.set(1f, 1f, 0.98f, 0.96f * flash);
        shapeDrawer.filledEllipse(x + cos * 2.5f, y + sin * 2.5f,
            Math.max(3.2f, baseLen * 0.22f), Math.max(2.4f, coneHalfW * 0.48f), rad, c3, c2);
    }

    private void drawFlamePetal(float x, float y, float angleRad, float len, float halfW, Color col, float alpha) {
        float cos = MathUtils.cos(angleRad);
        float sin = MathUtils.sin(angleRad);
        float px = -sin;
        float py = cos;
        float tipX = x + cos * len;
        float tipY = y + sin * len;
        float sh = len * 0.24f;
        float lx = x + cos * sh + px * halfW;
        float ly = y + sin * sh + py * halfW;
        float rx = x + cos * sh - px * halfW;
        float ry = y + sin * sh - py * halfW;

        c1.set(1f, 0.96f, 0.82f, alpha);
        c2.set(col.r, col.g, col.b, alpha * 0.72f);
        c3.set(col.r, col.g, col.b, 0f);
        shapeDrawer.filledTriangle(x, y, lx, ly, tipX, tipY, c1, c2, c3);
        shapeDrawer.filledTriangle(x, y, rx, ry, tipX, tipY, c1, c2, c3);
    }

    private void renderShockwaveRing(TransformComponent transform, VfxComponent vfx, float progress) {
        float ease = 1f - (1f - progress) * (1f - progress);
        float alpha = MathUtils.clamp(1f - progress, 0f, 1f);
        if (alpha <= 0.005f) return;

        float radius = vfx.size * (0.15f + 0.85f * ease);
        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.22f * alpha);
        shapeDrawer.setColor(c1);
        shapeDrawer.filledCircle(transform.x, transform.y, radius);

        c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.90f * alpha);
        shapeDrawer.setColor(c2);
        shapeDrawer.circle(transform.x, transform.y, radius, 3.5f * alpha + 1.2f);
    }

    private void renderLightningArc(TransformComponent transform, VfxComponent vfx, float progress) {
        float alpha = MathUtils.clamp(1f - progress, 0f, 1f);
        if (alpha <= 0.005f) return;

        float x0 = transform.x;
        float y0 = transform.y;
        float dx = vfx.endX - x0;
        float dy = vfx.endY - y0;
        float lenSq = dx * dx + dy * dy;
        if (lenSq <= 1e-4f) return;

        float len = (float) Math.sqrt(lenSq);
        float px = -dy / len;
        float py = dx / len;
        float maxJitter = Math.min(18f, len * 0.14f);
        float thickness = vfx.size > 0f ? vfx.size : 2.2f;

        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.85f * alpha);
        c2.set(0.95f, 0.99f, 1f, 0.95f * alpha);

        final int segments = 4;
        float prevX = x0;
        float prevY = y0;
        for (int seg = 1; seg <= segments; seg++) {
            float t = (float) seg / segments;
            float offset = (seg < segments) ? MathUtils.sin(vfx.seed + seg * 7.3f) * maxJitter : 0f;
            float nx = x0 + dx * t + px * offset;
            float ny = y0 + dy * t + py * offset;

            shapeDrawer.line(prevX, prevY, nx, ny, thickness * 2.1f * alpha, false, c1, c1);
            shapeDrawer.line(prevX, prevY, nx, ny, thickness * 0.85f * alpha, false, c2, c2);
            prevX = nx;
            prevY = ny;
        }
    }

    private void renderCryoShatter(TransformComponent transform, VfxComponent vfx, float progress) {
        float ease = 1f - (1f - progress) * (1f - progress);
        float alpha = MathUtils.clamp(1f - progress, 0f, 1f);
        if (alpha <= 0.005f) return;

        float radius = vfx.size * (0.20f + 0.80f * ease);
        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.88f * alpha);
        c2.set(0.85f, 0.98f, 1f, 0.95f * alpha);
        shapeDrawer.setColor(c1);
        shapeDrawer.circle(transform.x, transform.y, radius, 2.4f * alpha + 0.8f);

        float innerR = radius * 0.35f;
        float outerR = radius * 1.08f;
        for (int i = 0; i < 6; i++) {
            float angleDeg = transform.rotation + i * 60f;
            float cos = MathUtils.cosDeg(angleDeg);
            float sin = MathUtils.sinDeg(angleDeg);
            shapeDrawer.line(transform.x + cos * innerR, transform.y + sin * innerR,
                transform.x + cos * outerR, transform.y + sin * outerR,
                2.2f * alpha + 0.6f, false, c2, c1);
        }
    }

    private void renderEnemyDeath(TransformComponent transform, VfxComponent vfx, float progress) {
        float alpha = MathUtils.clamp(1f - progress, 0f, 1f);
        if (alpha <= 0.005f) return;

        float baseRadius = Math.max(8f, vfx.size * 0.5f);
        float ease = 1f - (1f - progress) * (1f - progress);

        float ringRadius = baseRadius * (0.65f + 1.15f * ease);
        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.85f * alpha);
        shapeDrawer.setColor(c1);
        shapeDrawer.circle(transform.x, transform.y, ringRadius, 2.6f * alpha + 0.6f);

        if (progress < 0.4f) {
            float coreScale = 1f - (progress / 0.4f);
            c2.set(1f, 0.92f, 0.92f, 0.85f * coreScale);
            shapeDrawer.setColor(c2);
            shapeDrawer.filledCircle(transform.x, transform.y, baseRadius * 0.7f * coreScale);
        }

        float innerDist = baseRadius * (0.30f + 0.95f * ease);
        float outerDist = innerDist + baseRadius * (0.55f * alpha + 0.15f);
        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.95f * alpha);
        c2.set(1f, 1f, 1f, 0.90f * alpha);
        float lineWidth = 2.0f * alpha + 0.5f;
        for (int i = 0; i < 6; i++) {
            float angleDeg = vfx.seed + i * 60f;
            float cos = MathUtils.cosDeg(angleDeg);
            float sin = MathUtils.sinDeg(angleDeg);
            shapeDrawer.line(transform.x + cos * innerDist, transform.y + sin * innerDist,
                transform.x + cos * outerDist, transform.y + sin * outerDist,
                lineWidth, false, c2, c1);
        }
    }

    private static boolean hasCustomTint(Color tint) {
        return tint != null && (tint.r < 0.98f || tint.g < 0.98f || tint.b < 0.98f);
    }

    public void renderBasicBullet(TransformComponent transform, BulletComponent bullet, Color tint, boolean emissivePass) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        float scale = MathUtils.clamp(transform.size / 8f, 0.85f, 1.65f);
        float x = transform.x;
        float y = transform.y;
        boolean customTint = hasCustomTint(tint);
        float tr = customTint ? tint.r : 1.0f;
        float tg = customTint ? tint.g : 0.78f;
        float tb = customTint ? tint.b : 0.28f;

        // 1. Subtle warm smoke ribbon in scene pass only (never bloomed)
        float maxTrailLen = 48f * scale;
        float trailLen = bullet != null
            ? Math.min(maxTrailLen, Math.max(0f, bullet.distanceTravelled))
            : maxTrailLen;
        if (!emissivePass && trailLen > 2f) {
            float smokeLen = trailLen * 0.92f;
            c1.set(0.42f, 0.40f, 0.44f, 0f);
            c2.set(0.80f, 0.74f, 0.66f, 0.26f);
            shapeDrawer.line(x - cos * smokeLen, y - sin * smokeLen,
                x - cos * (2.2f * scale), y - sin * (2.2f * scale), 3.0f * scale, false, c1, c2);
        }

        // 2. Tapered luminous amber/gold plasma-heat streak
        if (trailLen > 1.5f) {
            float tailBackX = x - cos * (trailLen + 1.5f * scale);
            float tailBackY = y - sin * (trailLen + 1.5f * scale);
            float tailStartX = x - cos * (1.2f * scale);
            float tailStartY = y - sin * (1.2f * scale);

            c1.set(tr, tg * 0.75f, tb * 0.45f, 0f);
            c2.set(tr, tg, tb, emissivePass ? 0.78f : 0.65f);
            shapeDrawer.line(tailBackX, tailBackY, tailStartX, tailStartY, 3.8f * scale, false, c1, c2);

            float hotLen = trailLen * 0.60f;
            c1.set(tr, tg, tb, 0f);
            c2.set(1f, 0.97f, 0.85f, 0.96f);
            shapeDrawer.line(x - cos * hotLen, y - sin * hotLen, tailStartX, tailStartY,
                1.7f * scale, false, c1, c2);
        }

        // 3. Soft nose halo
        c1.set(tr, tg, tb, emissivePass ? 0.65f : 0.42f);
        c2.set(tr, tg * 0.8f, tb * 0.4f, 0f);
        shapeDrawer.filledEllipse(x + cos * 1.4f * scale, y + sin * 1.4f * scale,
            7.2f * scale, 3.8f * scale, rad, c1, c2);

        // 4. Elongated glowing diamond sheath + blazing white-gold needle core
        float noseDist = 6.5f * scale;
        float tailDist = 4.6f * scale;
        float halfW = 1.9f * scale;

        float nx = x + cos * noseDist;
        float ny = y + sin * noseDist;
        float tx = x - cos * tailDist;
        float ty = y - sin * tailDist;
        float lx = x + px * halfW;
        float ly = y + py * halfW;
        float rx = x - px * halfW;
        float ry = y - py * halfW;

        c1.set(1f, 0.98f, 0.90f, 1f);
        c2.set(tr, tg, tb, 0.95f);
        shapeDrawer.filledTriangle(nx, ny, lx, ly, tx, ty, c1, c2, c2);
        shapeDrawer.filledTriangle(nx, ny, rx, ry, tx, ty, c1, c2, c2);

        float cNose = 5.4f * scale;
        float cTail = 2.6f * scale;
        float cHalfW = 0.95f * scale;
        c3.set(1f, 1f, 0.96f, 1f);
        shapeDrawer.filledTriangle(x + cos * cNose, y + sin * cNose,
            x + px * cHalfW, y + py * cHalfW, x - cos * cTail, y - sin * cTail, c3, c3, c1);
        shapeDrawer.filledTriangle(x + cos * cNose, y + sin * cNose,
            x - px * cHalfW, y - py * cHalfW, x - cos * cTail, y - sin * cTail, c3, c3, c1);
    }

    public void renderShotgunPellet(TransformComponent transform, BulletComponent bullet, Color tint, boolean emissivePass) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        float scale = MathUtils.clamp(transform.size / 8f, 0.85f, 1.55f);
        float x = transform.x;
        float y = transform.y;
        boolean customTint = hasCustomTint(tint);
        float tr = customTint ? tint.r : 1.0f;
        float tg = customTint ? tint.g : 0.56f;
        float tb = customTint ? tint.b : 0.16f;

        // Wide blazing ember tail
        float maxTail = 28f * scale;
        float tailLen = bullet != null
            ? Math.min(maxTail, Math.max(0f, bullet.distanceTravelled))
            : maxTail;
        if (tailLen > 1.5f) {
            float tx = x - cos * tailLen;
            float ty = y - sin * tailLen;
            c1.set(tr * 0.92f, tg * 0.45f, tb * 0.25f, 0f);
            c2.set(tr, tg, tb, emissivePass ? 0.82f : 0.72f);
            shapeDrawer.line(tx, ty, x, y, 4.4f * scale, false, c1, c2);

            float hotLen = tailLen * 0.55f;
            c1.set(1f, 0.78f, 0.28f, 0f);
            c2.set(1f, 0.96f, 0.75f, 0.95f);
            shapeDrawer.line(x - cos * hotLen, y - sin * hotLen, x, y, 1.8f * scale, false, c1, c2);
        }

        // Fiery outer flare halo
        c1.set(tr, tg * 0.9f, tb, emissivePass ? 0.75f : 0.48f);
        c2.set(tr, tg * 0.5f, tb * 0.2f, 0f);
        shapeDrawer.filledEllipse(x, y, 6.2f * scale, 4.2f * scale, rad, c1, c2);

        // Compact superheated flak core
        float noseDist = 5.0f * scale;
        float backDist = 3.2f * scale;
        float halfW = 2.15f * scale;
        c1.set(1f, 0.94f, 0.72f, 1f);
        c2.set(tr, tg, tb, 0.95f);
        shapeDrawer.filledTriangle(x + cos * noseDist, y + sin * noseDist,
            x + px * halfW, y + py * halfW, x - cos * backDist, y - sin * backDist, c1, c2, c2);
        shapeDrawer.filledTriangle(x + cos * noseDist, y + sin * noseDist,
            x - px * halfW, y - py * halfW, x - cos * backDist, y - sin * backDist, c1, c2, c2);

        c3.set(1f, 1f, 0.96f, 1f);
        shapeDrawer.setColor(c3);
        shapeDrawer.filledCircle(x + cos * 1.2f * scale, y + sin * 1.2f * scale, 1.45f * scale);
    }

    public void renderMinigunTracer(TransformComponent transform, BulletComponent bullet, Color tint, boolean emissivePass) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        float scale = MathUtils.clamp(transform.size / 8f, 0.85f, 1.50f);
        float x = transform.x;
        float y = transform.y;
        boolean customTint = hasCustomTint(tint);
        boolean crimson = !customTint && bullet != null && ((bullet.visualSeed & 0x7fffffff) % 3 == 0);
        float tr = customTint ? tint.r : 1.0f;
        float tg = customTint ? tint.g : (crimson ? 0.34f : 0.78f);
        float tb = customTint ? tint.b : (crimson ? 0.16f : 0.25f);

        // Long razor-sharp high-velocity tracer streak
        float maxLen = 68f * scale;
        float trailLen = bullet != null
            ? Math.min(maxLen, Math.max(0f, bullet.distanceTravelled))
            : maxLen;
        if (trailLen > 2f) {
            float tx = x - cos * trailLen;
            float ty = y - sin * trailLen;
            c1.set(tr, tg * 0.55f, tb * 0.3f, 0f);
            c2.set(tr, tg, tb, emissivePass ? 0.88f : 0.72f);
            shapeDrawer.line(tx, ty, x, y, 3.6f * scale, false, c1, c2);

            float hotLen = trailLen * 0.68f;
            c1.set(tr, tg, tb, 0f);
            c2.set(1f, 0.96f, 0.84f, 0.98f);
            shapeDrawer.line(x - cos * hotLen, y - sin * hotLen, x, y, 1.5f * scale, false, c1, c2);
        }

        // Intense pinpoint nose halo
        c1.set(tr, tg, tb, emissivePass ? 0.72f : 0.44f);
        c2.set(tr, tg * 0.6f, tb * 0.2f, 0f);
        shapeDrawer.filledEllipse(x + cos * 1.5f * scale, y + sin * 1.5f * scale,
            6.5f * scale, 2.8f * scale, rad, c1, c2);

        // Sleek needle projectile tip
        float noseDist = 7.4f * scale;
        float tailDist = 5.0f * scale;
        float halfW = 1.35f * scale;
        c1.set(1f, 1f, 0.96f, 1f);
        c2.set(tr, tg, tb, 0.96f);
        shapeDrawer.filledTriangle(x + cos * noseDist, y + sin * noseDist,
            x + px * halfW, y + py * halfW, x - cos * tailDist, y - sin * tailDist, c1, c2, c2);
        shapeDrawer.filledTriangle(x + cos * noseDist, y + sin * noseDist,
            x - px * halfW, y - py * halfW, x - cos * tailDist, y - sin * tailDist, c1, c2, c2);
    }

    public void renderRailgunSlug(TransformComponent transform, BulletComponent bullet, int rawTier, boolean emissivePass) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        int tier = Math.max(1, rawTier);

        // 1. Long intense ionized cyan plasma wake trailing behind the slug
        float maxWakeLen = 145f + tier * 32f;
        float wakeLen = bullet != null
            ? Math.min(maxWakeLen, Math.max(0f, bullet.distanceTravelled - 12f))
            : maxWakeLen;
        if (wakeLen > 2f) {
            float tailX = transform.x - cos * wakeLen;
            float tailY = transform.y - sin * wakeLen;
            float outerW = (emissivePass ? 7.8f : 6.2f) + tier * 1.6f;
            float innerW = 2.4f + tier * 0.5f;

            c1.set(0.08f, 0.65f, 1f, 0f);
            c2.set(0.22f, 0.88f, 1f, emissivePass ? 0.82f : 0.66f);
            shapeDrawer.line(tailX, tailY, transform.x, transform.y, outerW, false, c1, c2);

            c1.set(0.75f, 0.98f, 1f, 0f);
            c2.set(1f, 1f, 1f, 0.98f);
            shapeDrawer.line(tailX, tailY, transform.x, transform.y, innerW, false, c1, c2);
        }

        // 2. Glowing Mach bow-shock cone flaring from the hypersonic nose tip
        float noseDist = 11f + tier * 1.8f;
        float tailDist = 20f + tier * 3.4f;
        float shoulderDist = 2.5f;
        float outerHalfW = 4.2f + tier * 0.8f;

        float nx = transform.x + cos * noseDist;
        float ny = transform.y + sin * noseDist;
        float tx = transform.x - cos * tailDist;
        float ty = transform.y - sin * tailDist;
        float lx = transform.x + cos * shoulderDist + px * outerHalfW;
        float ly = transform.y + sin * shoulderDist + py * outerHalfW;
        float rx = transform.x + cos * shoulderDist - px * outerHalfW;
        float ry = transform.y + sin * shoulderDist - py * outerHalfW;

        float shockLen = 22f + tier * 4.2f;
        float shockBack = shockLen * 0.90f;
        float shockSide = shockLen * 0.44f;
        c1.set(0.88f, 1f, 1f, emissivePass ? 0.92f : 0.82f);
        c2.set(0.15f, 0.80f, 1f, 0f);
        shapeDrawer.line(nx, ny, nx - cos * shockBack + px * shockSide, ny - sin * shockBack + py * shockSide,
            2.3f, false, c1, c2);
        shapeDrawer.line(nx, ny, nx - cos * shockBack - px * shockSide, ny - sin * shockBack - py * shockSide,
            2.3f, false, c1, c2);

        // 3. Superheated plasma sheath + incandescent tungsten-white core
        c1.set(0.45f, 0.95f, 1f, 0.95f);
        c2.set(0.14f, 0.72f, 1f, 0.72f);
        c3.set(0.05f, 0.42f, 1f, 0.18f);
        shapeDrawer.filledTriangle(nx, ny, lx, ly, tx, ty, c1, c2, c3);
        shapeDrawer.filledTriangle(nx, ny, rx, ry, tx, ty, c1, c2, c3);

        float coreHalfW = outerHalfW * 0.52f;
        float cnx = transform.x + cos * (noseDist * 0.92f);
        float cny = transform.y + sin * (noseDist * 0.92f);
        float ctx = transform.x - cos * (tailDist * 0.70f);
        float cty = transform.y - sin * (tailDist * 0.70f);
        float clx = transform.x + cos * shoulderDist + px * coreHalfW;
        float cly = transform.y + sin * shoulderDist + py * coreHalfW;
        float crx = transform.x + cos * shoulderDist - px * coreHalfW;
        float cry = transform.y + sin * shoulderDist - py * coreHalfW;

        c1.set(1f, 1f, 1f, 1f);
        c2.set(0.78f, 0.97f, 1f, 0.92f);
        shapeDrawer.filledTriangle(cnx, cny, clx, cly, ctx, cty, c1, c1, c2);
        shapeDrawer.filledTriangle(cnx, cny, crx, cry, ctx, cty, c1, c1, c2);
    }

    public void renderRailgunBarrel(TransformComponent transform, int tier) {
        float cos = MathUtils.cosDeg(transform.rotation);
        float sin = MathUtils.sinDeg(transform.rotation);
        float px = -sin;
        float py = cos;

        float startDist = transform.size * 0.45f;
        float endDist = transform.size * 1.05f;
        float railOffset = 2.6f;

        float sx = transform.x + cos * startDist;
        float sy = transform.y + sin * startDist;
        float ex = transform.x + cos * endDist;
        float ey = transform.y + sin * endDist;

        float glowAlpha = Math.min(0.85f, 0.45f + tier * 0.12f);
        c1.set(0.25f, 0.85f, 1f, glowAlpha * 0.4f);
        c2.set(0.65f, 0.96f, 1f, glowAlpha);
        shapeDrawer.line(sx, sy, ex, ey, 2.4f, false, c1, c2);

        c1.set(0.85f, 0.94f, 1f, 1f);
        c2.set(Color.WHITE);
        shapeDrawer.line(sx + px * railOffset, sy + py * railOffset, ex + px * railOffset, ey + py * railOffset,
            1.8f, false, c1, c2);
        shapeDrawer.line(sx - px * railOffset, sy - py * railOffset, ex - px * railOffset, ey - py * railOffset,
            1.8f, false, c1, c2);
    }

    public void renderBulletTrail(TrailSegmentComponent seg, LifeTimeComponent life, boolean emissivePass) {
        if (seg == null) return;

        float alpha = (life != null && life.maxTime > 0f)
            ? MathUtils.clamp(life.timer / life.maxTime, 0f, 1f)
            : 1f;
        boolean enhanced = seg.slowPercent > 0f;

        float outerWidth = seg.radius * (enhanced ? 1.65f : 1.50f) * (0.45f + 0.55f * alpha);
        float innerWidth = seg.radius * 0.62f * (0.35f + 0.65f * alpha);

        c1.set(1f, 0.34f, 0.06f, (emissivePass ? 0.70f : 0.55f) * alpha);
        shapeDrawer.line(seg.x1, seg.y1, seg.x2, seg.y2, outerWidth, false, c1, c1);

        if (enhanced) {
            c2.set(1f, 0.95f, 0.58f, 0.95f * alpha);
        } else {
            c2.set(1f, 0.85f, 0.28f, 0.90f * alpha);
        }
        shapeDrawer.line(seg.x1, seg.y1, seg.x2, seg.y2, innerWidth, false, c2, c2);
    }

    public void renderSoulDart(TransformComponent transform, boolean emissivePass) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        float tailLen = emissivePass ? 24f : 20f;
        c1.set(0.75f, 0.25f, 1f, 0f);
        c2.set(0.92f, 0.38f, 1f, emissivePass ? 0.85f : 0.70f);
        shapeDrawer.line(transform.x - cos * tailLen, transform.y - sin * tailLen,
            transform.x, transform.y, emissivePass ? 5.6f : 4.5f, false, c1, c2);

        float noseX = transform.x + cos * 8.5f;
        float noseY = transform.y + sin * 8.5f;
        float backX = transform.x - cos * 5.2f;
        float backY = transform.y - sin * 5.2f;
        float lx = transform.x + px * 4.2f;
        float ly = transform.y + py * 4.2f;
        float rx = transform.x - px * 4.2f;
        float ry = transform.y - py * 4.2f;

        c1.set(0.92f, 0.38f, 1f, 0.95f);
        c2.set(0.68f, 0.16f, 0.98f, 0.78f);
        shapeDrawer.filledTriangle(noseX, noseY, lx, ly, backX, backY, c1, c1, c2);
        shapeDrawer.filledTriangle(noseX, noseY, rx, ry, backX, backY, c1, c1, c2);

        float cNoseX = transform.x + cos * 5.8f;
        float cNoseY = transform.y + sin * 5.8f;
        float cBackX = transform.x - cos * 3f;
        float cBackY = transform.y - sin * 3f;
        float clx = transform.x + px * 2.1f;
        float cly = transform.y + py * 2.1f;
        float crx = transform.x - px * 2.1f;
        float cry = transform.y - py * 2.1f;

        c3.set(1f, 0.94f, 1f, 1f);
        shapeDrawer.filledTriangle(cNoseX, cNoseY, clx, cly, cBackX, cBackY, c3, c3, c1);
        shapeDrawer.filledTriangle(cNoseX, cNoseY, crx, cry, cBackX, cBackY, c3, c3, c1);
    }

    public void renderAssassinsMark(TransformComponent transform, float stateTime) {
        float pulse = 1f + 0.10f * MathUtils.sin(stateTime * 6f);
        float radius = (transform.size * 0.5f + 5f) * pulse;
        float tickIn = radius - 3f;
        float tickOut = radius + 4.5f;

        c1.set(1f, 0.18f, 0.22f, 0.92f);
        shapeDrawer.setColor(c1);
        shapeDrawer.circle(transform.x, transform.y, radius, 2f);
        shapeDrawer.line(transform.x - tickOut, transform.y, transform.x - tickIn, transform.y, 2f);
        shapeDrawer.line(transform.x + tickIn, transform.y, transform.x + tickOut, transform.y, 2f);
        shapeDrawer.line(transform.x, transform.y - tickOut, transform.x, transform.y - tickIn, 2f);
        shapeDrawer.line(transform.x, transform.y + tickIn, transform.x, transform.y + tickOut, 2f);
    }

    public void renderCannonShell(TransformComponent transform, BulletComponent bullet, int rawTier, boolean emissivePass) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;
        int tier = Math.max(1, rawTier);
        float radius = MathUtils.clamp(transform.size * 0.38f, 3.8f, 7.6f);

        // 1. Thick dark-warm gunsmoke contrail behind the shell (scene pass only)
        if (!emissivePass) {
            float maxSmokeLen = 62f + tier * 10f;
            float smokeLen = bullet != null
                ? Math.min(maxSmokeLen, Math.max(0f, bullet.distanceTravelled))
                : maxSmokeLen;
            if (smokeLen > 2f) {
                float stx = transform.x - cos * smokeLen;
                float sty = transform.y - sin * smokeLen;
                c1.set(0.32f, 0.31f, 0.34f, 0f);
                c2.set(0.70f, 0.64f, 0.58f, 0.48f);
                shapeDrawer.line(stx, sty, transform.x, transform.y, radius * 1.48f, false, c1, c2);
            }
        }

        // 2. Roaring fiery thruster jet (scene + bloom)
        float maxWakeLen = 38f + tier * 7f;
        float wakeLen = bullet != null
            ? Math.min(maxWakeLen, Math.max(0f, bullet.distanceTravelled))
            : maxWakeLen;
        if (wakeLen > 2f) {
            float tailX = transform.x - cos * wakeLen;
            float tailY = transform.y - sin * wakeLen;
            c1.set(0.95f, 0.32f, 0.04f, 0f);
            c2.set(1f, 0.56f, 0.12f, emissivePass ? 0.90f : 0.80f);
            shapeDrawer.line(tailX, tailY, transform.x, transform.y, radius * (emissivePass ? 1.25f : 1.0f), false, c1, c2);

            c1.set(1f, 0.84f, 0.35f, 0f);
            c2.set(1f, 0.96f, 0.72f, 0.96f);
            shapeDrawer.line(tailX, tailY, transform.x, transform.y, radius * 0.46f, false, c1, c2);
        }

        // 3. Dark-bronze artillery shell body (scene pass only)
        if (!emissivePass) {
            float noseDist = radius * 1.65f;
            float tailDist = radius * 1.25f;
            float halfW = radius * 0.72f;
            float nx = transform.x + cos * noseDist;
            float ny = transform.y + sin * noseDist;
            float tx = transform.x - cos * tailDist;
            float ty = transform.y - sin * tailDist;
            float lx = transform.x + px * halfW;
            float ly = transform.y + py * halfW;
            float rx = transform.x - px * halfW;
            float ry = transform.y - py * halfW;

            c1.set(0.30f, 0.19f, 0.12f, 1f);
            c2.set(0.90f, 0.52f, 0.18f, 1f);
            shapeDrawer.filledTriangle(nx, ny, lx, ly, tx, ty, c2, c1, c1);
            shapeDrawer.filledTriangle(nx, ny, rx, ry, tx, ty, c2, c1, c1);

            shapeDrawer.setColor(c1);
            shapeDrawer.filledCircle(transform.x - cos * radius * 0.25f, transform.y - sin * radius * 0.25f, radius * 0.62f);
        }

        // 4. Molten warhead band + incandescent nose tip (scene + bloom)
        c1.set(1f, 0.58f, 0.14f, emissivePass ? 0.85f : 0.72f);
        c2.set(1f, 0.36f, 0.05f, 0f);
        shapeDrawer.filledEllipse(transform.x + cos * radius * 0.45f, transform.y + sin * radius * 0.45f,
            radius * 1.35f, radius * 1.0f, rad, c1, c2);

        float bandX = transform.x + cos * radius * 0.20f;
        float bandY = transform.y + sin * radius * 0.20f;
        c3.set(1f, 0.74f, 0.22f, 0.95f);
        shapeDrawer.line(bandX - px * radius * 0.62f, bandY - py * radius * 0.62f,
            bandX + px * radius * 0.62f, bandY + py * radius * 0.62f,
            Math.max(1.8f, radius * 0.34f), false, c3, c3);

        c3.set(1f, 0.94f, 0.68f, 1f);
        shapeDrawer.setColor(c3);
        shapeDrawer.filledCircle(transform.x + cos * radius * 0.72f, transform.y + sin * radius * 0.72f, radius * 0.46f);
    }

    /**
     * Renders bloomed archetype-specific barrel overlays anchored at the player's muzzle tip
     * so all 5 weapon archetypes read clearly on the single player sprite.
     */
    public void renderWeaponArchetypeOverlay(float mx, float my, float aimDeg, WeaponVisualType type,
                                             float barrelHeat, float stateTime, boolean siegeDeployed,
                                             float cursorDist, boolean emissivePass) {
        renderWeaponArchetypeOverlay(mx, my, aimDeg, type, barrelHeat, stateTime, siegeDeployed,
            cursorDist, false, 0f, emissivePass);
    }

    public void renderWeaponArchetypeOverlay(float mx, float my, float aimDeg, WeaponVisualType type,
                                             float barrelHeat, float stateTime, boolean siegeDeployed,
                                             float cursorDist, boolean isCharging, float chargeProgress,
                                             boolean emissivePass) {
        WeaponVisualType wType = type != null ? type : WeaponVisualType.BASIC;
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
    public void renderArchetypeDiegeticHud(float px, float dispY, WeaponComponent wpn,
                                           WeaponStateComponent ws, float stateTime) {
        if (wpn == null || ws == null) return;

        // Wall of Lead: 6-shell curved pip bar beneath player
        if (wpn.maxAmmo > 0 && ws.ammoInitialized) {
            int maxAmmo = wpn.maxAmmo;
            int loaded = MathUtils.clamp(ws.currentAmmo, 0, maxAmmo);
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
    public void renderSeekerArmingRing(float px, float py, float armingDist, float stateTime) {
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
    public void renderMissileArmingIndicator(TransformComponent transform, BulletComponent bullet,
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

    public void renderCannonBarrel(TransformComponent transform, int tier) {
        float cos = MathUtils.cosDeg(transform.rotation);
        float sin = MathUtils.sinDeg(transform.rotation);
        float startDist = transform.size * 0.35f;
        float endDist = transform.size * 0.98f;
        float sx = transform.x + cos * startDist;
        float sy = transform.y + sin * startDist;
        float ex = transform.x + cos * endDist;
        float ey = transform.y + sin * endDist;

        c1.set(0.26f, 0.28f, 0.32f, 1f);
        c2.set(0.45f, 0.46f, 0.50f, 1f);
        shapeDrawer.line(sx, sy, ex, ey, 7.2f + tier * 0.6f, false, c1, c2);

        c1.set(0.95f, 0.45f, 0.10f, 0.70f);
        c2.set(1f, 0.85f, 0.35f, 0.95f);
        shapeDrawer.line(sx, sy, ex, ey, 3.2f, false, c1, c2);
    }

    public void renderSiegeAnchor(TransformComponent transform, float stateTime, float visualSize) {
        float pulse = 1f + 0.04f * MathUtils.sin(stateTime * 5f);
        float radius = visualSize * 0.85f * pulse;
        c1.set(1f, 0.75f, 0.22f, 0.72f);
        shapeDrawer.setColor(c1);
        shapeDrawer.circle(transform.x, transform.y, radius, 2.2f);

        float inner = radius * 0.78f;
        float outer = radius * 1.18f;
        for (int i = 0; i < 4; i++) {
            float deg = 45f + i * 90f;
            float cos = MathUtils.cosDeg(deg);
            float sin = MathUtils.sinDeg(deg);
            shapeDrawer.line(transform.x + cos * inner, transform.y + sin * inner,
                transform.x + cos * outer, transform.y + sin * outer, 2.6f, false, c1, c1);
        }
    }

    public void renderProximityMine(TransformComponent transform, ProximityMineComponent mine, float stateTime) {
        if (mine == null) return;
        boolean armed = mine.armTimer <= 0f;

        c1.set(1f, 0.48f, 0.14f, armed ? 0.22f : 0.10f);
        shapeDrawer.setColor(c1);
        shapeDrawer.circle(transform.x, transform.y, mine.triggerRadius, 1.4f);

        c2.set(0.24f, 0.24f, 0.28f, 1f);
        shapeDrawer.setColor(c2);
        shapeDrawer.filledCircle(transform.x, transform.y, 7f);

        c1.set(0.55f, 0.55f, 0.60f, 0.90f);
        shapeDrawer.setColor(c1);
        shapeDrawer.circle(transform.x, transform.y, 7f, 1.5f);

        float blink = armed ? (0.55f + 0.45f * MathUtils.sin(stateTime * 9f)) : 0.25f;
        c3.set(1f, armed ? 0.25f : 0.55f, 0.12f, blink);
        shapeDrawer.setColor(c3);
        shapeDrawer.filledCircle(transform.x, transform.y, 3.2f);
    }

    public void renderAblativePlates(TransformComponent transform,
                                     com.karatesan.game.ecs.components.perks.ReactiveArmorComponent reactive,
                                     float visualSize) {
        if (reactive == null || reactive.maxPlates <= 0) return;
        int maxPlates = reactive.maxPlates;
        float radius = visualSize * 0.5f + 6f;
        float slotSpanDeg = 360f / maxPlates;
        float gapDeg = maxPlates > 1 ? 18f : 24f;
        float arcDeg = slotSpanDeg - gapDeg;
        int segments = 8;

        for (int i = 0; i < maxPlates; i++) {
            float startDeg = 90f + i * slotSpanDeg + gapDeg * 0.5f;
            boolean active = i < reactive.currentPlates;
            if (active) {
                c1.set(0.45f, 0.88f, 1f, 0.90f);
                drawArcSegments(transform.x, transform.y, radius, startDeg, arcDeg, segments, 2.6f, c1);
            } else {
                c2.set(0.30f, 0.45f, 0.55f, 0.30f);
                drawArcSegments(transform.x, transform.y, radius, startDeg, arcDeg, segments, 1.8f, c2);
                if (i == reactive.currentPlates && reactive.cooldown > 0f) {
                    float progress = MathUtils.clamp(1f - (reactive.remainingCooldown / reactive.cooldown), 0f, 1f);
                    if (progress > 0.02f) {
                        c1.set(0.45f, 0.88f, 1f, 0.55f);
                        drawArcSegments(transform.x, transform.y, radius, startDeg, arcDeg * progress, segments, 2.4f, c1);
                    }
                }
            }
        }
    }

    public void renderPainEngineCharge(TransformComponent transform,
                                       com.karatesan.game.ecs.components.perks.PainEngineComponent pain,
                                       float stateTime, float visualSize) {
        if (pain == null || pain.maxCharge <= 0f || pain.storedCharge <= 0f) return;
        float ratio = MathUtils.clamp(pain.storedCharge / pain.maxCharge, 0f, 1f);
        if (ratio <= 0.01f) return;

        float radius = visualSize * 0.5f + 2.5f;
        boolean armed = pain.storedCharge >= pain.minTriggerCharge;
        if (armed) {
            float pulse = 0.72f + 0.28f * MathUtils.sin(stateTime * 10f);
            c1.set(1f, 0.45f, 0.22f, pulse);
        } else {
            c1.set(0.95f, 0.65f, 0.25f, 0.65f);
        }
        drawArcSegments(transform.x, transform.y, radius, 90f, 360f * ratio, 16, armed ? 2.4f : 1.8f, c1);
    }

    private void drawArcSegments(float cx, float cy, float radius, float startDeg, float spanDeg,
                                 int segments, float lineWidth, Color color) {
        float step = spanDeg / segments;
        float prevX = cx + MathUtils.cosDeg(startDeg) * radius;
        float prevY = cy + MathUtils.sinDeg(startDeg) * radius;
        for (int s = 1; s <= segments; s++) {
            float deg = startDeg + s * step;
            float nx = cx + MathUtils.cosDeg(deg) * radius;
            float ny = cy + MathUtils.sinDeg(deg) * radius;
            shapeDrawer.line(prevX, prevY, nx, ny, lineWidth, false, color, color);
            prevX = nx;
            prevY = ny;
        }
    }

    public void renderAnomalyZone(TransformComponent transform, AnomalyZoneComponent zone, LifeTimeComponent life,
                                  float stateTime) {
        if (zone == null || zone.radius <= 0f) return;

        float fade = (life != null && life.maxTime > 0f)
            ? MathUtils.clamp(life.timer / Math.min(0.35f, life.maxTime), 0f, 1f)
            : 1f;
        float radius = zone.radius;

        if (zone.type == AnomalyZoneComponent.AnomalyType.GRAVITY_WELL) {
            c1.set(0.42f, 0.12f, 0.78f, 0.18f * fade);
            shapeDrawer.setColor(c1);
            shapeDrawer.filledCircle(transform.x, transform.y, radius);

            c2.set(0.75f, 0.30f, 1f, 0.72f * fade);
            shapeDrawer.setColor(c2);
            shapeDrawer.circle(transform.x, transform.y, radius, 2f);

            float phase1 = (stateTime * 1.4f) % 1f;
            float phase2 = (phase1 + 0.5f) % 1f;
            float r1 = radius * (1f - phase1 * 0.78f);
            float r2 = radius * (1f - phase2 * 0.78f);
            c3.set(0.88f, 0.45f, 1f, 0.65f * fade * (1f - phase1 * 0.4f));
            shapeDrawer.setColor(c3);
            shapeDrawer.circle(transform.x, transform.y, r1, 1.8f);
            c3.set(0.88f, 0.45f, 1f, 0.65f * fade * (1f - phase2 * 0.4f));
            shapeDrawer.setColor(c3);
            shapeDrawer.circle(transform.x, transform.y, r2, 1.8f);

            c1.set(0.95f, 0.55f, 1f, 0.90f * fade);
            shapeDrawer.setColor(c1);
            shapeDrawer.filledCircle(transform.x, transform.y, 5.5f);
        } else {
            c1.set(0.16f, 0.75f, 0.95f, 0.14f * fade);
            shapeDrawer.setColor(c1);
            shapeDrawer.filledCircle(transform.x, transform.y, radius);

            c2.set(0.35f, 0.92f, 1f, 0.78f * fade);
            shapeDrawer.setColor(c2);
            shapeDrawer.circle(transform.x, transform.y, radius, 2.2f);

            float baseDeg = stateTime * 28f;
            float inner = radius * 0.30f;
            float outer = radius * 0.85f;
            c3.set(0.65f, 0.96f, 1f, 0.55f * fade);
            for (int i = 0; i < 4; i++) {
                float deg = baseDeg + i * 90f;
                float cos = MathUtils.cosDeg(deg);
                float sin = MathUtils.sinDeg(deg);
                shapeDrawer.line(transform.x + cos * inner, transform.y + sin * inner,
                    transform.x + cos * outer, transform.y + sin * outer, 1.6f, false, c3, c2);
            }
        }
    }

    public void renderQuantumMark(TransformComponent transform, float stateTime) {
        float pulse = 1f + 0.08f * MathUtils.sin(stateTime * 7f);
        float radius = (transform.size * 0.5f + 5.5f) * pulse;
        float baseDeg = stateTime * 90f;

        c1.set(0.92f, 0.30f, 1f, 0.92f);
        shapeDrawer.setColor(c1);
        float prevX = transform.x + MathUtils.cosDeg(baseDeg) * radius;
        float prevY = transform.y + MathUtils.sinDeg(baseDeg) * radius;
        for (int i = 1; i <= 4; i++) {
            float deg = baseDeg + i * 90f;
            float nx = transform.x + MathUtils.cosDeg(deg) * radius;
            float ny = transform.y + MathUtils.sinDeg(deg) * radius;
            shapeDrawer.line(prevX, prevY, nx, ny, 2f);
            prevX = nx;
            prevY = ny;
        }
    }

    private void renderOmegaLanceBeam(TransformComponent transform, VfxComponent vfx, float progress) {
        float alpha = MathUtils.clamp(1f - progress, 0f, 1f);
        if (alpha <= 0.005f) return;

        float radius = vfx.size > 0f ? vfx.size : 65f;
        float ease = 1f - (1f - progress) * (1f - progress);
        float blastR = radius * (0.25f + 0.75f * ease);
        float topY = transform.y + 700f;

        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.36f * alpha);
        c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.85f * alpha);
        shapeDrawer.line(transform.x, topY, transform.x, transform.y, (16f + vfx.tier * 3f) * alpha + 3f, false, c1, c2);

        c3.set(0.98f, 0.95f, 0.88f, 0.94f * alpha);
        shapeDrawer.line(transform.x, topY, transform.x, transform.y, (5f + vfx.tier * 1.2f) * alpha + 1.5f, false, c3, c3);

        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.18f * alpha);
        shapeDrawer.setColor(c1);
        shapeDrawer.filledCircle(transform.x, transform.y, blastR);

        shapeDrawer.setColor(c2);
        shapeDrawer.circle(transform.x, transform.y, blastR, 3.2f * alpha + 1f);

        shapeDrawer.setColor(c3);
        shapeDrawer.filledCircle(transform.x, transform.y, (9f + vfx.tier * 2f) * alpha + 2f);
    }

    /**
     * Renders ground-plane Omega Protocol effects (orbital track & turret contact shadows,
     * champagne-gold Lance targeting ring, overhauled multi-layer Reactor containment field,
     * and faded-pastel cooldown recharge arc).
     */
    public void renderOmegaGroundEffect(TransformComponent transform, OmegaProtocolComponent omega, float stateTime,
                                        float visualSize, boolean emissivePass) {
        if (omega == null) return;

        float cx = transform.x;
        float cy = transform.y;

        if (omega.active) {
            switch (omega.currentMode) {
                case PRISM -> {
                    if (omega.prismCount <= 0) return;
                    float orbitR = OmegaProtocolComponent.PRISM_ORBIT_RADIUS;
                    float baseDeg = omega.orbitAngle * MathUtils.radiansToDegrees;
                    if (!emissivePass) {
                        // Delicate segmented pastel seafoam orbital track ring
                        c1.set(0.54f, 0.84f, 0.86f, 0.22f);
                        for (int i = 0; i < 6; i++) {
                            drawArcSegments(cx, cy, orbitR, baseDeg + i * 60f, 36f, 6, 1.4f, c1);
                        }
                        // Soft dark ground contact shadow directly beneath each hovering turret
                        c2.set(0.10f, 0.12f, 0.16f, 0.28f);
                        shapeDrawer.setColor(c2);
                        for (int p = 0; p < omega.prismCount; p++) {
                            float ang = omega.prismAngle(p);
                            float px = cx + MathUtils.cos(ang) * orbitR;
                            float py = cy + MathUtils.sin(ang) * orbitR;
                            shapeDrawer.filledEllipse(px, py, 7.5f, 5.5f, 0f, c2, c2);
                        }
                    } else {
                        // Very subtle seafoam orbital shimmer + ground reflection dot under turrets
                        c1.set(0.54f, 0.84f, 0.86f, 0.14f);
                        for (int i = 0; i < 6; i++) {
                            drawArcSegments(cx, cy, orbitR, baseDeg + i * 60f, 36f, 6, 1.6f, c1);
                        }
                        c2.set(0.58f, 0.88f, 0.90f, 0.22f);
                        c3.set(0.54f, 0.84f, 0.86f, 0f);
                        for (int p = 0; p < omega.prismCount; p++) {
                            float ang = omega.prismAngle(p);
                            float px = cx + MathUtils.cos(ang) * orbitR;
                            float py = cy + MathUtils.sin(ang) * orbitR;
                            shapeDrawer.filledEllipse(px, py, 6.5f, 4.8f, 0f, c2, c3);
                        }
                    }
                }
                case LANCE -> {
                    float radius = visualSize * 0.92f;
                    c1.set(0.92f, 0.81f, 0.56f, emissivePass ? 0.42f : 0.62f);
                    shapeDrawer.setColor(c1);
                    shapeDrawer.circle(cx, cy, radius, emissivePass ? 2.2f : 2.0f);

                    float baseDeg = stateTime * 110f;
                    float inner = radius * 0.80f;
                    float outer = radius * 1.20f;
                    c2.set(0.98f, 0.95f, 0.88f, emissivePass ? 0.78f : 0.88f);
                    for (int i = 0; i < 3; i++) {
                        float deg = baseDeg + i * 120f;
                        float tx = MathUtils.cosDeg(deg);
                        float ty = MathUtils.sinDeg(deg);
                        shapeDrawer.line(cx + tx * inner, cy + ty * inner,
                            cx + tx * outer, cy + ty * outer, 2.4f, false, c1, c2);
                    }
                }
                case REACTOR -> renderOmegaReactorGround(cx, cy, omega, stateTime, visualSize, emissivePass);
            }
        } else {
            float frac = omega.cooldownDuration > 0f
                ? MathUtils.clamp(1f - omega.stateTimer / omega.cooldownDuration, 0f, 1f)
                : 1f;
            if (frac <= 0.01f) return;

            switch (omega.currentMode) {
                case PRISM -> c1.set(0.54f, 0.84f, 0.86f, emissivePass ? 0.42f : 0.78f);
                case LANCE -> c1.set(0.92f, 0.81f, 0.56f, emissivePass ? 0.42f : 0.78f);
                case REACTOR -> c1.set(0.88f, 0.54f, 0.46f, emissivePass ? 0.42f : 0.78f);
            }
            float radius = visualSize * 0.72f;
            if (!emissivePass) {
                c2.set(c1.r, c1.g, c1.b, 0.18f);
                shapeDrawer.setColor(c2);
                shapeDrawer.circle(cx, cy, radius, 1.5f);
            }
            float spanDeg = 360f * frac;
            drawArcSegments(cx, cy, radius, 90f - spanDeg, spanDeg, 16, emissivePass ? 2.6f : 2.2f, c1);

            // Pale ivory leading progress tip dot
            float tipDeg = 90f - spanDeg;
            float tipX = cx + MathUtils.cosDeg(tipDeg) * radius;
            float tipY = cy + MathUtils.sinDeg(tipDeg) * radius;
            c3.set(0.98f, 0.95f, 0.88f, emissivePass ? 0.90f : 0.92f);
            shapeDrawer.setColor(c3);
            shapeDrawer.filledCircle(tipX, tipY, emissivePass ? 2.8f : 2.1f);
        }
    }

    /**
     * Multi-layered thermal containment field for Omega Protocol REACTOR mode in faded
     * coral-terracotta, dusty apricot, and muted rose-plum with Cooling Nova buildup telegraph.
     */
    private void renderOmegaReactorGround(float cx, float cy, OmegaProtocolComponent omega,
                                          float stateTime, float visualSize, boolean emissivePass) {
        float r = omega.reactorRadius;
        if (r <= 0f) return;

        float buildup = 0f;
        if (omega.activeDuration > 0f) {
            float remainFrac = MathUtils.clamp(omega.stateTimer / omega.activeDuration, 0f, 1f);
            if (remainFrac < 0.30f) {
                buildup = 1f - remainFrac / 0.30f;
            }
        }
        float pulse = 0.88f + 0.12f * MathUtils.sin(stateTime * (7.5f + buildup * 8f));

        // Layer 1: Soft radial heat-gradient field (scene pass only — no flat opaque fill)
        if (!emissivePass) {
            c1.set(0.88f, 0.54f, 0.46f, (0.14f + 0.08f * buildup) * pulse);
            c2.set(0.76f, 0.42f, 0.40f, 0.03f);
            shapeDrawer.filledEllipse(cx, cy, r, r, 0f, c1, c2);

            // Faint continuous muted rose-plum outer rim
            c3.set(0.66f, 0.38f, 0.38f, 0.36f);
            shapeDrawer.setColor(c3);
            shapeDrawer.circle(cx, cy, r, 1.4f);
        }

        // Layer 2: 6 clockwise-rotating segmented containment arcs + glowing nodal pips in gaps
        float outerRotDeg = stateTime * (22f + buildup * 36f);
        c1.set(0.88f, 0.54f, 0.46f, emissivePass ? 0.55f : 0.78f);
        for (int i = 0; i < 6; i++) {
            float segStart = outerRotDeg + i * 60f;
            drawArcSegments(cx, cy, r, segStart, 42f, 7, 2.4f, c1);

            // Midpoint of the 18-degree gap between segments
            float pipDeg = segStart + 51f;
            float px = cx + MathUtils.cosDeg(pipDeg) * r;
            float py = cy + MathUtils.sinDeg(pipDeg) * r;
            c2.set(0.92f, 0.68f, 0.48f, emissivePass ? 0.75f : 0.52f);
            c3.set(0.92f, 0.68f, 0.48f, 0f);
            shapeDrawer.filledEllipse(px, py, 5.2f, 5.2f, 0f, c2, c3);
            c2.set(0.98f, 0.89f, 0.80f, 0.94f);
            shapeDrawer.setColor(c2);
            shapeDrawer.filledCircle(px, py, 1.9f);
        }

        // Layer 3: Counter-rotating inner gyro-ring + radial heat-sink fins
        float innerRingR = r * (0.56f - 0.06f * buildup);
        float gyroDeg = -stateTime * (34f + buildup * 50f);
        c1.set(0.92f, 0.68f, 0.48f, emissivePass ? 0.42f : 0.52f);
        float collarIn = visualSize * 0.58f;
        float collarOut = visualSize * 0.72f;
        for (int i = 0; i < 6; i++) {
            float segStart = gyroDeg + i * 60f;
            drawArcSegments(cx, cy, innerRingR, segStart, 30f, 5, 1.6f, c1);

            float finDeg = segStart + 15f;
            float fCos = MathUtils.cosDeg(finDeg);
            float fSin = MathUtils.sinDeg(finDeg);
            shapeDrawer.line(cx + fCos * innerRingR * 0.88f, cy + fSin * innerRingR * 0.88f,
                cx + fCos * innerRingR * 1.12f, cy + fSin * innerRingR * 1.12f, 1.8f, false, c1, c1);
            // Subtle inward collar ticks around player
            shapeDrawer.line(cx + fCos * collarIn, cy + fSin * collarIn,
                cx + fCos * collarOut, cy + fSin * collarOut, 1.4f, false, c1, c1);
        }

        // Layer 4: Dual staggered eased thermal waves
        for (int w = 0; w < 2; w++) {
            float phase = (stateTime * (1.15f + 0.45f * buildup) + w * 0.5f) % 1f;
            float ease = 1f - (1f - phase) * (1f - phase);
            float waveR = r * (0.16f + 0.82f * ease);
            float inv = 1f - phase;
            float waveAlpha = (emissivePass ? 0.48f : 0.55f) * inv * inv;
            if (waveAlpha > 0.01f) {
                c1.set(0.94f, 0.72f, 0.52f, waveAlpha);
                shapeDrawer.setColor(c1);
                shapeDrawer.circle(cx, cy, waveR, 1.9f);
            }
        }

        // Layer 5: 8 deterministic orbiting heat embers spiraling outward
        for (int i = 0; i < 8; i++) {
            float p = (stateTime * (0.45f + 0.06f * i) + i * 0.137f) % 1f;
            float eAlpha = MathUtils.sin(p * MathUtils.PI) * (emissivePass ? 0.78f : 0.68f);
            if (eAlpha <= 0.01f) continue;
            float er = r * (0.22f + 0.70f * p);
            float ang = i * 0.785398f + stateTime * (0.9f + (i % 3) * 0.35f);
            float ex = cx + MathUtils.cos(ang) * er;
            float ey = cy + MathUtils.sin(ang) * er;
            float tanX = -MathUtils.sin(ang);
            float tanY = MathUtils.cos(ang);
            float tail = 5.5f + 3.5f * (1f - p);
            c1.set(0.88f, 0.54f, 0.46f, 0f);
            c2.set(0.94f, 0.72f, 0.52f, eAlpha);
            shapeDrawer.line(ex - tanX * tail, ey - tanY * tail, ex, ey, 1.5f, false, c1, c2);
            c3.set(0.98f, 0.89f, 0.80f, eAlpha);
            shapeDrawer.setColor(c3);
            shapeDrawer.filledCircle(ex, ey, 1.35f);
        }

        // Layer 6: Cooling Nova buildup telegraph in final 30% of Reactor phase
        if (buildup > 0.05f) {
            float convergeR = r * (1f - 0.55f * buildup);
            c1.set(0.98f, 0.89f, 0.80f, (emissivePass ? 0.72f : 0.68f) * buildup);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, convergeR, 2.0f + 1.4f * buildup);

            float haloR = visualSize * (0.55f + 0.45f * buildup);
            c2.set(0.94f, 0.72f, 0.52f, (emissivePass ? 0.52f : 0.34f) * buildup * pulse);
            c3.set(0.88f, 0.54f, 0.46f, 0f);
            shapeDrawer.filledEllipse(cx, cy, haloR, haloR, 0f, c2, c3);
        }
    }

    /**
     * Renders detailed orbiting Omega Protocol PRISM sentinel drones on the elevated weapon plane.
     * Scene pass draws crisp slate-steel chassis + twin barrels + luminous accents; emissive pass
     * draws thruster halos, seafoam wing trim, emitter tips, and pulsing prism cores for soft bloom.
     */
    public void renderOmegaElevatedEffect(TransformComponent transform, OmegaProtocolComponent omega,
                                          float stateTime, boolean emissivePass) {
        if (omega == null || !omega.active || omega.currentMode != OmegaProtocolComponent.OmegaMode.PRISM
                || omega.prismCount <= 0) {
            return;
        }

        float cos = MathUtils.cosDeg(transform.rotation);
        float sin = MathUtils.sinDeg(transform.rotation);
        float perpX = -sin;
        float perpY = cos;
        float pulse = 0.86f + 0.14f * MathUtils.sin(stateTime * 7.5f);

        for (int p = 0; p < omega.prismCount; p++) {
            float orbit = omega.prismAngle(p);
            float px = transform.x + MathUtils.cos(orbit) * OmegaProtocolComponent.PRISM_ORBIT_RADIUS;
            float bobY = MathUtils.sin(stateTime * 4.8f + p * 2.1f) * 2.8f;
            float py = transform.y + MathUtils.sin(orbit) * OmegaProtocolComponent.PRISM_ORBIT_RADIUS + bobY;

            // 1. Thruster / hover halo slightly aft of center (scene + emissive)
            c1.set(0.54f, 0.84f, 0.86f, (emissivePass ? 0.62f : 0.36f) * pulse);
            c2.set(0.54f, 0.84f, 0.86f, 0f);
            shapeDrawer.filledEllipse(px - cos * 3.5f, py - sin * 3.5f, 7.5f, 5.2f,
                transform.rotation * MathUtils.degreesToRadians, c1, c2);

            // Wing anchor points
            float wRootX = px + cos * 1.0f;
            float wRootY = py + sin * 1.0f;
            float wTipBackX = px - cos * 6.5f;
            float wTipBackY = py - sin * 6.5f;
            float wMidBackX = px - cos * 4.8f;
            float wMidBackY = py - sin * 4.8f;
            float lTipX = wTipBackX + perpX * 8.6f;
            float lTipY = wTipBackY + perpY * 8.6f;
            float rTipX = wTipBackX - perpX * 8.6f;
            float rTipY = wTipBackY - perpY * 8.6f;

            // Barrel start/end points
            float bStartFwd = 4.0f;
            float bEndFwd = 11.5f;
            float lbSx = px + cos * bStartFwd + perpX * 2.4f;
            float lbSy = py + sin * bStartFwd + perpY * 2.4f;
            float lbEx = px + cos * bEndFwd + perpX * 2.0f;
            float lbEy = py + sin * bEndFwd + perpY * 2.0f;
            float rbSx = px + cos * bStartFwd - perpX * 2.4f;
            float rbSy = py + sin * bStartFwd - perpY * 2.4f;
            float rbEx = px + cos * bEndFwd - perpX * 2.0f;
            float rbEy = py + sin * bEndFwd - perpY * 2.0f;

            // 2. Detailed sentinel drone chassis (scene pass only — keeps metallic hull crisp)
            if (!emissivePass) {
                // Swept twin stabilizer wings/fins in deep slate-steel
                c1.set(0.30f, 0.37f, 0.46f, 0.98f);
                c2.set(0.24f, 0.30f, 0.38f, 0.98f);
                shapeDrawer.filledTriangle(wRootX + perpX * 2.2f, wRootY + perpY * 2.2f,
                    lTipX, lTipY, wMidBackX + perpX * 2.8f, wMidBackY + perpY * 2.8f, c1, c2, c2);
                shapeDrawer.filledTriangle(wRootX - perpX * 2.2f, wRootY - perpY * 2.2f,
                    rTipX, rTipY, wMidBackX - perpX * 2.8f, wMidBackY - perpY * 2.8f, c1, c2, c2);

                // Twin parallel dark-slate micro-barrels
                c3.set(0.22f, 0.27f, 0.34f, 1f);
                shapeDrawer.line(lbSx, lbSy, lbEx, lbEy, 1.7f, false, c3, c3);
                shapeDrawer.line(rbSx, rbSy, rbEx, rbEy, 1.7f, false, c3, c3);

                // Faceted armored central hull (slate-steel base + pale porcelain-silver bevel)
                float noseX = px + cos * 9.5f;
                float noseY = py + sin * 9.5f;
                float backX = px - cos * 7.0f;
                float backY = py - sin * 7.0f;
                float lhX = px + perpX * 5.2f;
                float lhY = py + perpY * 5.2f;
                float rhX = px - perpX * 5.2f;
                float rhY = py - perpY * 5.2f;

                c1.set(0.36f, 0.44f, 0.54f, 1f);
                c2.set(0.78f, 0.84f, 0.88f, 1f);
                shapeDrawer.filledTriangle(noseX, noseY, lhX, lhY, backX, backY, c2, c1, c1);
                shapeDrawer.filledTriangle(noseX, noseY, rhX, rhY, backX, backY, c1, c1, c1);
                shapeDrawer.filledTriangle(noseX, noseY, px + cos * 1.2f + perpX * 3.0f,
                    py + sin * 1.2f + perpY * 3.0f, backX, backY, c2, c2, c1);
            }

            // 3. Luminous energy accents (scene + emissive)
            // Thin pastel seafoam wing trim along swept fin outer edges
            c1.set(0.58f, 0.88f, 0.90f, emissivePass ? 0.72f : 0.65f);
            shapeDrawer.line(wRootX + perpX * 3.0f, wRootY + perpY * 3.0f, lTipX, lTipY, 1.2f, false, c1, c1);
            shapeDrawer.line(wRootX - perpX * 3.0f, wRootY - perpY * 3.0f, rTipX, rTipY, 1.2f, false, c1, c1);

            // Glowing seafoam emitter tips on twin micro-barrels
            c2.set(0.58f, 0.88f, 0.90f, emissivePass ? 0.95f : 0.85f);
            shapeDrawer.setColor(c2);
            shapeDrawer.filledCircle(lbEx, lbEy, 1.5f);
            shapeDrawer.filledCircle(rbEx, rbEy, 1.5f);

            // Pulsing central prism crystal core
            float cNose = 3.8f * pulse;
            float cBack = 2.8f * pulse;
            float cHalfW = 2.5f * pulse;
            c1.set(0.54f, 0.84f, 0.86f, emissivePass ? 0.96f : 0.90f);
            c3.set(0.92f, 0.98f, 0.97f, 0.98f);
            shapeDrawer.filledTriangle(px + cos * cNose, py + sin * cNose,
                px + perpX * cHalfW, py + perpY * cHalfW, px - cos * cBack, py - sin * cBack, c3, c1, c1);
            shapeDrawer.filledTriangle(px + cos * cNose, py + sin * cNose,
                px - perpX * cHalfW, py - perpY * cHalfW, px - cos * cBack, py - sin * cBack, c3, c1, c1);
            shapeDrawer.setColor(c3);
            shapeDrawer.filledCircle(px + cos * 0.4f, py + sin * 0.4f, 1.35f * pulse);
        }
    }
}
