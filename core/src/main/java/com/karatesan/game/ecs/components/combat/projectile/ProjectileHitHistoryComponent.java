package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.IntSet;
import com.badlogic.gdx.utils.Pool;

public class ProjectileHitHistoryComponent implements Component, Pool.Poolable {
    public final IntSet hitTargetIds = new IntSet();

    @Override
    public void reset() {
        hitTargetIds.clear();
    }
}
