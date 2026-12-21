package com.karatesan.game.ecs.logic.combat;

import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.factory.EnemyType;

/**
 * Shared zero-GC helper for applying knockback impulses and crowd-control statuses to enemies.
 */
public final class StatusEffectHelper {

    public static final float MAX_SLOW_PERCENT = 0.70f;
    public static final float MAX_KNOCKBACK_SPEED = 700f;
    private static final float TANK_KNOCKBACK_SCALE = 0.5f;
    private static final float PULL_DEADZONE_SQ = 16f * 16f;
    private static final float PULL_DAMPING_COMPENSATION = 8.0f;

    private StatusEffectHelper() {}

    public static void applySlow(EnemyComponent enemy, float slowPercent, float duration) {
        if (enemy == null || slowPercent <= 0f || duration <= 0f) return;
        float clamped = Math.min(MAX_SLOW_PERCENT, slowPercent);
        if (enemy.slowTimer <= 0f || clamped > enemy.slowPercent) {
            enemy.slowPercent = clamped;
            enemy.slowTimer = Math.max(enemy.slowTimer, duration);
        } else if (clamped == enemy.slowPercent) {
            enemy.slowTimer = Math.max(enemy.slowTimer, duration);
        }
    }

    public static void applyChill(EnemyComponent enemy, float slowPercent, float duration) {
        if (enemy == null || slowPercent <= 0f || duration <= 0f) return;
        float clamped = Math.min(MAX_SLOW_PERCENT, slowPercent);
        if (enemy.chillTimer <= 0f || clamped > enemy.chillSlowPercent) {
            enemy.chillSlowPercent = clamped;
        }
        enemy.chillTimer = Math.max(enemy.chillTimer, duration);
    }

    public static boolean applyFreeze(EnemyComponent enemy, float duration, float immunityDuration,
                                      float critMultBonus) {
        if (enemy == null || duration <= 0f || enemy.freezeTimer > 0f || enemy.freezeImmunityTimer > 0f) {
            return false;
        }
        enemy.freezeTimer = duration;
        enemy.freezeImmunityTimer = duration + Math.max(0f, immunityDuration);
        enemy.frozenCritMultBonus = Math.max(enemy.frozenCritMultBonus, Math.max(0f, critMultBonus));
        enemy.chillTimer = Math.max(enemy.chillTimer, duration);
        return true;
    }

    public static boolean applyStun(EnemyComponent enemy, float duration, float immunityDuration) {
        if (enemy == null || duration <= 0f || enemy.stunTimer > 0f || enemy.stunImmunityTimer > 0f) {
            return false;
        }
        enemy.stunTimer = duration;
        enemy.stunImmunityTimer = duration + Math.max(0f, immunityDuration);
        return true;
    }

    public static void applyKnockback(EnemyComponent enemy, float dirX, float dirY, float impulseSpeed) {
        if (enemy == null || impulseSpeed <= 0f || enemy.isChargerDashing()) return;
        float lenSq = dirX * dirX + dirY * dirY;
        if (lenSq <= 1e-6f) return;

        float invLen = 1f / (float) Math.sqrt(lenSq);
        float scale = switch (enemy.type) {
            case TANK -> TANK_KNOCKBACK_SCALE;
            case CHARGER -> 0.55f;
            default -> 1f;
        };
        float impulse = impulseSpeed * scale;

        float nx = enemy.knockbackVelX + dirX * invLen * impulse;
        float ny = enemy.knockbackVelY + dirY * invLen * impulse;
        float magSq = nx * nx + ny * ny;
        float maxSq = MAX_KNOCKBACK_SPEED * MAX_KNOCKBACK_SPEED;
        if (magSq > maxSq) {
            float clampScale = MAX_KNOCKBACK_SPEED / (float) Math.sqrt(magSq);
            nx *= clampScale;
            ny *= clampScale;
        }
        enemy.knockbackVelX = nx;
        enemy.knockbackVelY = ny;
    }

    public static void applyKnockbackFrom(EnemyComponent enemy, float sourceX, float sourceY,
                                          float targetX, float targetY, float impulseSpeed) {
        applyKnockback(enemy, targetX - sourceX, targetY - sourceY, impulseSpeed);
    }

    public static void applyVulnerability(EnemyComponent enemy, float bonusDamagePercent, float duration) {
        if (enemy == null || bonusDamagePercent <= 0f || duration <= 0f) return;
        if (enemy.vulnerabilityTimer <= 0f || bonusDamagePercent > enemy.vulnerabilityBonus) {
            enemy.vulnerabilityBonus = bonusDamagePercent;
        }
        enemy.vulnerabilityTimer = Math.max(enemy.vulnerabilityTimer, duration);
    }

    public static void applyPullImpulse(EnemyComponent enemy, float centerX, float centerY,
                                        float targetX, float targetY, float impulseSpeed) {
        if (enemy == null || impulseSpeed <= 0f) return;
        float dx = centerX - targetX;
        float dy = centerY - targetY;
        if (dx * dx + dy * dy <= PULL_DEADZONE_SQ) return;
        applyKnockback(enemy, dx, dy, impulseSpeed);
    }

    public static void applyPullToward(EnemyComponent enemy, float centerX, float centerY,
                                       float targetX, float targetY, float pullSpeed, float deltaTime) {
        if (enemy == null || pullSpeed <= 0f || deltaTime <= 0f) return;
        applyPullImpulse(enemy, centerX, centerY, targetX, targetY,
            pullSpeed * PULL_DAMPING_COMPENSATION * deltaTime);
    }
}
