package com.karatesan.game.ecs.components.perks;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;

public class LifeStealComponent implements Component, Pool.Poolable {
    public float flatHpPerHit;
    public float flatHpPerKill;
    public float percentageOfDamageDealtHeal;
    public float maxHealPerSecond;
    public float windowStartTime = -1f;
    public float healedInWindow;

    @Override
    public void reset() {
        flatHpPerHit = 0f;
        flatHpPerKill = 0f;
        percentageOfDamageDealtHeal = 0f;
        maxHealPerSecond = 0f;
        windowStartTime = -1f;
        healedInWindow = 0f;
    }
}
