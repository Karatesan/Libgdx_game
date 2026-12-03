package com.karatesan.game.ecs.systems.movement;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class MovementSystem extends IteratingSystem implements PausableSystem {

    public MovementSystem() {
        super(Family.all(TransformComponent.class, VelocityComponent.class).get());
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        TransformComponent transform = Mappers.transform.get(entity);
        VelocityComponent velocity = Mappers.velocity.get(entity);

        transform.prevX = transform.x;
        transform.prevY = transform.y;
        transform.x += velocity.x * deltaTime;
        transform.y += velocity.y * deltaTime;
    }
}
