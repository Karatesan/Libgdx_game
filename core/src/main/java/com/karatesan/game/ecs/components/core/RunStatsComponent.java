package com.karatesan.game.ecs.components.core;

import com.badlogic.ashley.core.Component;
import java.util.Arrays;

/**
 * Shared per-run combat, defense, sustain, and progression statistics.
 * Attached to the session entity so both headless balance runs and the live Game Over screen read the same data.
 */
public class RunStatsComponent implements Component {

    // Disjoint damage breakdown (sums to totalDamage)
    public float totalDamage;
    public float baseProjectileDamage;
    public float overchargeDamage;
    public float pierceDamage;
    public float ricochetDamage;
    public float deathBlossomDamage;
    public float soulHarvestDamage;
    public float shrapnelDamage;
    public float explosionDamage;
    public float chainExplosionDamage;
    public float trailDamage;
    public float bonusShotDamage;
    public float vitalBurstDamage;
    public float shockwaveDamage;      // iron_plates
    public float cryoShatterDamage;
    public float chainLightningDamage;
    public float chaosAnomalyDamage;
    public float omegaProtocolDamage;
    public float siegeDamage;          // mines + L3 cannon shockwave
    public float bulldozeDamage;
    public float otherDamage;

    // Combat precision, crits & peaks
    public int shotsFired;
    public int primaryBulletsSpawned;
    public int primaryBulletsHit;
    public int totalHitsDealt;
    public int critHits;
    public float critBonusDamage;
    public float overkillDamage;
    public float biggestHit;
    public boolean biggestHitWasCrit;
    public float peakDps;

    // 5-second sliding window for peakDps (zero allocations)
    private final float[] dpsBuckets = new float[5];
    private int dpsBucketIndex;
    private float dpsBucketElapsed;
    private float dpsTotalElapsed;

    // Kills by enemy type
    public int killsStandard;
    public int killsSwarmer;
    public int killsTank;
    public int killsBoiler;
    public int killsGunner;
    public int killsCharger;
    public int killsStampede;

    // Procs & caps
    public int overchargeProcs;
    public int chainExplosionProcs;
    public int soulHarvestProcs;
    public int shrapnelProcs;
    public int maxProcDepth;
    public int trailCapHits;
    public int chainLightningProcs;
    public int cryoFreezeProcs;
    public int chaosAnomalyProcs;
    public int bonusShotProcs;
    public int markKills;

    // Defense & sustain
    public int hitsTaken;
    public float damageTaken;
    public int hitsDodged;
    public float damageDodged;
    public int hitsBlocked;
    public float damageBlocked;
    public float damageMitigatedByArmor;
    public float hpHealedRegen;
    public float hpHealedLifesteal;
    public float hpHealedSkip;
    public float hpHealedCheatDeath;
    public float hpHealedMaxHpGain;
    public float hpOverhealWasted;
    public int cheatDeathTriggers;
    public String lastFatalSource = "NONE";
    public String killerType = "NONE";

    // XP tracking
    public int rawXpDropped;
    public int rawXpCollected;
    public float effectiveXpCollected;

    // HP & buff uptime profile
    public float hpRatioSum;
    public float hpRatioTime;
    public float minHpRatio = 1f;
    public float timeBelow30PctHp;
    public float lastStandOwnedTime;
    public float lastStandActiveTime;
    public float rampageOwnedTime;
    public float rampageStackTimeSum;
    public float rampageMaxStackTime;
    public float painEngineOwnedTime;
    public float painEngineStackTimeSum;
    public float siegeOwnedTime;
    public float siegeDeployedTime;

    public void recordDamageForDps(float dmg) {
        dpsBuckets[dpsBucketIndex] += dmg;
    }

    public void advanceDpsWindow(float dt) {
        if (dt <= 0f) return;
        dpsTotalElapsed += dt;
        float windowSum = 0f;
        for (float b : dpsBuckets) {
            windowSum += b;
        }
        float windowSpan = dpsTotalElapsed < 5f ? Math.max(1f, dpsTotalElapsed) : (4f + dpsBucketElapsed);
        float currentDps = windowSum / windowSpan;
        if (currentDps > peakDps) {
            peakDps = currentDps;
        }
        dpsBucketElapsed += dt;
        while (dpsBucketElapsed >= 1f) {
            dpsBucketElapsed -= 1f;
            dpsBucketIndex = (dpsBucketIndex + 1) % dpsBuckets.length;
            dpsBuckets[dpsBucketIndex] = 0f;
        }
    }

