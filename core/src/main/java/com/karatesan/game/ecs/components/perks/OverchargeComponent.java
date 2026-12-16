package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class OverchargeComponent implements PerkComponent, Pool.Poolable {
    public int interval;
    public float damageMultiplier = 1f;
    public int bonusPierce;
    public float sizeMultiplier = 1f;
    public boolean guaranteedCrit;
    public int shotCounter;

    @Override
    public void reset() {
        interval = 0;
        damageMultiplier = 1f;
        bonusPierce = 0;
        sizeMultiplier = 1f;
        guaranteedCrit = false;
        shotCounter = 0;
    }
}
