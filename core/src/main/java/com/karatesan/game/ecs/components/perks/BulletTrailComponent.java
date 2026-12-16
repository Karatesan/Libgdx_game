package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class BulletTrailComponent implements PerkComponent, Pool.Poolable {
    public float trailDuration;
    public float trailDamagePercent;
    public float trailSlowPercent;

    @Override
    public void reset() {
        trailDuration = 0f;
        trailDamagePercent = 0f;
        trailSlowPercent = 0f;
    }
}
