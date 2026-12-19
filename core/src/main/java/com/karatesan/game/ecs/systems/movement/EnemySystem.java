package com.karatesan.game.ecs.systems.movement;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.utility.PausableSystem;

public class EnemySystem extends IteratingSystem implements PausableSystem {

    private static final float KNOCKBACK_DAMPING = 8.0f;
    private static final float KNOCKBACK_STOP_SQ = 4.0f;

    private final GameContext context;
    private float playerX;
    private float playerY;
    private float playerVelX;
    private float playerVelY;

    public EnemySystem(GameContext context) {
        super(Family.all(EnemyComponent.class, TransformComponent.class, VelocityComponent.class, MovementComponent.class).get());
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        TransformComponent playerPos = Mappers.transform.get(player);
        VelocityComponent playerVel = Mappers.velocity.get(player);
        playerX = playerPos.x;
        playerY = playerPos.y;
        playerVelX = playerVel != null ? playerVel.x : 0f;
        playerVelY = playerVel != null ? playerVel.y : 0f;

        super.update(deltaTime);
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        EnemyComponent enemy = Mappers.enemy.get(entity);
        VelocityComponent enemyVel = Mappers.velocity.get(entity);
        MovementComponent movement = Mappers.movement.get(entity);

        float effectiveSpeed = movement.maxSpeed;
        if (enemy.slowTimer > 0f) {
            enemy.slowTimer -= deltaTime;
            if (enemy.slowTimer <= 0f) {
                enemy.slowTimer = 0f;
                enemy.slowPercent = 0f;
            }
        }
        if (enemy.chillTimer > 0f) {
            enemy.chillTimer -= deltaTime;
            if (enemy.chillTimer <= 0f) {
                enemy.chillTimer = 0f;
                enemy.chillSlowPercent = 0f;
            }
        }
        float activeSlow = Math.max(enemy.slowPercent, enemy.chillSlowPercent);
        if (activeSlow > 0f) {
            effectiveSpeed *= Math.max(1f - StatusEffectHelper.MAX_SLOW_PERCENT, 1f - activeSlow);
        }
        if (enemy.freezeTimer > 0f) {
            enemy.freezeTimer -= deltaTime;
            if (enemy.freezeTimer <= 0f) {
                enemy.freezeTimer = 0f;
                enemy.frozenCritMultBonus = 0f;
            }
        }
        if (enemy.freezeImmunityTimer > 0f) {
            enemy.freezeImmunityTimer = Math.max(0f, enemy.freezeImmunityTimer - deltaTime);
        }
        if (enemy.stunTimer > 0f) {
            enemy.stunTimer = Math.max(0f, enemy.stunTimer - deltaTime);
        }
        if (enemy.stunImmunityTimer > 0f) {
            enemy.stunImmunityTimer = Math.max(0f, enemy.stunImmunityTimer - deltaTime);
        }
        if (enemy.vulnerabilityTimer > 0f) {
            enemy.vulnerabilityTimer -= deltaTime;
            if (enemy.vulnerabilityTimer <= 0f) {
                enemy.vulnerabilityTimer = 0f;
                enemy.vulnerabilityBonus = 0f;
            }
        }
        if (enemy.quantumMarkTimer > 0f) {
            enemy.quantumMarkTimer = Math.max(0f, enemy.quantumMarkTimer - deltaTime);
        }

        TransformComponent enemyPos = Mappers.transform.get(entity);
        if (enemy.isFrozen() || enemy.isStunned()) {
            enemyVel.x = 0f;
            enemyVel.y = 0f;
        } else if (enemy.isStampede) {
            enemyVel.x = enemy.stampedeDirX * effectiveSpeed;
            enemyVel.y = enemy.stampedeDirY * effectiveSpeed;
        } else {
            float dx = playerX - enemyPos.x;
            float dy = playerY - enemyPos.y;
            float distSq = dx * dx + dy * dy;

            if (enemy.leadFactor > 0f && distSq > 6400f && effectiveSpeed > 0f) {
                float dist = (float) Math.sqrt(distSq);
                float fade = MathUtils.clamp((dist - 80f) / 200f, 0f, 1f);
                float leadTime = Math.min(dist / effectiveSpeed, 0.8f) * enemy.leadFactor * fade;
                dx = (playerX + playerVelX * leadTime) - enemyPos.x;
                dy = (playerY + playerVelY * leadTime) - enemyPos.y;
                distSq = dx * dx + dy * dy;
            }

            if (distSq > 0.0001f) {
                float invDist = effectiveSpeed / (float) Math.sqrt(distSq);
                enemyVel.x = dx * invDist;
                enemyVel.y = dy * invDist;
            } else {
                enemyVel.x = 0f;
                enemyVel.y = 0f;
            }
        }

        // Update visual facing from chase/stampede intent before knockback is added.
        if (!enemy.isFrozen() && !enemy.isStunned()
            && enemyVel.x * enemyVel.x + enemyVel.y * enemyVel.y > 1f) {
            enemyPos.rotation = MathUtils.atan2(enemyVel.y, enemyVel.x) * MathUtils.radiansToDegrees;
        }

        if (enemy.knockbackVelX != 0f || enemy.knockbackVelY != 0f) {
            enemyVel.x += enemy.knockbackVelX;
            enemyVel.y += enemy.knockbackVelY;
            float decay = (float) Math.exp(-KNOCKBACK_DAMPING * deltaTime);
            enemy.knockbackVelX *= decay;
            enemy.knockbackVelY *= decay;
            if (enemy.knockbackVelX * enemy.knockbackVelX + enemy.knockbackVelY * enemy.knockbackVelY < KNOCKBACK_STOP_SQ) {
                enemy.knockbackVelX = 0f;
                enemy.knockbackVelY = 0f;
            }
        }
    }
}
