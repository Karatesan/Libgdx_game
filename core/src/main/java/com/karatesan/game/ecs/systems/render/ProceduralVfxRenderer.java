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

        float baseLen = (vfx.size > 0f ? vfx.size : 16f) * (0.88f + 0.24f * h1) * (0.45f + 0.55f * flash);
        float coneHalfW = switch (wType) {
            case SHOTGUN -> baseLen * 0.36f;
            case SIEGE -> baseLen * 0.40f;
            case MINIGUN -> baseLen * 0.22f;
            case RAILGUN -> baseLen * 0.20f;
            default -> baseLen * 0.27f;
        };

        float x = transform.x;
        float y = transform.y;
        float tilt = (h2 - 0.5f) * 0.14f;
        float mCos = MathUtils.cos(rad + tilt);
        float mSin = MathUtils.sin(rad + tilt);
        float mPx = -mSin;
        float mPy = mCos;

        // 1. Soft radial barrel-mouth glow
        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.34f * flash);
        c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0f);
        float glowR = baseLen * 0.42f;
        shapeDrawer.filledEllipse(x + cos * glowR * 0.25f, y + sin * glowR * 0.25f, glowR, glowR * 0.78f, rad, c1, c2);

        // 2. Main directional flame cone
        float tipX = x + mCos * baseLen;
        float tipY = y + mSin * baseLen;
        float shDist = baseLen * 0.22f;
        float lX = x + mCos * shDist + mPx * coneHalfW;
        float lY = y + mSin * shDist + mPy * coneHalfW;
        float rX = x + mCos * shDist - mPx * coneHalfW;
        float rY = y + mSin * shDist - mPy * coneHalfW;

        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.92f * flash);
        c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.55f * flash);
        c3.set(vfx.color.r, vfx.color.g, vfx.color.b, 0f);
        shapeDrawer.filledTriangle(x, y, lX, lY, tipX, tipY, c1, c2, c3);
        shapeDrawer.filledTriangle(x, y, rX, rY, tipX, tipY, c1, c2, c3);

        // 3. Randomized side compensator vents / sparks
        float ventSpreadA = MathUtils.lerp(44f, 66f, h2) * MathUtils.degreesToRadians;
        float ventSpreadB = MathUtils.lerp(44f, 66f, h3) * MathUtils.degreesToRadians;
        float ventLenA = baseLen * MathUtils.lerp(0.42f, 0.62f, h3);
        float ventLenB = baseLen * MathUtils.lerp(0.40f, 0.60f, h1);

        if (wType == WeaponVisualType.SHOTGUN || wType == WeaponVisualType.SIEGE) {
            // Fuller side blast fins + sparks
            float finW = coneHalfW * 0.42f;
            float ax = x + MathUtils.cos(rad + ventSpreadA) * ventLenA;
            float ay = y + MathUtils.sin(rad + ventSpreadA) * ventLenA;
            float bx = x + MathUtils.cos(rad - ventSpreadB) * ventLenB;
            float by = y + MathUtils.sin(rad - ventSpreadB) * ventLenB;

            c1.set(1f, 0.94f, 0.72f, 0.85f * flash);
            c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0f);
            shapeDrawer.filledTriangle(x, y, x + px * finW, y + py * finW, ax, ay, c1, c2, c2);
            shapeDrawer.filledTriangle(x, y, x - px * finW, y - py * finW, bx, by, c1, c2, c2);

            float sparkLen = baseLen * (0.70f + 0.30f * h2);
            float sx = x + MathUtils.cos(rad + (h1 - 0.5f) * 0.75f) * sparkLen;
            float sy = y + MathUtils.sin(rad + (h1 - 0.5f) * 0.75f) * sparkLen;
            shapeDrawer.line(x, y, sx, sy, 1.5f, false, c1, c2);
        } else if (wType == WeaponVisualType.RAILGUN) {
            // Sharp electric cyan prongs
            c1.set(0.90f, 1f, 1f, 0.95f * flash);
            c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0f);
            float ax = x + MathUtils.cos(rad + ventSpreadA * 0.85f) * (ventLenA * 1.15f);
            float ay = y + MathUtils.sin(rad + ventSpreadA * 0.85f) * (ventLenA * 1.15f);
            float bx = x + MathUtils.cos(rad - ventSpreadB * 0.85f) * (ventLenB * 1.15f);
            float by = y + MathUtils.sin(rad - ventSpreadB * 0.85f) * (ventLenB * 1.15f);
            shapeDrawer.line(x, y, ax, ay, 1.7f, false, c1, c2);
            shapeDrawer.line(x, y, bx, by, 1.7f, false, c1, c2);
            // Forward center lance streak
            shapeDrawer.line(x, y, tipX + cos * (baseLen * 0.28f), tipY + sin * (baseLen * 0.28f),
                1.6f, false, c1, c2);
        } else {
            // Crisp twin spark streaks for BASIC / MINIGUN
            c1.set(1f, 0.95f, 0.78f, 0.88f * flash);
            c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0f);
            float ax = x + MathUtils.cos(rad + ventSpreadA) * ventLenA;
            float ay = y + MathUtils.sin(rad + ventSpreadA) * ventLenA;
            float bx = x + MathUtils.cos(rad - ventSpreadB) * ventLenB;
            float by = y + MathUtils.sin(rad - ventSpreadB) * ventLenB;
            shapeDrawer.line(x, y, ax, ay, 1.6f, false, c1, c2);
            shapeDrawer.line(x, y, bx, by, 1.6f, false, c1, c2);
        }

        // 4. White-hot inner flame tongue + tight muzzle-exit core
        float coreLen = baseLen * 0.55f;
        float coreHalfW = coneHalfW * 0.52f;
        float cTipX = x + mCos * coreLen;
        float cTipY = y + mSin * coreLen;
        float cSh = coreLen * 0.28f;
        float cLx = x + mCos * cSh + mPx * coreHalfW;
        float cLy = y + mSin * cSh + mPy * coreHalfW;
        float cRx = x + mCos * cSh - mPx * coreHalfW;
        float cRy = y + mSin * cSh - mPy * coreHalfW;

        c1.set(1f, 1f, 0.94f, 0.96f * flash);
        c2.set(1f, 0.98f, 0.88f, 0f);
        shapeDrawer.filledTriangle(x, y, cLx, cLy, cTipX, cTipY, c1, c1, c2);
        shapeDrawer.filledTriangle(x, y, cRx, cRy, cTipX, cTipY, c1, c1, c2);

        c3.set(1f, 1f, 0.96f, 0.92f * flash);
        shapeDrawer.filledEllipse(x + cos * 2f, y + sin * 2f,
            Math.max(2.2f, baseLen * 0.16f), Math.max(1.8f, coneHalfW * 0.42f), rad, c3, c2);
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

    public void renderBasicBullet(TransformComponent transform, BulletComponent bullet, Color tint) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        float scale = MathUtils.clamp(transform.size / 8f, 0.85f, 1.55f);
        float x = transform.x;
        float y = transform.y;

        // 1. Distinct tapered gunsmoke ribbon clamped to distance travelled
        float maxSmokeLen = 36f * scale;
        float smokeLen = bullet != null
            ? Math.min(maxSmokeLen, Math.max(0f, bullet.distanceTravelled))
            : maxSmokeLen;
        if (smokeLen > 1.5f) {
            float tailBackX = x - cos * (smokeLen + 1.8f * scale);
            float tailBackY = y - sin * (smokeLen + 1.8f * scale);
            float tailStartX = x - cos * (1.8f * scale);
            float tailStartY = y - sin * (1.8f * scale);

            c1.set(0.38f, 0.40f, 0.46f, 0f);
            c2.set(0.78f, 0.76f, 0.73f, 0.46f);
            shapeDrawer.line(tailBackX, tailBackY, tailStartX, tailStartY, 2.9f * scale, false, c1, c2);

            float tracerLen = smokeLen * 0.45f;
            float trX = x - cos * (tracerLen + 1.5f * scale);
            float trY = y - sin * (tracerLen + 1.5f * scale);
            c1.set(1.0f, 0.72f, 0.28f, 0f);
            c2.set(1.0f, 0.95f, 0.78f, 0.85f);
            shapeDrawer.line(trX, trY, tailStartX, tailStartY, 1.25f * scale, false, c1, c2);
        }

        // 2. Subtle tight warm halo
        c1.set(1.0f, 0.82f, 0.42f, 0.24f);
        c2.set(1.0f, 0.72f, 0.25f, 0f);
        shapeDrawer.filledEllipse(x, y, 4.2f * scale, 2.4f * scale, rad, c1, c2);

        // 3. Compact elongated brass/tinted diamond slug
        float noseDist = 3.8f * scale;
        float tailDist = 2.7f * scale;
        float halfW = 1.45f * scale;

        float nx = x + cos * noseDist;
        float ny = y + sin * noseDist;
        float tx = x - cos * tailDist;
        float ty = y - sin * tailDist;
        float lx = x + px * halfW;
        float ly = y + py * halfW;
        float rx = x - px * halfW;
        float ry = y - py * halfW;

        c1.set(1f, 0.98f, 0.88f, 1f);
        if (tint != null) {
            c2.set(tint);
        } else {
            c2.set(1.0f, 0.86f, 0.48f, 1f);
        }
        shapeDrawer.filledTriangle(nx, ny, lx, ly, tx, ty, c1, c2, c2);
        shapeDrawer.filledTriangle(nx, ny, rx, ry, tx, ty, c1, c2, c2);

        // 4. Crisp white-hot core highlight
        float cNose = 3.0f * scale;
        float cTail = 1.0f * scale;
        float cHalfW = 0.7f * scale;
        c3.set(1f, 0.98f, 0.92f, 0.96f);
        shapeDrawer.filledTriangle(
            x + cos * cNose, y + sin * cNose,
            x + px * cHalfW, y + py * cHalfW,
            x - cos * cTail, y - sin * cTail,
            c3, c3, c1);
        shapeDrawer.filledTriangle(
            x + cos * cNose, y + sin * cNose,
            x - px * cHalfW, y - py * cHalfW,
            x - cos * cTail, y - sin * cTail,
            c3, c3, c1);
    }

    public void renderRailgunSlug(TransformComponent transform, BulletComponent bullet, int rawTier) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        int tier = Math.max(1, rawTier);

        // 1. Dynamic tapered plasma wake trailing behind the slug
        float maxWakeLen = 110f + tier * 25f;
        float wakeLen = bullet != null
            ? Math.min(maxWakeLen, Math.max(0f, bullet.distanceTravelled - 24f))
            : maxWakeLen;
        if (wakeLen > 2f) {
            float tailX = transform.x - cos * wakeLen;
            float tailY = transform.y - sin * wakeLen;
            float outerW = 5.5f + tier * 1.4f;
            float innerW = 1.8f + tier * 0.45f;

            c1.set(0.10f, 0.65f, 1f, 0f);
            c2.set(tier >= 3 ? 0.25f : 0.12f, 0.78f, 1f, 0.55f);
            shapeDrawer.line(tailX, tailY, transform.x, transform.y, outerW, false, c1, c2);

            c1.set(0.75f, 0.96f, 1f, 0f);
            c2.set(0.95f, 0.99f, 1f, 0.90f);
            shapeDrawer.line(tailX, tailY, transform.x, transform.y, innerW, false, c1, c2);
        }

        // 2. Mach bow-shock cone flaring from the hypersonic nose tip
        float noseDist = 9f + tier * 1.5f;
        float tailDist = 17f + tier * 3.0f;
        float shoulderDist = 2f;
        float outerHalfW = 3.6f + tier * 0.7f;

        float nx = transform.x + cos * noseDist;
        float ny = transform.y + sin * noseDist;
        float tx = transform.x - cos * tailDist;
        float ty = transform.y - sin * tailDist;
        float lx = transform.x + cos * shoulderDist + px * outerHalfW;
        float ly = transform.y + sin * shoulderDist + py * outerHalfW;
        float rx = transform.x + cos * shoulderDist - px * outerHalfW;
        float ry = transform.y + sin * shoulderDist - py * outerHalfW;

        float shockLen = 18f + tier * 3.5f;
        float shockBack = shockLen * 0.91f;
        float shockSide = shockLen * 0.41f;
        c1.set(0.85f, 0.98f, 1f, 0.72f);
        c2.set(0.15f, 0.75f, 1f, 0f);
        shapeDrawer.line(nx, ny, nx - cos * shockBack + px * shockSide, ny - sin * shockBack + py * shockSide,
            1.8f, false, c1, c2);
        shapeDrawer.line(nx, ny, nx - cos * shockBack - px * shockSide, ny - sin * shockBack - py * shockSide,
            1.8f, false, c1, c2);

        // 3. Superheated plasma sheath + white-hot tungsten penetrator core
        c1.set(0.40f, 0.92f, 1f, 0.88f);
        c2.set(0.12f, 0.65f, 1f, 0.58f);
        c3.set(0.05f, 0.35f, 0.95f, 0.12f);
        shapeDrawer.filledTriangle(nx, ny, lx, ly, tx, ty, c1, c2, c3);
        shapeDrawer.filledTriangle(nx, ny, rx, ry, tx, ty, c1, c2, c3);

        float coreHalfW = outerHalfW * 0.48f;
        float cnx = transform.x + cos * (noseDist * 0.9f);
        float cny = transform.y + sin * (noseDist * 0.9f);
        float ctx = transform.x - cos * (tailDist * 0.65f);
        float cty = transform.y - sin * (tailDist * 0.65f);
        float clx = transform.x + cos * shoulderDist + px * coreHalfW;
        float cly = transform.y + sin * shoulderDist + py * coreHalfW;
        float crx = transform.x + cos * shoulderDist - px * coreHalfW;
        float cry = transform.y + sin * shoulderDist - py * coreHalfW;

        c1.set(1f, 1f, 1f, 1f);
        c2.set(0.75f, 0.95f, 1f, 0.85f);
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

    public void renderBulletTrail(TrailSegmentComponent seg, LifeTimeComponent life) {
        if (seg == null) return;

        float alpha = (life != null && life.maxTime > 0f)
            ? MathUtils.clamp(life.timer / life.maxTime, 0f, 1f)
            : 1f;
        boolean enhanced = seg.slowPercent > 0f;

        float outerWidth = seg.radius * (enhanced ? 1.55f : 1.4f) * (0.45f + 0.55f * alpha);
        float innerWidth = seg.radius * 0.55f * (0.35f + 0.65f * alpha);

        c1.set(1f, 0.32f, 0.05f, 0.55f * alpha);
        shapeDrawer.line(seg.x1, seg.y1, seg.x2, seg.y2, outerWidth, false, c1, c1);

        if (enhanced) {
            c2.set(1f, 0.95f, 0.55f, 0.90f * alpha);
        } else {
            c2.set(1f, 0.85f, 0.25f, 0.85f * alpha);
        }
        shapeDrawer.line(seg.x1, seg.y1, seg.x2, seg.y2, innerWidth, false, c2, c2);
    }

    public void renderSoulDart(TransformComponent transform) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;

        float tailLen = 18f;
        c1.set(0.75f, 0.25f, 1f, 0f);
        c2.set(0.90f, 0.35f, 1f, 0.65f);
        shapeDrawer.line(transform.x - cos * tailLen, transform.y - sin * tailLen,
            transform.x, transform.y, 4.5f, false, c1, c2);

        float noseX = transform.x + cos * 8f;
        float noseY = transform.y + sin * 8f;
        float backX = transform.x - cos * 5f;
        float backY = transform.y - sin * 5f;
        float lx = transform.x + px * 4f;
        float ly = transform.y + py * 4f;
        float rx = transform.x - px * 4f;
        float ry = transform.y - py * 4f;

        c1.set(0.90f, 0.35f, 1f, 0.90f);
        c2.set(0.65f, 0.15f, 0.95f, 0.70f);
        shapeDrawer.filledTriangle(noseX, noseY, lx, ly, backX, backY, c1, c1, c2);
        shapeDrawer.filledTriangle(noseX, noseY, rx, ry, backX, backY, c1, c1, c2);

        float cNoseX = transform.x + cos * 5.5f;
        float cNoseY = transform.y + sin * 5.5f;
        float cBackX = transform.x - cos * 3f;
        float cBackY = transform.y - sin * 3f;
        float clx = transform.x + px * 2f;
        float cly = transform.y + py * 2f;
        float crx = transform.x - px * 2f;
        float cry = transform.y - py * 2f;

        c3.set(1f, 0.92f, 1f, 1f);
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

    public void renderCannonShell(TransformComponent transform, BulletComponent bullet, int rawTier) {
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;
        int tier = Math.max(1, rawTier);
        float radius = MathUtils.clamp(transform.size * 0.36f, 3.6f, 7.2f);

        // 1. Thick dark-warm gunsmoke contrail behind the shell
        float maxSmokeLen = 58f + tier * 10f;
        float smokeLen = bullet != null
            ? Math.min(maxSmokeLen, Math.max(0f, bullet.distanceTravelled))
            : maxSmokeLen;
        if (smokeLen > 2f) {
            float stx = transform.x - cos * smokeLen;
            float sty = transform.y - sin * smokeLen;
            c1.set(0.32f, 0.31f, 0.34f, 0f);
            c2.set(0.70f, 0.64f, 0.58f, 0.50f);
            shapeDrawer.line(stx, sty, transform.x, transform.y, radius * 1.45f, false, c1, c2);
        }

        // 2. Shorter fiery core jet
        float maxWakeLen = 30f + tier * 6f;
        float wakeLen = bullet != null
            ? Math.min(maxWakeLen, Math.max(0f, bullet.distanceTravelled))
            : maxWakeLen;
        if (wakeLen > 2f) {
            float tailX = transform.x - cos * wakeLen;
            float tailY = transform.y - sin * wakeLen;
            c1.set(0.95f, 0.35f, 0.05f, 0f);
            c2.set(1f, 0.58f, 0.14f, 0.72f);
            shapeDrawer.line(tailX, tailY, transform.x, transform.y, radius * 0.90f, false, c1, c2);

            c1.set(1f, 0.84f, 0.35f, 0f);
            c2.set(1f, 0.95f, 0.70f, 0.92f);
            shapeDrawer.line(tailX, tailY, transform.x, transform.y, radius * 0.40f, false, c1, c2);
        }

        // 3. Elongated dark-bronze artillery shell body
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

        c1.set(0.32f, 0.21f, 0.13f, 1f);
        c2.set(0.88f, 0.52f, 0.18f, 1f);
        shapeDrawer.filledTriangle(nx, ny, lx, ly, tx, ty, c2, c1, c1);
        shapeDrawer.filledTriangle(nx, ny, rx, ry, tx, ty, c2, c1, c1);

        // Compact bronze rear body + glowing nose tip
        shapeDrawer.setColor(c1);
        shapeDrawer.filledCircle(transform.x - cos * radius * 0.25f, transform.y - sin * radius * 0.25f, radius * 0.62f);

        c3.set(1f, 0.90f, 0.55f, 0.96f);
        shapeDrawer.setColor(c3);
        shapeDrawer.filledCircle(transform.x + cos * radius * 0.65f, transform.y + sin * radius * 0.65f, radius * 0.40f);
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

        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.40f * alpha);
        c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.90f * alpha);
        shapeDrawer.line(transform.x, topY, transform.x, transform.y, (16f + vfx.tier * 3f) * alpha + 3f, false, c1, c2);

        c3.set(1f, 0.98f, 0.88f, 0.96f * alpha);
        shapeDrawer.line(transform.x, topY, transform.x, transform.y, (5f + vfx.tier * 1.2f) * alpha + 1.5f, false, c3, c3);

        c1.set(vfx.color.r, vfx.color.g, vfx.color.b, 0.24f * alpha);
        shapeDrawer.setColor(c1);
        shapeDrawer.filledCircle(transform.x, transform.y, blastR);

        shapeDrawer.setColor(c2);
        shapeDrawer.circle(transform.x, transform.y, blastR, 3.2f * alpha + 1f);

        shapeDrawer.setColor(c3);
        shapeDrawer.filledCircle(transform.x, transform.y, (9f + vfx.tier * 2f) * alpha + 2f);
    }

    public void renderOmegaPlayerEffect(TransformComponent transform, OmegaProtocolComponent omega, float stateTime,
                                        float visualSize) {
        if (omega == null) return;

        if (omega.active) {
            switch (omega.currentMode) {
                case PRISM -> {
                    if (omega.prismCount <= 0) return;
                    float cos = MathUtils.cosDeg(transform.rotation);
                    float sin = MathUtils.sinDeg(transform.rotation);
                    float perpX = -sin;
                    float perpY = cos;
                    c1.set(0.35f, 0.95f, 1f, 0.92f);
                    c2.set(0.15f, 0.65f, 1f, 0.78f);
                    c3.set(1f, 1f, 1f, 0.98f);
                    for (int p = 0; p < omega.prismCount; p++) {
                        float orbit = omega.prismAngle(p);
                        float px = transform.x + MathUtils.cos(orbit) * OmegaProtocolComponent.PRISM_ORBIT_RADIUS;
                        float py = transform.y + MathUtils.sin(orbit) * OmegaProtocolComponent.PRISM_ORBIT_RADIUS;
                        float fx = px + cos * 8.5f;
                        float fy = py + sin * 8.5f;
                        float bx = px - cos * 6f;
                        float by = py - sin * 6f;
                        shapeDrawer.filledTriangle(fx, fy, bx + perpX * 5f, by + perpY * 5f,
                            bx - perpX * 5f, by - perpY * 5f, c1, c2, c2);
                        shapeDrawer.setColor(c3);
                        shapeDrawer.filledCircle(px + cos * 1.5f, py + sin * 1.5f, 2.4f);
                    }
                }
                case LANCE -> {
                    float radius = visualSize * 0.92f;
                    c1.set(1f, 0.85f, 0.28f, 0.75f);
                    shapeDrawer.setColor(c1);
                    shapeDrawer.circle(transform.x, transform.y, radius, 2f);

                    float baseDeg = stateTime * 110f;
                    float inner = radius * 0.80f;
                    float outer = radius * 1.20f;
                    c2.set(1f, 0.96f, 0.68f, 0.95f);
                    for (int i = 0; i < 3; i++) {
                        float deg = baseDeg + i * 120f;
                        float cx = MathUtils.cosDeg(deg);
                        float cy = MathUtils.sinDeg(deg);
                        shapeDrawer.line(transform.x + cx * inner, transform.y + cy * inner,
                            transform.x + cx * outer, transform.y + cy * outer, 2.4f, false, c1, c2);
                    }
                }
                case REACTOR -> {
                    if (omega.reactorRadius <= 0f) return;
                    float pulse = 0.88f + 0.12f * MathUtils.sin(stateTime * 9f);
                    c1.set(1f, 0.36f, 0.10f, 0.11f * pulse);
                    shapeDrawer.setColor(c1);
                    shapeDrawer.filledCircle(transform.x, transform.y, omega.reactorRadius);

                    c2.set(1f, 0.48f, 0.14f, 0.74f);
                    shapeDrawer.setColor(c2);
                    shapeDrawer.circle(transform.x, transform.y, omega.reactorRadius, 2.4f);

                    float wavePhase = (stateTime * 1.8f) % 1f;
                    float innerR = omega.reactorRadius * (0.20f + 0.78f * wavePhase);
                    c3.set(1f, 0.72f, 0.25f, 0.55f * (1f - wavePhase));
                    shapeDrawer.setColor(c3);
                    shapeDrawer.circle(transform.x, transform.y, innerR, 1.8f);
                }
            }
        } else {
            float frac = omega.cooldownDuration > 0f
                ? MathUtils.clamp(1f - omega.stateTimer / omega.cooldownDuration, 0f, 1f)
                : 1f;
            if (frac <= 0.01f) return;

            switch (omega.currentMode) {
                case PRISM -> c1.set(0.35f, 0.95f, 1f, 0.82f);
                case LANCE -> c1.set(1f, 0.85f, 0.28f, 0.82f);
                case REACTOR -> c1.set(1f, 0.44f, 0.14f, 0.82f);
            }
            float radius = visualSize * 0.72f;
            float totalAngle = MathUtils.PI2 * frac;
            int segments = 16;
            float step = MathUtils.PI2 / segments;
            float startBase = MathUtils.HALF_PI;
            for (int i = 0; i < segments; i++) {
                float a0 = i * step;
                if (a0 >= totalAngle) break;
                float a1 = Math.min(totalAngle, a0 + step);
                float x0 = transform.x + MathUtils.cos(startBase - a0) * radius;
                float y0 = transform.y + MathUtils.sin(startBase - a0) * radius;
                float x1 = transform.x + MathUtils.cos(startBase - a1) * radius;
                float y1 = transform.y + MathUtils.sin(startBase - a1) * radius;
                shapeDrawer.line(x0, y0, x1, y1, 2.2f, false, c1, c1);
            }
        }
    }
}
