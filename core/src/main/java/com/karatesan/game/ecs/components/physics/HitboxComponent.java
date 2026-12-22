package com.karatesan.game.ecs.components.physics;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool.Poolable;

public class HitboxComponent implements Component, Poolable {
    public float radius = 10f;
    public float bodyRadius = 0f;
    public float bodyMinZ = 0f;
    public float bodyMaxZ = 0f;

    public float bodyCenterZ() {
        return 0.5f * (bodyMinZ + bodyMaxZ);
    }

    @Override
    public void reset() {
        radius = 10f;
        bodyRadius = 0f;
        bodyMinZ = 0f;
        bodyMaxZ = 0f;
    }
}
