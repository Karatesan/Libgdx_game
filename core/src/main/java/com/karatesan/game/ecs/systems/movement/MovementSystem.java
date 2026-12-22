package com.karatesan.game.ecs.systems.movement;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.math.Vector2;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class MovementSystem extends IteratingSystem implements PausableSystem {

    public MovementSystem() {
        super(Family.all(TransformComponent.class, VelocityComponent.class).get());
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        TransformComponent transform = Mappers.transform.get(entity);
        VelocityComponent velocity = Mappers.velocity.get(entity);

        InputComponent input = Mappers.input.get(entity);
        if (input != null) {
            MovementComponent movement = Mappers.movement.get(entity);
            if (movement != null) {
                float dx = input.moveX;
                float dy = input.moveY;
                float len = Vector2.len(dx, dy);
                if (len > 1f) {
                    dx /= len;
                    dy /= len;
                }
                velocity.x = dx * movement.maxSpeed;
                velocity.y = dy * movement.maxSpeed;
                WeaponStateComponent ws = Mappers.weaponState.get(entity);
                WeaponComponent wpn = Mappers.weapon.get(entity);
                if (ws != null && ws.isCharging && wpn != null && wpn.chargeEnabled) {
                    velocity.x *= wpn.chargeMoveSpeedMultiplier;
                    velocity.y *= wpn.chargeMoveSpeedMultiplier;
                }
            }
        }

        BulletComponent bullet = Mappers.bullet.get(entity);
        if (bullet != null && bullet.spawnSweepPending) {
            bullet.spawnSweepPending = false;
        } else {
            transform.prevX = transform.x;
            transform.prevY = transform.y;
        }
        transform.x += velocity.x * deltaTime;
        transform.y += velocity.y * deltaTime;
    }
}
