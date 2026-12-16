package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;

public class TrailEmitterComponent implements Component, Pool.Poolable {
    public float duration;
    public float dps;
    public float slowPercent;
    public float lastEmitX;
    public float lastEmitY;

    @Override
    public void reset() {
        duration = 0f;
        dps = 0f;
        slowPercent = 0f;
        lastEmitX = 0f;
        lastEmitY = 0f;
    }
}
