package com.karatesan.game.ecs.systems.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.TrailSegmentComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VfxComponent;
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
        }
    }

    private void renderMuzzleFlash(TransformComponent transform, VfxComponent vfx, float progress) {
        float flash = MathUtils.clamp(1f - progress, 0f, 1f);
        if (flash <= 0.005f) return;

        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float px = -sin;
        float py = cos;
        int tier = Math.max(1, vfx.tier);

        c1.set(1f, 1f, 1f, 0.90f * flash);
        c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0f);
        shapeDrawer.filledEllipse(transform.x, transform.y, 7f * flash + 2.5f, 4.5f * flash + 1.5f, rad, c1, c2);

        float sparkLen = (vfx.size > 0f ? vfx.size : 12f + tier * 2f) * flash + 3f;
        float forward = sparkLen * 0.80f;
        float side = sparkLen * 0.60f;
        c1.set(0.85f, 0.98f, 1f, 0.85f * flash);
        c2.set(vfx.color.r, vfx.color.g, vfx.color.b, 0f);
        shapeDrawer.line(transform.x, transform.y,
            transform.x + cos * forward + px * side, transform.y + sin * forward + py * side,
            1.8f, false, c1, c2);
        shapeDrawer.line(transform.x, transform.y,
            transform.x + cos * forward - px * side, transform.y + sin * forward - py * side,
            1.8f, false, c1, c2);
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
}
