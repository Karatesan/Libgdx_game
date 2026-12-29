package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;

/**
 * Ground anomaly zone:
 * Gravity Well (pull + damage absorption -> collapse implosion),
 * Frost Ring (lingering Chill aura that enables Cryo Shatter on death),
 * or Paradox Collapse (Cryo Singularity fusion build-up -> stun detonation).
 */
public class AnomalyZoneComponent implements Component, Pool.Poolable {

    public enum AnomalyType {
        GRAVITY_WELL,
        FROST_RING,
        PARADOX_COLLAPSE
    }

    public AnomalyType type = AnomalyType.GRAVITY_WELL;
    public Entity owner;
    public float radius;

    // Gravity Well / Paradox pull & collapse
    public float pullSpeed;
    public float absorbRatio;
    public float absorbedDamage;
    public float maxAbsorbedDamage;
    public float collapseDamagePercent;
    public float collapsePullImpulse;

    // Frost Ring chill aura
    public float slowPercent;
    public float chillDuration;

    // Paradox detonation
    public float paradoxStunDuration;

    // Parent offset/radii relative to Paradox midpoint (Frost Ring starts opposite Gravity Well)
    public float singStartOffsetX;
    public float singStartOffsetY;
    public float singStartRadius;
    public float riftStartRadius;
    public float mistEmitAccum;

    public float getChargeRatio() {
        if (maxAbsorbedDamage <= 0f) return 0f;
        float r = absorbedDamage / maxAbsorbedDamage;
        return r < 0f ? 0f : (r > 1f ? 1f : r);
    }

    @Override
    public void reset() {
        type = AnomalyType.GRAVITY_WELL;
        owner = null;
        radius = 0f;
        pullSpeed = 0f;
        absorbRatio = 0f;
        absorbedDamage = 0f;
        maxAbsorbedDamage = 0f;
        collapseDamagePercent = 0f;
        collapsePullImpulse = 0f;
        slowPercent = 0f;
        chillDuration = 0f;
        paradoxStunDuration = 0f;
        singStartOffsetX = 0f;
        singStartOffsetY = 0f;
        singStartRadius = 0f;
        riftStartRadius = 0f;
        mistEmitAccum = 0f;
    }
}
