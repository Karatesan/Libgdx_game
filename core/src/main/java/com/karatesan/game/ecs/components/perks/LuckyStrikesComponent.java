package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class LuckyStrikesComponent implements PerkComponent, Pool.Poolable {

    public float triggerChance;
    public float damagePercent;
    public float internalCooldown;
    public float cooldownTimer;

    @Override
    public void reset() {
        triggerChance = 0f;
        damagePercent = 0f;
        internalCooldown = 0f;
        cooldownTimer = 0f;
    }
}
