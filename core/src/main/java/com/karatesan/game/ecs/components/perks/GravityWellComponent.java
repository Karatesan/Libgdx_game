package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

/**
 * Stores Gravity Well anomaly configuration and cooldown state.
 */
public class GravityWellComponent implements PerkComponent, CooldownTickable, Pool.Poolable {

    public float triggerChance;
    public float internalCooldown;
    public int maxZones;

    public float radius;
    public float duration;
    public float pullSpeed;
    public float absorbRatio;
    public float baseDamagePercent;
    public float maxStoredMultiplier;
    public float collapsePullImpulse;

    public float cooldownTimer;

    @Override
    public void tickCooldowns(float deltaTime) {
        cooldownTimer = CooldownTickable.countdown(cooldownTimer, deltaTime);
    }

    @Override
    public void reset() {
        triggerChance = 0f;
        internalCooldown = 0f;
        maxZones = 0;
        radius = 0f;
        duration = 0f;
        pullSpeed = 0f;
        absorbRatio = 0f;
        baseDamagePercent = 0f;
        maxStoredMultiplier = 0f;
        collapsePullImpulse = 0f;
        cooldownTimer = 0f;
    }
}
