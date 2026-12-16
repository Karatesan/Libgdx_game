package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class ShrapnelBurstComponent implements PerkComponent, Pool.Poolable {
    public int fragmentCount;
    public float fragmentDamagePercent;
    public boolean inheritCrit;
    public boolean inheritPierce;

    @Override
    public void reset() {
        fragmentCount = 0;
        fragmentDamagePercent = 0f;
        inheritCrit = false;
        inheritPierce = false;
    }
}
