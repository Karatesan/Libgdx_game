package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class SoulHarvestComponent implements PerkComponent, Pool.Poolable {
    public float triggerChance;
    public int dartCount;
    public float dartDamagePercent;
    public boolean dartInheritCrit;

    @Override
    public void reset() {
        triggerChance = 0f;
        dartCount = 0;
        dartDamagePercent = 0f;
        dartInheritCrit = false;
    }
}
