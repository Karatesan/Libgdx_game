package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;

public class TrailSegmentComponent implements Component, Pool.Poolable {
    public Entity owner;
    public float x1;
    public float y1;
    public float x2;
    public float y2;
    public float radius;
    public float dps;
    public float slowPercent;

    @Override
    public void reset() {
        owner = null;
        x1 = 0f;
        y1 = 0f;
        x2 = 0f;
        y2 = 0f;
        radius = 0f;
        dps = 0f;
        slowPercent = 0f;
    }
}
