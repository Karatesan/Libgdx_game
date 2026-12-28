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
                        shapeDrawer.setColor(0.32f, 0.95f, 1.0f, 0.72f);
                        shapeDrawer.circle(transform.x, transform.y, transform.size * 0.5f + 3.5f, 1.6f);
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
        float radius = zone.radius * popScale;
        Texture soft = (spriteBank != null) ? spriteBank.softCircle : null;

        switch (zone.type) {
            case GRAVITY_WELL -> renderSingularityZone(soft, cx, cy, radius, zone, progress, spawnIn, stateTime, emissivePass);
            case TIME_BUBBLE -> renderChronoRiftZone(soft, cx, cy, radius, zone, life, spawnIn, stateTime, emissivePass);
            case PARADOX_COLLAPSE -> renderParadoxCollapseZone(soft, cx, cy, radius, zone, progress, stateTime, emissivePass);
        }
    }

    private void renderSingularityZone(Texture soft, float cx, float cy, float radius,
                                       AnomalyZoneComponent zone, float progress, float spawnIn,
                                       float stateTime, boolean emissivePass) {
        float charge = zone.getChargeRatio();
        float collapseLead = progress > 0.72f ? (progress - 0.72f) / 0.28f : 0f;
        float collapsePulse = 1f + collapseLead * 0.14f * MathUtils.sin(stateTime * 42f);
        float coreRadius = (9f + 9f * charge + 6f * collapseLead) * collapsePulse;

        if (!emissivePass) {
            if (soft != null) {
                float d = radius * 2.15f;
                batch.setColor(0.28f, 0.05f, 0.56f, (0.34f + 0.16f * charge) * spawnIn);
                batch.draw(soft, cx - d * 0.5f, cy - d * 0.5f, d, d);
                float midD = radius * 1.1f;
                batch.setColor(0.06f, 0.01f, 0.14f, 0.62f * spawnIn);
                batch.draw(soft, cx - midD * 0.5f, cy - midD * 0.5f, midD, midD);
                batch.setColor(Color.WHITE);
            }

            // Outer warped gravity rim
            c1.set(0.68f, 0.24f, 1.0f, (0.58f + 0.28f * collapseLead) * spawnIn);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, radius, 1.9f + 0.8f * charge);

            // 4 logarithmic-style accretion arms spiralling inward
            float rotSpeed = 135f + 160f * charge + 220f * collapseLead;
            float baseDeg = -stateTime * rotSpeed;
            c2.set(0.58f, 0.18f, 0.96f, 0.20f * spawnIn);
            c3.set(0.96f, 0.56f, 1.0f, (0.72f + 0.25f * charge) * spawnIn);
            for (int arm = 0; arm < 4; arm++) {
                float armDeg = baseDeg + arm * 90f;
                float prevX = cx + MathUtils.cosDeg(armDeg) * radius * 0.92f;
                float prevY = cy + MathUtils.sinDeg(armDeg) * radius * 0.92f;
                for (int s = 1; s <= 5; s++) {
                    float t = s / 5f;
                    float r = MathUtils.lerp(radius * 0.92f, coreRadius * 1.15f, t);
                    float deg = armDeg - t * 92f;
                    float nx = cx + MathUtils.cosDeg(deg) * r;
                    float ny = cy + MathUtils.sinDeg(deg) * r;
                    c1.set(c2).lerp(c3, t);
                    shapeDrawer.line(prevX, prevY, nx, ny, 1.2f + 1.5f * t, false, c1, c1);
                    prevX = nx;
                    prevY = ny;
                }
            }

            // Infalling luminous motes
            c4.set(0.95f, 0.72f, 1.0f, 0.85f * spawnIn);
            shapeDrawer.setColor(c4);
            for (int i = 0; i < 6; i++) {
                float phase = (stateTime * (1.35f + 0.5f * charge) + i * 0.1667f) % 1f;
                float r = radius * (1f - phase * 0.85f);
                float deg = baseDeg * 0.7f + i * 60f - phase * 110f;
                shapeDrawer.filledCircle(cx + MathUtils.cosDeg(deg) * r,
                    cy + MathUtils.sinDeg(deg) * r, 1.6f + 1.4f * (1f - phase));
            }

            // Event horizon dark core + bright accretion ring
            c1.set(0.04f, 0.01f, 0.08f, 0.94f * spawnIn);
            shapeDrawer.setColor(c1);
            shapeDrawer.filledCircle(cx, cy, coreRadius);
            c2.set(0.95f, 0.62f, 1.0f, (0.85f + 0.15f * charge) * spawnIn);
            shapeDrawer.setColor(c2);
            shapeDrawer.circle(cx, cy, coreRadius + 1.5f, 2.0f + 1.4f * charge + 1.5f * collapseLead);
        } else {
            // Selective bloom emissive pass
            if (soft != null) {
                float coreGlow = (coreRadius * 4.2f) * (1f + 0.45f * collapseLead);
                batch.setColor(0.84f, 0.30f, 1.0f, (0.42f + 0.35f * charge + 0.25f * collapseLead) * spawnIn);
                batch.draw(soft, cx - coreGlow * 0.5f, cy - coreGlow * 0.5f, coreGlow, coreGlow);
                if (charge > 0.15f || collapseLead > 0f) {
                    float hot = coreRadius * 2.1f;
                    batch.setColor(1.0f, 0.84f, 1.0f, (0.35f * charge + 0.48f * collapseLead) * spawnIn);
                    batch.draw(soft, cx - hot * 0.5f, cy - hot * 0.5f, hot, hot);
                }
                batch.setColor(Color.WHITE);
            }
            float ringPhase = (stateTime * (1.5f + collapseLead * 2f)) % 1f;
            float ringR = radius * (1f - ringPhase * 0.82f);
            c1.set(0.90f, 0.44f, 1.0f, (0.55f + 0.35f * collapseLead) * (1f - ringPhase * 0.5f) * spawnIn);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, ringR, 2.2f + 1.2f * collapseLead);
            shapeDrawer.circle(cx, cy, coreRadius + 1.5f, 2.5f + 1.5f * charge);
        }
    }

    private void renderChronoRiftZone(Texture soft, float cx, float cy, float radius,
                                      AnomalyZoneComponent zone, LifeTimeComponent life, float spawnIn,
                                      float stateTime, boolean emissivePass) {
        float fadeOut = (life != null && life.maxTime > 0f)
            ? MathUtils.clamp(life.timer / Math.min(0.35f, life.maxTime), 0f, 1f)
            : 1f;
        float alpha = spawnIn * fadeOut;
        float warpFlash = MathUtils.clamp(zone.warpFlashTimer / 0.22f, 0f, 1f);

        if (!emissivePass) {
            if (soft != null) {
                float d = radius * 2.1f;
                batch.setColor(0.08f, 0.62f, 0.86f, (0.24f + 0.20f * warpFlash) * alpha);
                batch.draw(soft, cx - d * 0.5f, cy - d * 0.5f, d, d);
                batch.setColor(Color.WHITE);
            }

            // Outer chrono dial ring + counter-rotating arc segments
            c1.set(0.24f, 0.90f, 1.0f, (0.65f + 0.30f * warpFlash) * alpha);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, radius, 1.8f + 1.4f * warpFlash);

            float arcBase = stateTime * 0.55f;
            float innerR = radius * 0.72f;
            c2.set(0.55f, 0.96f, 1.0f, (0.55f + 0.35f * warpFlash) * alpha);
            shapeDrawer.setColor(c2);
            for (int i = 0; i < 4; i++) {
                float startRad = arcBase + i * (MathUtils.PI * 0.5f);
                shapeDrawer.arc(cx, cy, radius * 0.90f, startRad, 0.78f, 2.4f);
                float revRad = -arcBase * 1.45f + i * (MathUtils.PI * 0.5f) + 0.4f;
                shapeDrawer.arc(cx, cy, innerR, revRad, 0.58f, 1.6f);
            }

            // Clock-tick markers around perimeter (12 chrono ticks)
            c3.set(0.76f, 0.98f, 1.0f, 0.48f * alpha);
            for (int i = 0; i < 12; i++) {
                float deg = i * 30f + stateTime * 10f;
                float cos = MathUtils.cosDeg(deg);
                float sin = MathUtils.sinDeg(deg);
                float r0 = radius * ((i % 3 == 0) ? 0.78f : 0.86f);
                shapeDrawer.line(cx + cos * r0, cy + sin * r0,
                    cx + cos * (radius * 0.96f), cy + sin * (radius * 0.96f),
                    (i % 3 == 0) ? 2.0f : 1.1f, false, c3, c1);
            }

            // Central prism diamond that flares on bullet Warp Charge
            float prismR = (10f + 7f * warpFlash) * (1f + 0.08f * MathUtils.sin(stateTime * 6f));
            float pDeg = stateTime * 42f;
            c4.set(0.78f, 0.98f, 1.0f, (0.72f + 0.28f * warpFlash) * alpha);
            shapeDrawer.setColor(c4);
            float prevX = cx + MathUtils.cosDeg(pDeg) * prismR;
            float prevY = cy + MathUtils.sinDeg(pDeg) * prismR;
            for (int i = 1; i <= 4; i++) {
                float deg = pDeg + i * 90f;
                float nx = cx + MathUtils.cosDeg(deg) * prismR;
                float ny = cy + MathUtils.sinDeg(deg) * prismR;
                shapeDrawer.line(prevX, prevY, nx, ny, 1.8f + 1.2f * warpFlash);
                prevX = nx;
                prevY = ny;
            }
        } else {
            if (soft != null) {
                float coreD = radius * (0.75f + 0.45f * warpFlash);
                batch.setColor(0.24f, 0.92f, 1.0f, (0.28f + 0.46f * warpFlash) * alpha);
                batch.draw(soft, cx - coreD * 0.5f, cy - coreD * 0.5f, coreD, coreD);
                batch.setColor(Color.WHITE);
            }
            c1.set(0.36f, 0.96f, 1.0f, (0.50f + 0.48f * warpFlash) * alpha);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, radius, 2.2f + 2.4f * warpFlash);
            if (warpFlash > 0.05f) {
                float burstR = radius * (0.30f + 0.70f * (1f - warpFlash));
                c2.set(0.88f, 1.0f, 1.0f, 0.85f * warpFlash * alpha);
                shapeDrawer.setColor(c2);
                shapeDrawer.circle(cx, cy, burstR, 3.0f * warpFlash + 1f);
            }
        }
    }

    private void renderParadoxCollapseZone(Texture soft, float cx, float cy, float radius,
                                           AnomalyZoneComponent zone, float progress,
                                           float stateTime, boolean emissivePass) {
        if (zone.echoPending) {
            // Brief unstable aftermath telegraphing the Echo wave
            float inv = 1f - progress;
            float r = radius * (0.55f + 0.50f * progress);
            if (soft != null && emissivePass) {
                float d = r * 1.6f;
                batch.setColor(0.35f, 0.95f, 1.0f, 0.35f * inv);
                batch.draw(soft, cx - d * 0.5f, cy - d * 0.5f, d, d);
                batch.setColor(Color.WHITE);
            }
            c1.set(0.45f, 0.96f, 1.0f, (emissivePass ? 0.85f : 0.65f) * inv);
            shapeDrawer.setColor(c1);
            shapeDrawer.circle(cx, cy, r, 2.6f * inv + 1f);
            return;
        }

        // Dramatic 0.22s convergence build-up: violet + cyan rings collapsing into white-gold singularity
        float ease = progress * progress;
        float collapseR = radius * (1.0f - 0.82f * ease);
        float coreR = 10f + 22f * progress;

        if (soft != null) {
            float glowD = radius * (emissivePass ? 1.55f : 1.90f);
            batch.setColor(0.75f, 0.36f, 1.0f, (emissivePass ? 0.45f : 0.28f) * (0.4f + 0.6f * progress));
            batch.draw(soft, cx - glowD * 0.5f, cy - glowD * 0.5f, glowD, glowD);
            float hotD = coreR * (emissivePass ? 4.8f : 3.0f);
            batch.setColor(1.0f, 0.90f, 0.98f, (emissivePass ? 0.82f : 0.65f) * progress);
            batch.draw(soft, cx - hotD * 0.5f, cy - hotD * 0.5f, hotD, hotD);
            batch.setColor(Color.WHITE);
        }

        c1.set(0.88f, 0.38f, 1.0f, 0.92f);
        shapeDrawer.setColor(c1);
        shapeDrawer.circle(cx, cy, collapseR, 2.8f + 2.2f * progress);

        c2.set(0.32f, 0.96f, 1.0f, 0.92f);
        shapeDrawer.setColor(c2);
        shapeDrawer.circle(cx, cy, radius * (0.35f + 0.65f * (1f - progress)), 2.2f);

        float baseDeg = stateTime * 420f;
        c3.set(1.0f, 0.95f, 0.88f, 0.95f);
        for (int i = 0; i < 6; i++) {
            float deg = baseDeg + i * 60f;
            float cos = MathUtils.cosDeg(deg);
            float sin = MathUtils.sinDeg(deg);
            Color col = (i % 2 == 0) ? c1 : c2;
            shapeDrawer.line(cx + cos * collapseR, cy + sin * collapseR,
                cx + cos * (coreR * 0.5f), cy + sin * (coreR * 0.5f), 2.4f, false, col, c3);
        }

        shapeDrawer.setColor(c3);
        shapeDrawer.filledCircle(cx, cy, coreR * 0.55f);
    }

    void renderWarpBulletOverlay(TransformComponent transform, BulletComponent bullet, boolean emissivePass) {
        if (bullet == null || !bullet.warpCharged) return;
        float rad = transform.rotation * MathUtils.degreesToRadians;
        float cos = MathUtils.cos(rad);
        float sin = MathUtils.sin(rad);
        float tailLen = Math.max(18f, transform.size * 2.6f);
        float w = Math.max(2.2f, transform.size * (emissivePass ? 0.42f : 0.30f));

        c1.set(0.28f, 0.94f, 1.0f, emissivePass ? 0.88f : 0.75f);
        c2.set(0.76f, 0.36f, 1.0f, 0.0f);
        shapeDrawer.line(transform.x, transform.y,
            transform.x - cos * tailLen, transform.y - sin * tailLen, w, false, c1, c2);

        if (emissivePass) {
            c3.set(0.85f, 0.99f, 1.0f, 0.90f);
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
