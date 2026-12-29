package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class CryoShatterComponent implements PerkComponent, CooldownTickable, Pool.Poolable {

    public float triggerChance;
    public float internalCooldown;
    public int maxZones;
    public float frostRingRadius;
    public float frostRingDuration;
    public float chillSlowPercent;
    public float chillDuration;
    public float shatterRadius;
    public float shatterDamagePercent;
    public boolean shatterSpreadsChill;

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
        frostRingRadius = 0f;
        frostRingDuration = 0f;
        chillSlowPercent = 0f;
        chillDuration = 0f;
        shatterRadius = 0f;
        shatterDamagePercent = 0f;
        shatterSpreadsChill = false;
        cooldownTimer = 0f;
    }
}
