package com.karatesan.game.ecs.components.perks;

/**
 * Implemented by player perk components that maintain self-contained cooldown or recharge timers.
 * Ticked once per frame by {@link com.karatesan.game.ecs.systems.perks.PerkCooldownSystem}.
 */
public interface CooldownTickable {

    void tickCooldowns(float deltaTime);

    static float countdown(float timer, float deltaTime) {
        return timer > 0f ? Math.max(0f, timer - deltaTime) : 0f;
    }
}
