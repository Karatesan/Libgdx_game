package com.karatesan.game.ecs.systems.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Zero-GC ring-buffer layer for stylized floor blood splatters, ballistic 2.5D blood
 * droplets that stamp decals on landing, and soft pastel smoke puffs.
 */
public class WorldEffectsLayer {

    private static final int MAX_DECALS = 260;
    private static final int MAX_DROPLETS = 320;
    private static final int MAX_SMOKE = 120;
    private static final int MAX_DROPLETS_PER_FRAME = 48;
    private static final float GRAVITY = -460f;
    private static final float DECAL_FADE_DURATION = 4.0f;

    // Stylized Death's Door berry-crimson blood palette
    private static final float[] BLOOD_R = {0.56f, 0.66f, 0.48f};
    private static final float[] BLOOD_G = {0.14f, 0.17f, 0.12f};
    private static final float[] BLOOD_B = {0.21f, 0.24f, 0.18f};

    // Floor decals ring buffer
    private final float[] decalX = new float[MAX_DECALS];
    private final float[] decalY = new float[MAX_DECALS];
    private final float[] decalScale = new float[MAX_DECALS];
    private final float[] decalRot = new float[MAX_DECALS];
    private final float[] decalAge = new float[MAX_DECALS];
    private final float[] decalMaxAge = new float[MAX_DECALS];
    private final float[] decalR = new float[MAX_DECALS];
    private final float[] decalG = new float[MAX_DECALS];
    private final float[] decalB = new float[MAX_DECALS];
    private final float[] decalA = new float[MAX_DECALS];
    private final int[] decalVariant = new int[MAX_DECALS];
    private int decalCursor = 0;

    // Airborne ballistic blood droplets ring buffer
    private final float[] dropX = new float[MAX_DROPLETS];
    private final float[] dropY = new float[MAX_DROPLETS];
    private final float[] dropZ = new float[MAX_DROPLETS];
    private final float[] dropVx = new float[MAX_DROPLETS];
    private final float[] dropVy = new float[MAX_DROPLETS];
    private final float[] dropVz = new float[MAX_DROPLETS];
    private final float[] dropSize = new float[MAX_DROPLETS];
    private final float[] dropR = new float[MAX_DROPLETS];
    private final float[] dropG = new float[MAX_DROPLETS];
    private final float[] dropB = new float[MAX_DROPLETS];
    private final boolean[] dropActive = new boolean[MAX_DROPLETS];
    private int dropCursor = 0;
    private int dropletsSpawnedThisFrame = 0;

    // Soft smoke puffs ring buffer
    private final float[] smokeX = new float[MAX_SMOKE];
    private final float[] smokeY = new float[MAX_SMOKE];
    private final float[] smokeZ = new float[MAX_SMOKE];
    private final float[] smokeVx = new float[MAX_SMOKE];
    private final float[] smokeVy = new float[MAX_SMOKE];
    private final float[] smokeVz = new float[MAX_SMOKE];
    private final float[] smokeSize = new float[MAX_SMOKE];
    private final float[] smokeEndSize = new float[MAX_SMOKE];
    private final float[] smokeAge = new float[MAX_SMOKE];
    private final float[] smokeMaxAge = new float[MAX_SMOKE];
    private final float[] smokeR = new float[MAX_SMOKE];
    private final float[] smokeG = new float[MAX_SMOKE];
    private final float[] smokeB = new float[MAX_SMOKE];
    private final float[] smokeA = new float[MAX_SMOKE];
    private int smokeCursor = 0;

