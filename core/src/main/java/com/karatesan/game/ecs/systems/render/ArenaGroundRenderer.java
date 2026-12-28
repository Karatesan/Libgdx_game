package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DelayedBoilerBlastComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VisualComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.factory.EnemyType;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Renders the ground plane: infinite watercolor floor, ground scatter, and ground-plane
 * enemy/boiler combat telegraphs.
 */
final class ArenaGroundRenderer {

    private static final float FLOOR_TILE_SCALE = 0.36f;
    private static final float FLOOR_ALT_LAYER_RATIO = 1.67f;
    private static final float FLOOR_ALT_COLOR = Color.toFloatBits(1f, 1f, 1f, 0.42f);
    private static final float MACRO_WASH_RATIO = 3.73f;
    private static final float SCATTER_CELL_SIZE = 180f;

    private final SpriteBatch batch;
    private final ShapeDrawer shapeDrawer;
    private final SpriteBank spriteBank;
    private final float[] floorAltVertices = new float[20];
    private final float[] chargerLaneVerts = new float[8];

    ArenaGroundRenderer(SpriteBatch batch, ShapeDrawer shapeDrawer, SpriteBank spriteBank) {
        this.batch = batch;
        this.shapeDrawer = shapeDrawer;
        this.spriteBank = spriteBank;
    }

