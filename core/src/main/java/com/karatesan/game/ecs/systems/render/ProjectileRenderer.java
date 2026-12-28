package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Reusable-scratch zero-GC procedural renderer for player and enemy projectile visuals.
 */
final class ProjectileRenderer {

    private final ShapeDrawer shapeDrawer;
    private final Color c1 = new Color();
    private final Color c2 = new Color();
    private final Color c3 = new Color();

    ProjectileRenderer(ShapeDrawer shapeDrawer) {
        this.shapeDrawer = shapeDrawer;
    }

    /**
     * Resolves the height-compensated draw transform for an elevated projectile into caller-owned
     * {@code outScratch} when its spawn height differs from {@link IsoProjection#WEAPON_HOVER_Z}.
     */
    static TransformComponent resolveElevatedTransform(TransformComponent transform, BulletComponent bullet,
                                                       TransformComponent outScratch) {
        if (bullet != null && Math.abs(bullet.spawnVisualZ - IsoProjection.WEAPON_HOVER_Z) > 0.01f) {
            float zShiftWorldY = (bullet.spawnVisualZ - IsoProjection.WEAPON_HOVER_Z) / IsoProjection.Y_SCALE;
            outScratch.x = transform.x;
            outScratch.y = transform.y + zShiftWorldY;
            outScratch.prevX = transform.prevX;
            outScratch.prevY = transform.prevY + zShiftWorldY;
            outScratch.z = transform.z;
            outScratch.size = transform.size;
            outScratch.rotation = transform.rotation;
            return outScratch;
        }
        return transform;
    }

    void renderElevatedProjectile(Entity entity, VisualComponent visual, BulletComponent bullet,
                                  TransformComponent drawTransform, boolean emissivePass) {
        switch (visual.id) {
            case BULLET_SOUL_DART -> renderSoulDart(drawTransform, emissivePass);
            case BULLET_RAILGUN -> renderRailgunSlug(drawTransform, bullet, visual.variant, emissivePass);
            case BULLET_CANNON -> renderCannonShell(drawTransform, bullet, visual.variant, emissivePass);
            case BULLET_SHOTGUN -> renderShotgunPellet(drawTransform, bullet, visual.tint, emissivePass);
            case BULLET_MINIGUN -> renderMinigunTracer(drawTransform, bullet, visual.tint, emissivePass);
            case BULLET_BASIC -> renderBasicBullet(drawTransform, bullet, visual.tint, emissivePass);
            case ENEMY_BULLET_SLAG -> renderEnemySlagBullet(drawTransform, Mappers.velocity.get(entity), emissivePass);
            default -> {
                shapeDrawer.setColor(visual.tint != null ? visual.tint : Color.WHITE);
                shapeDrawer.filledCircle(drawTransform.x, drawTransform.y, drawTransform.size * 0.5f);
            }
        }
    }

    private static boolean hasCustomTint(Color tint) {
        return tint != null && (tint.r < 0.98f || tint.g < 0.98f || tint.b < 0.98f);
    }

    private void renderBasicBullet(TransformComponent transform, BulletComponent bullet, Color tint, boolean emissivePass) {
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

    private void renderShotgunPellet(TransformComponent transform, BulletComponent bullet, Color tint, boolean emissivePass) {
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

    private void renderMinigunTracer(TransformComponent transform, BulletComponent bullet, Color tint, boolean emissivePass) {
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

    private void renderRailgunSlug(TransformComponent transform, BulletComponent bullet, int rawTier, boolean emissivePass) {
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



    private void renderSoulDart(TransformComponent transform, boolean emissivePass) {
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


    private void renderCannonShell(TransformComponent transform, BulletComponent bullet, int rawTier, boolean emissivePass) {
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



    private void renderEnemySlagBullet(TransformComponent transform, VelocityComponent vel, boolean emissivePass) {
        float r = Math.max(4f, transform.size * 0.5f);
        float dx = vel != null ? vel.x : 1f;
        float dy = vel != null ? vel.y : 0f;
        float lenSq = dx * dx + dy * dy;
        if (lenSq > 1f) {
            float inv = 1f / (float) Math.sqrt(lenSq);
            dx *= inv;
            dy *= inv;
            shapeDrawer.setColor(1f, 0.25f, 0.08f, emissivePass ? 0.45f : 0.42f);
            shapeDrawer.line(transform.x, transform.y,
                transform.x - dx * r * 2.6f, transform.y - dy * r * 2.6f, r * 1.1f);
        }
        shapeDrawer.setColor(1f, 0.23f, 0.12f, emissivePass ? 0.60f : 0.38f);
        shapeDrawer.filledCircle(transform.x, transform.y, r * 1.75f);
        shapeDrawer.setColor(1f, 0.35f, 0.12f, 1f);
        shapeDrawer.filledCircle(transform.x, transform.y, r);
        if (!emissivePass) {
            shapeDrawer.setColor(1f, 0.88f, 0.54f, 0.95f);
            shapeDrawer.filledCircle(transform.x, transform.y, r * 0.48f);
        }
    }
}
