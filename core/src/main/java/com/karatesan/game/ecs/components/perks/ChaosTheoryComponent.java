package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

/**
 * Stores Chaos Theory battlefield anomaly configuration and proc cooldown state.
 */
public class ChaosTheoryComponent implements PerkComponent, Pool.Poolable {

    // Config
    public float triggerChance;
    public float internalCooldown;
    public int maxZonesPerType;

    public float singularityRadius;
    public float singularityDuration;
    public float singularityPullSpeed;

    public float timeBubbleRadius;
    public float timeBubbleDuration;
    public float timeBubbleSlowPercent;
    public float timeBubbleVulnerability;

    public int cloneCount;
    public float cloneDamagePercent;
    public boolean cloneInheritCrit;
    public boolean cloneInheritPierce;

    public float quantumMarkDuration;
    public float quantumRadius;
    public float quantumDamagePercent;
    public float quantumPullImpulse;

    // Runtime
    public float cooldownTimer;

    @Override
    public void reset() {
        triggerChance = 0f;
        internalCooldown = 0f;
        maxZonesPerType = 0;

        singularityRadius = 0f;
        singularityDuration = 0f;
        singularityPullSpeed = 0f;

        timeBubbleRadius = 0f;
        timeBubbleDuration = 0f;
        timeBubbleSlowPercent = 0f;
        timeBubbleVulnerability = 0f;

        cloneCount = 0;
        cloneDamagePercent = 0f;
        cloneInheritCrit = false;
        cloneInheritPierce = false;

        quantumMarkDuration = 0f;
        quantumRadius = 0f;
        quantumDamagePercent = 0f;
        quantumPullImpulse = 0f;

        cooldownTimer = 0f;
    }
}
