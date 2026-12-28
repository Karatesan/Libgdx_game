package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.math.Vector2;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

//Handles bullet range expiration
public class BulletRangeSystem extends IteratingSystem implements PausableSystem {

    private final AudioService audio;

    public BulletRangeSystem() {
        this(null);
    }

    public BulletRangeSystem(AudioService audio) {
        super(Family.all(BulletComponent.class, VelocityComponent.class).exclude(PendingRemovalComponent.class).get());
        this.audio = audio;
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        BulletComponent bullet = Mappers.bullet.get(entity);
        VelocityComponent velocity = Mappers.velocity.get(entity);

        float distance = Vector2.len(velocity.x, velocity.y) * deltaTime;
        bullet.distanceTravelled += distance;

        if (!bullet.armed && bullet.armingDistance > 0f && bullet.distanceTravelled >= bullet.armingDistance) {
            bullet.armed = true;
            bullet.armFlashTimer = 0.16f;
            if (bullet.isSeekerMissile && audio != null && bullet.distanceTravelled < bullet.range) {
                TransformComponent transform = Mappers.transform.get(entity);
                if (transform != null) {
                    audio.playAt(SoundCue.SEEKER_MIDFLIGHT, transform.x, transform.y);
                } else {
                    audio.play(SoundCue.SEEKER_MIDFLIGHT);
                }
            }
        }
        if (bullet.armFlashTimer > 0f) {
            bullet.armFlashTimer = Math.max(0f, bullet.armFlashTimer - deltaTime);
        }

        if (bullet.distanceTravelled >= bullet.range) {
            entity.add(getEngine().createComponent(PendingRemovalComponent.class));
        }
    }
}
