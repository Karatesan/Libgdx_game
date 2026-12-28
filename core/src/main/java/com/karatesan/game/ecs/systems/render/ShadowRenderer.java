package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.factory.EnemyType;

/**
 * Renders 2-layer ground contact AO, sheared sprite silhouette cast shadows, and the
 * true-3D projected Siege Protocol shadow (kneeling operator, tripod feet/legs, receiver,
 * barrel, and muzzle brake) using shared poses from {@link PlayerPoseResolver}.
 */
final class ShadowRenderer {

    // Up-right sun projection aligned with baked KeySun (front-left lighting in tools/bake_sprites.py)
    private static final float SHADOW_SKEW_X = 0.44f;
    private static final float SHADOW_SQUASH_Y = 0.40f;
    private static final float SUN_GROUND_OFF_X = SHADOW_SKEW_X * 0.70710678f;
    private static final float SUN_GROUND_OFF_Y = (SHADOW_SQUASH_Y * 0.70710678f) / IsoProjection.Y_SCALE;

    private static final Color CONTACT_SHADOW_COLOR = new Color(0.06f, 0.08f, 0.14f, 0.42f);
    private static final Color CAST_SHADOW_COLOR = new Color(0.08f, 0.10f, 0.18f, 0.25f);

    private final SpriteBatch batch;
    private final SpriteBank spriteBank;
    private final float[] shadowQuadVertices = new float[20];

    ShadowRenderer(SpriteBatch batch, SpriteBank spriteBank) {
        this.batch = batch;
        this.spriteBank = spriteBank;
    }

    /** Subtle contact AO under ground-plane proximity mines. */
    void drawMineShadow(float x, float y) {
        batch.setColor(CONTACT_SHADOW_COLOR.r, CONTACT_SHADOW_COLOR.g, CONTACT_SHADOW_COLOR.b, 0.30f);
        batch.draw(spriteBank.softContactShadow, x - 8.5f, y - 7f, 17f, 14f);
        batch.setColor(Color.WHITE);
    }

