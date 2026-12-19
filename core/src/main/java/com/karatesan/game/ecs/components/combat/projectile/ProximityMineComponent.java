package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;

/**
 * Armed proximity mine spawned by Siege Protocol that detonates when an enemy enters its trigger radius.
 */
public class ProximityMineComponent implements Component, Pool.Poolable {

    public Entity owner;
    public float triggerRadius;
    public float blastRadius;
    public float damage;
    public float knockbackForce;
    public float slowPercent;
    public float slowDuration;
    public float armTimer;

    @Override
    public void reset() {
        owner = null;
        triggerRadius = 0f;
        blastRadius = 0f;
        damage = 0f;
        knockbackForce = 0f;
        slowPercent = 0f;
        slowDuration = 0f;
        armTimer = 0f;
    }
}
