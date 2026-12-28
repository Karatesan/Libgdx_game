package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class ShrapnelCarapaceComponent implements PerkComponent, CooldownTickable, Pool.Poolable {

    public float internalCooldown;
    public int projectileCount;
    public float baseDamage;
    public float armorScaling;
    public int procDepth = 1;

    public float cooldownTimer;

    @Override
    public void tickCooldowns(float deltaTime) {
        cooldownTimer = CooldownTickable.countdown(cooldownTimer, deltaTime);
    }

    @Override
    public void reset() {
        internalCooldown = 0f;
        projectileCount = 0;
        baseDamage = 0f;
        armorScaling = 0f;
        procDepth = 1;
        cooldownTimer = 0f;
    }
}
