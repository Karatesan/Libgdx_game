package com.karatesan.game.config;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.ObjectMap;

public class GameConfig {

    // ── Display ─────────────────────────────────────────
    public float viewportWidth = 800f;
    public float viewportHeight = 600f;

    // ── Wave System ─────────────────────────────────────
    public float waveChangeTime = 60f;
    public float waveTextDuration = 3f;
    public int maxEnemiesOnScreen = 450;
    public float spawnMargin = 120f;
    public float enemyRelocateDistanceFactor = 1.4f;
    public float maxTankRatio = 0.18f;
    public float pressureFloorSpawnBoost = 1.8f;
    public float burstInterval = 22f;
    public float swarmerPackMultiplier = 2.0f;

    // ── Wave Formations ─────────────────────────────────
    public float arcStepAngle = 15f;
    public int formationScatterWeight = 25;
    public int formationArcWeight = 30;
    public int formationClusterWeight = 20;
    public int formationPincerWeight = 15;
    public float clusterRadius = 45f;
    // Circle weight is implicit: 100 - scatter - arc - cluster - pincer

    // ── Wave Definitions ────────────────────────────────
    // One entry per wave. Last entry repeats for all subsequent waves.
    public Array<WaveEntry> waves = new Array<>();

    // ── Combat ──────────────────────────────────────────
    public float iFramesDuration = 0.20f;
    public float armorConstant = 50f;
    public float minFireCooldown = 0.08f;
    public float maxFireCooldown = 3.0f;
    public float critChanceFloor = 0.f;
    public float critChanceCeiling = 0.8f;

    public float bulletSize = 4f;

    // ── Pullable ──────────────────────────────────────────
    public float pullSpeed = 220f;
    public int maxXpOrbsOnMap = 400;
    public float xpOffscreenMargin = 120f;

    // ── Enemy Behavior ──────────────────────────────────
    public float separationForce = 150f;
    public float enemySpeedVariance = 0.08f;

    // ── Progression ─────────────────────────────────────
    public float xpFormulaBase = 20f;
    public float xpFormulaExponent = 1.35f;
    public int basePerkChoices = 3;
    public float ownedPerkWeight = 3.0f;
    public float ownedRarityWeightBonus = 5.0f;
    public int maxPerkSlots = 8;
    public int startingRerolls = 1;
    public int startingBanishes = 0;
    public float skipHealPercent = 0.20f;

    public int xpThreshold(int level) {
        return (int) Math.floor(xpFormulaBase * Math.pow(level, xpFormulaExponent));
    }

    // ── Projectile Mechanics ────────────────────────────
    public float pierceDamageRetention = 0.85f;
    public float ricochetBaseRetention = 0.85f;
    public float ricochetMaxBounceRange = 700f;
    public float explosionRadius = 60f;
    public float explosionDamageRatio = 0.50f;

    // ── Gatling Heat & Overheat ─────────────────────────
    public float gatlingOverheatCoolRate = 0.55f;
    public float gatlingIdleCoolRate = 0.48f;
    public float gatlingOverheatRecoveryThreshold = 0.25f;
    public float gatlingRedlineMinCooldown = 0.055f;
    public float gatlingRedlineThreshold = 0.65f;
    public float gatlingHeatPerShotLv1 = 0.032f;
    public float gatlingHeatPerShotLv2 = 0.028f;
    public float gatlingHeatPerShotLv3 = 0.025f;
    public float gatlingRedlineFireRateBonusLv1 = 0.25f;
    public float gatlingRedlineFireRateBonusLv2 = 0.35f;
    public float gatlingRedlineFireRateBonusLv3 = 0.45f;

    private GameConfig() {}

    public static GameConfig load() {
        return load(Gdx.files.internal("data/config.json"));
    }

    public static GameConfig load(FileHandle file) {
        return new Json().fromJson(GameConfig.class, file);
    }

