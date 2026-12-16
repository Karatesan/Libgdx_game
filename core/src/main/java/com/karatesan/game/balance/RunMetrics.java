package com.karatesan.game.balance;

import com.karatesan.game.ecs.components.core.RunStatsComponent;
import java.util.ArrayList;
import java.util.List;

/**
 * Metrics container for a single headless simulation run.
 */
public class RunMetrics {
    public String mode = "STRATEGIES";
    public String strategy;
    public String startingPerks = "";
    public int runIndex;
    public long seed;

    public float survivalTime;
    public int finalLevel;
    public int killCount;
    public int finalWave;
    public boolean survivedLimit;

    public int enemiesAliveAtDeath;
    public int xpOnMapAtDeath;

    // Entity / engine peaks
    public int maxEnemiesAlive;
    public float secondsAtEnemyCap;
    public int maxBulletsAlive;
    public int maxExplosionsAlive;
    public int maxXpOrbsAlive;
    public int maxTotalEntities;

    // Cap saturation & build progression
    public boolean hitMinFireCooldownCap;
    public boolean hitCritChanceCap;
    public float timeSlotsFull = -1f;
    public float timeAllMaxed = -1f;

    // Checkpoints (60s, 120s, 180s, 300s)
    public static final int[] CHECKPOINT_SECONDS = {60, 120, 180, 300};
    public final int[] cpLevel = new int[CHECKPOINT_SECONDS.length];
    public final int[] cpKills = new int[CHECKPOINT_SECONDS.length];
    public final int[] cpEnemies = new int[CHECKPOINT_SECONDS.length];

    public RunStatsComponent stats = new RunStatsComponent();
    public final List<String> perkHistory = new ArrayList<>();

    public String perkHistoryJoined() {
        if (perkHistory.isEmpty()) return "";
        return String.join(";", perkHistory);
    }
}
