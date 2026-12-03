package com.karatesan.game.ecs.systems.economy;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.economy.PullableComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class MagnetSystem extends IteratingSystem implements PausableSystem {

    private final GameContext context;
    private final GameConfig config;

    private float playerX;
    private float playerY;
    private float magnetRadiusSq;

    public MagnetSystem(GameContext context, GameConfig config) {
        // Look for ANYTHING that is Pullable and has a Transform/Velocity
        super(Family.all(PullableComponent.class, TransformComponent.class, VelocityComponent.class).get());
        this.context = context;
        this.config = config;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        TransformComponent pPos = Mappers.transform.get(player);
        playerX = pPos.x;
        playerY = pPos.y;
        float r = Mappers.utility.get(player).pickupRadius;
        magnetRadiusSq = r * r;

        super.update(deltaTime);
    }

    @Override
    protected void processEntity(Entity item, float deltaTime) {
        TransformComponent pos = Mappers.transform.get(item);
        PullableComponent pull = Mappers.pullable.get(item);

        float dx = playerX - pos.x;
        float dy = playerY - pos.y;
        float distSq = dx * dx + dy * dy;

        if (!pull.attracted) {
            if (distSq > magnetRadiusSq) return;   // at rest; velocity is 0 from spawn/pool reset
            pull.attracted = true;        // sticky: follows player from now on
        }

        if (distSq > 0.01f) {             // 0.1^2, avoid div by zero
            float inv = config.pullSpeed * pull.pullSpeedMultiplier / (float) Math.sqrt(distSq);
            VelocityComponent vel = Mappers.velocity.get(item);
            vel.x = dx * inv;
            vel.y = dy * inv;
        }
    }
}
