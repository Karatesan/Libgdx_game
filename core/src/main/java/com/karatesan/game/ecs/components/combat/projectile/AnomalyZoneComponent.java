package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;

/**
 * Ground anomaly zone spawned by Chaos Theory:
 * Singularity (pull + damage absorption -> collapse implosion),
 * Chrono Rift (slow + vulnerability + bullet Warp Charge),
 * or Paradox Collapse (fusion build-up -> stun detonation + delayed echo wave).
 */
public class AnomalyZoneComponent implements Component, Pool.Poolable {

    public enum AnomalyType {
        GRAVITY_WELL,
        TIME_BUBBLE,
        PARADOX_COLLAPSE
    }

    public AnomalyType type = AnomalyType.GRAVITY_WELL;
    public Entity owner;
    public float radius;

    // Singularity / Paradox pull & collapse
    public float pullSpeed;
    public float absorbRatio;
    public float absorbedDamage;
    public float maxAbsorbedDamage;
    public float collapseDamagePercent;
    public float collapsePullImpulse;

    // Chrono Rift debuff & Warp Charge
    public float slowPercent;
    public float vulnerabilityBonus;
    public float warpDamageBonus;
    public float warpSpeedBonus;
    public float warpCritChanceBonus;
    public int warpBonusPierce;
    public float warpFlashTimer;

    // Paradox detonation & echo
    public float paradoxStunDuration;
    public float paradoxEchoDelay;
    public float paradoxEchoDamageRatio;
    public boolean echoPending;
    public float echoDamage;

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
        vulnerabilityBonus = 0f;
        warpDamageBonus = 0f;
        warpSpeedBonus = 0f;
        warpCritChanceBonus = 0f;
        warpBonusPierce = 0;
        warpFlashTimer = 0f;
        paradoxStunDuration = 0f;
        paradoxEchoDelay = 0f;
        paradoxEchoDamageRatio = 0f;
        echoPending = false;
        echoDamage = 0f;
    }
}
