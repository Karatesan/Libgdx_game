package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool.Poolable;

public class BulletComponent implements Component, Poolable {
    public float range;
    public float distanceTravelled = 0f;

    @Override
    public void reset() {
        range = 0f;
        distanceTravelled = 0f;
    }
}
