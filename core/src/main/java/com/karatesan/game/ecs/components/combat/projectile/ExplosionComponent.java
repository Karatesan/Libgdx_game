package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;

public class ExplosionComponent implements Component, Pool.Poolable {
    public boolean damageApplied;
    public int excludedTargetId = 0;
    public float seed = 0f;
    public int procDepth = 1;
    public boolean visualBurstSpawned = false;

    @Override
    public void reset() {
        damageApplied = false;
        excludedTargetId = 0;
        seed = 0f;
        procDepth = 1;
        visualBurstSpawned = false;
    }
}