    /** Pass 1a (groundMatrix): contact AO, XP crystal bob shadows, fallback ovals, and Siege 3D shadow. */
    void renderGroundContactAndCustomShadows(Array<Entity> uprightEntities,
                                             Array<PlayerPoseResolver.SpritePose> uprightPoses) {
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity entity = uprightEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            TransformComponent transform = Mappers.transform.get(entity);

            if (visual.id == VisualId.XP_CRYSTAL) {
                float bob = UprightEntityRenderer.computeXpBob(transform, visual);
                float z = 6f + bob;
                float lift01 = MathUtils.clamp(z / 14f, 0f, 1f);
                float s = Math.max(9f, transform.size * 1.15f) * (1f - 0.18f * lift01);
                float sh = s * 0.85f;
                float sx = transform.x + SUN_GROUND_OFF_X * z;
                float sy = transform.y + SUN_GROUND_OFF_Y * z;
                batch.setColor(CAST_SHADOW_COLOR.r, CAST_SHADOW_COLOR.g, CAST_SHADOW_COLOR.b,
                    0.32f * (1f - 0.25f * lift01));
                batch.draw(spriteBank.softContactShadow, sx - s * 0.5f, sy - sh * 0.5f, s, sh);
                continue;
            }

            PlayerPoseResolver.SpritePose pose = uprightPoses.get(i);

            if (visual.id == VisualId.ENEMY) {
                EnemyComponent enemy = Mappers.enemy.get(entity);
                EnemyType type = enemy != null ? enemy.type : EnemyType.STANDARD;
                if (pose.hasSprite) {
                    float cw, ch;
                    switch (type) {
                        case SWARMER -> { cw = 22f; ch = 16f; }
                        case TANK -> { cw = 62f; ch = 46f; }
                        case BOILER -> { cw = 32f; ch = 24f; }
                        case GUNNER -> { cw = 29f; ch = 22f; }
                        case CHARGER -> { cw = 42f; ch = 31f; }
                        default -> { cw = 28f; ch = 21f; }
                    }
                    drawContactShadow(transform.x, transform.y, cw, ch, 0f);
                } else {
                    float lift01 = MathUtils.clamp(pose.hopY / 4f, 0f, 1f);
                    drawFallbackGroundedShadow(transform.x, transform.y,
                        transform.size * 1.05f, transform.size * 0.80f, lift01);
                }
                continue;
            }

            if (visual.id == VisualId.PLAYER) {
                SiegeProtocolComponent siege = Mappers.siegeProtocol.get(entity);
                if (siege != null && siege.deployed) {
                    drawSiegeProtocolShadow(entity, transform, siege);
                } else {
                    float kick = PlayerPoseResolver.computeBodyRecoilDist(entity, Mappers.template.get(entity));
                    float aimRad = transform.rotation * MathUtils.degreesToRadians;
                    float px = transform.x - MathUtils.cos(aimRad) * kick;
                    float py = transform.y - MathUtils.sin(aimRad) * kick;
                    if (pose.hasSprite) {
                        drawContactShadow(px, py, 30f, 22f, 0f);
                    } else {
                        float lift01 = MathUtils.clamp(pose.hopY / 4f, 0f, 1f);
                        drawFallbackGroundedShadow(px, py,
                            transform.size * 1.15f, transform.size * 0.88f, lift01);
                    }
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    /** Pass 1b (camera.combined): real-time sheared sprite silhouette cast shadows. */
    void renderProjectedSilhouetteShadows(Array<Entity> uprightEntities,
                                          Array<PlayerPoseResolver.SpritePose> uprightPoses) {
        ShaderProgram shadowShader = spriteBank.silhouetteShadowShader;
        if (shadowShader != null) {
            batch.setShader(shadowShader);
        }
        float shadowColorBits = (shadowShader != null)
            ? Color.toFloatBits(CAST_SHADOW_COLOR.r, CAST_SHADOW_COLOR.g, CAST_SHADOW_COLOR.b, CAST_SHADOW_COLOR.a)
            : Color.toFloatBits(0f, 0f, 0f, CAST_SHADOW_COLOR.a);

        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity entity = uprightEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            if (visual.id != VisualId.ENEMY && visual.id != VisualId.PLAYER) continue;
            if (visual.id == VisualId.PLAYER) {
                SiegeProtocolComponent siege = Mappers.siegeProtocol.get(entity);
                if (siege != null && siege.deployed) continue;
            }
            PlayerPoseResolver.SpritePose pose = uprightPoses.get(i);
            if (!pose.hasSprite || pose.region == null) continue;
            drawShearedShadowQuad(pose.region, pose.drawX, pose.drawY,
                pose.targetSize, 0.5f, pose.anchorNormY,
                pose.scaleX, pose.scaleY, shadowColorBits);
        }

        if (shadowShader != null) {
            batch.setShader(null);
        }
    }

    private void drawContactShadow(float x, float y, float w, float h, float lift01) {
        float lift = MathUtils.clamp(lift01, 0f, 1f);
        float drawW = w * (1f - 0.14f * lift);
        float drawH = h * (1f - 0.12f * lift);
        batch.setColor(CONTACT_SHADOW_COLOR.r, CONTACT_SHADOW_COLOR.g, CONTACT_SHADOW_COLOR.b,
            CONTACT_SHADOW_COLOR.a * (1f - 0.45f * lift));
        batch.draw(spriteBank.softContactShadow, x - drawW * 0.5f, y - drawH * 0.5f, drawW, drawH);
    }

    private void drawFallbackGroundedShadow(float x, float y, float baseW, float baseH, float lift01) {
        float lift = MathUtils.clamp(lift01, 0f, 1f);
        float castW = baseW * (1.22f + 0.08f * lift);
        float castH = baseH * (1.06f + 0.06f * lift);
        float castX = x + SUN_GROUND_OFF_X * baseW * 0.32f;
        float castY = y + SUN_GROUND_OFF_Y * baseH * 0.28f;
        batch.setColor(CAST_SHADOW_COLOR.r, CAST_SHADOW_COLOR.g, CAST_SHADOW_COLOR.b,
            CAST_SHADOW_COLOR.a * (1f - 0.30f * lift));
        batch.draw(spriteBank.softContactShadow, castX - castW * 0.5f, castY - castH * 0.5f, castW, castH);
        drawContactShadow(x, y, baseW, baseH, lift);
    }

    private void drawShadowCapsuleSegment(float x1, float y1, float x2, float y2, float width, float alpha) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.01f) return;
        float drawLen = len + width * 0.8f;
        float cx = (x1 + x2) * 0.5f;
        float cy = (y1 + y2) * 0.5f;
        float deg = MathUtils.atan2(dy, dx) * MathUtils.radiansToDegrees;
        float halfL = drawLen * 0.5f;
        float halfW = width * 0.5f;
        batch.setColor(CAST_SHADOW_COLOR.r, CAST_SHADOW_COLOR.g, CAST_SHADOW_COLOR.b, alpha);
        batch.draw(spriteBank.shadowCapsule, cx - halfL, cy - halfW, halfL, halfW, drawLen, width, 1f, 1f, deg,
            0, 0, spriteBank.shadowCapsule.getWidth(), spriteBank.shadowCapsule.getHeight(), false, false);
    }

