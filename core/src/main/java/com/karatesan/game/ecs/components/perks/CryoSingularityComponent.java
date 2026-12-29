package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

/**
 * Stores Cryo Singularity (Gravity Well + Frost Ring overlap fusion) configuration and cooldown state.
 */
public class CryoSingularityComponent implements PerkComponent, CooldownTickable, Pool.Poolable {

    public float buildUpDuration;
    public float radius;
    public float damagePercent;
    public float absorbMultiplier;
    public float stunDuration;
    public float cooldown;

    public float cooldownTimer;

    @Override
    public void tickCooldowns(float deltaTime) {
        cooldownTimer = CooldownTickable.countdown(cooldownTimer, deltaTime);
    }

    @Override
    public void reset() {
        buildUpDuration = 0f;
        radius = 0f;
        damagePercent = 0f;
        absorbMultiplier = 0f;
        stunDuration = 0f;
        cooldown = 0f;
        cooldownTimer = 0f;
    }
}
