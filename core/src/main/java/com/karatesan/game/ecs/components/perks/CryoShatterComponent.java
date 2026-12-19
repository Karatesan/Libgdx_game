package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class CryoShatterComponent implements PerkComponent, Pool.Poolable {

    public float chillSlowPercent;
    public float chillDuration;
    public float freezeChance;
    public float freezeDuration;
    public float freezeImmunity;
    public float frozenCritMultBonus;
    public float shatterRadius;
    public float shatterDamagePercent;
    public boolean shatterSpreadsChill;

    @Override
    public void reset() {
        chillSlowPercent = 0f;
        chillDuration = 0f;
        freezeChance = 0f;
        freezeDuration = 0f;
        freezeImmunity = 0f;
        frozenCritMultBonus = 0f;
        shatterRadius = 0f;
        shatterDamagePercent = 0f;
        shatterSpreadsChill = false;
    }
}
