package com.karatesan.game.ecs.systems.economy;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.economy.CollectibleComponent;
import com.karatesan.game.ecs.components.event.CollectedEventComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class PickupSystem extends IteratingSystem implements PausableSystem {

    private final GameContext context;

    private float playerX;
    private float playerY;
    private float playerRadius;

    public PickupSystem(GameContext context) {
        super(Family.all(CollectibleComponent.class, TransformComponent.class, HitboxComponent.class).get());
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        TransformComponent p = Mappers.transform.get(player);
        playerX = p.x;
        playerY = p.y;
        playerRadius = Mappers.hitbox.get(player).radius;

        super.update(deltaTime);
    }

    @Override
    protected void processEntity(Entity item, float deltaTime) {
        TransformComponent pos = Mappers.transform.get(item);
        HitboxComponent box = Mappers.hitbox.get(item);

        // Check Collision
        float dx = playerX - pos.x;
        float dy = playerY - pos.y;
        float distSq = (dx * dx) + (dy * dy);

        float combinedRadii = playerRadius + box.radius;

        // IF THE PLAYER TOUCHES THE ITEM...
        if (distSq <= (combinedRadii * combinedRadii)) {
            // 1. Tag it as Collected!
            item.add(getEngine().createComponent(CollectedEventComponent.class));

            // 2. Remove Collectible so it's not picked up again (Ashley applies component changes after this system's update)
            item.remove(CollectibleComponent.class);

            context.getAudio().playXpPickup();
        }
    }
}
