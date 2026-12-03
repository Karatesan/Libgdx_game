package com.karatesan.game.ecs.systems.core;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class LifeTimeSystem extends IteratingSystem implements PausableSystem {

    public LifeTimeSystem() {
        super(Family.all(LifeTimeComponent.class).exclude(PendingRemovalComponent.class).get());
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        LifeTimeComponent lifeTimeComponent = Mappers.lifeTime.get(entity);
        lifeTimeComponent.timer -= deltaTime;

        if (lifeTimeComponent.timer <= 0) {
            entity.add(getEngine().createComponent(PendingRemovalComponent.class));
        }
    }
}
