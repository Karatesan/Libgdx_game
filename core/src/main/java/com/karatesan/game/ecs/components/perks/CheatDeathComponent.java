package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class CheatDeathComponent implements PerkComponent, CooldownTickable, Pool.Poolable {
    public float restoreHpPercent;
    public float invincibilityDuration;
    public float remainingCooldown = 0;
    public float cooldown = 0;
    public boolean invincibilityActive = false;

    @Override
    public void tickCooldowns(float deltaTime) {
        remainingCooldown = CooldownTickable.countdown(remainingCooldown, deltaTime);
    }

    @Override
    public void reset() {
        restoreHpPercent = 0;
        invincibilityDuration = 0;
        cooldown = 0;
        remainingCooldown = 0;
        invincibilityActive = false;
    }
}
