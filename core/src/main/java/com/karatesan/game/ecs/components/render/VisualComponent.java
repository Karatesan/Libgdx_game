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
    public float runCyclePhase = 0f;
    public int runOctant = 0;
    public float hitFlashTimer = 0f;
    public float hitFlashDuration = 0.10f;
    public float hitSqueezeTimer = 0f;
    public float hitSqueezeDuration = 0.11f;
    public float hitSqueezeAngleRad = 0f;

    @Override
    public void reset() {
        id = VisualId.CIRCLE;
        tint = Color.WHITE;
        variant = 0;
        stateTime = 0f;
        runCyclePhase = 0f;
        runOctant = 0;
        hitFlashTimer = 0f;
        hitFlashDuration = 0.10f;
        hitSqueezeTimer = 0f;
        hitSqueezeDuration = 0.11f;
        hitSqueezeAngleRad = 0f;
    }
}
