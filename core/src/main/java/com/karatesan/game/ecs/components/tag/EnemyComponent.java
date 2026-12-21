package com.karatesan.game.ecs.components.tag;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Pool;
import com.karatesan.game.ecs.factory.EnemyType;

public class EnemyComponent implements Component, Pool.Poolable {

    public enum EnemyBehaviorState {
        CHASE,
        WINDUP,
        ACTION,
        RECOVERY
    }

    public EnemyType type = EnemyType.STANDARD;
    public int entityId;
    public boolean isStampede = false;
    public float stampedeDirX = 0f;
    public float stampedeDirY = 0f;
    public float leadFactor = 0f;
    public float trailDamageCooldown = 0f;
    public float slowPercent = 0f;
    public float slowTimer = 0f;
    public float knockbackVelX = 0f;
    public float knockbackVelY = 0f;
    public float chillSlowPercent = 0f;
    public float chillTimer = 0f;
    public float freezeTimer = 0f;
    public float freezeImmunityTimer = 0f;
    public float frozenCritMultBonus = 0f;
    public float stunTimer = 0f;
    public float stunImmunityTimer = 0f;
    public boolean isAssassinsMarked = false;
    public float vulnerabilityBonus = 0f;
    public float vulnerabilityTimer = 0f;
    public float quantumMarkTimer = 0f;

    // Archetype behavior state machine (Boiler, Gunner, Charger)
    public EnemyBehaviorState behaviorState = EnemyBehaviorState.CHASE;
    public float stateTimer = 0f;
    public float stateDuration = 0f;
    public float actionCooldown = 0f;
    public float aimDirX = 0f;
    public float aimDirY = 0f;
    public float baseContactDamage = 0f;
    public float dashContactDamage = 0f;
    public float damageScale = 1f;
    public boolean detonationQueued = false;

    public boolean isChilled() {
        return chillTimer > 0f;
    }

    public boolean isFrozen() {
        return freezeTimer > 0f;
    }

    public boolean isStunned() {
        return stunTimer > 0f;
    }

    public boolean isVulnerable() {
        return vulnerabilityTimer > 0f && vulnerabilityBonus > 0f;
    }

    public boolean isQuantumMarked() {
        return quantumMarkTimer > 0f;
    }

    public boolean isChargerDashing() {
        return type == EnemyType.CHARGER && behaviorState == EnemyBehaviorState.ACTION;
    }

    public boolean isTelegraphing() {
        return behaviorState == EnemyBehaviorState.WINDUP;
    }

    public boolean isRecovering() {
        return behaviorState == EnemyBehaviorState.RECOVERY;
    }

    public float getTelegraphProgress() {
        return stateDuration > 0f ? MathUtils.clamp(stateTimer / stateDuration, 0f, 1f) : 0f;
    }

    @Override
    public void reset() {
        type = EnemyType.STANDARD;
        entityId = 0;
        isStampede = false;
        stampedeDirX = 0f;
        stampedeDirY = 0f;
        leadFactor = 0f;
        trailDamageCooldown = 0f;
        slowPercent = 0f;
        slowTimer = 0f;
        knockbackVelX = 0f;
        knockbackVelY = 0f;
        chillSlowPercent = 0f;
        chillTimer = 0f;
        freezeTimer = 0f;
        freezeImmunityTimer = 0f;
        frozenCritMultBonus = 0f;
        stunTimer = 0f;
        stunImmunityTimer = 0f;
        isAssassinsMarked = false;
        vulnerabilityBonus = 0f;
        vulnerabilityTimer = 0f;
        quantumMarkTimer = 0f;
        behaviorState = EnemyBehaviorState.CHASE;
        stateTimer = 0f;
        stateDuration = 0f;
        actionCooldown = 0f;
        aimDirX = 0f;
        aimDirY = 0f;
        baseContactDamage = 0f;
        dashContactDamage = 0f;
        damageScale = 1f;
        detonationQueued = false;
    }
}
