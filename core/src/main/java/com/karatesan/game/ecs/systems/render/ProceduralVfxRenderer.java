package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.ExplosionComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VfxComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Reusable-scratch zero-GC procedural shape renderer for transient VFX particles and volumetric explosions.
 */
final class ProceduralVfxRenderer {

    private static final Color EXP_CORE = new Color(1.00f, 0.96f, 0.84f, 1f);
    private static final Color EXP_MID = new Color(1.00f, 0.62f, 0.16f, 1f);
    private static final Color EXP_OUTER = new Color(0.84f, 0.22f, 0.08f, 1f);
    private static final Color EXP_SMOKE = new Color(0.24f, 0.21f, 0.22f, 1f);

    private final SpriteBatch batch;
    private final ShapeDrawer shapeDrawer;
    private final SpriteBank spriteBank;
    private final TransformComponent scratchTransform = new TransformComponent();
    private final Color c1 = new Color();
    private final Color c2 = new Color();
    private final Color c3 = new Color();
    private final Color c4 = new Color();

    ProceduralVfxRenderer(SpriteBatch batch, ShapeDrawer shapeDrawer, SpriteBank spriteBank) {
        this.batch = batch;
        this.shapeDrawer = shapeDrawer;
        this.spriteBank = spriteBank;
    }

    void renderElevatedVfx(Entity entity, PlayerPoseResolver.ElevatedMuzzleState elevatedMuzzle) {
        TransformComponent transform = Mappers.transform.get(entity);
        VfxComponent vfx = Mappers.vfx.get(entity);
        if (vfx == null) return;
        LifeTimeComponent life = Mappers.lifeTime.get(entity);
        float progress = (life != null && life.maxTime > 0f)
            ? MathUtils.clamp(1f - life.timer / life.maxTime, 0f, 1f)
            : 0f;
        TransformComponent drawTransform = transform;
        if (vfx.type == VfxType.MUZZLE_FLASH && vfx.followPlayerMuzzle && elevatedMuzzle.valid) {
            scratchTransform.x = elevatedMuzzle.x;
            scratchTransform.y = elevatedMuzzle.y;
            scratchTransform.z = transform.z;
            scratchTransform.size = transform.size;
            scratchTransform.rotation = elevatedMuzzle.aimDeg;
            drawTransform = scratchTransform;
        } else if (Math.abs(vfx.visualZ - IsoProjection.WEAPON_HOVER_Z) > 0.01f) {
            scratchTransform.x = transform.x;
            scratchTransform.y = transform.y
                + (vfx.visualZ - IsoProjection.WEAPON_HOVER_Z) / IsoProjection.Y_SCALE;
            scratchTransform.z = transform.z;
            scratchTransform.size = transform.size;
            scratchTransform.rotation = transform.rotation;
            drawTransform = scratchTransform;
        }
        renderVfx(drawTransform, vfx, progress);
    }