    private void drawSiegeProtocolShadow(Entity entity, TransformComponent transform, SiegeProtocolComponent siege) {
        float aimRad = transform.rotation * MathUtils.degreesToRadians;
        float fx = MathUtils.cos(aimRad);
        float fy = MathUtils.sin(aimRad);
        float rx = fy;
        float ry = -fx;

        float kick = PlayerPoseResolver.computeBodyRecoilDist(entity, Mappers.template.get(entity));
        float ox = transform.x - fx * kick;
        float oy = transform.y - fy * kick;

        float comp = PlayerPoseResolver.computeSiegeDeployCompression(siege);
        float spread = 1f + 0.10f * comp;
        float zScale = 1f - 0.28f * comp;

        WeaponStateComponent ws = Mappers.weaponState.get(entity);
        int shootIdx = PlayerPoseResolver.resolveSiegeShootFrameIndex(ws, spriteBank.getPlayerSiegeShootFrames().size);
        String siegeRegionKey = shootIdx >= 0 ? PlayerPoseResolver.getSiegeShootKey(shootIdx) : "player_siege_idle";

        boolean charMode = spriteBank.isPlayerSiegeCharMode();
        float[] muzzle = charMode ? spriteBank.getMuzzleUV(siegeRegionKey, transform.rotation) : null;
        float muzzleFwd;
        float gunRight;
        float muzzleZ;
        if (muzzle != null) {
            float mx = muzzle[2] * IsoProjection.WORLD_UNITS_PER_METER;
            float my = muzzle[3] * IsoProjection.WORLD_UNITS_PER_METER;
            muzzleZ = muzzle[4] * IsoProjection.WORLD_UNITS_PER_METER * zScale;
            muzzleFwd = mx * fx + my * fy;
            gunRight = mx * rx + my * ry;
        } else if (charMode) {
            muzzleFwd = 66.2f;
            gunRight = 10.4f;
            muzzleZ = 31.2f * zScale;
        } else {
            muzzleFwd = IsoProjection.weaponMuzzleDistance(WeaponVisualType.SIEGE, true);
            gunRight = 0f;
            muzzleZ = IsoProjection.WEAPON_HOVER_Z * zScale;
        }

        float s = charMode ? 1f : (muzzleFwd / 66.2f);
        Texture soft = spriteBank.softContactShadow;

        // 1. Kneeling operator cast shadow + contact AO
        float opX = ox + fx * 2f + rx * 2f;
        float opY = oy + fy * 2f + ry * 2f;
        float opZ = 22f * zScale;
        float opW = 30f * spread;
        float opH = 24f * spread;
        batch.setColor(CAST_SHADOW_COLOR.r, CAST_SHADOW_COLOR.g, CAST_SHADOW_COLOR.b, 0.26f);
        batch.draw(soft, opX + SUN_GROUND_OFF_X * opZ - opW * 0.5f,
            opY + SUN_GROUND_OFF_Y * opZ - opH * 0.5f, opW, opH);
        batch.setColor(CONTACT_SHADOW_COLOR.r, CONTACT_SHADOW_COLOR.g, CONTACT_SHADOW_COLOR.b, 0.40f);
        batch.draw(soft, opX - opW * 0.5f, opY - opH * 0.5f, opW, opH);

        // 2. Three grounded tripod feet (Z = 0)
        float f1x = ox + fx * (54f * s) + rx * gunRight;
        float f1y = oy + fy * (54f * s) + ry * gunRight;
        float f2x = ox + fx * (32f * s) + rx * (gunRight + 13.6f * s);
        float f2y = oy + fy * (32f * s) + ry * (gunRight + 13.6f * s);
        float f3x = ox + fx * (28f * s) + rx * (gunRight - 12.9f * s);
        float f3y = oy + fy * (28f * s) + ry * (gunRight - 12.9f * s);

        // 3. Three splayed tripod leg cast shadows converging on projected hub
        float hubFwd = 36f * s;
        float hubZ = 22.5f * zScale * s;
        float hubShX = ox + fx * hubFwd + rx * gunRight + SUN_GROUND_OFF_X * hubZ;
        float hubShY = oy + fy * hubFwd + ry * gunRight + SUN_GROUND_OFF_Y * hubZ;
        drawShadowCapsuleSegment(f1x, f1y, hubShX, hubShY, 4.2f, 0.24f);
        drawShadowCapsuleSegment(f2x, f2y, hubShX, hubShY, 4.2f, 0.24f);
        drawShadowCapsuleSegment(f3x, f3y, hubShX, hubShY, 4.2f, 0.24f);

        batch.setColor(CAST_SHADOW_COLOR.r, CAST_SHADOW_COLOR.g, CAST_SHADOW_COLOR.b, 0.22f);
        batch.draw(soft, hubShX - 5.5f, hubShY - 4.5f, 11f, 9f);

        batch.setColor(CONTACT_SHADOW_COLOR.r, CONTACT_SHADOW_COLOR.g, CONTACT_SHADOW_COLOR.b, 0.40f);
        batch.draw(soft, f1x - 4.25f, f1y - 3.5f, 8.5f, 7f);
        batch.draw(soft, f2x - 4.25f, f2y - 3.5f, 8.5f, 7f);
        batch.draw(soft, f3x - 4.25f, f3y - 3.5f, 8.5f, 7f);

        // 4. Heavy receiver + long stretched barrel + muzzle brake cast shadow
        float recStartFwd = 10f * s;
        float recEndFwd = 40f * s;
        float recStartZ = 28f * zScale;
        float recEndZ = 30f * zScale;
        drawShadowCapsuleSegment(
            ox + fx * recStartFwd + rx * gunRight + SUN_GROUND_OFF_X * recStartZ,
            oy + fy * recStartFwd + ry * gunRight + SUN_GROUND_OFF_Y * recStartZ,
            ox + fx * recEndFwd + rx * gunRight + SUN_GROUND_OFF_X * recEndZ,
            oy + fy * recEndFwd + ry * gunRight + SUN_GROUND_OFF_Y * recEndZ,
            10.5f, 0.26f);

        float barStartZ = 30.5f * zScale;
        float barEndFwd = Math.max(42f * s, muzzleFwd - 3.5f);
        drawShadowCapsuleSegment(
            ox + fx * recEndFwd + rx * gunRight + SUN_GROUND_OFF_X * barStartZ,
            oy + fy * recEndFwd + ry * gunRight + SUN_GROUND_OFF_Y * barStartZ,
            ox + fx * barEndFwd + rx * gunRight + SUN_GROUND_OFF_X * muzzleZ,
            oy + fy * barEndFwd + ry * gunRight + SUN_GROUND_OFF_Y * muzzleZ,
            5.6f, 0.25f);

        float muzStartFwd = Math.max(41f * s, muzzleFwd - 4.5f);
        float muzEndFwd = muzzleFwd + 1.0f;
        drawShadowCapsuleSegment(
            ox + fx * muzStartFwd + rx * gunRight + SUN_GROUND_OFF_X * muzzleZ,
            oy + fy * muzStartFwd + ry * gunRight + SUN_GROUND_OFF_Y * muzzleZ,
            ox + fx * muzEndFwd + rx * gunRight + SUN_GROUND_OFF_X * muzzleZ,
            oy + fy * muzEndFwd + ry * gunRight + SUN_GROUND_OFF_Y * muzzleZ,
            7.8f, 0.24f);
    }