    public static GameConfig defaults() {
        GameConfig c = new GameConfig();
        c.waves.add(new WaveEntry(1.80f, 1, 4, 0.85f, 1.00f, 100, 0, 0, 0, 0, 0));
        c.waves.add(new WaveEntry(1.50f, 2, 8, 0.90f, 1.00f, 80, 20, 0, 0, 0, 0));
        c.waves.add(new WaveEntry(1.30f, 2, 14, 1.00f, 1.00f, 70, 25, 5, 0, 0, 0));
        c.waves.add(new WaveEntry(1.38f, 3, 18, 1.04f, 1.05f, 58, 24, 6, 12, 0, 0));
        c.waves.add(new WaveEntry(1.22f, 4, 26, 1.10f, 1.10f, 52, 26, 8, 14, 0, 0));
        c.waves.add(new WaveEntry(1.02f, 5, 36, 1.20f, 1.18f, 44, 26, 8, 12, 10, 0));
        c.waves.add(new WaveEntry(0.86f, 6, 46, 1.32f, 1.28f, 40, 28, 9, 11, 12, 0));
        c.waves.add(new WaveEntry(0.72f, 7, 60, 1.45f, 1.40f, 34, 28, 9, 10, 11, 8));
        c.waves.add(new WaveEntry(0.65f, 8, 75, 1.55f, 1.50f, 32, 28, 10, 10, 11, 9));
        c.waves.add(new WaveEntry(0.58f, 10, 90, 1.70f, 1.60f, 30, 28, 10, 11, 11, 10));
        c.waves.add(new WaveEntry(0.52f, 11, 110, 1.85f, 1.68f, 28, 29, 10, 11, 12, 10));
        c.waves.add(new WaveEntry(0.46f, 13, 130, 2.05f, 1.76f, 26, 30, 11, 11, 12, 10));
        c.waves.add(new WaveEntry(0.42f, 14, 150, 2.25f, 1.84f, 25, 30, 11, 11, 12, 11));
        c.waves.add(new WaveEntry(0.38f, 16, 175, 2.50f, 1.92f, 24, 31, 11, 11, 12, 11));
        c.waves.add(new WaveEntry(0.35f, 18, 200, 2.80f, 2.00f, 23, 31, 12, 11, 12, 11));
        return c;
    }

    public static class WaveEntry {

        public float spawnInterval;
        public int spawnCount;
        public int minEnemies = 10;
        public ObjectMap<String, Integer> weights = new ObjectMap<>();
        public int standardPct;
        public int swarmerPct;
        public int tankPct;
        public float hpScale;
        public float damageScale = 1f;

        public WaveEntry() {}

        public WaveEntry(float spawnInterval, int spawnCount, int standardPct, int swarmerPct, int tankPct,
                         float hpScale, float damageScale) {
            this(spawnInterval, spawnCount, 10, standardPct, swarmerPct, tankPct, hpScale, damageScale);
        }

        public WaveEntry(float spawnInterval, int spawnCount, int minEnemies, int standardPct, int swarmerPct,
                         int tankPct, float hpScale, float damageScale) {
            this(spawnInterval, spawnCount, minEnemies, hpScale, damageScale,
                standardPct, swarmerPct, tankPct, 0, 0, 0);
        }

        public WaveEntry(float spawnInterval, int spawnCount, int minEnemies, float hpScale, float damageScale,
                         int standardW, int swarmerW, int tankW, int boilerW, int gunnerW, int chargerW) {
            this.spawnInterval = spawnInterval;
            this.spawnCount = spawnCount;
            this.minEnemies = minEnemies;
            this.standardPct = standardW;
            this.swarmerPct = swarmerW;
            this.tankPct = tankW;
            this.hpScale = hpScale;
            this.damageScale = damageScale;
            if (standardW > 0) this.weights.put("STANDARD", standardW);
            if (swarmerW > 0) this.weights.put("SWARMER", swarmerW);
            if (tankW > 0) this.weights.put("TANK", tankW);
            if (boilerW > 0) this.weights.put("BOILER", boilerW);
            if (gunnerW > 0) this.weights.put("GUNNER", gunnerW);
            if (chargerW > 0) this.weights.put("CHARGER", chargerW);
        }
    }
}
