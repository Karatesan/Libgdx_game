package com.karatesan.game.ecs.components.physics;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool.Poolable;

public class InputComponent implements Component, Poolable {
    public float moveX = 0f;
    public float moveY = 0f;
    public float aimX = 0f;
    public float aimY = 0f;
    public boolean shooting = false;

    @Override
    public void reset() {
        moveX = 0f;
        moveY = 0f;
        aimX = 0f;
        aimY = 0f;
        shooting = false;
    }
}
