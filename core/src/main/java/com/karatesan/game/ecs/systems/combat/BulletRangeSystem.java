package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.math.Vector2;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

//Handles bullet range expiration
public class BulletRangeSystem extends IteratingSystem implements PausableSystem {

    public BulletRangeSystem() {
        super(Family.all(BulletComponent.class, VelocityComponent.class).exclude(PendingRemovalComponent.class).get());
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        BulletComponent bullet = Mappers.bullet.get(entity);
        VelocityComponent velocity = Mappers.velocity.get(entity);

        float distance = Vector2.len(velocity.x, velocity.y) * deltaTime;
        bullet.distanceTravelled += distance;

        if (bullet.distanceTravelled >= bullet.range) {
            entity.add(getEngine().createComponent(PendingRemovalComponent.class));
        }
    }
}