    public float accuracy() {
        return primaryBulletsSpawned > 0 ? (float) primaryBulletsHit / primaryBulletsSpawned : 0f;
    }

    public float critRate() {
        return totalHitsDealt > 0 ? (float) critHits / totalHitsDealt : 0f;
    }

    public float avgHpRatio() {
        return hpRatioTime > 0f ? hpRatioSum / hpRatioTime : 1f;
    }

    public float xpCollectionRatio() {
        return rawXpDropped > 0 ? (float) rawXpCollected / rawXpDropped : 0f;
    }

    public float lastStandUptime() {
        return lastStandOwnedTime > 0f ? lastStandActiveTime / lastStandOwnedTime : 0f;
    }

    public float rampageAvgStacks() {
        return rampageOwnedTime > 0f ? rampageStackTimeSum / rampageOwnedTime : 0f;
    }

    public float rampageMaxStackUptime() {
        return rampageOwnedTime > 0f ? rampageMaxStackTime / rampageOwnedTime : 0f;
    }

    public float painEngineAvgStacks() {
        return painEngineOwnedTime > 0f ? painEngineStackTimeSum / painEngineOwnedTime : 0f;
    }

    public float siegeUptime() {
        return siegeOwnedTime > 0f ? siegeDeployedTime / siegeOwnedTime : 0f;
    }

    public void reset() {
        totalDamage = 0f;
        baseProjectileDamage = 0f;
        overchargeDamage = 0f;
        pierceDamage = 0f;
        ricochetDamage = 0f;
        deathBlossomDamage = 0f;
        soulHarvestDamage = 0f;
        shrapnelDamage = 0f;
        explosionDamage = 0f;
        chainExplosionDamage = 0f;
        trailDamage = 0f;
        bonusShotDamage = 0f;
        vitalBurstDamage = 0f;
        shockwaveDamage = 0f;
        cryoShatterDamage = 0f;
        chainLightningDamage = 0f;
        chaosAnomalyDamage = 0f;
        omegaProtocolDamage = 0f;
        siegeDamage = 0f;
        bulldozeDamage = 0f;
        otherDamage = 0f;

        shotsFired = 0;
        primaryBulletsSpawned = 0;
        primaryBulletsHit = 0;
        totalHitsDealt = 0;
        critHits = 0;
        critBonusDamage = 0f;
        overkillDamage = 0f;
        biggestHit = 0f;
        biggestHitWasCrit = false;
        peakDps = 0f;

        Arrays.fill(dpsBuckets, 0f);
        dpsBucketIndex = 0;
        dpsBucketElapsed = 0f;
        dpsTotalElapsed = 0f;

        killsStandard = 0;
        killsSwarmer = 0;
        killsTank = 0;
        killsBoiler = 0;
        killsGunner = 0;
        killsCharger = 0;
        killsStampede = 0;

        overchargeProcs = 0;
        chainExplosionProcs = 0;
        soulHarvestProcs = 0;
        shrapnelProcs = 0;
        maxProcDepth = 0;
        trailCapHits = 0;
        chainLightningProcs = 0;
        cryoFreezeProcs = 0;
        chaosAnomalyProcs = 0;
        bonusShotProcs = 0;
        markKills = 0;

        hitsTaken = 0;
        damageTaken = 0f;
        hitsDodged = 0;
        damageDodged = 0f;
        hitsBlocked = 0;
        damageBlocked = 0f;
        damageMitigatedByArmor = 0f;
        hpHealedRegen = 0f;
        hpHealedLifesteal = 0f;
        hpHealedSkip = 0f;
        hpHealedCheatDeath = 0f;
        hpHealedMaxHpGain = 0f;
        hpOverhealWasted = 0f;
        cheatDeathTriggers = 0;
        lastFatalSource = "NONE";
        killerType = "NONE";

        rawXpDropped = 0;
        rawXpCollected = 0;
        effectiveXpCollected = 0f;

        hpRatioSum = 0f;
        hpRatioTime = 0f;
        minHpRatio = 1f;
        timeBelow30PctHp = 0f;
        lastStandOwnedTime = 0f;
        lastStandActiveTime = 0f;
        rampageOwnedTime = 0f;
        rampageStackTimeSum = 0f;
        rampageMaxStackTime = 0f;
        painEngineOwnedTime = 0f;
        painEngineStackTimeSum = 0f;
        siegeOwnedTime = 0f;
        siegeDeployedTime = 0f;
    }
}
