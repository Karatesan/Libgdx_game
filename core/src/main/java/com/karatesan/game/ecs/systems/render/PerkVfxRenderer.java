package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProximityMineComponent;
import com.karatesan.game.ecs.components.combat.projectile.TrailSegmentComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.perks.PainEngineComponent;
import com.karatesan.game.ecs.components.perks.ReactiveArmorComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Reusable-scratch zero-GC procedural renderer for perk world effects (Assassin's Mark, Siege Protocol,
 * Ablative Plates, Pain Engine, Chaos Theory anomaly zones, and Omega Protocol).
 */
final class PerkVfxRenderer {

    private static final float[][] RUNE_STROKES = {
        {0f, -1f, 0f, 1f, -0.7f, -0.5f, 0f, -0.05f, 0f, -0.05f, 0.7f, -0.5f},
        {-0.45f, -1f, -0.45f, 1f, -0.45f, -1f, 0.55f, -0.35f, 0.55f, -0.35f, -0.45f, 0.15f, -0.1f, 0f, 0.6f, 1f},
        {-0.6f, -0.75f, 0.6f, 0.75f, 0.6f, 0.75f, 0.6f, -0.75f, 0.6f, -0.75f, -0.6f, 0.75f, -0.6f, 0.75f, -0.6f, -0.75f},
        {0.45f, -0.65f, -0.35f, -0.65f, -0.35f, -0.65f, -0.65f, 0f, -0.65f, 0f, -0.35f, 0.65f, -0.35f, 0.65f, 0.45f, 0.65f, 0.25f, -0.15f, 0.25f, 0.25f},
        {0f, -1f, 0f, 1f, -0.65f, -0.3f, 0f, -1f, 0f, -1f, 0.65f, -0.3f},
        {0.5f, -0.9f, -0.45f, -0.15f, -0.45f, -0.15f, 0.45f, 0.2f, 0.45f, 0.2f, -0.5f, 0.9f},
        {0f, -1f, 0f, 1f, -0.65f, -0.45f, 0.65f, 0.05f, -0.55f, 0.15f, 0.55f, 0.65f},
        {0f, -0.9f, 0.62f, -0.1f, 0.62f, -0.1f, 0f, 0.65f, 0f, 0.65f, -0.62f, -0.1f, -0.62f, -0.1f, 0f, -0.9f, 0f, 0.65f, 0f, 1.05f},
        {-0.45f, -1f, -0.45f, 1f, -0.45f, -0.6f, 0.6f, -0.95f, -0.45f, 0f, 0.45f, -0.3f},
        {-0.55f, -0.7f, 0.55f, 0.85f, 0.55f, -0.7f, -0.55f, 0.85f},
        {-0.45f, -1f, -0.45f, 1f, -0.45f, -1f, 0.5f, -0.48f, 0.5f, -0.48f, -0.45f, 0f, -0.45f, 0f, 0.55f, 0.48f, 0.55f, 0.48f, -0.45f, 1f},
        {-0.55f, -0.85f, 0.55f, -0.85f, 0f, -0.85f, 0f, 0.85f, -0.55f, 0.2f, 0.55f, 0.2f}
    };

    private static final float[] SPIRAL_R_T = new float[10];
    static {
        for (int i = 0; i < SPIRAL_R_T.length; i++) {
            SPIRAL_R_T[i] = (float) Math.pow((i + 1) / 10f, 0.88f);
        }
    }

    private final SpriteBatch batch;
    private final ShapeDrawer shapeDrawer;
    private final SpriteBank spriteBank;
    private final Color c1 = new Color();
    private final Color c2 = new Color();
    private final Color c3 = new Color();
    private final Color c4 = new Color();

    PerkVfxRenderer(SpriteBatch batch, ShapeDrawer shapeDrawer, SpriteBank spriteBank) {
        this.batch = batch;
        this.shapeDrawer = shapeDrawer;
        this.spriteBank = spriteBank;
    }

