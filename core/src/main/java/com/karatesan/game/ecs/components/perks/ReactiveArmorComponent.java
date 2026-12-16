package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class ReactiveArmorComponent implements PerkComponent, Pool.Poolable {
    public float cooldown;
    public float remainingCooldown;
    public boolean ready;

    @Override
    public void reset() {
        cooldown = 0f;
        remainingCooldown = 0f;
        ready = false;
    }
}
