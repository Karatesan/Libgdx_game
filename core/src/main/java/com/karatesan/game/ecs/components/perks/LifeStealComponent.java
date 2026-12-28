package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class LifeStealComponent implements PerkComponent, CooldownTickable, Pool.Poolable {
    public float flatHpPerHit;
    public float flatHpPerKill;
    public float percentageOfDamageDealtHeal;
    public float maxHealPerSecond;
    public float windowTimer;
    public float healedInWindow;

    @Override
    public void tickCooldowns(float deltaTime) {
        if (windowTimer > 0f) {
            windowTimer = CooldownTickable.countdown(windowTimer, deltaTime);
            if (windowTimer <= 0f) {
                healedInWindow = 0f;
            }
        }
    }

    @Override
    public void reset() {
        flatHpPerHit = 0f;
        flatHpPerKill = 0f;
        percentageOfDamageDealtHeal = 0f;
        maxHealPerSecond = 0f;
        windowTimer = 0f;
        healedInWindow = 0f;
    }
}
