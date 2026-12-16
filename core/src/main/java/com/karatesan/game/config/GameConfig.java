package com.karatesan.game.config;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Json;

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
    public float iFramesDuration = 0.40f;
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

    private GameConfig() {}

    public static GameConfig load() {
        return load(Gdx.files.internal("data/config.json"));
    }

    public static GameConfig load(FileHandle file) {
        return new Json().fromJson(GameConfig.class, file);
    }

    public static GameConfig defaults() {
        GameConfig c = new GameConfig();
        c.waves.add(new WaveEntry(1.80f, 1, 4, 100, 0, 0, 0.85f, 1.00f));
        c.waves.add(new WaveEntry(1.50f, 2, 8, 80, 20, 0, 0.90f, 1.00f));
        c.waves.add(new WaveEntry(1.30f, 2, 14, 70, 25, 5, 1.00f, 1.00f));
        c.waves.add(new WaveEntry(1.38f, 3, 18, 67, 26, 7, 1.04f, 1.05f));
        c.waves.add(new WaveEntry(1.22f, 4, 26, 61, 30, 9, 1.10f, 1.10f));
        c.waves.add(new WaveEntry(1.02f, 5, 36, 56, 34, 10, 1.20f, 1.18f));
        c.waves.add(new WaveEntry(0.86f, 6, 46, 53, 36, 11, 1.32f, 1.28f));
        c.waves.add(new WaveEntry(0.72f, 7, 60, 50, 38, 12, 1.45f, 1.40f));
        c.waves.add(new WaveEntry(0.65f, 8, 75, 50, 36, 14, 1.55f, 1.50f));
        c.waves.add(new WaveEntry(0.58f, 10, 90, 48, 38, 14, 1.70f, 1.60f));
        c.waves.add(new WaveEntry(0.52f, 11, 110, 48, 38, 14, 1.85f, 1.68f));
        c.waves.add(new WaveEntry(0.46f, 13, 130, 46, 39, 15, 2.05f, 1.76f));
        c.waves.add(new WaveEntry(0.42f, 14, 150, 46, 39, 15, 2.25f, 1.84f));
        c.waves.add(new WaveEntry(0.38f, 16, 175, 45, 40, 15, 2.50f, 1.92f));
        c.waves.add(new WaveEntry(0.35f, 18, 200, 45, 40, 15, 2.80f, 2.00f));
        return c;
    }

    public static class WaveEntry {

        public float spawnInterval;
        public int spawnCount;
        public int minEnemies = 10;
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
            this.spawnInterval = spawnInterval;
            this.spawnCount = spawnCount;
            this.minEnemies = minEnemies;
            this.standardPct = standardPct;
            this.swarmerPct = swarmerPct;
            this.tankPct = tankPct;
            this.hpScale = hpScale;
            this.damageScale = damageScale;
        }
    }
}