    void drawInfiniteFloor(OrthographicCamera camera, float viewWidth, float viewHeight) {
        Texture floor = spriteBank.floorTexture;
        if (floor == null) return;

        float worldViewH = viewHeight / IsoProjection.Y_SCALE;
        float pad = 32f;
        float startX = camera.position.x - (viewWidth * 0.5f) - pad;
        float startY = (camera.position.y / IsoProjection.Y_SCALE) - (worldViewH * 0.5f) - pad;
        float drawW = viewWidth + pad * 2f;
        float drawH = worldViewH + pad * 2f;

        float scaledW = floor.getWidth() * FLOOR_TILE_SCALE;
        float scaledH = floor.getHeight() * FLOOR_TILE_SCALE;
        float u = startX / scaledW;
        float v = startY / scaledH;
        float u2 = (startX + drawW) / scaledW;
        float v2 = (startY + drawH) / scaledH;

        // Layer 1: Borderless muted watercolor ground base
        batch.setColor(Color.WHITE);
        batch.draw(floor, startX, startY, drawW, drawH, u, v, u2, v2);

        // Layer 2: Pattern-breaking true 90°-transposed world-locked UV overlay at irrational 1.67x scale
        float altW = scaledW * FLOOR_ALT_LAYER_RATIO;
        float altH = scaledH * FLOOR_ALT_LAYER_RATIO;
        float endX = startX + drawW;
        float endY = startY + drawH;
        float au = startY / altW;
        float au2 = endY / altW;
        float av = startX / altH;
        float av2 = endX / altH;
        float[] verts = floorAltVertices;
        verts[Batch.X1] = startX; verts[Batch.Y1] = startY; verts[Batch.C1] = FLOOR_ALT_COLOR; verts[Batch.U1] = au;  verts[Batch.V1] = av;
        verts[Batch.X2] = startX; verts[Batch.Y2] = endY;   verts[Batch.C2] = FLOOR_ALT_COLOR; verts[Batch.U2] = au2; verts[Batch.V2] = av;
        verts[Batch.X3] = endX;   verts[Batch.Y3] = endY;   verts[Batch.C3] = FLOOR_ALT_COLOR; verts[Batch.U3] = au2; verts[Batch.V3] = av2;
        verts[Batch.X4] = endX;   verts[Batch.Y4] = startY; verts[Batch.C4] = FLOOR_ALT_COLOR; verts[Batch.U4] = au;  verts[Batch.V4] = av2;
        batch.draw(floor, verts, 0, verts.length);

        // Layer 3: Sunlit/cool 2x-multiply macro wash at irrational 3.73x scale
        Texture wash = spriteBank.floorMacroWashTexture;
        if (wash != null) {
            float washW = scaledW * MACRO_WASH_RATIO;
            float washH = scaledH * MACRO_WASH_RATIO;
            float wu = startX / washW;
            float wv = startY / washH;
            float wu2 = (startX + drawW) / washW;
            float wv2 = (startY + drawH) / washH;
            batch.setBlendFunction(GL20.GL_DST_COLOR, GL20.GL_SRC_COLOR);
            batch.setColor(Color.WHITE);
            batch.draw(wash, startX, startY, drawW, drawH, wu, wv, wu2, wv2);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
    }

    void drawGroundScatter(OrthographicCamera camera, float viewWidth, float viewHeight) {
        TextureRegion[] accents = spriteBank.groundAccents;
        if (accents == null || accents.length == 0) return;

        float worldViewH = viewHeight / IsoProjection.Y_SCALE;
        float pad = 110f;
        float minX = camera.position.x - (viewWidth * 0.5f) - pad;
        float maxX = camera.position.x + (viewWidth * 0.5f) + pad;
        float minY = (camera.position.y / IsoProjection.Y_SCALE) - (worldViewH * 0.5f) - pad;
        float maxY = (camera.position.y / IsoProjection.Y_SCALE) + (worldViewH * 0.5f) + pad;

        int cx0 = MathUtils.floor(minX / SCATTER_CELL_SIZE);
        int cx1 = MathUtils.floor(maxX / SCATTER_CELL_SIZE);
        int cy0 = MathUtils.floor(minY / SCATTER_CELL_SIZE);
        int cy1 = MathUtils.floor(maxY / SCATTER_CELL_SIZE);

        for (int cy = cy0; cy <= cy1; cy++) {
            for (int cx = cx0; cx <= cx1; cx++) {
                int h0 = hashCell(cx, cy, 17);
                int count = (h0 & 3) == 0 ? 2 : 1;
                for (int k = 0; k < count; k++) {
                    int h = hashCell(cx, cy, 31 + k * 97);
                    int variant = Math.floorMod(h >>> 2, accents.length);
                    TextureRegion reg = accents[variant];
                    float jx = ((h >>> 5) & 0xFF) / 255f;
                    float jy = ((h >>> 13) & 0xFF) / 255f;
                    float rot = (((h >>> 21) & 0xFF) / 255f) * 360f;
                    int h2 = hashCell(cx, cy, 193 + k * 53);
                    float f01 = (h2 & 0xFF) / 255f;
                    float a01 = ((h2 >>> 8) & 0xFF) / 255f;

                    float size;
                    float alpha;
                    switch (variant) {
                        case 0 -> { // Single small weathered flagstone (< hero width!)
                            size = 22f + f01 * 12f;
                            alpha = 0.45f + a01 * 0.20f;
                        }
                        case 1 -> { // Broken 2-3 tiny stepping stones
                            size = 34f + f01 * 16f;
                            alpha = 0.42f + a01 * 0.18f;
                        }
                        case 2 -> { // Soft broad moss bed
                            size = 55f + f01 * 40f;
                            alpha = 0.30f + a01 * 0.18f;
                        }
                        default -> { // Crack, pebbles, weathered petals
                            size = 24f + f01 * 18f;
                            alpha = 0.28f + a01 * 0.17f;
                        }
                    }

                    float wx = (cx + jx) * SCATTER_CELL_SIZE;
                    float wy = (cy + jy) * SCATTER_CELL_SIZE;
                    float half = size * 0.5f;
                    batch.setColor(1f, 1f, 1f, alpha);
                    batch.draw(reg, wx - half, wy - half, half, half, size, size, 1f, 1f, rot);
                }
            }
        }
        batch.setColor(Color.WHITE);
    }

    private static int hashCell(int cx, int cy, int salt) {
        int h = cx * 374761393 + cy * 668265263 + salt * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }


    void renderEnemyTelegraphs(ImmutableArray<Entity> delayedBoilerBlasts,
                               Array<Entity> uprightEntities, boolean emissive) {
        // 1. Queued domino-chain Boiler blast rings
        if (delayedBoilerBlasts != null) {
            for (int i = 0, n = delayedBoilerBlasts.size(); i < n; i++) {
                Entity blastEnt = delayedBoilerBlasts.get(i);
                DelayedBoilerBlastComponent db = Mappers.delayedBoilerBlast.get(blastEnt);
                TransformComponent bt = Mappers.transform.get(blastEnt);
                if (db == null || bt == null) continue;
                float p = db.maxDelay > 0f ? MathUtils.clamp(1f - db.delayTimer / db.maxDelay, 0f, 1f) : 1f;
                float r = db.blastRadius;
                shapeDrawer.setColor(1f, 0.36f, 0.12f, emissive ? 0.45f : 0.22f + 0.25f * p);
                shapeDrawer.filledCircle(bt.x, bt.y, r * (0.4f + 0.6f * p));
                shapeDrawer.setColor(1f, 0.62f, 0.22f, emissive ? 0.85f : 0.95f);
                shapeDrawer.circle(bt.x, bt.y, r, 3.0f);
            }
        }

        // 2. Active enemy windup / dash / recovery ground telegraphs
        for (int i = 0, n = uprightEntities.size; i < n; i++) {
            Entity entity = uprightEntities.get(i);
            VisualComponent visual = Mappers.visual.get(entity);
            if (visual == null || visual.id != VisualId.ENEMY) continue;
            EnemyComponent enemy = Mappers.enemy.get(entity);
            if (enemy == null) continue;
            TransformComponent t = Mappers.transform.get(entity);
            if (t == null) continue;

            if (enemy.type == EnemyType.BOILER && enemy.isTelegraphing()) {
                float p = enemy.getTelegraphProgress();
                float r = 95f;
                if (!emissive) {
                    shapeDrawer.setColor(1f, 0.35f, 0.10f, 0.12f + 0.22f * p);
                    shapeDrawer.filledCircle(t.x, t.y, r);
                }
                shapeDrawer.setColor(1f, 0.67f, 0.16f, emissive ? 0.28f + 0.35f * p : 0.28f);
                shapeDrawer.filledCircle(t.x, t.y, r * Math.max(0.08f, p));
                shapeDrawer.setColor(1f, 0.35f, 0.12f, emissive ? 0.75f : 0.92f);
                shapeDrawer.circle(t.x, t.y, r, 2.6f);
            } else if (enemy.type == EnemyType.CHARGER
                && (enemy.isTelegraphing() || enemy.isChargerDashing())) {
                float p = enemy.isTelegraphing() ? enemy.getTelegraphProgress() : 1f;
                float fade = enemy.isChargerDashing() ? (1f - enemy.getTelegraphProgress() * 0.7f) : 1f;
                float len = 253f;
                float halfW = 22f;
                float dx = enemy.aimDirX;
                float dy = enemy.aimDirY;
                float px = -dy;
                float py = dx;
                float ex = t.x + dx * len;
                float ey = t.y + dy * len;
                if (!emissive) {
                    chargerLaneVerts[0] = t.x + px * halfW;
                    chargerLaneVerts[1] = t.y + py * halfW;
                    chargerLaneVerts[2] = ex + px * halfW;
                    chargerLaneVerts[3] = ey + py * halfW;
                    chargerLaneVerts[4] = ex - px * halfW;
                    chargerLaneVerts[5] = ey - py * halfW;
                    chargerLaneVerts[6] = t.x - px * halfW;
                    chargerLaneVerts[7] = t.y - py * halfW;
                    shapeDrawer.setColor(1f, 0.26f, 0.10f, (0.14f + 0.20f * p) * fade);
                    shapeDrawer.filledPolygon(chargerLaneVerts);
                }
                shapeDrawer.setColor(1f, 0.44f, 0.14f, (emissive ? 0.65f : 0.90f) * fade);
                shapeDrawer.line(t.x + px * halfW, t.y + py * halfW, ex + px * halfW, ey + py * halfW, 2.2f);
                shapeDrawer.line(t.x - px * halfW, t.y - py * halfW, ex - px * halfW, ey - py * halfW, 2.2f);
                shapeDrawer.line(ex + px * halfW, ey + py * halfW, ex - px * halfW, ey - py * halfW, 2.2f);
                // 3 forward chevron ticks animated along the lane
                float animShift = (visual.stateTime * 2.2f) % 1f;
                shapeDrawer.setColor(1f, 0.78f, 0.34f, (emissive ? 0.7f : 0.85f) * fade);
                for (int c = 0; c < 3; c++) {
                    float along = ((c + animShift) / 3f) * len;
                    float cx = t.x + dx * along;
                    float cy = t.y + dy * along;
                    float bx = cx - dx * 12f;
                    float by = cy - dy * 12f;
                    shapeDrawer.line(bx + px * 13f, by + py * 13f, cx, cy, 2.2f);
                    shapeDrawer.line(bx - px * 13f, by - py * 13f, cx, cy, 2.2f);
                }
            } else if (enemy.type == EnemyType.GUNNER && enemy.isTelegraphing()) {
                float p = enemy.getTelegraphProgress();
                shapeDrawer.setColor(1f, 0.40f, 0.12f, emissive ? 0.45f + 0.35f * p : 0.65f);
                shapeDrawer.circle(t.x, t.y, 16f + 6f * p, 2.0f);
                float stub = 55f * (0.4f + 0.6f * p);
                shapeDrawer.setColor(1f, 0.62f, 0.22f, emissive ? 0.55f : 0.48f + 0.3f * p);
                shapeDrawer.line(t.x, t.y, t.x + enemy.aimDirX * stub, t.y + enemy.aimDirY * stub, 2.0f);
            } else if (enemy.type == EnemyType.CHARGER && enemy.isRecovering() && !emissive) {
                float pulse = 0.5f + 0.5f * MathUtils.sin(visual.stateTime * 14f);
                shapeDrawer.setColor(0.84f, 0.86f, 0.88f, 0.25f + 0.28f * pulse);
                shapeDrawer.circle(t.x, t.y, 24f + 6f * pulse, 2.4f);
            }
        }
    }
}
