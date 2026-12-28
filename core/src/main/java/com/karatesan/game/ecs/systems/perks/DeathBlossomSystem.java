package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.graphics.Color;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.perks.DeathBlossomComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.utility.PausableSystem;

public class DeathBlossomSystem extends EntitySystem implements PausableSystem {

    private static final Color BLOSSOM_COLOR = new Color(0.45f, 0.95f, 1f, 1f);

    private final EntityFactory entityFactory;
    private final GameContext context;

    public DeathBlossomSystem(EntityFactory entityFactory, GameContext context) {
        this.entityFactory = entityFactory;
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        DeathBlossomComponent blossom = Mappers.deathBlossom.get(player);
        if (blossom == null || blossom.interval <= 0f || blossom.bulletCount <= 0) return;

        TransformComponent transform = Mappers.transform.get(player);
        if (transform == null) return;

        blossom.timer += deltaTime;
        if (!blossom.windupPlayed && blossom.interval > 0.35f
            && blossom.timer >= blossom.interval - 0.25f && blossom.timer < blossom.interval) {
            blossom.windupPlayed = true;
            context.getAudio().play(SoundCue.PERK_DEATH_BLOSSOM_WINDUP);
        }
        if (blossom.timer < blossom.interval) return;

        blossom.windupPlayed = false;
        blossom.timer = Math.min(blossom.timer - blossom.interval, blossom.interval);
        context.getAudio().play(SoundCue.PERK_DEATH_BLOSSOM_FIRE);

        float step = 360f / blossom.bulletCount;
        for (int i = 0; i < blossom.bulletCount; i++) {
            float angle = blossom.angleOffset + i * step;
            entityFactory.projectiles().createSecondaryBullet(player, transform.x, transform.y, angle,
                blossom.damagePercent, 1, blossom.inheritCrit, blossom.inheritPierce, 1f, BLOSSOM_COLOR,
                ProjectileOrigin.DEATH_BLOSSOM);
        }
        blossom.angleOffset = (blossom.angleOffset + 15f) % 360f;
    }
}