    void renderGroundStatusOverlays(Array<Entity> uprightEntities) {
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity entity = uprightEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            TransformComponent transform = Mappers.transform.get(entity);

            if (visual.id == VisualId.ENEMY) {
                EnemyComponent enemy = Mappers.enemy.get(entity);
                if (enemy != null) {
                    if (enemy.isFrozen()) {
                        shapeDrawer.setColor(0.70f, 0.96f, 1.0f, 0.88f);
                        shapeDrawer.circle(transform.x, transform.y, transform.size * 0.5f + 2f, 2f);
                    }
                    if (enemy.isAssassinsMarked) {
                        renderAssassinsMark(transform, visual.stateTime);
                    }
                    if (enemy.isVulnerable()) {
                        shapeDrawer.setColor(0.48f, 0.86f, 0.96f, 0.68f);
                        shapeDrawer.circle(transform.x, transform.y, transform.size * 0.5f + 3.5f, 1.5f);
                    }
                }
                continue;
            }

            if (visual.id == VisualId.PLAYER) {
                SiegeProtocolComponent siege = Mappers.siegeProtocol.get(entity);
                boolean isSiegeDeployed = (siege != null && siege.deployed);
                float ringSize = transform.size * IsoProjection.PLAYER_VISUAL_RING_SCALE;

                if (Mappers.invincibility.has(entity)) {
                    float pulse = 0.5f + 0.5f * MathUtils.sin(visual.stateTime * 36f);
                    c1.set(1f, 0.25f + 0.75f * pulse, 0.25f + 0.75f * pulse, 0.85f);
                    shapeDrawer.setColor(c1);
                    shapeDrawer.circle(transform.x, transform.y, ringSize * 0.5f + 4f, 2.2f);
                }
                if (isSiegeDeployed) {
                    renderSiegeAnchor(transform, visual.stateTime, ringSize);
                }
                ReactiveArmorComponent reactive = Mappers.reactiveArmor.get(entity);
                if (reactive != null && reactive.maxPlates > 0) {
                    renderAblativePlates(transform, reactive, ringSize);
                }
                PainEngineComponent pain = Mappers.painEngine.get(entity);
                if (pain != null) {
                    renderPainEngineCharge(transform, pain, visual.stateTime, ringSize);
                }
                OmegaProtocolComponent omega = Mappers.omegaProtocol.get(entity);
                if (omega != null) {
                    renderOmegaGroundEffect(transform, omega, visual.stateTime, ringSize, false);
                }
            }
        }
    }

    private void renderAssassinsMark(TransformComponent transform, float stateTime) {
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


    private void renderSiegeAnchor(TransformComponent transform, float stateTime, float visualSize) {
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

    void renderProximityMine(TransformComponent transform, ProximityMineComponent mine, float stateTime,
                             boolean emissivePass) {
        if (mine == null) return;
        if (emissivePass) {
            float pulse = 0.5f + 0.5f * MathUtils.sin(stateTime * 10f);
            c1.set(1f, 0.35f, 0.18f, 0.35f + 0.35f * pulse);
            shapeDrawer.setColor(c1);
            shapeDrawer.filledCircle(transform.x, transform.y, Math.max(4f, transform.size * 0.28f));
            return;
        }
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

    private void renderAblativePlates(TransformComponent transform,
                                      ReactiveArmorComponent reactive,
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

    private void renderPainEngineCharge(TransformComponent transform,
                                        PainEngineComponent pain,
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

    private void drawGroundMistRing(Texture wispy, float cx, float cy, float ringRadius, float rotRad,
                                    Color colA, Color colB, int count, float puffSize, float alpha,
                                    float stateTime) {
        if (wispy == null || alpha <= 0.006f || puffSize <= 2f || count <= 0) return;
        int tw = wispy.getWidth();
        int th = wispy.getHeight();
        float half = puffSize * 0.5f;
        float step = MathUtils.PI2 / count;
        for (int i = 0; i < count; i++) {
            float ang = rotRad + i * step;
            float wobble = MathUtils.sin(stateTime * 0.85f + i * 2.1f) * 4.5f;
            float r = ringRadius + wobble;
            float px = cx + MathUtils.cos(ang) * r;
            float py = cy + MathUtils.sin(ang) * r;
            float a = MathUtils.clamp(alpha * (0.74f + 0.26f * MathUtils.sin(stateTime * 1.15f + i * 1.7f)), 0f, 1f);
            Color col = (i % 2 == 0) ? colA : colB;
            batch.setColor(col.r, col.g, col.b, a);
            batch.draw(wispy, px - half, py - half, half, half, puffSize, puffSize,
                1f, 1f, (ang * 0.7f + i) * MathUtils.radiansToDegrees, 0, 0, tw, th, false, false);
        }
        batch.setColor(Color.WHITE);
    }

    private void drawDashedCircle(float cx, float cy, float radius, int dashes, float lineWidth, Color color) {
        if (dashes <= 0 || radius <= 1f || color.a <= 0.008f) return;
        float slot = 360f / dashes;
        float span = slot * 0.48f;
        for (int i = 0; i < dashes; i++) {
            drawArcSegments(cx, cy, radius, i * slot, span, 1, lineWidth, color);
        }
    }

    private void drawGlyphLine(float gx, float gy, float cos, float sin, float s,
                               float x0, float y0, float x1, float y1, float lw, Color color) {
        float lx0 = x0 * s, ly0 = y0 * s;
        float lx1 = x1 * s, ly1 = y1 * s;
        shapeDrawer.line(
            gx + lx0 * cos - ly0 * sin, gy + lx0 * sin + ly0 * cos,
            gx + lx1 * cos - ly1 * sin, gy + lx1 * sin + ly1 * cos,
            lw, false, color, color);
    }

    private void drawRuneGlyphById(float gx, float gy, float cos, float sin, int id,
                                   float s, float lw, Color color) {
        float[] segs = RUNE_STROKES[id % RUNE_STROKES.length];
        for (int i = 0; i < segs.length; i += 4) {
            drawGlyphLine(gx, gy, cos, sin, s, segs[i], segs[i + 1], segs[i + 2], segs[i + 3], lw, color);
        }
    }

    private void drawRunicFrostRing(float cx, float cy, float r, float rotRad, float alpha,
                                    float warpFlash, boolean compact, boolean emissivePass) {
        if (alpha <= 0.01f || r <= 6f) return;
        float rInner = compact ? r * 0.84f : r * 0.78f;

        if (!emissivePass) {
            c1.set(0.92f, 0.98f, 1.00f, (0.84f + 0.14f * warpFlash) * alpha);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, r, (compact ? 1.9f : 2.1f) + 0.8f * warpFlash);

            c2.set(0.74f, 0.94f, 1.00f, (0.64f + 0.24f * warpFlash) * alpha);
            shapeDrawer.setColor(c2);
            if (!compact) {
                shapeDrawer.circle(cx, cy, r * 0.955f, 1.25f);
            }

            c1.set(0.92f, 0.98f, 1.00f, (0.72f + 0.20f * warpFlash) * alpha);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, rInner, (compact ? 1.4f : 1.6f) + 0.6f * warpFlash);

            if (!compact) {
                c2.set(0.74f, 0.94f, 1.00f, (0.36f + 0.22f * warpFlash) * alpha);
                shapeDrawer.setColor(c2);
                shapeDrawer.circle(cx, cy, rInner * 0.94f, 1.0f);
            }

            if (!compact || r > 28f) {
                int slots = compact ? 12 : 20;
                float rGlyph = compact ? r * 0.92f : r * 0.865f;
                float glyphSize = compact ? Math.min(4.8f, r * 0.052f) : 5.1f;
                float step = MathUtils.PI2 / slots;
                c1.set(0.92f, 0.98f, 1.00f, (0.78f + 0.20f * warpFlash) * alpha);
                c2.set(0.74f, 0.94f, 1.00f, 0.85f * alpha);
                for (int i = 0; i < slots; i++) {
                    float ang = rotRad + i * step;
                    float gx = cx + MathUtils.cos(ang) * rGlyph;
                    float gy = cy + MathUtils.sin(ang) * rGlyph;
                    float gRot = ang + MathUtils.HALF_PI;
                    float cos = MathUtils.cos(gRot);
                    float sin = MathUtils.sin(gRot);
                    if (!compact && i % 5 == 0) {
                        drawGlyphLine(gx, gy, cos, sin, glyphSize, -0.75f, -1.05f, -0.75f, 1.05f, 1.35f, c2);
                        drawGlyphLine(gx, gy, cos, sin, glyphSize, 0f, -1.25f, 0f, 1.25f, 1.35f, c2);
                        drawGlyphLine(gx, gy, cos, sin, glyphSize, 0.75f, -1.05f, 0.75f, 1.05f, 1.35f, c2);
                    } else {
                        drawRuneGlyphById(gx, gy, cos, sin, i + (compact ? 2 : 3), glyphSize,
                            compact ? 1.2f : 1.4f, c1);
                    }
                }
            }
        } else {
            c1.set(0.44f, 0.84f, 0.96f, (0.55f + 0.36f * warpFlash) * alpha);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, r, (compact ? 4.8f : 5.8f) + 3.0f * warpFlash);

            c2.set(0.74f, 0.94f, 1.00f, (0.48f + 0.34f * warpFlash) * alpha);
            shapeDrawer.setColor(c2);
            shapeDrawer.circle(cx, cy, rInner, (compact ? 2.4f : 3.0f) + 1.8f * warpFlash);

            if (warpFlash > 0.04f && !compact) {
                float br = r * (0.28f + 0.72f * (1f - warpFlash));
                c3.set(0.92f, 0.98f, 1.00f, 0.78f * warpFlash * alpha);
                shapeDrawer.setColor(c3);
                shapeDrawer.circle(cx, cy, br, 2.8f * warpFlash + 1f);
            }
        }
    }

    private void drawCollapsingSpiralVortex(float cx, float cy, float outerR, float coreR,
                                            float spinDeg, float shrinkT, float charge,
                                            float alpha, boolean emissivePass) {
        if (alpha <= 0.01f || outerR <= coreR + 1f) return;

        if (!emissivePass) {
            c2.set(0.42f, 0.18f, 0.78f, 1f);
            c3.set(0.72f, 0.36f, 0.94f, 1f);
            float warmMix = MathUtils.clamp(shrinkT, 0f, 1f);
            float hiR = MathUtils.lerp(0.96f, 1.00f, warmMix);
            float hiG = MathUtils.lerp(0.84f, 0.86f, warmMix);
            float hiB = MathUtils.lerp(1.00f, 0.76f, warmMix);

            for (int arm = 0; arm < 3; arm++) {
                float armDeg = spinDeg + arm * 120f;
                float prevX = cx + MathUtils.cosDeg(armDeg) * outerR;
                float prevY = cy + MathUtils.sinDeg(armDeg) * outerR;
                for (int s = 1; s <= 10; s++) {
                    float u = s / 10f;
                    float env = MathUtils.sin(u * MathUtils.PI);
                    float rr = MathUtils.lerp(outerR, coreR, SPIRAL_R_T[s - 1]);
                    float deg = armDeg - u * (115f + 60f * shrinkT);
                    float nx = cx + MathUtils.cosDeg(deg) * rr;
                    float ny = cy + MathUtils.sinDeg(deg) * rr;

                    c1.set(c2).lerp(c3, u);
                    c1.a = env * (0.58f + 0.22f * charge) * alpha;
                    float wakeW = Math.max(0.9f, MathUtils.lerp(1.0f, 6.8f, env) * (1f - 0.50f * shrinkT));
                    shapeDrawer.line(prevX, prevY, nx, ny, wakeW, false, c1, c1);

                    c4.set(hiR, hiG, hiB, env * (0.72f + 0.22f * charge) * alpha);
                    float filW = Math.max(0.6f, (0.9f + 1.7f * env) * (1f - 0.42f * shrinkT));
                    shapeDrawer.line(prevX, prevY, nx, ny, filW, false, c4, c4);

                    prevX = nx;
                    prevY = ny;
                }
            }

            c1.set(0.96f, 0.84f, 1.00f, 0.42f * alpha);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, outerR, 1.35f);
        } else {
            c1.set(0.72f, 0.36f, 0.94f, 0.45f * alpha);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, outerR, 3.0f * (1f - 0.38f * shrinkT));
        }
    }

    private void drawSingularityCore(Texture soft, float cx, float cy, float baseCoreR,
                                     float charge, float pinch, float alpha, float stateTime, boolean emissivePass) {
        if (alpha <= 0.01f) return;
        float coreR = baseCoreR * (0.55f + 0.45f * alpha) * (1f - 0.34f * pinch);
        float dopplerDeg = (-stateTime * 66f) + 28f;
        float dopplerSpan = 140f + 100f * pinch;
        float hotMix = MathUtils.clamp(charge * 0.45f + pinch * 0.55f, 0f, 1f);
        float hiR = MathUtils.lerp(0.96f, 1.00f, hotMix);
        float hiG = MathUtils.lerp(0.84f, 0.86f, hotMix);
        float hiB = MathUtils.lerp(1.00f, 0.76f, hotMix);

        if (!emissivePass) {
            c1.set(0.05f, 0.02f, 0.11f, 0.99f * alpha);
            shapeDrawer.setColor(c1);
            shapeDrawer.filledCircle(cx, cy, coreR);

            c2.set(0.72f, 0.36f, 0.94f, (0.72f + 0.22f * pinch) * alpha);
            shapeDrawer.setColor(c2);
            shapeDrawer.circle(cx, cy, coreR + 1.5f, 2.3f + 1.1f * charge + 1.5f * pinch);

            c3.set(hiR, hiG, hiB, 0.96f * alpha);
            drawArcSegments(cx, cy, coreR + 1.5f, dopplerDeg, dopplerSpan, 14,
                3.0f + 1.3f * charge + 1.8f * pinch, c3);

            if (pinch > 0.05f && soft != null) {
                float pg = coreR * (3.6f + 2.2f * pinch);
                batch.setColor(hiR, hiG, hiB, 0.56f * pinch * alpha);
                batch.draw(soft, cx - pg * 0.5f, cy - pg * 0.5f, pg, pg);
                batch.setColor(Color.WHITE);
            }

            if (charge > 0.02f && pinch < 0.7f) {
                c4.set(1.00f, 0.86f, 0.76f, 0.68f * (1f - pinch) * alpha);
                drawArcSegments(cx, cy, coreR + 6.0f, 90f, -360f * charge, 16, 1.6f, c4);
            }
        } else {
            if (soft != null) {
                float g1 = coreR * (4.2f + 2.4f * pinch);
                batch.setColor(0.72f, 0.36f, 0.94f, (0.46f + 0.26f * charge + 0.32f * pinch) * alpha);
                batch.draw(soft, cx - g1 * 0.5f, cy - g1 * 0.5f, g1, g1);

                float g2 = coreR * (2.5f + 1.5f * pinch);
                batch.setColor(hiR, hiG, hiB, (0.34f + 0.45f * pinch) * alpha);
                batch.draw(soft, cx - g2 * 0.5f, cy - g2 * 0.5f, g2, g2);
                batch.setColor(Color.WHITE);
            }
            c3.set(hiR, hiG, hiB, 0.85f * alpha);
            drawArcSegments(cx, cy, coreR + 1.5f, dopplerDeg, dopplerSpan, 14,
                3.0f + 2.0f * pinch, c3);
        }
    }

    void renderAnomalyZone(TransformComponent transform, AnomalyZoneComponent zone,
                           LifeTimeComponent life, float stateTime, boolean emissivePass) {
        if (zone == null || zone.radius <= 0f) return;

        float progress = (life != null && life.maxTime > 0f)
            ? MathUtils.clamp(1f - (life.timer / life.maxTime), 0f, 1f)
            : 0f;
        float spawnIn = MathUtils.clamp(stateTime / 0.14f, 0f, 1f);
        float popScale = 0.55f + 0.45f * (1f - (1f - spawnIn) * (1f - spawnIn));
        float cx = transform.x;
        float cy = transform.y;
        float radius = (zone.type == AnomalyZoneComponent.AnomalyType.PARADOX_COLLAPSE)
            ? zone.radius
            : zone.radius * popScale;
        Texture soft = (spriteBank != null) ? spriteBank.softCircle : null;
        Texture wispy = (spriteBank != null) ? spriteBank.wispyCloud : null;

        switch (zone.type) {
            case GRAVITY_WELL -> renderSingularityZone(soft, wispy, cx, cy, radius, zone, progress, spawnIn, stateTime, emissivePass);
            case TIME_BUBBLE -> renderChronoRiftZone(soft, wispy, cx, cy, radius, zone, life, spawnIn, stateTime, emissivePass);
            case PARADOX_COLLAPSE -> renderParadoxCollapseZone(soft, wispy, cx, cy, radius, zone, progress, stateTime, emissivePass);
        }
    }

    private void renderSingularityZone(Texture soft, Texture wispy, float cx, float cy, float radius,
                                       AnomalyZoneComponent zone, float progress, float spawnIn,
                                       float stateTime, boolean emissivePass) {
        float charge = zone.getChargeRatio();
        float shrinkT = MathUtils.clamp(progress / 0.90f, 0f, 1f);
        float pinch = progress > 0.90f ? MathUtils.clamp((progress - 0.90f) / 0.10f, 0f, 1f) : 0f;
        float baseCoreR = 13f + 6.5f * charge;
        float easeR = (float) Math.pow(shrinkT, 1.52f);
        float curOuterR = MathUtils.lerp(radius, baseCoreR * 0.88f, easeR);
        float spinDeg = -(shrinkT * 185f + shrinkT * shrinkT * 310f + stateTime * 28f);
        float vortexAlpha = (shrinkT < 0.82f ? 1f : (1f - (shrinkT - 0.82f) / 0.18f)) * spawnIn;

        if (!emissivePass) {
            c1.set(0.72f, 0.36f, 0.94f, 0.34f * (1f - pinch) * spawnIn);
            drawDashedCircle(cx, cy, radius, 20, 1.3f, c1);

            if (shrinkT < 0.99f) {
                c2.set(0.42f, 0.18f, 0.78f, 1f);
                c3.set(0.86f, 0.44f, 0.86f, 1f);
                drawGroundMistRing(wispy, cx, cy, curOuterR * 0.65f,
                    spinDeg * MathUtils.degreesToRadians * 0.85f, c2, c3, 8,
                    MathUtils.lerp(88f, 22f, easeR), 0.36f * vortexAlpha, stateTime);

                if (soft != null) {
                    float d = curOuterR * 2.1f;
                    batch.setColor(0.24f, 0.08f, 0.48f, 0.42f * vortexAlpha);
                    batch.draw(soft, cx - d * 0.5f, cy - d * 0.5f, d, d);
                    float darkD = baseCoreR * 3.0f;
                    batch.setColor(0.05f, 0.02f, 0.11f, 0.70f * spawnIn);
                    batch.draw(soft, cx - darkD * 0.5f, cy - darkD * 0.5f, darkD, darkD);
                    batch.setColor(Color.WHITE);
                }
            }
        }

        if (shrinkT < 0.99f) {
            drawCollapsingSpiralVortex(cx, cy, curOuterR, baseCoreR * 0.92f,
                spinDeg, shrinkT, charge, vortexAlpha, emissivePass);
        }

        drawSingularityCore(soft, cx, cy, baseCoreR, charge, pinch, spawnIn, stateTime, emissivePass);
    }

    private void renderChronoRiftZone(Texture soft, Texture wispy, float cx, float cy, float radius,
                                      AnomalyZoneComponent zone, LifeTimeComponent life, float spawnIn,
                                      float stateTime, boolean emissivePass) {
        float fadeOut = (life != null && life.maxTime > 0f)
            ? MathUtils.clamp(life.timer / Math.min(0.35f, life.maxTime), 0f, 1f)
            : 1f;
        float alpha = spawnIn * fadeOut;
        float warpFlash = MathUtils.clamp(zone.warpFlashTimer / 0.22f, 0f, 1f);
        float rotOuter = stateTime * 0.14f;

        if (!emissivePass) {
            c2.set(0.44f, 0.84f, 0.96f, 1f);
            c3.set(0.18f, 0.56f, 0.78f, 1f);
            drawGroundMistRing(wispy, cx, cy, radius * 0.96f, stateTime * 0.12f,
                c2, c3, 10, 94f, (0.28f + 0.12f * warpFlash) * alpha, stateTime);
            drawGroundMistRing(wispy, cx, cy, radius * 0.68f, -stateTime * 0.10f,
                c3, c2, 6, 76f, 0.15f * alpha, stateTime);

            if (soft != null) {
                float d = radius * 1.95f;
                batch.setColor(0.18f, 0.56f, 0.78f, (0.20f + 0.12f * warpFlash) * alpha);
                batch.draw(soft, cx - d * 0.5f, cy - d * 0.5f, d, d);
                batch.setColor(Color.WHITE);
            }
        } else if (soft != null) {
            float d = radius * (1.05f + 0.25f * warpFlash);
            batch.setColor(0.18f, 0.56f, 0.78f, (0.20f + 0.26f * warpFlash) * alpha);
            batch.draw(soft, cx - d * 0.5f, cy - d * 0.5f, d, d);
            batch.setColor(Color.WHITE);
        }

        drawRunicFrostRing(cx, cy, radius, rotOuter, alpha, warpFlash, false, emissivePass);

        if (!emissivePass) {
            c4.set(0.92f, 0.98f, 1.00f, 1f);
            for (int i = 0; i < 6; i++) {
                float a = -stateTime * 0.11f + i * 1.0472f + MathUtils.sin(stateTime * 0.8f + i) * 0.18f;
                float d = radius * (0.24f + 0.40f * ((i * 0.37f) % 1f));
                float pulse = 0.5f + 0.5f * MathUtils.sin(stateTime * 2.5f + i * 1.7f);
                c4.a = (0.35f + 0.45f * pulse) * alpha;
                shapeDrawer.setColor(c4);
                shapeDrawer.filledCircle(cx + MathUtils.cos(a) * d, cy + MathUtils.sin(a) * d, 1.4f + 0.7f * pulse);
            }
        }
    }

    private void drawMergingEclipseContour(float cx, float cy, float bodyR, float lobeOffset,
                                           float waistPinch, float axisRad, float lineWidth,
                                           float alpha, float hiR, float hiG, float hiB) {
        if (alpha <= 0.01f || bodyR <= 2f) return;
        final int segments = 36;
        float cosA = MathUtils.cos(axisRad);
        float sinA = MathUtils.sin(axisRad);
        float majorR = bodyR + lobeOffset;

        float prevX = cx + majorR * cosA;
        float prevY = cy + majorR * sinA;
        c1.set(hiR, hiG, hiB, alpha);

        for (int i = 1; i <= segments; i++) {
            float theta = (i / (float) segments) * MathUtils.PI2;
            float ct = MathUtils.cos(theta);
            float st = MathUtils.sin(theta);
            float lx = ct * majorR;
            float ly = st * bodyR * (1f - waistPinch * st * st);
            float nx = cx + lx * cosA - ly * sinA;
            float ny = cy + lx * sinA + ly * cosA;

            float mix = 0.5f + 0.5f * ct; // 1 = Singularity side (violet-gold), 0 = Rift side (frost-cyan)
            c2.set(
                MathUtils.lerp(0.76f, hiR, mix),
                MathUtils.lerp(0.96f, hiG, mix),
                MathUtils.lerp(1.00f, hiB, mix),
                alpha);
            shapeDrawer.line(prevX, prevY, nx, ny, lineWidth, false, c1, c2);
            prevX = nx;
            prevY = ny;
            c1.set(c2);
        }
    }

    private void renderParadoxCollapseZone(Texture soft, Texture wispy, float cx, float cy, float radius,
                                           AnomalyZoneComponent zone, float progress,
                                           float stateTime, boolean emissivePass) {
        // Organic Twin-Orbital Eclipse (~1.20s): binary flight (0-52%), peanut->oval->circle merger (52-84%), pinch + flare (84-100%)
        float approachT = MathUtils.clamp(progress / 0.84f, 0f, 1f);
        float smoothApproach = approachT * approachT * (3f - 2f * approachT);
        float decay = 1f - smoothApproach;
        float sweepRad = approachT * 2.6f + Math.max(0f, progress - 0.84f) * 1.4f;
        float cosS = MathUtils.cos(sweepRad);
        float sinS = MathUtils.sin(sweepRad);

        float sox = zone.singStartOffsetX * decay;
        float soy = zone.singStartOffsetY * decay;
        float ox = sox * cosS - soy * sinS;
        float oy = sox * sinS + soy * cosS;
        float vx = cx + ox;
        float vy = cy + oy;
        float rx = cx - ox;
        float ry = cy - oy;

        float baseAxisRad = MathUtils.atan2(zone.singStartOffsetY, zone.singStartOffsetX);
        float axisRad = baseAxisRad + sweepRad;
        float curHalfDist = (float) Math.sqrt(ox * ox + oy * oy);

        float pinch = progress > 0.84f ? (progress - 0.84f) / 0.16f : 0f;
        float pinchScale = 1f - 0.38f * pinch;
        float bodyR = MathUtils.lerp(14f, 30f, smoothApproach) * pinchScale;

        // Geometry-driven organic merger: skin wraps both bodies as soon as their rims approach, morphing peanut -> oval -> circle
        float touchRatio = curHalfDist / Math.max(1f, bodyR * 1.85f);
        float contourAlpha = MathUtils.clamp(1.25f - touchRatio, 0f, 1f);
        float sepNorm = MathUtils.clamp(curHalfDist / Math.max(1f, bodyR * 1.50f), 0f, 1f);
        float waistPinch = sepNorm * 0.48f;
        float fadeIn = MathUtils.clamp(progress / 0.08f, 0f, 1f);

        if (!emissivePass) {
            c2.set(0.44f, 0.84f, 0.96f, 1f);
            c3.set(0.72f, 0.36f, 0.94f, 1f);
            drawGroundMistRing(wispy, cx, cy, MathUtils.lerp(radius * 0.82f, bodyR * 1.15f, smoothApproach),
                -sweepRad * 0.55f, c2, c3, 8, MathUtils.lerp(82f, 30f, smoothApproach), 0.34f * fadeIn, stateTime);
            if (soft != null) {
                float d = MathUtils.lerp(radius * 1.75f, bodyR * 4.0f, smoothApproach);
                batch.setColor(0.24f, 0.08f, 0.48f, (0.24f + 0.38f * progress) * fadeIn);
                batch.draw(soft, cx - d * 0.5f, cy - d * 0.5f, d, d);
                batch.setColor(Color.WHITE);
            }
        }

        // Phase 1 & 2: Both anomalies continuously spiral inward & shrink directly onto the merging circle
        float parentAlpha = (progress < 0.82f ? 0.95f : MathUtils.clamp(1f - (progress - 0.82f) / 0.14f, 0f, 1f)) * fadeIn;
        if (parentAlpha > 0.01f) {
            float tetherFade = MathUtils.clamp((curHalfDist - bodyR * 0.75f) / Math.max(1f, bodyR * 1.25f), 0f, 1f);
            if (tetherFade > 0.02f) {
                float tetherAlpha = tetherFade * (emissivePass ? 0.68f : 0.50f) * fadeIn;
                c2.set(0.72f, 0.36f, 0.94f, tetherAlpha);
                c3.set(0.44f, 0.84f, 0.96f, tetherAlpha);
                shapeDrawer.line(vx, vy, rx, ry, emissivePass ? 3.2f : 1.8f, false, c2, c3);
            }

            float maxStartR = radius * 0.54f;
            float startSingR = Math.min(zone.singStartRadius > 0f ? zone.singStartRadius : maxStartR, maxStartR);
            float startRiftR = Math.min(zone.riftStartRadius > 0f ? zone.riftStartRadius : maxStartR, maxStartR);
            float singR = MathUtils.lerp(startSingR, bodyR * 1.28f, smoothApproach);
            float riftR = MathUtils.lerp(startRiftR, bodyR * 1.12f, smoothApproach);
            float spinDeg = -(approachT * 360f + approachT * approachT * 420f);

            drawCollapsingSpiralVortex(vx, vy, singR, Math.max(9f, bodyR * 0.75f),
                spinDeg, approachT * 0.80f, 0.85f, parentAlpha, emissivePass);
            drawRunicFrostRing(rx, ry, riftR, -sweepRad * 0.75f, parentAlpha, approachT * 0.55f, true, emissivePass);
        }

        // Moving parent cores that physically overlap and coalesce into the unified dark circle
        float hiR = MathUtils.lerp(0.96f, 1.00f, progress);
        float hiG = MathUtils.lerp(0.84f, 0.86f, progress);
        float hiB = MathUtils.lerp(1.00f, 0.76f, progress);
        if (!emissivePass) {
            // Singularity dark core travels continuously from (vx, vy) into (cx, cy)
            c1.set(0.05f, 0.02f, 0.11f, 0.98f * fadeIn);
            shapeDrawer.setColor(c1);
            shapeDrawer.filledCircle(vx, vy, bodyR);

            // Chrono Rift core smoothly transitions from icy frost into the merging dark void
            float soloAlpha = (1f - contourAlpha) * fadeIn;
            if (soloAlpha > 0.02f) {
                c2.set(0.74f, 0.95f, 1.00f, 0.55f * soloAlpha);
                shapeDrawer.setColor(c2);
                shapeDrawer.filledCircle(rx, ry, bodyR * 0.52f);

                // Individual Singularity rim while separate, smoothly handed off to the merged contour
                c3.set(hiR, hiG, hiB, 0.90f * soloAlpha);
                shapeDrawer.setColor(c3);
                shapeDrawer.circle(vx, vy, bodyR + 1.2f, 2.2f);
            }
            if (contourAlpha > 0.01f) {
                c1.set(0.05f, 0.02f, 0.11f, 0.98f * contourAlpha);
                shapeDrawer.setColor(c1);
                shapeDrawer.filledCircle(rx, ry, bodyR);
                float neckR = bodyR * MathUtils.lerp(0.58f, 1.0f, 1f - sepNorm);
                shapeDrawer.filledCircle(cx, cy, neckR);

                // Liquid peanut -> oval -> perfect circle dual-tone eclipse rim
                drawMergingEclipseContour(cx, cy, bodyR + 1.4f, curHalfDist, waistPinch, axisRad,
                    2.6f + 1.8f * progress + 1.2f * pinch, 0.95f * contourAlpha, hiR, hiG, hiB);
            }
        } else {
            if (soft != null) {
                float singGlow = bodyR * (3.6f + 2.2f * pinch);
                batch.setColor(0.72f, 0.36f, 0.94f, (0.42f + 0.36f * pinch) * fadeIn);
                batch.draw(soft, vx - singGlow * 0.5f, vy - singGlow * 0.5f, singGlow, singGlow);

                float riftGlow = bodyR * (3.0f + 1.6f * pinch);
                batch.setColor(0.44f, 0.84f, 0.96f, (0.34f + 0.28f * pinch) * fadeIn);
                batch.draw(soft, rx - riftGlow * 0.5f, ry - riftGlow * 0.5f, riftGlow, riftGlow);

                if (contourAlpha > 0.01f) {
                    float hotGlow = bodyR * (2.2f + 1.4f * pinch);
                    batch.setColor(hiR, hiG, hiB, (0.35f + 0.52f * pinch) * contourAlpha);
                    batch.draw(soft, cx - hotGlow * 0.5f, cy - hotGlow * 0.5f, hotGlow, hotGlow);
                }
                batch.setColor(Color.WHITE);
            }
            if (contourAlpha > 0.01f) {
                drawMergingEclipseContour(cx, cy, bodyR + 1.4f, curHalfDist, waistPinch, axisRad,
                    4.0f + 2.6f * pinch, 0.78f * contourAlpha, hiR, hiG, hiB);
            }
        }

        // Phase 3: 4-point star-flare eclipse cross during final pinch
        if (pinch > 0.05f) {
            float fl = radius * 0.75f * pinch;
            c4.set(1.00f, 0.86f, 0.76f, 0.95f * pinch);
            float w = (emissivePass ? 6.0f : 2.8f) * pinch;
            shapeDrawer.line(cx - fl, cy, cx + fl, cy, w, false, c4, c4);
            shapeDrawer.line(cx, cy - fl * 0.75f, cx, cy + fl * 0.75f, w, false, c4, c4);
        }
    }

    void renderWarpBulletOverlay(TransformComponent transform, BulletComponent bullet, boolean emissivePass) {
        if (bullet == null || !bullet.warpCharged) return;
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float tailLen = Math.max(18f, transform.size * 2.6f);
        float w = Math.max(2.2f, transform.size * (emissivePass ? 0.42f : 0.30f));

        c1.set(0.68f, 0.94f, 1.00f, emissivePass ? 0.84f : 0.78f);
        c2.set(0.56f, 0.42f, 0.92f, 0.0f);
        shapeDrawer.line(transform.x, transform.y,
            transform.x - cos * tailLen, transform.y - sin * tailLen, w, false, c1, c2);

        if (emissivePass) {
            c3.set(0.94f, 0.99f, 1.00f, 0.92f);
            shapeDrawer.setColor(c3);
            shapeDrawer.filledCircle(transform.x, transform.y, Math.max(2.6f, transform.size * 0.35f));
        }
    }


    /**
     * Renders ground-plane Omega Protocol effects (orbital track & turret contact shadows,
     * champagne-gold Lance targeting ring, overhauled multi-layer Reactor containment field,
     * and faded-pastel cooldown recharge arc).
     */
    void renderOmegaGroundEffect(TransformComponent transform, OmegaProtocolComponent omega, float stateTime,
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
    void renderOmegaElevatedEffect(TransformComponent transform, OmegaProtocolComponent omega,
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


    void renderBulletTrail(TrailSegmentComponent seg, LifeTimeComponent life, boolean emissivePass) {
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

}
