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
import com.karatesan.game.ecs.utility.PausableSystem;

public class EnemySystem extends IteratingSystem implements PausableSystem {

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
            } else {
                effectiveSpeed *= Math.max(0.1f, 1f - enemy.slowPercent);
            }
        }

        if (enemy.isStampede) {
            enemyVel.x = enemy.stampedeDirX * effectiveSpeed;
            enemyVel.y = enemy.stampedeDirY * effectiveSpeed;
            return;
        }

        TransformComponent enemyPos = Mappers.transform.get(entity);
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
}
