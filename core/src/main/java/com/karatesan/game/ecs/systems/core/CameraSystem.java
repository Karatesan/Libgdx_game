package com.karatesan.game.ecs.systems.core;

import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.systems.render.IsoProjection;
import com.karatesan.game.ecs.utility.PausableSystem;

public class CameraSystem extends EntitySystem implements PausableSystem {
    private final OrthographicCamera camera;
    private final GameContext context;
    private float shakeTimer = 0f;
    private float shakeDuration = 0f;
    private float shakeIntensity = 0f;

    public CameraSystem(OrthographicCamera camera, GameContext context) {
        this.camera = camera;
        this.context = context;
    }

    public void triggerShake(float duration, float intensity) {
        if (duration <= 0f || intensity <= 0f) return;
        if (shakeTimer <= 0f || intensity >= shakeIntensity) {
            shakeDuration = duration;
            shakeTimer = duration;
            shakeIntensity = intensity;
        }
    }

    @Override
    public void update(float deltaTime) {
        if (context.getPlayer() == null) return;
        TransformComponent transformComponent = Mappers.transform.get(context.getPlayer());
        float camX = transformComponent.x;
        float camY = IsoProjection.worldToDisplayY(transformComponent.y);
        if (shakeTimer > 0f) {
            shakeTimer = Math.max(0f, shakeTimer - deltaTime);
            float factor = shakeDuration > 0f ? (shakeTimer / shakeDuration) : 0f;
            float currentIntensity = shakeIntensity * factor;
            camX += MathUtils.random(-currentIntensity, currentIntensity);
            camY += MathUtils.random(-currentIntensity, currentIntensity);
        }
        camera.position.x = camX;
        camera.position.y = camY;
        camera.update();
    }

}
