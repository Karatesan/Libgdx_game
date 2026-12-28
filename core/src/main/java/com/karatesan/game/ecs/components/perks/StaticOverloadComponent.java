package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class StaticOverloadComponent implements PerkComponent, CooldownTickable, Pool.Poolable {

    public float triggerChance;
    public int chainTargets;
    public float chainRange;
    public float damagePercent;
    public float stunDuration;
    public float stunImmunity;
    public float internalCooldown;

    public float cooldownTimer;

    @Override
    public void tickCooldowns(float deltaTime) {
        cooldownTimer = CooldownTickable.countdown(cooldownTimer, deltaTime);
    }

    @Override
    public void reset() {
        triggerChance = 0f;
        chainTargets = 0;
        chainRange = 0f;
        damagePercent = 0f;
        stunDuration = 0f;
        stunImmunity = 0f;
        internalCooldown = 0f;
        cooldownTimer = 0f;
    }
}
