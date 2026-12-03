package com.karatesan.game.ecs.components.render;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Pool.Poolable;

public class ShapeComponent implements Component, Poolable {
    public Color color = Color.WHITE;

    @Override
    public void reset() {
        color = Color.WHITE;
    }
}
