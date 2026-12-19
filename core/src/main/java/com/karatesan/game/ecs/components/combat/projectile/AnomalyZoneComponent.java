package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;

/**
 * Ground anomaly zone spawned by Chaos Theory (gravity well pull or time bubble slow + vulnerability).
 */
public class AnomalyZoneComponent implements Component, Pool.Poolable {

    public enum AnomalyType {
        GRAVITY_WELL,
        TIME_BUBBLE
    }

    public AnomalyType type = AnomalyType.GRAVITY_WELL;
    public float radius;
    public float pullSpeed;
    public float slowPercent;
    public float vulnerabilityBonus;

    @Override
    public void reset() {
        type = AnomalyType.GRAVITY_WELL;
        radius = 0f;
        pullSpeed = 0f;
        slowPercent = 0f;
        vulnerabilityBonus = 0f;
    }
}