    void renderVfx(TransformComponent transform, VfxComponent vfx, float progress) {
        switch (vfx.type) {
            case MUZZLE_FLASH -> renderMuzzleFlash(transform, vfx, progress);
            case SHOCKWAVE_RING -> renderShockwaveRing(transform, vfx, progress);
            case SIEGE_REPULSE -> renderSiegeRepulse(transform, vfx, progress, false, false);
            case CANNON_SHOCKWAVE -> renderCannonShockwaveGround(transform, vfx, progress, false);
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

    /** Draws a segmented arc around (cx, cy) without allocating. */
    private void drawArcPoly(float cx, float cy, float radius, float startRad, float endRad,
                             int segments, float width, Color color) {
        if (segments <= 0 || radius <= 0.5f) return;
        float step = (endRad - startRad) / segments;
        float px = cx + MathUtils.cos(startRad) * radius;
        float py = cy + MathUtils.sin(startRad) * radius;
        for (int i = 1; i <= segments; i++) {
            float a = startRad + i * step;
            float nx = cx + MathUtils.cos(a) * radius;
            float ny = cy + MathUtils.sin(a) * radius;
            shapeDrawer.line(px, py, nx, ny, width, false, color, color);
            px = nx;
            py = ny;
        }
    }

    /** Shared notched AoE perimeter indicator + fast inner pressure front for explosions and Siege shells. */
    private void drawNotchedBlastRing(float cx, float cy, float maxR, float timeSec, float ringDur,
                                      Color accent, boolean emissivePass, float crowdAtten) {
        if (maxR <= 1f || timeSec < 0f || timeSec >= ringDur) return;
        float rp = timeSec / ringDur;
        float snap = MathUtils.clamp(timeSec / 0.08f, 0f, 1f);
        float rCur = maxR * (0.86f + 0.14f * snap);
        float ra = (rp < 0.36f ? 0.92f : 0.92f * (1f - (rp - 0.36f) / 0.64f)) * crowdAtten;
        if (ra <= 0.01f) return;

        if (!emissivePass) {
            c1.set(accent.r, accent.g, accent.b, 0.12f * ra);
            shapeDrawer.setColor(c1);
            shapeDrawer.filledCircle(cx, cy, rCur);
        }

        c2.set(accent.r, accent.g, accent.b, (emissivePass ? 0.62f : 0.90f) * ra);
        float rimW = (emissivePass ? 2.0f : 2.4f);
        for (int i = 0; i < 8; i++) {
            float a0 = i * (MathUtils.PI * 0.25f) + 0.09f;
            float a1 = (i + 1) * (MathUtils.PI * 0.25f) - 0.09f;
            drawArcPoly(cx, cy, rCur, a0, a1, 5, rimW, c2);
        }

        c3.set(1f, 0.92f, 0.72f, (emissivePass ? 0.72f : 0.94f) * ra);
        for (int k = 0; k < 4; k++) {
            float ak = k * (MathUtils.PI * 0.5f);
            float cos = MathUtils.cos(ak);
            float sin = MathUtils.sin(ak);
            shapeDrawer.line(cx + cos * (rCur - 7f), cy + sin * (rCur - 7f),
                cx + cos * (rCur + 4f), cy + sin * (rCur + 4f), 2.1f, false, c3, c3);
        }

        // Fast inner pressure shock front racing outward
        if (timeSec < 0.26f) {
            float wp = timeSec / 0.26f;
            float inv = 1f - wp;
            float wr = maxR * (0.15f + 0.85f * (1f - inv * inv * inv));
            c4.set(1f, 0.95f, 0.78f, (emissivePass ? 0.78f : 0.92f) * inv * crowdAtten);
            shapeDrawer.setColor(c4);
            shapeDrawer.circle(cx, cy, wr, (emissivePass ? 2.4f : 3.4f) * inv + 0.8f);
        }
    }

    /** Ground-plane charred scorch mark with cooling ember cracks (normal alpha pass only). */
    void drawScorchDecal(float cx, float cy, float maxR, float progress, float seed, float crowdAtten) {
        if (progress >= 0.96f || maxR <= 2f) return;
        float inv = 1f - progress / 0.96f;
        float sa = inv * inv * 0.72f * crowdAtten;
        if (sa <= 0.01f) return;

        if (spriteBank != null && spriteBank.contactShadow != null) {
            float diam = maxR * 0.92f;
            float half = diam * 0.5f;
            batch.setColor(0.09f, 0.06f, 0.05f, sa);
            batch.draw(spriteBank.contactShadow, cx - half, cy - half, diam, diam);
            batch.setColor(Color.WHITE);
        }

        if (progress < 0.55f) {
            float ea = (1f - progress / 0.55f);
            c1.set(1f, 0.54f, 0.14f, 0.76f * ea * ea * crowdAtten);
            float sr = maxR * 0.42f;
            for (int i = 0; i < 6; i++) {
                float a = seed * 0.47f + i * 1.0472f + 0.3f;
                float len = sr * (0.58f + (i % 2) * 0.28f);
                float mx = cx + MathUtils.cos(a + 0.14f) * len * 0.55f;
                float my = cy + MathUtils.sin(a + 0.14f) * len * 0.55f;
                shapeDrawer.line(cx, cy, mx, my, 1.7f, false, c1, c1);
                shapeDrawer.line(mx, my, cx + MathUtils.cos(a) * len, cy + MathUtils.sin(a) * len, 1.2f, false, c1, c1);
            }
        }
    }

    /** Kinetic Bastion Discharge for Siege Protocol deploy repulse (normal alpha dust/rim or additive arcs). */
    void renderSiegeRepulse(TransformComponent transform, VfxComponent vfx, float progress,
                            boolean dustOnlyPass, boolean emissivePass) {
        if (progress >= 0.99f) return;
        float maxR = Math.max(16f, vfx.size);
        float timeSec = progress * 0.52f;
        float cx = transform.x;
        float cy = transform.y;

        if (dustOnlyPass) {
            // 1. Subtle fading dashed rim marking exact repulse radius
            float rimA = MathUtils.clamp(1f - Math.max(0f, (progress - 0.15f) / 0.85f), 0f, 1f) * 0.55f;
            if (rimA > 0.01f) {
                c1.set(1f, 0.80f, 0.38f, rimA);
                float step = MathUtils.PI2 / 24f;
                for (int i = 0; i < 24; i++) {
                    float a0 = i * step;
                    drawArcPoly(cx, cy, maxR, a0, a0 + step * 0.52f, 2, 1.8f, c1);
                }
            }
            // 2. Perimeter dust puff ring
            if (progress > 0.14f && spriteBank != null && spriteBank.contactShadow != null) {
                float dT = (progress - 0.14f) / 0.86f;
                float dInv = 1f - dT;
                float dA = dInv * dInv * 0.38f;
                if (dA > 0.01f) {
                    batch.setColor(0.82f, 0.72f, 0.58f, dA);
                    float dEase = 1f - dInv * dInv;
                    for (int i = 0; i < 12; i++) {
                        float a = (i / 12f) * MathUtils.PI2 + 0.18f;
                        float dr = maxR * (0.76f + 0.26f * dEase);
                        float diam = 22f + (i % 3) * 6f + dT * 18f;
                        float half = diam * 0.5f;
                        batch.draw(spriteBank.contactShadow,
                            cx + MathUtils.cos(a) * dr - half,
                            cy + MathUtils.sin(a) * dr - half, diam, diam);
                    }
                    batch.setColor(Color.WHITE);
                }
            }
            return;
        }

        // Additive / emissive pass: 4-vent segmented wave front + push streaks + claw flares
        if (timeSec < 0.34f) {
            float wT = timeSec / 0.34f;
            float wInv = 1f - wT;
            float wEase = 1f - wInv * wInv * wInv;
            float r = maxR * (0.18f + 0.82f * wEase);
            float spanRad = (62f - wT * 10f) * MathUtils.degreesToRadians;
            float outerW = (emissivePass ? 3.0f : 4.2f) * wInv + 1.2f;
            float innerW = (emissivePass ? 1.8f : 2.2f) * wInv + 0.8f;

            c1.set(1f, 0.91f, 0.63f, (emissivePass ? 0.76f : 0.95f) * wInv);
            c2.set(1f, 0.59f, 0.14f, (emissivePass ? 0.58f : 0.74f) * wInv);
            for (int i = 0; i < 4; i++) {
                float cAng = i * (MathUtils.PI * 0.5f);
                drawArcPoly(cx, cy, r, cAng - spanRad * 0.5f, cAng + spanRad * 0.5f, 8, outerW, c1);
                if (r > 12f) {
                    drawArcPoly(cx, cy, r - 10f, cAng - spanRad * 0.42f, cAng + spanRad * 0.42f, 6, innerW, c2);
                }
            }

            // 12 radial push force streaks
            for (int s = 0; s < 12; s++) {
                float sa = (s * 30f + (s % 2 == 0 ? 0f : 7f)) * MathUtils.degreesToRadians;
                float cos = MathUtils.cos(sa);
                float sin = MathUtils.sin(sa);
                float hR = maxR * (0.28f + 0.72f * wEase);
                float tR = Math.max(14f, hR - (24f + (s % 3) * 8f) * wInv);
                Color sc = (s % 3 == 0) ? c1 : c2;
                float sw = (s % 3 == 0 ? 2.4f : 1.5f) * (0.5f + 0.5f * wInv);
                shapeDrawer.line(cx + cos * tR, cy + sin * tR, cx + cos * hR, cy + sin * hR, sw, false, sc, sc);
            }
        }

        // Cardinal hydraulic anchor-claw flares (aligns with PerkVfxRenderer.renderSiegeAnchor at 45° diagonals)
        if (timeSec < 0.14f) {
            float fa = 1f - timeSec / 0.14f;
            c3.set(1f, 0.97f, 0.82f, fa * (emissivePass ? 0.82f : 1f));
            float r0 = 20f;
            float r1 = 44f + (1f - fa) * 26f;
            float fw = 4.6f * fa;
            for (int k = 0; k < 4; k++) {
                float ak = (45f + k * 90f) * MathUtils.degreesToRadians;
                float cos = MathUtils.cos(ak);
                float sin = MathUtils.sin(ak);
                shapeDrawer.line(cx + cos * r0, cy + sin * r0, cx + cos * r1, cy + sin * r1, fw, false, c3, c3);
            }
        }
    }

    /** Ground-plane notched AoE indicator for Siege Cannon terminal detonation. */
    void renderCannonShockwaveGround(TransformComponent transform, VfxComponent vfx, float progress,
                                     boolean emissivePass) {
        float maxR = Math.max(12f, vfx.size);
        float timeSec = progress * 0.85f;
        drawNotchedBlastRing(transform.x, transform.y, maxR, timeSec, 0.40f, vfx.color, emissivePass, 1f);
    }

    /** Scorch mark for Siege Cannon terminal detonation (normal alpha ground pass). */
    void renderCannonShockwaveScorch(TransformComponent transform, VfxComponent vfx, float progress) {
        drawScorchDecal(transform.x, transform.y, Math.max(12f, vfx.size), progress, vfx.seed, 1f);
    }

    /** Compact amber 5-puff kinetic burst for Siege Cannon terminal detonation (airborne pass). */
    void renderCannonShockwaveFireball(TransformComponent transform, VfxComponent vfx, float progress,
                                       float crowdAtten) {
        float timeSec = progress * 0.85f;
        if (timeSec >= 0.36f) return;
        float fp = timeSec / 0.36f;
        renderExplosionFireballCore(transform.x, IsoProjection.worldToDisplayY(transform.y) + 12f,
            Math.max(12f, vfx.size), vfx.seed, false, fp, crowdAtten, true);
    }

    /** Compact additive flash core for Siege Cannon terminal detonation. */
    void renderCannonShockwaveFlash(TransformComponent transform, VfxComponent vfx, float progress,
                                    boolean emissivePass, float crowdAtten) {
        float timeSec = progress * 0.85f;
        if (timeSec >= 0.19f) return;
        float fp = timeSec / 0.36f;
        renderExplosionFlashCore(transform.x, IsoProjection.worldToDisplayY(transform.y) + 15f,
            Math.max(12f, vfx.size), vfx.seed, false, fp, emissivePass, crowdAtten, true);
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


    /** Ground-plane scorch mark for explosive_rounds / chain explosions (Pass 1c normal alpha). */
    void renderExplosionScorch(TransformComponent transform, ExplosionComponent exp,
                               float progress, float crowdAtten) {
        float maxR = Math.max(12f, transform.size * 0.5f);
        drawScorchDecal(transform.x, transform.y, maxR, progress, exp != null ? exp.seed : 0f, crowdAtten);
    }

    /** Ground-plane notched AoE indicator matching the blast radius (Pass 1c additive & Emissive). */
    void renderExplosionGround(TransformComponent transform, float progress,
                               boolean emissivePass, float crowdAtten) {
        float maxR = Math.max(12f, transform.size * 0.5f);
        drawNotchedBlastRing(transform.x, transform.y, maxR, progress * 0.36f, 0.36f, EXP_MID, emissivePass, crowdAtten);
    }

    /** Volumetric 2.5D billowing fireball above upright entities (Pass 4, normal alpha blending). */
    void renderExplosionFireball(TransformComponent transform, ExplosionComponent exp,
                                 float progress, float crowdAtten) {
        renderExplosionFireballCore(transform.x, IsoProjection.worldToDisplayY(transform.y) + 12f,
            Math.max(12f, transform.size * 0.5f),
            exp != null ? exp.seed : 0f,
            exp != null && exp.procDepth > 1,
            progress, crowdAtten, false);
    }

    private void renderExplosionFireballCore(float baseX, float baseY, float R, float seed, boolean isChain,
                                             float progress, float crowdAtten, boolean compact) {
        if (progress >= 0.96f || spriteBank == null || spriteBank.contactShadow == null) return;

        float invP = 1f - progress;
        float easeOut = 1f - invP * invP;
        float easeCubic = 1f - invP * invP * invP;
        float pop = MathUtils.clamp(progress / 0.16f, 0f, 1f);
        float popCurve = 0.42f + 0.58f * (1f - (1f - pop) * (1f - pop));

        Texture puffTex = spriteBank.contactShadow;
        int texW = puffTex.getWidth();
        int texH = puffTex.getHeight();
        int puffCount = compact ? 5 : (crowdAtten < 0.52f ? 5 : 7);
        float sizeScale = compact ? 0.64f : 1f;
        float crowdAlpha = 0.78f + 0.22f * crowdAtten;

        for (int i = 0; i < puffCount; i++) {
            boolean isCore = (i == puffCount - 1);
            float h1 = 0.5f + 0.5f * MathUtils.sin(seed * 1.73f + i * 4.17f);
            float h2 = 0.5f + 0.5f * MathUtils.sin(seed * 3.11f + i * 7.31f);
            float localT = MathUtils.clamp(progress * (compact ? 1.24f : 1.12f)
                + (isCore ? -0.10f : 0.04f + 0.14f * (1f - i / (float) puffCount)), 0f, 1f);
            if (localT >= 0.98f) continue;

            float tailShrink = localT > 0.65f ? MathUtils.lerp(1f, 0.72f, (localT - 0.65f) / 0.35f) : 1f;
            float diam = R * sizeScale * (isCore ? 0.80f + 0.14f * h1 : 0.54f + 0.26f * h1)
                * popCurve * (0.94f + 0.26f * easeOut) * tailShrink;
            float half = diam * 0.5f;

            float px = baseX;
            float py = baseY + R * sizeScale * (0.08f + 0.22f * easeOut);
            if (!isCore) {
                float angle = seed * 0.61f + i * 2.3999632f + (h2 - 0.5f) * 0.35f;
                float dist = R * sizeScale * (0.16f + 0.34f * h1) * (0.35f + 0.65f * easeCubic);
                px = baseX + MathUtils.cos(angle) * dist;
                py = baseY + MathUtils.sin(angle) * dist * 0.62f + R * sizeScale * (0.06f + 0.26f * h2) * easeOut + i * 2.2f;
            }

            // Blackbody thermal cooling ramp: incandescent core -> amber -> crimson -> dark charcoal (less smoke if compact)
            if (localT < 0.22f) {
                c1.set(EXP_CORE).lerp(EXP_MID, (localT / 0.22f) * 0.60f);
            } else if (localT < 0.50f) {
                c1.set(EXP_MID).lerp(EXP_OUTER, (localT - 0.22f) / 0.28f);
            } else if (localT < 0.78f && !compact) {
                c1.set(EXP_OUTER).lerp(EXP_SMOKE, (localT - 0.50f) / 0.28f);
            } else {
                c1.set(compact ? EXP_OUTER : EXP_SMOKE);
            }
            if (isCore && localT < 0.45f) {
                c1.lerp(EXP_CORE, (1f - localT / 0.45f) * (isChain ? 0.80f : 0.65f));
            }

            float baseAlpha = isCore ? 0.90f : (compact ? 0.68f : 0.84f);
            float fade = localT < 0.42f ? 1f : (1f - (localT - 0.42f) / 0.58f);
            float alpha = baseAlpha * fade * fade * crowdAlpha;
            if (alpha <= 0.015f) continue;

            // Subtle oval stretch breaks circle uniformity when reusing contactShadow
            float scaleX = 1.0f + (h1 - 0.5f) * 0.28f;
            float scaleY = 1.0f - (h1 - 0.5f) * 0.20f;
            batch.setColor(c1.r, c1.g, c1.b, alpha);
            batch.draw(puffTex, px - half, py - half, half, half, diam, diam, scaleX, scaleY,
                seed * 57.3f + i * 73f, 0, 0, texW, texH, false, false);
        }
        batch.setColor(Color.WHITE);
    }

    /** Additive detonation flash core + starburst flame petals (Pass 4 & airborne Emissive Pass). */
    void renderExplosionFlash(TransformComponent transform, ExplosionComponent exp,
                              float progress, boolean emissivePass, float crowdAtten) {
        renderExplosionFlashCore(transform.x, IsoProjection.worldToDisplayY(transform.y) + 15f,
            Math.max(12f, transform.size * 0.5f),
            exp != null ? exp.seed : 0f,
            exp != null && exp.procDepth > 1,
            progress, emissivePass, crowdAtten, false);
    }

    private void renderExplosionFlashCore(float cx, float cy, float R, float seed, boolean isChain,
                                          float progress, boolean emissivePass, float crowdAtten,
                                          boolean compact) {
        if (progress >= 0.52f) return;
        float sizeScale = compact ? 0.72f : 1f;

        if (spriteBank != null && spriteBank.softCircle != null) {
            float heartT = progress / 0.52f;
            float heartInv = 1f - heartT;
            float diam = R * sizeScale * (0.72f + 0.55f * heartT) * (isChain ? 1.10f : 1.0f)
                * (emissivePass ? 1.15f : 0.92f);
            float half = diam * 0.5f;
            c1.set(EXP_MID).lerp(EXP_CORE, MathUtils.clamp(heartInv * 1.35f, 0f, 1f));
            batch.setColor(c1.r, c1.g, c1.b, (emissivePass ? 0.72f : 0.80f) * heartInv * heartInv * crowdAtten);
            batch.draw(spriteBank.softCircle, cx - half, cy - half + R * sizeScale * 0.08f * heartT, diam, diam);
            batch.setColor(Color.WHITE);
        }

        if (progress < 0.36f) {
            float petalT = progress / 0.36f;
            float petalInv = 1f - petalT;
            float petalAlpha = petalInv * petalInv * (emissivePass ? 0.68f : 0.88f) * crowdAtten;
            float ease = 1f - petalInv * petalInv;
            int petalCount = (compact || crowdAtten < 0.55f) ? 4 : 5;
            c4.set(EXP_MID);
            for (int i = 0; i < petalCount; i++) {
                float hLen = 0.5f + 0.5f * MathUtils.sin(seed * 2.37f + i * 5.13f);
                float hAng = 0.5f + 0.5f * MathUtils.sin(seed * 4.19f + i * 3.71f);
                float angle = seed * 0.43f + (i / (float) petalCount) * MathUtils.PI2 + (hAng - 0.5f) * 0.42f;
                drawFlamePetal(cx, cy, angle, R * sizeScale * (0.48f + 0.46f * hLen) * (0.40f + 0.65f * ease),
                    R * sizeScale * (0.12f + 0.06f * hLen) * (0.45f + 0.55f * petalInv), c4, petalAlpha);
            }
        }
    }

}
