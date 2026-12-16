package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;

public class HomingComponent implements Component, Pool.Poolable {
    public float range;
    public float turnRateDeg;
    public float coneHalfAngleDeg = 180f;
    public Entity lockedTarget;
    public int lockedTargetId;
    public float retargetCooldown;

    @Override
    public void reset() {
        range = 0f;
        turnRateDeg = 0f;
        coneHalfAngleDeg = 180f;
        lockedTarget = null;
        lockedTargetId = 0;
        retargetCooldown = 0f;
    }
}