    public void update(float dt) {
        dropletsSpawnedThisFrame = 0;

        for (int i = 0; i < MAX_DECALS; i++) {
            if (decalMaxAge[i] > 0f) {
                decalAge[i] += dt;
                if (decalAge[i] >= decalMaxAge[i]) {
                    decalMaxAge[i] = 0f;
                }
            }
        }

        for (int i = 0; i < MAX_DROPLETS; i++) {
            if (!dropActive[i]) continue;
            dropX[i] += dropVx[i] * dt;
            dropY[i] += dropVy[i] * dt;
            dropVz[i] += GRAVITY * dt;
            dropZ[i] += dropVz[i] * dt;
            if (dropZ[i] <= 0f) {
                dropActive[i] = false;
                spawnBloodSplatter(dropX[i], dropY[i], dropSize[i] * 2.2f, false);
            }
        }

        for (int i = 0; i < MAX_SMOKE; i++) {
            if (smokeMaxAge[i] <= 0f) continue;
            smokeAge[i] += dt;
            if (smokeAge[i] >= smokeMaxAge[i]) {
                smokeMaxAge[i] = 0f;
                continue;
            }
            smokeX[i] += smokeVx[i] * dt;
            smokeY[i] += smokeVy[i] * dt;
            smokeZ[i] += smokeVz[i] * dt;
            float drag = Math.max(0f, 1f - 3.2f * dt);
            smokeVx[i] *= drag;
            smokeVy[i] *= drag;
        }
    }

    public void spawnBloodSplatter(float x, float y, float scale, boolean heavy) {
        int idx = decalCursor;
        decalCursor = (decalCursor + 1) % MAX_DECALS;

        int colorIdx = MathUtils.random(BLOOD_R.length - 1);
        float bright = heavy ? 0.92f : MathUtils.random(0.90f, 1.08f);

        decalX[idx] = x + MathUtils.random(-3f, 3f);
        decalY[idx] = y + MathUtils.random(-3f, 3f);
        decalScale[idx] = Math.max(6f, scale);
        decalRot[idx] = MathUtils.random(360f);
        decalAge[idx] = 0f;
        decalMaxAge[idx] = heavy ? MathUtils.random(17f, 22f) : MathUtils.random(14f, 19f);
        decalR[idx] = MathUtils.clamp(BLOOD_R[colorIdx] * bright, 0f, 1f);
        decalG[idx] = MathUtils.clamp(BLOOD_G[colorIdx] * bright, 0f, 1f);
        decalB[idx] = MathUtils.clamp(BLOOD_B[colorIdx] * bright, 0f, 1f);
        decalA[idx] = heavy ? 0.88f : MathUtils.random(0.66f, 0.84f);
        decalVariant[idx] = MathUtils.random(3);
    }

    public void spawnHitBloodSpray(float x, float y, float startZ, float impactAngleRad, int count, boolean crit) {
        int spawned = 0;
        while (spawned < count && dropletsSpawnedThisFrame < MAX_DROPLETS_PER_FRAME) {
            float spread = crit ? 0.95f : 0.72f;
            float angle = impactAngleRad + MathUtils.random(-spread, spread);
            float speed = crit ? MathUtils.random(95f, 210f) : MathUtils.random(60f, 155f);
            float vz = crit ? MathUtils.random(95f, 185f) : MathUtils.random(65f, 140f);
            float size = crit ? MathUtils.random(3.2f, 5.4f) : MathUtils.random(2.4f, 4.2f);
            addDroplet(x, y, startZ, MathUtils.cos(angle) * speed, MathUtils.sin(angle) * speed, vz, size, crit);
            spawned++;
        }
    }

    public void spawnDeathGoreBurst(float x, float y, float entitySize) {
        float sizeRatio = MathUtils.clamp(entitySize / 30f, 0.6f, 2.5f);
        int splatCount = entitySize >= 50f ? 2 : 1;
        for (int i = 0; i < splatCount; i++) {
            float ox = (i == 0) ? 0f : MathUtils.random(-entitySize * 0.35f, entitySize * 0.35f);
            float oy = (i == 0) ? 0f : MathUtils.random(-entitySize * 0.35f, entitySize * 0.35f);
            spawnBloodSplatter(x + ox, y + oy, entitySize * MathUtils.random(1.1f, 1.55f), true);
        }

        int dropletCount = MathUtils.clamp(Math.round(8f + sizeRatio * 4f), 8, 16);
        int spawned = 0;
        while (spawned < dropletCount && dropletsSpawnedThisFrame < MAX_DROPLETS_PER_FRAME) {
            float angle = MathUtils.random(MathUtils.PI2);
            float speed = MathUtils.random(55f, 175f) * (0.75f + 0.25f * sizeRatio);
            float vz = MathUtils.random(95f, 220f);
            float size = MathUtils.random(2.8f, 5.6f) * (0.85f + 0.2f * sizeRatio);
            addDroplet(x, y, entitySize * 0.35f,
                MathUtils.cos(angle) * speed, MathUtils.sin(angle) * speed, vz, size, false);
            spawned++;
        }

        int puffCount = entitySize >= 50f ? 3 : 2;
        for (int i = 0; i < puffCount; i++) {
            spawnDeathSmoke(x + MathUtils.random(-6f, 6f), y + MathUtils.random(-6f, 6f),
                entitySize * 0.3f, entitySize * 0.65f);
        }
    }

