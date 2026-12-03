package com.karatesan.game.ecs.components.economy;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;

public class PullableComponent implements Component, Pool.Poolable {
    public float pullSpeedMultiplier = 1f; // Heavy items can be pulled slower!
    public boolean attracted = false; // Once true, item homes on player regardless of radius

    @Override
    public void reset() {
        pullSpeedMultiplier = 1f;
        attracted = false;
    }
}
