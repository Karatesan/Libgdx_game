package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class ChainReactionComponent implements PerkComponent, Pool.Poolable {
    public float chance;

    @Override
    public void reset() {
        chance = 0f;
    }
}
