package com.karatesan.game.ecs.components.stats;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;

public class DefenseStatsComponent implements Component, Pool.Poolable {
    public float armor;
    public float dodgeChance;
    public float maxHitDamageCapPercent;

    @Override
    public void reset() {
        armor = 0;
        dodgeChance = 0;
        maxHitDamageCapPercent = 0f;
    }
}
