package com.karatesan.game.ecs.systems.movement;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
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

    public EnemySystem(GameContext context) {
        super(Family.all(EnemyComponent.class, TransformComponent.class, VelocityComponent.class, MovementComponent.class).get());
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        TransformComponent playerPos = Mappers.transform.get(player);
        playerX = playerPos.x;
        playerY = playerPos.y;

        super.update(deltaTime);
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        TransformComponent enemyPos = Mappers.transform.get(entity);
        VelocityComponent enemyVel = Mappers.velocity.get(entity);
        MovementComponent movement = Mappers.movement.get(entity);

        float dx = playerX - enemyPos.x;
        float dy = playerY - enemyPos.y;
        float distSq = dx * dx + dy * dy;

        if (distSq > 0.0001f) {
            float invDist = movement.maxSpeed / (float) Math.sqrt(distSq);
            enemyVel.x = dx * invDist;
            enemyVel.y = dy * invDist;
        } else {
            enemyVel.x = 0f;
            enemyVel.y = 0f;
        }
    }
}
