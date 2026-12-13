package com.karatesan.game.ecs.components.render;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Pool.Poolable;

/**
 * Describes how a persistent entity should be rendered (placeholder shape now, 1-frame sprite + code animation later).
 */
public class VisualComponent implements Component, Poolable {
    public VisualId id = VisualId.CIRCLE;
    public Color tint = Color.WHITE;
    public int variant = 0;
    public float stateTime = 0f;
    public float hitFlashTimer = 0f;

    @Override
    public void reset() {
        id = VisualId.CIRCLE;
        tint = Color.WHITE;
        variant = 0;
        stateTime = 0f;
        hitFlashTimer = 0f;
    }
}
