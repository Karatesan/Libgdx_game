package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

/**
 * Stores Chaos Theory 2-pillar spacetime anomaly configuration and cooldown state.
 */
public class ChaosTheoryComponent implements PerkComponent, CooldownTickable, Pool.Poolable {

    // Trigger config
    public float triggerChance;
    public float internalCooldown;
    public int maxZonesPerType;

    // Pillar 1: Singularity (gravity pull + damage absorption -> collapse implosion)
    public float singularityRadius;
    public float singularityDuration;
    public float singularityPullSpeed;
    public float singularityAbsorbRatio;
    public float singularityBaseDamagePercent;
    public float singularityMaxStoredMultiplier;
    public float singularityCollapsePullImpulse;

    // Pillar 2: Chrono Rift (slow + vulnerability + bullet Warp Charge)
    public float timeBubbleRadius;
    public float timeBubbleDuration;
    public float timeBubbleSlowPercent;
    public float timeBubbleVulnerability;
    public float warpDamageBonus;
    public float warpSpeedBonus;
    public float warpCritChanceBonus;
    public int warpBonusPierce;

    // Fusion: Paradox Detonation (Singularity + Chrono Rift overlap)
    public float paradoxBuildUpDuration;
    public float paradoxRadius;
    public float paradoxDamagePercent;
    public float paradoxAbsorbMultiplier;
    public float paradoxStunDuration;
    public float paradoxEchoDelay;
    public float paradoxEchoDamageRatio;
    public float paradoxCooldown;

    // Runtime
    public float cooldownTimer;
    public float paradoxCooldownTimer;

    @Override
    public void tickCooldowns(float deltaTime) {
        cooldownTimer = CooldownTickable.countdown(cooldownTimer, deltaTime);
        paradoxCooldownTimer = CooldownTickable.countdown(paradoxCooldownTimer, deltaTime);
    }

    @Override
    public void reset() {
        triggerChance = 0f;
        internalCooldown = 0f;
        maxZonesPerType = 0;

        singularityRadius = 0f;
        singularityDuration = 0f;
        singularityPullSpeed = 0f;
        singularityAbsorbRatio = 0f;
        singularityBaseDamagePercent = 0f;
        singularityMaxStoredMultiplier = 0f;
        singularityCollapsePullImpulse = 0f;

        timeBubbleRadius = 0f;
        timeBubbleDuration = 0f;
        timeBubbleSlowPercent = 0f;
        timeBubbleVulnerability = 0f;
        warpDamageBonus = 0f;
        warpSpeedBonus = 0f;
        warpCritChanceBonus = 0f;
        warpBonusPierce = 0;

        paradoxBuildUpDuration = 0f;
        paradoxRadius = 0f;
        paradoxDamagePercent = 0f;
        paradoxAbsorbMultiplier = 0f;
        paradoxStunDuration = 0f;
        paradoxEchoDelay = 0f;
        paradoxEchoDamageRatio = 0f;
        paradoxCooldown = 0f;

        cooldownTimer = 0f;
        paradoxCooldownTimer = 0f;
    }
}
