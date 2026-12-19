package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class PainEngineComponent implements PerkComponent, Pool.Poolable {

    public float maxCharge;
    public float minTriggerCharge;
    public float chargeMultiplier;
    public int bonusPierce;
    public float bonusKnockback;
    public float healPercentPerKill;

    public float storedCharge;

    @Override
    public void reset() {
        maxCharge = 0f;
        minTriggerCharge = 0f;
        chargeMultiplier = 0f;
        bonusPierce = 0;
        bonusKnockback = 0f;
        healPercentPerKill = 0f;
        storedCharge = 0f;
    }
}