    private void addDroplet(float x, float y, float z, float vx, float vy, float vz, float size, boolean bright) {
        int idx = dropCursor;
        dropCursor = (dropCursor + 1) % MAX_DROPLETS;
        dropletsSpawnedThisFrame++;

        int colorIdx = MathUtils.random(BLOOD_R.length - 1);
        float mult = bright ? 1.18f : 1.0f;
        dropX[idx] = x;
        dropY[idx] = y;
        dropZ[idx] = z;
        dropVx[idx] = vx;
        dropVy[idx] = vy;
        dropVz[idx] = vz;
        dropSize[idx] = size;
        dropR[idx] = MathUtils.clamp(BLOOD_R[colorIdx] * mult, 0f, 1f);
        dropG[idx] = MathUtils.clamp(BLOOD_G[colorIdx] * mult, 0f, 1f);
        dropB[idx] = MathUtils.clamp(BLOOD_B[colorIdx] * mult, 0f, 1f);
        dropActive[idx] = true;
    }

    public void spawnMuzzleSmoke(float x, float y, float z, float aimDeg, WeaponVisualType type) {
        int count = switch (type) {
            case SHOTGUN, SIEGE -> 3;
            case RAILGUN -> 2;
            default -> 1;
        };
        float rad = aimDeg * MathUtils.degreesToRadians;
        for (int i = 0; i < count; i++) {
            int idx = smokeCursor;
            smokeCursor = (smokeCursor + 1) % MAX_SMOKE;

            float spread = rad + MathUtils.random(-0.55f, 0.55f);
            float speed = (type == WeaponVisualType.SIEGE || type == WeaponVisualType.SHOTGUN)
                ? MathUtils.random(30f, 78f)
                : MathUtils.random(18f, 48f);

            smokeX[idx] = x;
            smokeY[idx] = y;
            smokeZ[idx] = z;
            smokeVx[idx] = MathUtils.cos(spread) * speed;
            smokeVy[idx] = MathUtils.sin(spread) * speed;
            smokeVz[idx] = MathUtils.random(14f, 34f);
            smokeAge[idx] = 0f;

            if (type == WeaponVisualType.RAILGUN) {
                smokeSize[idx] = MathUtils.random(6f, 9f);
                smokeEndSize[idx] = MathUtils.random(18f, 26f);
                smokeMaxAge[idx] = MathUtils.random(0.28f, 0.42f);
                smokeR[idx] = 0.72f;
                smokeG[idx] = 0.90f;
                smokeB[idx] = 0.96f;
                smokeA[idx] = 0.46f;
            } else if (type == WeaponVisualType.SIEGE) {
                smokeSize[idx] = MathUtils.random(9f, 14f);
                smokeEndSize[idx] = MathUtils.random(28f, 40f);
                smokeMaxAge[idx] = MathUtils.random(0.45f, 0.65f);
                smokeR[idx] = 0.88f;
                smokeG[idx] = 0.80f;
                smokeB[idx] = 0.72f;
                smokeA[idx] = 0.52f;
            } else {
                smokeSize[idx] = MathUtils.random(5f, 8f);
                smokeEndSize[idx] = MathUtils.random(14f, 22f);
                smokeMaxAge[idx] = MathUtils.random(0.22f, 0.36f);
                smokeR[idx] = 0.90f;
                smokeG[idx] = 0.86f;
                smokeB[idx] = 0.80f;
                smokeA[idx] = 0.38f;
            }
        }
    }

