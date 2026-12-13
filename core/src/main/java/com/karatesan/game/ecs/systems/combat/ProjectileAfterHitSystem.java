package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.effects.ExplosionHitEffect;
import com.karatesan.game.ecs.logic.combat.effects.ProjectileHitEffect;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;

/**
 * Applies post-resolution projectile hit effects (such as explosions) after {@link CombatResolutionSystem}.
 */
public final class ProjectileAfterHitSystem extends IteratingSystem {

    private final Array<ProjectileHitEffect> hitEffects = new Array<>();
    private final ProjectileImpactContext context = new ProjectileImpactContext();

    public ProjectileAfterHitSystem(EntityFactory factory) {
        super(Family.all(HitEventComponent.class, ResolvedHitComponent.class).get());
        hitEffects.add(new ExplosionHitEffect(factory));
    }

    @Override
    protected void processEntity(Entity eventEntity, float deltaTime) {
        HitEventComponent hit = Mappers.hitEvent.get(eventEntity);

        if (hit.sourceType != HitSourceType.PROJECTILE) {
            return;
        }

        if (!shouldProcessProjectileAftermath(hit.outcome)) {
            return;
        }

        Entity bullet = hit.source;
        if (bullet == null) {
            throw new IllegalStateException("Projectile hit has null source bullet.");
        }

        DamagePayloadComponent payload = Mappers.damage.get(bullet);
        if (payload == null) {
            throw new IllegalStateException("Projectile source has no DamagePayloadComponent.");
        }

        context.set(getEngine(), eventEntity, hit, bullet, payload);

        for (int i = 0; i < hitEffects.size; i++) {
            hitEffects.get(i).apply(context);
        }

        context.clear();
    }

    private boolean shouldProcessProjectileAftermath(HitOutcome outcome) {
        return switch (outcome) {
            case DAMAGED, KILLED, IMMUNE -> true;
            default -> false;
        };
    }
}
