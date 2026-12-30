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
    private static final int MAX_SMOKE = 420;
    private static final int MAX_SPARKS = 260;
    private static final int MAX_LIGHTS = 48;
    private static final int MAX_CASINGS = 160;
    private static final int MAX_DROPLETS_PER_FRAME = 48;
    private static final float GRAVITY = -840f;
    private static final float CASING_GRAVITY = -680f;
    private static final float CASING_FADE_DURATION = 0.6f;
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
    private final boolean[] decalIsScorch = new boolean[MAX_DECALS];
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
    private int explosionBurstsThisFrame = 0;

    // Soft smoke puffs ring buffer
    public static final byte SMOKE_SOFT = 0;
    public static final byte SMOKE_HEAVY = 1;
    public static final byte SMOKE_WISPY = 2;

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
    private final byte[] smokeStyle = new byte[MAX_SMOKE];
    private final float[] smokeRot = new float[MAX_SMOKE];
    private final float[] smokeRotSpeed = new float[MAX_SMOKE];
    private int smokeCursor = 0;

    // Glowing muzzle & impact sparks ring buffer
    private final float[] sparkX = new float[MAX_SPARKS];
    private final float[] sparkY = new float[MAX_SPARKS];
    private final float[] sparkZ = new float[MAX_SPARKS];
    private final float[] sparkVx = new float[MAX_SPARKS];
    private final float[] sparkVy = new float[MAX_SPARKS];
    private final float[] sparkVz = new float[MAX_SPARKS];
    private final float[] sparkLen = new float[MAX_SPARKS];
    private final float[] sparkWidth = new float[MAX_SPARKS];
    private final float[] sparkAge = new float[MAX_SPARKS];
    private final float[] sparkMaxAge = new float[MAX_SPARKS];
    private final float[] sparkR = new float[MAX_SPARKS];
    private final float[] sparkG = new float[MAX_SPARKS];
    private final float[] sparkB = new float[MAX_SPARKS];
    private final boolean[] sparkStar = new boolean[MAX_SPARKS];
    private int sparkCursor = 0;

    // Dynamic ground light spills ring buffer
    private final float[] lightX = new float[MAX_LIGHTS];
    private final float[] lightY = new float[MAX_LIGHTS];
    private final float[] lightRadius = new float[MAX_LIGHTS];
    private final float[] lightAge = new float[MAX_LIGHTS];
    private final float[] lightMaxAge = new float[MAX_LIGHTS];
    private final float[] lightR = new float[MAX_LIGHTS];
    private final float[] lightG = new float[MAX_LIGHTS];
    private final float[] lightB = new float[MAX_LIGHTS];
    private final float[] lightA = new float[MAX_LIGHTS];
    private int lightCursor = 0;

    // 2.5D bouncing shell casings ring buffer
    private final float[] casingX = new float[MAX_CASINGS];
    private final float[] casingY = new float[MAX_CASINGS];
    private final float[] casingZ = new float[MAX_CASINGS];
    private final float[] casingVx = new float[MAX_CASINGS];
    private final float[] casingVy = new float[MAX_CASINGS];
    private final float[] casingVz = new float[MAX_CASINGS];
    private final float[] casingAngle = new float[MAX_CASINGS];
    private final float[] casingSpin = new float[MAX_CASINGS];
    private final float[] casingLen = new float[MAX_CASINGS];
    private final float[] casingW = new float[MAX_CASINGS];
    private final float[] casingAge = new float[MAX_CASINGS];
    private final float[] casingMaxAge = new float[MAX_CASINGS];
    private final float[] casingR = new float[MAX_CASINGS];
    private final float[] casingG = new float[MAX_CASINGS];
    private final float[] casingB = new float[MAX_CASINGS];
    private final boolean[] casingSettled = new boolean[MAX_CASINGS];
    private int casingCursor = 0;

    // Reactive screen-edge post-FX state
    private float damageFlash = 0f;
    private float chromaIntensity = 0f;
    private float chromaTimer = 0f;
    private float chromaDuration = 0f;

    private final Color tmpC1 = new Color();
    private final Color tmpC2 = new Color();

    public void update(float dt) {
        dropletsSpawnedThisFrame = 0;
        explosionBurstsThisFrame = 0;

        if (damageFlash > 0f) {
            damageFlash = Math.max(0f, damageFlash - dt * 3.4f);
        }
        if (chromaTimer > 0f) {
            chromaTimer = Math.max(0f, chromaTimer - dt);
        }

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
            smokeRot[i] += smokeRotSpeed[i] * dt;
            float drag = Math.max(0f, 1f - 3.2f * dt);
            smokeVx[i] *= drag;
            smokeVy[i] *= drag;
        }

        for (int i = 0; i < MAX_SPARKS; i++) {
            if (sparkMaxAge[i] <= 0f) continue;
            sparkAge[i] += dt;
            if (sparkAge[i] >= sparkMaxAge[i]) {
                sparkMaxAge[i] = 0f;
                continue;
            }
            if (!sparkStar[i]) {
                sparkX[i] += sparkVx[i] * dt;
                sparkY[i] += sparkVy[i] * dt;
                sparkZ[i] += sparkVz[i] * dt;
                sparkVz[i] += -380f * dt;
                float drag = Math.max(0f, 1f - 5.2f * dt);
                sparkVx[i] *= drag;
                sparkVy[i] *= drag;
                if (sparkZ[i] < 0f) {
                    sparkZ[i] = 0f;
                    sparkVz[i] = -sparkVz[i] * 0.25f;
                }
            }
        }

        for (int i = 0; i < MAX_LIGHTS; i++) {
            if (lightMaxAge[i] <= 0f) continue;
            lightAge[i] += dt;
            if (lightAge[i] >= lightMaxAge[i]) {
                lightMaxAge[i] = 0f;
            }
        }

        for (int i = 0; i < MAX_CASINGS; i++) {
            if (casingMaxAge[i] <= 0f) continue;
            casingAge[i] += dt;
            if (casingAge[i] >= casingMaxAge[i]) {
                casingMaxAge[i] = 0f;
                continue;
            }
            if (!casingSettled[i]) {
                casingX[i] += casingVx[i] * dt;
                casingY[i] += casingVy[i] * dt;
                casingVz[i] += CASING_GRAVITY * dt;
                casingZ[i] += casingVz[i] * dt;
                casingAngle[i] += casingSpin[i] * dt;
                if (casingZ[i] <= 0f) {
                    casingZ[i] = 0f;
                    if (Math.abs(casingVz[i]) > 35f) {
                        casingVz[i] = -casingVz[i] * 0.42f;
                        casingVx[i] *= 0.55f;
                        casingVy[i] *= 0.55f;
                        casingSpin[i] *= 0.50f;
                    } else {
                        casingVz[i] = 0f;
                        casingVx[i] = 0f;
                        casingVy[i] = 0f;
                        casingSpin[i] = 0f;
                        casingSettled[i] = true;
                    }
                }
            }
        }
    }

    public void triggerDamageScreenPulse(float intensity) {
        float clamped = MathUtils.clamp(intensity, 0f, 1f);
        if (clamped > damageFlash) {
            damageFlash = clamped;
        }
        triggerChromaPulse(clamped * 0.85f, 0.22f);
    }

    public void triggerChromaPulse(float intensity, float duration) {
        if (intensity <= 0f || duration <= 0f) return;
        float currentStrength = getChromaStrength();
        if (intensity >= currentStrength) {
            chromaIntensity = MathUtils.clamp(intensity, 0f, 1f);
            chromaDuration = duration;
            chromaTimer = duration;
        }
    }

    public float getDamageFlash() {
        return damageFlash;
    }

    public float getChromaStrength() {
        if (chromaTimer <= 0f || chromaDuration <= 0f) return 0f;
        float t = MathUtils.clamp(chromaTimer / chromaDuration, 0f, 1f);
        return chromaIntensity * t * t;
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
        decalIsScorch[idx] = false;
    }

    public void spawnScorchMark(float x, float y, float blastRadius) {
        int idx = decalCursor;
        decalCursor = (decalCursor + 1) % MAX_DECALS;
        float soot = MathUtils.random(0.13f, 0.18f);
        decalX[idx] = x + MathUtils.random(-2.5f, 2.5f);
        decalY[idx] = y + MathUtils.random(-2.5f, 2.5f);
        decalScale[idx] = Math.max(28f, blastRadius * MathUtils.random(1.30f, 1.68f));
        decalRot[idx] = MathUtils.random(360f);
        decalAge[idx] = 0f;
        decalMaxAge[idx] = MathUtils.random(7.5f, 10.5f);
        decalR[idx] = soot + 0.02f;
        decalG[idx] = soot;
        decalB[idx] = soot + 0.01f;
        decalA[idx] = MathUtils.random(0.42f, 0.54f);
        decalIsScorch[idx] = true;
    }

    /** Spawns scorch mark, light, rising smoke, and 360° sparks scaled by {@code crowdAtten}. */
    public void spawnExplosionBurst(float x, float y, float radius, float crowdAtten, int activeExplosionCount) {
        float density = explosionBurstsThisFrame >= 5 ? crowdAtten * 0.45f : crowdAtten;
        float radiusScale = MathUtils.clamp(radius / 80f, 0.65f, 1.85f);

        if (explosionBurstsThisFrame < 3 && activeExplosionCount <= 6) {
            spawnScorchMark(x, y, radius);
        }
        spawnGroundLight(x, y, radius * 1.65f, 1.0f, 0.54f, 0.16f, MathUtils.lerp(0.24f, 0.66f, density), 0.22f);
        if (explosionBurstsThisFrame == 0) {
            triggerChromaPulse(0.22f * crowdAtten, 0.12f);
        }

        int smokeCount = Math.round(MathUtils.lerp(1f, 5f, density));
        for (int i = 0; i < smokeCount; i++) {
            float angle = (i / (float) Math.max(1, smokeCount)) * MathUtils.PI2 + MathUtils.random(-0.55f, 0.55f);
            float startDist = radius * MathUtils.random(0.10f, 0.34f);
            float speed = radius * MathUtils.random(0.45f, 1.05f);
            float shade = MathUtils.random(0.24f, 0.32f);
            emitSmokePuff(
                x + MathUtils.cos(angle) * startDist,
                y + MathUtils.sin(angle) * startDist,
                MathUtils.random(10f, 24f),
                MathUtils.cos(angle) * speed,
                MathUtils.sin(angle) * speed,
                MathUtils.random(28f, 62f),
                MathUtils.random(16f, 26f) * radiusScale,
                MathUtils.random(36f, 56f) * radiusScale,
                MathUtils.random(0.36f, 0.54f),
                shade + 0.03f, shade, shade,
                MathUtils.random(0.26f, 0.38f) * (0.65f + 0.35f * density),
                SMOKE_SOFT, 0f);
        }

        int sparkCount = Math.round(MathUtils.lerp(2f, 12f, density));
        for (int i = 0; i < sparkCount; i++) {
            float angle = MathUtils.random(MathUtils.PI2);
            float speed = MathUtils.random(165f, 360f) * (0.72f + 0.28f * radiusScale);
            float hot = MathUtils.random(0.25f, 0.85f);
            addSpark(x + MathUtils.cos(angle) * 6f, y + MathUtils.sin(angle) * 6f, MathUtils.random(10f, 22f),
                MathUtils.cos(angle) * speed, MathUtils.sin(angle) * speed, MathUtils.random(50f, 155f),
                MathUtils.random(8f, 16f) * (0.85f + 0.15f * radiusScale), MathUtils.random(1.3f, 2.3f),
                MathUtils.random(0.16f, 0.34f), 1.0f, MathUtils.lerp(0.62f, 0.96f, hot),
                MathUtils.lerp(0.16f, 0.68f, hot), false);
        }
        explosionBurstsThisFrame++;
    }

    public void spawnHitBloodSpray(float x, float y, float startZ, float impactAngleRad, int count, boolean crit) {
        int spawned = 0;
        while (spawned < count && dropletsSpawnedThisFrame < MAX_DROPLETS_PER_FRAME) {
            float spread = crit ? 0.68f : 0.52f;
            float angle = impactAngleRad + MathUtils.random(-spread, spread);
            float speed = crit ? MathUtils.random(130f, 265f) : MathUtils.random(95f, 210f);
            float vz = crit ? MathUtils.random(24f, 62f) : MathUtils.random(16f, 46f);
            float size = crit ? MathUtils.random(1.5f, 2.9f) : MathUtils.random(1.1f, 2.3f);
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
            float speed = MathUtils.random(85f, 225f) * (0.75f + 0.25f * sizeRatio);
            float vz = MathUtils.random(50f, 135f);
            float size = MathUtils.random(1.6f, 3.4f) * (0.85f + 0.2f * sizeRatio);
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

    public void emitSmokePuff(float x, float y, float z, float vx, float vy, float vz,
                              float startSize, float endSize, float maxAge,
                              float r, float g, float b, float a, byte style, float rotSpeed) {
        int idx = smokeCursor;
        smokeCursor = (smokeCursor + 1) % MAX_SMOKE;
        smokeX[idx] = x;
        smokeY[idx] = y;
        smokeZ[idx] = z;
        smokeVx[idx] = vx;
        smokeVy[idx] = vy;
        smokeVz[idx] = vz;
        smokeSize[idx] = startSize;
        smokeEndSize[idx] = endSize;
        smokeAge[idx] = 0f;
        smokeMaxAge[idx] = maxAge;
        smokeR[idx] = r;
        smokeG[idx] = g;
        smokeB[idx] = b;
        smokeA[idx] = a;
        smokeStyle[idx] = style;
        smokeRot[idx] = MathUtils.random(360f);
        smokeRotSpeed[idx] = rotSpeed;
    }

    public void spawnMuzzleSmoke(float x, float y, float z, float aimDeg, WeaponVisualType type) {
        int count = switch (type) {
            case SHOTGUN -> 3;
            case SIEGE -> 4;
            case RAILGUN -> 2;
            default -> MathUtils.randomBoolean(0.45f) ? 2 : 1;
        };
        float rad = aimDeg * MathUtils.degreesToRadians;
        for (int i = 0; i < count; i++) {
            float spread = rad + MathUtils.random(-0.55f, 0.55f);
            float speed = (type == WeaponVisualType.SIEGE || type == WeaponVisualType.SHOTGUN)
                ? MathUtils.random(30f, 78f)
                : MathUtils.random(18f, 48f);
            float vx = MathUtils.cos(spread) * speed;
            float vy = MathUtils.sin(spread) * speed;
            float vz = MathUtils.random(14f, 34f);

            if (type == WeaponVisualType.RAILGUN) {
                emitSmokePuff(x, y, z, vx, vy, vz, MathUtils.random(5f, 8f), MathUtils.random(16f, 24f),
                    MathUtils.random(0.28f, 0.42f), 0.72f, 0.90f, 0.96f, 0.42f, SMOKE_SOFT, 0f);
            } else if (type == WeaponVisualType.SIEGE) {
                emitSmokePuff(x, y, z, vx, vy, vz, MathUtils.random(8f, 11f), MathUtils.random(26f, 38f),
                    MathUtils.random(0.48f, 0.70f), 0.86f, 0.79f, 0.72f, 0.40f, SMOKE_SOFT, 0f);
            } else {
                emitSmokePuff(x, y, z, vx, vy, vz, MathUtils.random(4f, 7f), MathUtils.random(12f, 20f),
                    MathUtils.random(0.22f, 0.36f), 0.88f, 0.85f, 0.80f, 0.32f, SMOKE_SOFT, 0f);
            }
        }
    }

    public void spawnDeathSmoke(float x, float y, float z, float size) {
        float angle = MathUtils.random(MathUtils.PI2);
        float speed = MathUtils.random(12f, 38f);
        emitSmokePuff(x, y, z,
            MathUtils.cos(angle) * speed, MathUtils.sin(angle) * speed, MathUtils.random(22f, 52f),
            Math.max(8f, size * 0.65f), Math.max(20f, size * 1.45f), MathUtils.random(0.38f, 0.60f),
            0.82f, 0.74f, 0.76f, 0.42f, SMOKE_SOFT, 0f);
    }

    public void spawnSiegeTransitionSmoke(float x, float y, boolean deploying) {
        final int heavyCount = deploying ? 38 : 34;
        for (int i = 0; i < heavyCount; i++) {
            float ox = (MathUtils.random() + MathUtils.random() - 1f) * 32f;
            float oy = (MathUtils.random() + MathUtils.random() - 1f) * 32f;
            float z = MathUtils.random(6f, 60f);
            float angle = MathUtils.random(MathUtils.PI2);
            float speed = MathUtils.random(8f, 36f);
            float r, g, b;
            if (z < 24f) {
                float shade = MathUtils.random(0.48f, 0.58f);
                r = shade + 0.02f;
                g = shade + 0.01f;
                b = shade;
            } else {
                float shade = MathUtils.random(0.68f, 0.80f);
                r = shade + 0.03f;
                g = shade + 0.01f;
                b = shade - 0.02f;
            }
            emitSmokePuff(x + ox, y + oy, z,
                MathUtils.cos(angle) * speed, MathUtils.sin(angle) * speed, MathUtils.random(12f, 36f),
                MathUtils.random(44f, 62f), MathUtils.random(80f, 110f),
                deploying ? MathUtils.random(0.68f, 1.00f) : MathUtils.random(0.55f, 0.85f),
                r, g, b, MathUtils.random(0.76f, 0.90f), SMOKE_HEAVY, 0f);
        }

        final int ringCount = deploying ? 20 : 12;
        for (int i = 0; i < ringCount; i++) {
            float baseAngle = (i / (float) ringCount) * MathUtils.PI2;
            float angle = baseAngle + MathUtils.random(-0.18f, 0.18f);
            float startRadius = MathUtils.random(13f, 26f);
            float speed = deploying ? MathUtils.random(65f, 136f) : MathUtils.random(42f, 91f);
            float shade = MathUtils.random(0.66f, 0.78f);
            emitSmokePuff(
                x + MathUtils.cos(angle) * startRadius,
                y + MathUtils.sin(angle) * startRadius,
                MathUtils.random(3f, 13f),
                MathUtils.cos(angle) * speed, MathUtils.sin(angle) * speed, MathUtils.random(8f, 24f),
                MathUtils.random(26f, 36f), MathUtils.random(68f, 91f), MathUtils.random(0.58f, 0.88f),
                shade + 0.02f, shade, shade - 0.02f, MathUtils.random(0.42f, 0.58f), SMOKE_SOFT, 0f);
        }
    }

    /**
     * Heavy cannon recoil smoke: twin opposing parallel barrel-vent lines of SMOKE_HEAVY
     * plus a thin ground dust ring of SMOKE_SOFT radiating around the player.
     */
    public void spawnSiegeShotSmoke(float playerX, float playerY,
                                    float muzzleX, float muzzleY, float muzzleZ, float aimDeg) {
        float rad = aimDeg * MathUtils.degreesToRadians;
        float fwdX = MathUtils.cos(rad);
        float fwdY = MathUtils.sin(rad);
        float perpX = -fwdY;
        float perpY = fwdX;

        // 1. Twin opposing parallel muzzle-brake vent plumes
        final int perSide = 6;
        for (int side = -1; side <= 1; side += 2) {
            float dirX = perpX * side;
            float dirY = perpY * side;
            for (int i = 0; i < perSide; i++) {
                float t = i / (float) (perSide - 1);
                float sideOffset = 5f + t * 14f;
                float backOffset = MathUtils.random(-2f, 2f);
                float speed = MathUtils.lerp(48f, 118f, t) + MathUtils.random(-8f, 8f);
                float driftFwd = MathUtils.random(-8f, 8f);
                float shade = MathUtils.random(0.62f, 0.78f);
                emitSmokePuff(
                    muzzleX + dirX * sideOffset + fwdX * backOffset,
                    muzzleY + dirY * sideOffset + fwdY * backOffset,
                    muzzleZ + MathUtils.random(-2f, 2f),
                    dirX * speed + fwdX * driftFwd,
                    dirY * speed + fwdY * driftFwd,
                    MathUtils.random(4f, 16f),
                    MathUtils.lerp(11f, 16f, t) + MathUtils.random(-1.5f, 1.5f),
                    MathUtils.lerp(24f, 38f, t) + MathUtils.random(-2f, 2f),
                    MathUtils.random(0.42f, 0.64f),
                    shade + 0.03f, shade + 0.01f, shade - 0.02f,
                    MathUtils.lerp(0.82f, 0.62f, t), SMOKE_HEAVY, 0f);
            }
        }

        // 2. Thin mortar-style ground recoil dust ring around the player
        final int ringCount = 16;
        for (int i = 0; i < ringCount; i++) {
            float baseAngle = (i / (float) ringCount) * MathUtils.PI2;
            float angle = baseAngle + MathUtils.random(-0.10f, 0.10f);
            float startRadius = MathUtils.random(16f, 22f);
            float speed = MathUtils.random(75f, 112f);
            float shade = MathUtils.random(0.66f, 0.78f);
            emitSmokePuff(
                playerX + MathUtils.cos(angle) * startRadius,
                playerY + MathUtils.sin(angle) * startRadius,
                MathUtils.random(2f, 6f),
                MathUtils.cos(angle) * speed, MathUtils.sin(angle) * speed, MathUtils.random(4f, 12f),
                MathUtils.random(14f, 20f), MathUtils.random(34f, 46f),
                MathUtils.random(0.38f, 0.56f),
                shade + 0.02f, shade, shade - 0.02f,
                MathUtils.random(0.34f, 0.46f), SMOKE_SOFT, 0f);
        }
    }

    public void spawnHeatWisp(float x, float y, float z) {
        emitSmokePuff(x + MathUtils.random(-2.5f, 2.5f), y + MathUtils.random(-2.5f, 2.5f), z,
            MathUtils.random(-12f, 12f), MathUtils.random(-10f, 10f), MathUtils.random(24f, 44f),
            MathUtils.random(3.5f, 5.5f), MathUtils.random(11f, 17f), MathUtils.random(0.28f, 0.44f),
            0.90f, 0.85f, 0.80f, 0.30f, SMOKE_SOFT, 0f);
    }

    // ── Chaos Theory Anomaly Mist, Bursts & Particle Suction ─────────────────

    public void spawnChronoRiftMist(float cx, float cy, float radius, int count) {
        for (int i = 0; i < count; i++) {
            float angle = MathUtils.random(MathUtils.PI2);
            float dist = radius * MathUtils.random(0.84f, 1.08f);
            float cos = MathUtils.cos(angle);
            float sin = MathUtils.sin(angle);
            float outSpd = MathUtils.random(8f, 18f);
            float tanSpd = MathUtils.random(-14f, 14f);
            float mix = MathUtils.random(0.45f, 1.0f);
            emitSmokePuff(
                cx + cos * dist, cy + sin * dist, MathUtils.random(2f, 8f),
                cos * outSpd - sin * tanSpd, sin * outSpd + cos * tanSpd, MathUtils.random(10f, 22f),
                MathUtils.random(32f, 48f), MathUtils.random(68f, 96f), MathUtils.random(0.95f, 1.55f),
                MathUtils.lerp(0.18f, 0.74f, mix),
                MathUtils.lerp(0.56f, 0.94f, mix),
                MathUtils.lerp(0.78f, 1.00f, mix),
                MathUtils.random(0.22f, 0.34f),
                SMOKE_WISPY, MathUtils.random(-35f, 35f));
        }
    }

    public void spawnSingularityCollapseBurst(float x, float y, float radius) {
        final int count = 16;
        for (int i = 0; i < count; i++) {
            float angle = (i / (float) count) * MathUtils.PI2 + MathUtils.random(-0.22f, 0.22f);
            float cos = MathUtils.cos(angle);
            float sin = MathUtils.sin(angle);
            float speed = MathUtils.random(65f, 165f);
            float warmMix = MathUtils.random(0f, 0.45f);
            emitSmokePuff(
                x + cos * 10f, y + sin * 10f, MathUtils.random(6f, 16f),
                cos * speed, sin * speed, MathUtils.random(14f, 32f),
                MathUtils.random(28f, 44f), MathUtils.random(82f, 120f), MathUtils.random(0.50f, 0.82f),
                MathUtils.lerp(0.72f, 1.00f, warmMix),
                MathUtils.lerp(0.36f, 0.86f, warmMix),
                MathUtils.lerp(0.94f, 0.76f, warmMix),
                0.36f, SMOKE_WISPY, MathUtils.random(-48f, 48f));
        }
        spawnGroundLight(x, y, radius * 1.15f, 0.72f, 0.36f, 0.94f, 0.55f, 0.28f);
        triggerChromaPulse(0.16f, 0.12f);
    }

    public void spawnParadoxBurst(float x, float y, float radius) {
        final int smokeCount = 22;
        for (int i = 0; i < smokeCount; i++) {
            float angle = (i / (float) smokeCount) * MathUtils.PI2 + MathUtils.random(-0.20f, 0.20f);
            float cos = MathUtils.cos(angle);
            float sin = MathUtils.sin(angle);
            float speed = MathUtils.random(110f, 220f);
            boolean frost = (i % 2 == 0);
            emitSmokePuff(
                x + cos * 14f, y + sin * 14f, MathUtils.random(8f, 18f),
                cos * speed, sin * speed, MathUtils.random(18f, 42f),
                MathUtils.random(30f, 48f), MathUtils.random(96f, 140f), MathUtils.random(0.60f, 0.95f),
                frost ? 0.44f : 0.72f, frost ? 0.84f : 0.36f, frost ? 0.96f : 0.94f,
                0.40f, SMOKE_WISPY, MathUtils.random(-55f, 55f));
        }
        final int sparkCount = 14;
        for (int i = 0; i < sparkCount; i++) {
            float angle = (i / (float) sparkCount) * MathUtils.PI2 + MathUtils.random(-0.18f, 0.18f);
            float cos = MathUtils.cos(angle);
            float sin = MathUtils.sin(angle);
            float speed = MathUtils.random(180f, 340f);
            boolean frost = (i % 2 == 0);
            addSpark(x + cos * 10f, y + sin * 10f, MathUtils.random(8f, 20f),
                cos * speed, sin * speed, MathUtils.random(40f, 120f),
                MathUtils.random(10f, 18f), MathUtils.random(1.8f, 2.6f), MathUtils.random(0.24f, 0.44f),
                frost ? 0.92f : 1.00f, frost ? 0.98f : 0.86f, frost ? 1.00f : 0.76f, false);
        }
        applyRadialBlastImpulse(x, y, radius, 260f);
        spawnGroundLight(x, y, radius * 1.35f, 0.96f, 0.84f, 1.00f, 0.72f, 0.32f);
        triggerChromaPulse(0.40f, 0.20f);
    }

    private static float applySwirlPull(float cx, float cy, float x, float y,
                                        float[] vx, float[] vy, int i,
                                        float maxR, float maxRSq,
                                        float pullBase, float pullScale,
                                        float swirlBase, float swirlScale, float dt) {
        float dx = cx - x;
        float dy = cy - y;
        float dSq = dx * dx + dy * dy;
        if (dSq > maxRSq || dSq < 16f) return -1f;
        float d = (float) Math.sqrt(dSq);
        float nx = dx / d;
        float ny = dy / d;
        float falloff = 1f - d / maxR;
        float p = (pullBase + pullScale * falloff) * dt;
        float s = (swirlBase + swirlScale * falloff) * dt;
        vx[i] += nx * p - ny * s;
        vy[i] += ny * p + nx * s;
        return falloff;
    }

    public void applyAnomalySuction(float cx, float cy, float radius, float pullStrength,
                                    float swirlStrength, boolean liftCasings, float dt) {
        if (radius <= 1f || dt <= 0f) return;

        float smokeR = radius * 1.25f;
        float smokeRSq = smokeR * smokeR;
        for (int i = 0; i < MAX_SMOKE; i++) {
            if (smokeMaxAge[i] <= 0f) continue;
            float falloff = applySwirlPull(cx, cy, smokeX[i], smokeY[i], smokeVx, smokeVy, i,
                smokeR, smokeRSq, pullStrength * 0.45f, pullStrength * 0.85f,
                swirlStrength * 0.35f, swirlStrength * 0.65f, dt);
            if (falloff >= 0f && smokeZ[i] > 14f) {
                smokeVz[i] = Math.max(-18f, smokeVz[i] - 42f * falloff * dt);
                smokeZ[i] = Math.max(14f, smokeZ[i] - 28f * falloff * dt);
            }
        }

        float partR = radius * 1.15f;
        float partRSq = partR * partR;
        for (int i = 0; i < MAX_SPARKS; i++) {
            if (sparkMaxAge[i] <= 0f || sparkStar[i]) continue;
            applySwirlPull(cx, cy, sparkX[i], sparkY[i], sparkVx, sparkVy, i,
                partR, partRSq, pullStrength * 0.575f, pullStrength * 1.15f,
                0f, swirlStrength * 0.95f, dt);
        }

        for (int i = 0; i < MAX_DROPLETS; i++) {
            if (!dropActive[i]) continue;
            applySwirlPull(cx, cy, dropX[i], dropY[i], dropVx, dropVy, i,
                partR, partRSq, pullStrength * 0.55f, pullStrength * 1.10f,
                0f, swirlStrength * 0.85f, dt);
        }

        if (liftCasings) {
            for (int i = 0; i < MAX_CASINGS; i++) {
                if (casingMaxAge[i] <= 0f) continue;
                float falloff = applySwirlPull(cx, cy, casingX[i], casingY[i], casingVx, casingVy, i,
                    partR, partRSq, pullStrength * 0.34f, pullStrength * 0.85f,
                    0f, swirlStrength * 0.80f, dt);
                if (falloff < 0f) continue;
                if (casingSettled[i]) {
                    casingSettled[i] = false;
                    casingVz[i] = MathUtils.random(95f, 155f);
                    casingSpin[i] = MathUtils.random(-540f, 540f);
                } else if (casingZ[i] < 48f) {
                    casingVz[i] = Math.min(145f, casingVz[i] + (760f + 220f * falloff) * dt);
                }
            }
        }
    }

    public void applyRadialBlastImpulse(float cx, float cy, float radius, float impulse) {
        if (radius <= 1f || impulse <= 0f) return;
        float blastR = radius * 1.15f;
        float blastRSq = blastR * blastR;
        for (int i = 0; i < MAX_CASINGS; i++) {
            if (casingMaxAge[i] <= 0f) continue;
            float dx = casingX[i] - cx;
            float dy = casingY[i] - cy;
            float dSq = dx * dx + dy * dy;
            if (dSq > blastRSq) continue;
            float dist = (float) Math.sqrt(dSq);
            float d = dist > 1f ? dist : 1f;
            float falloff = 1f - dist / blastR;
            casingSettled[i] = false;
            casingVx[i] += (dx / d) * impulse * falloff;
            casingVy[i] += (dy / d) * impulse * falloff;
            casingVz[i] += 95f * falloff;
            casingSpin[i] = MathUtils.random(-720f, 720f);
        }
    }

    public void spawnMuzzleSparks(float x, float y, float z, float aimDeg, WeaponVisualType type) {
        int count = switch (type) {
            case SHOTGUN -> 6;
            case SIEGE -> 7;
            case RAILGUN -> 5;
            case MINIGUN -> 2;
            default -> 3;
        };
        float spreadRad = switch (type) {
            case SHOTGUN -> 0.65f;
            case SIEGE -> 0.72f;
            case RAILGUN -> 0.48f;
            default -> 0.42f;
        };
        float baseRad = aimDeg * MathUtils.degreesToRadians;
        for (int i = 0; i < count; i++) {
            float angle = baseRad + MathUtils.random(-spreadRad, spreadRad);
            float speed = MathUtils.random(190f, 420f);
            float vz = MathUtils.random(-15f, 45f);
            float maxAge = MathUtils.random(0.07f, 0.16f);
            float r, g, b;
            if (type == WeaponVisualType.RAILGUN) {
                r = 0.45f; g = 0.95f; b = 1.0f;
            } else if (type == WeaponVisualType.SIEGE) {
                r = 1.0f; g = MathUtils.random(0.48f, 0.78f); b = 0.18f;
            } else {
                r = 1.0f; g = MathUtils.random(0.70f, 0.94f); b = MathUtils.random(0.24f, 0.55f);
            }
            addSpark(x, y, z, MathUtils.cos(angle) * speed, MathUtils.sin(angle) * speed, vz,
                MathUtils.random(7f, 15f), MathUtils.random(1.2f, 2.1f), maxAge, r, g, b, false);
        }
    }

    public void spawnImpactBurst(float x, float y, float z, float impactRad,
                                 float r, float g, float b, boolean crit) {
        // Central crisp 4-point impact flash star
        float starSize = crit ? MathUtils.random(16f, 22f) : MathUtils.random(9f, 13f);
        float starLife = crit ? 0.095f : 0.068f;
        addSpark(x, y, z, 0f, 0f, 0f, starSize, crit ? 2.6f : 1.9f, starLife, r, g, b, true);

        int count = crit ? 6 : 3;
        for (int i = 0; i < count; i++) {
            float angle = impactRad + MathUtils.random(-1.15f, 1.15f);
            float speed = crit ? MathUtils.random(150f, 340f) : MathUtils.random(110f, 240f);
            float vz = MathUtils.random(15f, 80f);
            float len = crit ? MathUtils.random(9f, 17f) : MathUtils.random(6f, 11f);
            addSpark(x, y, z, MathUtils.cos(angle) * speed, MathUtils.sin(angle) * speed, vz,
                len, crit ? 2.0f : 1.4f, MathUtils.random(0.08f, 0.17f), r, g, b, false);
        }
    }

    private void addSpark(float x, float y, float z, float vx, float vy, float vz,
                          float len, float width, float maxAge,
                          float r, float g, float b, boolean isStar) {
        int idx = sparkCursor;
        sparkCursor = (sparkCursor + 1) % MAX_SPARKS;
        sparkX[idx] = x;
        sparkY[idx] = y;
        sparkZ[idx] = z;
        sparkVx[idx] = vx;
        sparkVy[idx] = vy;
        sparkVz[idx] = vz;
        sparkLen[idx] = len;
        sparkWidth[idx] = width;
        sparkAge[idx] = 0f;
        sparkMaxAge[idx] = maxAge;
        sparkR[idx] = r;
        sparkG[idx] = g;
        sparkB[idx] = b;
        sparkStar[idx] = isStar;
    }

    public void spawnGroundLight(float x, float y, float radius,
                                 float r, float g, float b, float alpha, float duration) {
        if (duration <= 0f || radius <= 0f) return;
        int idx = lightCursor;
        lightCursor = (lightCursor + 1) % MAX_LIGHTS;
        lightX[idx] = x;
        lightY[idx] = y;
        lightRadius[idx] = radius;
        lightAge[idx] = 0f;
        lightMaxAge[idx] = duration;
        lightR[idx] = r;
        lightG[idx] = g;
        lightB[idx] = b;
        lightA[idx] = alpha;
    }

    public void spawnShellCasing(float x, float y, float z, float aimDeg, WeaponVisualType type) {
        if (type == WeaponVisualType.RAILGUN) {
            // Railgun vents sideways cyan electric sparks instead of a brass casing
            float sideRad = (aimDeg - 90f) * MathUtils.degreesToRadians;
            for (int i = 0; i < 3; i++) {
                float a = sideRad + (i == 0 ? 0f : MathUtils.PI) + MathUtils.random(-0.45f, 0.45f);
                float sp = MathUtils.random(120f, 220f);
                addSpark(x, y, z, MathUtils.cos(a) * sp, MathUtils.sin(a) * sp, MathUtils.random(10f, 40f),
                    MathUtils.random(6f, 11f), 1.4f, MathUtils.random(0.08f, 0.14f), 0.35f, 0.94f, 1.0f, false);
            }
            return;
        }

        int idx = casingCursor;
        casingCursor = (casingCursor + 1) % MAX_CASINGS;

        float ejectDeg = aimDeg - 90f + MathUtils.random(-24f, 24f);
        float ejectRad = ejectDeg * MathUtils.degreesToRadians;
        float speed = MathUtils.random(45f, 105f);

        casingX[idx] = x;
        casingY[idx] = y;
        casingZ[idx] = z;
        casingVx[idx] = MathUtils.cos(ejectRad) * speed;
        casingVy[idx] = MathUtils.sin(ejectRad) * speed;
        casingVz[idx] = MathUtils.random(70f, 135f);
        casingAngle[idx] = MathUtils.random(360f);
        casingSpin[idx] = MathUtils.random(-650f, 650f);
        casingAge[idx] = 0f;
        casingMaxAge[idx] = MathUtils.random(2.2f, 3.2f);
        casingSettled[idx] = false;

        if (type == WeaponVisualType.SHOTGUN) {
            casingLen[idx] = 4.2f;
            casingW[idx] = 2.0f;
            casingR[idx] = 0.86f;
            casingG[idx] = 0.22f;
            casingB[idx] = 0.18f;
        } else if (type == WeaponVisualType.SIEGE) {
            casingLen[idx] = 5.4f;
            casingW[idx] = 2.4f;
            casingR[idx] = 0.96f;
            casingG[idx] = 0.72f;
            casingB[idx] = 0.28f;
        } else {
            casingLen[idx] = 3.2f;
            casingW[idx] = 1.4f;
            casingR[idx] = 0.95f;
            casingG[idx] = 0.78f;
            casingB[idx] = 0.34f;
        }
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

            Texture tex = decalIsScorch[i] ? bank.scorchTexture : bank.splatterTextures[decalVariant[i] & 3];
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
        Texture heavy = bank.contactShadow;
        Texture wispy = bank.wispyCloud;
        for (int i = 0; i < MAX_SMOKE; i++) {
            float maxAge = smokeMaxAge[i];
            if (maxAge <= 0f) continue;
            float t = MathUtils.clamp(smokeAge[i] / maxAge, 0f, 1f);
            float size = MathUtils.lerp(smokeSize[i], smokeEndSize[i], t);
            float drawY = IsoProjection.worldToDisplayY(smokeY[i]) + smokeZ[i];
            float half = size * 0.5f;
            byte style = smokeStyle[i];
            if (style == SMOKE_WISPY) {
                float env;
                if (t < 0.16f) {
                    env = t / 0.16f;
                } else {
                    float inv = 1f - (t - 0.16f) / 0.84f;
                    env = inv * inv;
                }
                float alpha = smokeA[i] * env;
                if (alpha <= 0.008f) continue;
                batch.setColor(smokeR[i], smokeG[i], smokeB[i], alpha);
                batch.draw(wispy, smokeX[i] - half, drawY - half, half, half, size, size,
                    1f, 1f, smokeRot[i], 0, 0, wispy.getWidth(), wispy.getHeight(), false, false);
                continue;
            }
            float alpha;
            Texture tex;
            if (style == SMOKE_HEAVY) {
                tex = heavy;
                if (t < 0.28f) {
                    alpha = smokeA[i];
                } else {
                    float fadeT = (t - 0.28f) / 0.72f;
                    float fadeInv = 1f - fadeT;
                    alpha = smokeA[i] * fadeInv * fadeInv;
                }
            } else {
                tex = soft;
                float inv = 1f - t;
                alpha = smokeA[i] * inv * inv;
            }
            if (alpha <= 0.01f) continue;

            batch.setColor(smokeR[i], smokeG[i], smokeB[i], alpha);
            batch.draw(tex, smokeX[i] - half, drawY - half, size, size);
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
            float stretch = MathUtils.clamp(1f + speed * 0.0022f, 1f, 1.55f);
            float r = dropSize[i] * 0.50f;

            shapeDrawer.setColor(dropR[i], dropG[i], dropB[i], 0.94f);
            shapeDrawer.filledEllipse(dx, dy, r * stretch, r * 0.68f, angle);
        }
        shapeDrawer.setColor(Color.WHITE);
    }

    /** Renders additive ground light spills. Call on groundMatrix with additive blending active. */
    public void renderGroundLights(SpriteBatch batch, SpriteBank bank, boolean emissivePass) {
        Texture soft = bank.softCircle;
        float mult = emissivePass ? 0.85f : 0.62f;
        for (int i = 0; i < MAX_LIGHTS; i++) {
            float maxAge = lightMaxAge[i];
            if (maxAge <= 0f) continue;
            float t = MathUtils.clamp(lightAge[i] / maxAge, 0f, 1f);
            float inv = 1f - t;
            float alpha = lightA[i] * inv * inv * mult;
            if (alpha <= 0.008f) continue;
            float d = lightRadius[i] * 2f * (0.85f + 0.25f * t);
            float half = d * 0.5f;
            batch.setColor(lightR[i], lightG[i], lightB[i], alpha);
            batch.draw(soft, lightX[i] - half, lightY[i] - half, d, d);
        }
        batch.setColor(Color.WHITE);
    }

    /** Renders settled shell casings on the ground plane. Call during Pass 1a with groundMatrix. */
    public void renderSettledCasings(ShapeDrawer shapeDrawer) {
        for (int i = 0; i < MAX_CASINGS; i++) {
            if (!casingSettled[i]) continue;
            float maxAge = casingMaxAge[i];
            if (maxAge <= 0f) continue;
            float remaining = maxAge - casingAge[i];
            float alpha = remaining < CASING_FADE_DURATION
                ? MathUtils.clamp(remaining / CASING_FADE_DURATION, 0f, 1f) * 0.92f
                : 0.92f;
            if (alpha <= 0.01f) continue;

            float rad = casingAngle[i] * MathUtils.degreesToRadians;
            float cos = MathUtils.cos(rad);
            float sin = MathUtils.sin(rad);
            float halfL = casingLen[i] * 0.5f;
            shapeDrawer.setColor(casingR[i] * 0.78f, casingG[i] * 0.78f, casingB[i] * 0.78f, alpha);
            shapeDrawer.line(
                casingX[i] - cos * halfL, casingY[i] - sin * halfL,
                casingX[i] + cos * halfL, casingY[i] + sin * halfL,
                casingW[i], false);
        }
        shapeDrawer.setColor(Color.WHITE);
    }

    /** Renders airborne spinning shell casings. Call during Pass 4 with camera.combined. */
    public void renderAirborneCasings(ShapeDrawer shapeDrawer) {
        for (int i = 0; i < MAX_CASINGS; i++) {
            if (casingSettled[i]) continue;
            if (casingMaxAge[i] <= 0f) continue;
            float cx = casingX[i];
            float cy = IsoProjection.worldToDisplayY(casingY[i]) + casingZ[i];
            float rad = casingAngle[i] * MathUtils.degreesToRadians;
            float cos = MathUtils.cos(rad);
            float sin = MathUtils.sin(rad);
            float halfL = casingLen[i] * 0.5f;
            shapeDrawer.setColor(casingR[i], casingG[i], casingB[i], 0.98f);
            shapeDrawer.line(cx - cos * halfL, cy - sin * halfL, cx + cos * halfL, cy + sin * halfL,
                casingW[i], false);
        }
        shapeDrawer.setColor(Color.WHITE);
    }

    /** Renders additive glowing sparks and 4-point impact stars. Call with additive blending active. */
    public void renderSparks(ShapeDrawer shapeDrawer, boolean emissivePass) {
        float boost = emissivePass ? 1.0f : 0.95f;
        for (int i = 0; i < MAX_SPARKS; i++) {
            float maxAge = sparkMaxAge[i];
            if (maxAge <= 0f) continue;
            float t = MathUtils.clamp(sparkAge[i] / maxAge, 0f, 1f);
            float inv = 1f - t;
            float alpha = inv * inv * boost;
            if (alpha <= 0.01f) continue;

            float sx = sparkX[i];
            float sy = IsoProjection.worldToDisplayY(sparkY[i]) + sparkZ[i];

            if (sparkStar[i]) {
                float arm = sparkLen[i] * (0.45f + 0.65f * t);
                float w = sparkWidth[i] * (0.4f + 0.6f * inv);
                tmpC1.set(1f, 1f, 0.96f, alpha);
                tmpC2.set(sparkR[i], sparkG[i], sparkB[i], 0f);
                shapeDrawer.line(sx - arm, sy, sx, sy, w, false, tmpC2, tmpC1);
                shapeDrawer.line(sx, sy, sx + arm, sy, w, false, tmpC1, tmpC2);
                shapeDrawer.line(sx, sy - arm, sx, sy, w, false, tmpC2, tmpC1);
                shapeDrawer.line(sx, sy, sx, sy + arm, w, false, tmpC1, tmpC2);
                float diag = arm * 0.55f;
                shapeDrawer.line(sx - diag, sy - diag, sx, sy, w * 0.7f, false, tmpC2, tmpC1);
                shapeDrawer.line(sx, sy, sx + diag, sy + diag, w * 0.7f, false, tmpC1, tmpC2);
                shapeDrawer.line(sx - diag, sy + diag, sx, sy, w * 0.7f, false, tmpC2, tmpC1);
                shapeDrawer.line(sx, sy, sx + diag, sy - diag, w * 0.7f, false, tmpC1, tmpC2);
            } else {
                float screenVy = sparkVy[i] * IsoProjection.Y_SCALE + sparkVz[i];
                float speed = (float) Math.sqrt(sparkVx[i] * sparkVx[i] + screenVy * screenVy);
                if (speed < 1f) continue;
                float dirX = sparkVx[i] / speed;
                float dirY = screenVy / speed;
                float len = sparkLen[i] * (0.35f + 0.65f * inv);
                tmpC1.set(sparkR[i], sparkG[i], sparkB[i], 0f);
                tmpC2.set(
                    MathUtils.lerp(sparkR[i], 1f, 0.45f),
                    MathUtils.lerp(sparkG[i], 1f, 0.45f),
                    MathUtils.lerp(sparkB[i], 1f, 0.45f),
                    alpha);
                shapeDrawer.line(sx - dirX * len, sy - dirY * len, sx, sy,
                    sparkWidth[i] * (0.4f + 0.6f * inv), false, tmpC1, tmpC2);
            }
        }
        shapeDrawer.setColor(Color.WHITE);
    }
}
