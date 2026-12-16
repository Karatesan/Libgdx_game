package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

public class ChaosTheoryComponent implements PerkComponent, Pool.Poolable {

    public enum EffectKind {
        PIERCE,
        GUARANTEED_RICOCHET,
        GUARANTEED_CRIT,
        GUARANTEED_EXPLOSION
    }

    public record EffectEntry(EffectKind kind, int value, float critMultBonus, float radiusBonus) {}

    public int count;
    public final Array<EffectEntry> pool = new Array<>();

    @Override
    public void reset() {
        count = 0;
        pool.clear();
    }
}
