package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

/**
 * Stores configuration and runtime deployment state for Siege Protocol.
 */
public class SiegeProtocolComponent implements PerkComponent, CooldownTickable, Pool.Poolable {

    public static final String SOURCE_ID = "siege_protocol";
    public static final float DEPLOY_ANIM_DURATION = 0.80f;

    // Config
    public float deployDelay;
    public float repulseRadius;
    public float repulseKnockback;
    public float repulseCooldown;
    public float mineInterval;
    public int maxMines;
    public float mineLifetime;
    public float mineTriggerRadius;
    public float mineBlastRadius;
    public float mineDamagePercent;
    public float mineKnockback;
    public float mineSlowPercent;
    public float mineSlowDuration;
    public float cannonShockwaveRadius;
    public float cannonShockwaveDamagePercent;
    public final Array<Buff> stationaryBuffs = new Array<>(8);

    // Runtime
    public float stationaryTimer;
    public boolean deployed;
    public float repulseCooldownTimer;
    public float mineSpawnTimer;
    public float mineAngleOffset;
    public float deployAnimTimer;
    public float deployAnimDuration;
    public boolean deploySmokePending;
    public boolean undeploySmokePending;

    @Override
    public void tickCooldowns(float deltaTime) {
        repulseCooldownTimer = CooldownTickable.countdown(repulseCooldownTimer, deltaTime);
        // Intentionally ticks continuously while mobile; SiegeProtocolSystem floors to 0.35s on deploy.
        mineSpawnTimer = CooldownTickable.countdown(mineSpawnTimer, deltaTime);
    }

    @Override
    public void reset() {
        deployDelay = 0f;
        repulseRadius = 0f;
        repulseKnockback = 0f;
        repulseCooldown = 0f;
        mineInterval = 0f;
        maxMines = 0;
        mineLifetime = 0f;
        mineTriggerRadius = 0f;
        mineBlastRadius = 0f;
        mineDamagePercent = 0f;
        mineKnockback = 0f;
        mineSlowPercent = 0f;
        mineSlowDuration = 0f;
        cannonShockwaveRadius = 0f;
        cannonShockwaveDamagePercent = 0f;
        stationaryBuffs.clear();

        stationaryTimer = 0f;
        deployed = false;
        repulseCooldownTimer = 0f;
        mineSpawnTimer = 0f;
        mineAngleOffset = 0f;
        deployAnimTimer = 0f;
        deployAnimDuration = 0f;
        deploySmokePending = false;
        undeploySmokePending = false;
    }
}