    private void drawShearedShadowQuad(TextureAtlas.AtlasRegion region, float ax, float ay,
                                       float targetSize, float anchorNormX, float anchorNormY,
                                       float scaleX, float scaleY, float colorBits) {
        if (region == null) return;
        float origW = region.originalWidth > 0 ? region.originalWidth : region.getRegionWidth();
        float origH = region.originalHeight > 0 ? region.originalHeight : region.getRegionHeight();
        float unitScale = targetSize / Math.max(origW, origH);

        float drawW = region.getRegionWidth() * unitScale;
        float drawH = region.getRegionHeight() * unitScale;

        float originX = (origW * anchorNormX - region.offsetX) * unitScale;
        float originY = (origH * anchorNormY - region.offsetY) * unitScale;

        float xMin = -originX * scaleX;
        float xMax = (drawW - originX) * scaleX;
        float yMin = -originY * scaleY;
        float yMax = (drawH - originY) * scaleY;

        float u = region.getU();
        float v = region.getV();
        float u2 = region.getU2();
        float v2 = region.getV2();

        float[] verts = shadowQuadVertices;
        verts[Batch.X1] = ax + xMin + SHADOW_SKEW_X * yMin;
        verts[Batch.Y1] = ay + SHADOW_SQUASH_Y * yMin;
        verts[Batch.C1] = colorBits;
        verts[Batch.X2] = ax + xMin + SHADOW_SKEW_X * yMax;
        verts[Batch.Y2] = ay + SHADOW_SQUASH_Y * yMax;
        verts[Batch.C2] = colorBits;
        verts[Batch.X3] = ax + xMax + SHADOW_SKEW_X * yMax;
        verts[Batch.Y3] = ay + SHADOW_SQUASH_Y * yMax;
        verts[Batch.C3] = colorBits;
        verts[Batch.X4] = ax + xMax + SHADOW_SKEW_X * yMin;
        verts[Batch.Y4] = ay + SHADOW_SQUASH_Y * yMin;
        verts[Batch.C4] = colorBits;

        if (region.rotate) {
            verts[Batch.U1] = u2; verts[Batch.V1] = v2;
            verts[Batch.U2] = u;  verts[Batch.V2] = v2;
            verts[Batch.U3] = u;  verts[Batch.V3] = v;
            verts[Batch.U4] = u2; verts[Batch.V4] = v;
        } else {
            verts[Batch.U1] = u;  verts[Batch.V1] = v2;
            verts[Batch.U2] = u;  verts[Batch.V2] = v;
            verts[Batch.U3] = u2; verts[Batch.V3] = v;
            verts[Batch.U4] = u2; verts[Batch.V4] = v2;
        }
        batch.draw(region.getTexture(), verts, 0, verts.length);
    }
}