    public void spawnDeathSmoke(float x, float y, float z, float size) {
        int idx = smokeCursor;
        smokeCursor = (smokeCursor + 1) % MAX_SMOKE;

        float angle = MathUtils.random(MathUtils.PI2);
        float speed = MathUtils.random(12f, 38f);
        smokeX[idx] = x;
        smokeY[idx] = y;
        smokeZ[idx] = z;
        smokeVx[idx] = MathUtils.cos(angle) * speed;
        smokeVy[idx] = MathUtils.sin(angle) * speed;
        smokeVz[idx] = MathUtils.random(22f, 52f);
        smokeSize[idx] = Math.max(8f, size * 0.65f);
        smokeEndSize[idx] = Math.max(20f, size * 1.45f);
        smokeAge[idx] = 0f;
        smokeMaxAge[idx] = MathUtils.random(0.38f, 0.60f);
        smokeR[idx] = 0.82f;
        smokeG[idx] = 0.74f;
        smokeB[idx] = 0.76f;
        smokeA[idx] = 0.42f;
    }

    /** Renders flat ground decals. Call during Pass 1 with {@code groundMatrix}. */
    public void renderFloorDecals(SpriteBatch batch, SpriteBank bank) {
        for (int i = 0; i < MAX_DECALS; i++) {
            float maxAge = decalMaxAge[i];
            if (maxAge <= 0f) continue;

            float remaining = maxAge - decalAge[i];
            float alpha = decalA[i];
            if (remaining < DECAL_FADE_DURATION) {
                alpha *= MathUtils.clamp(remaining / DECAL_FADE_DURATION, 0f, 1f);
            }
            if (alpha <= 0.01f) continue;

            Texture tex = bank.splatterTextures[decalVariant[i] & 3];
            float s = decalScale[i];
            float half = s * 0.5f;
            batch.setColor(decalR[i], decalG[i], decalB[i], alpha);
            batch.draw(tex, decalX[i] - half, decalY[i] - half, half, half, s, s, 1f, 1f,
                decalRot[i], 0, 0, tex.getWidth(), tex.getHeight(), false, false);
        }
        batch.setColor(Color.WHITE);
    }

    /** Renders airborne 2.5D blood droplets and smoke puffs. Call during Pass 4 with sprite matrix. */
    public void renderAirborneParticles(SpriteBatch batch, ShapeDrawer shapeDrawer, SpriteBank bank) {
        // Soft smoke puffs behind sharper droplets
        Texture soft = bank.softCircle;
        for (int i = 0; i < MAX_SMOKE; i++) {
            float maxAge = smokeMaxAge[i];
            if (maxAge <= 0f) continue;
            float t = MathUtils.clamp(smokeAge[i] / maxAge, 0f, 1f);
            float inv = 1f - t;
            float size = MathUtils.lerp(smokeSize[i], smokeEndSize[i], t);
            float alpha = smokeA[i] * inv * inv;
            if (alpha <= 0.01f) continue;

            float drawY = IsoProjection.worldToDisplayY(smokeY[i]) + smokeZ[i];
            float half = size * 0.5f;
            batch.setColor(smokeR[i], smokeG[i], smokeB[i], alpha);
            batch.draw(soft, smokeX[i] - half, drawY - half, size, size);
        }
        batch.setColor(Color.WHITE);

        // Ballistic blood droplets stretched along their screen-space velocity
        for (int i = 0; i < MAX_DROPLETS; i++) {
            if (!dropActive[i]) continue;
            float dx = dropX[i];
            float dy = IsoProjection.worldToDisplayY(dropY[i]) + dropZ[i];
            float screenVy = dropVy[i] * IsoProjection.Y_SCALE + dropVz[i];
            float angle = MathUtils.atan2(screenVy, dropVx[i]);
            float speed = (float) Math.sqrt(dropVx[i] * dropVx[i] + screenVy * screenVy);
            float stretch = MathUtils.clamp(1f + speed * 0.0045f, 1f, 2.2f);
            float r = dropSize[i] * 0.55f;

            shapeDrawer.setColor(dropR[i], dropG[i], dropB[i], 0.96f);
            shapeDrawer.filledEllipse(dx, dy, r * stretch, r * 0.85f, angle);
        }
        shapeDrawer.setColor(Color.WHITE);
    }
}
