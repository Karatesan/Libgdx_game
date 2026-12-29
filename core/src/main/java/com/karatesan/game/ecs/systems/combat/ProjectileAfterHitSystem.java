package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.logic.combat.effects.CannonImpactHitEffect;
import com.karatesan.game.ecs.logic.combat.effects.ChainLightningHitEffect;
import com.karatesan.game.ecs.logic.combat.effects.CryoRingHitEffect;
import com.karatesan.game.ecs.logic.combat.effects.GravityWellHitEffect;
import com.karatesan.game.ecs.logic.combat.effects.ExplosionHitEffect;
import com.karatesan.game.ecs.logic.combat.effects.LuckyStrikesHitEffect;
import com.karatesan.game.ecs.logic.combat.effects.ProjectileHitEffect;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Applies post-resolution projectile hit effects (explosions, on-crit procs, etc.) after {@link CombatResolutionSystem}.
 */
public final class ProjectileAfterHitSystem extends IteratingSystem implements PausableSystem {

    private final Array<ProjectileHitEffect> hitEffects = new Array<>();
    private final ProjectileImpactContext context = new ProjectileImpactContext();

    public ProjectileAfterHitSystem(EntityFactory factory, GameContext context, EnemySpatialGrid enemyGrid) {
        super(Family.all(HitEventComponent.class, ResolvedHitComponent.class).get());
        var audio = context != null ? context.getAudio() : null;
        hitEffects.add(new ExplosionHitEffect(factory, audio));
        hitEffects.add(new LuckyStrikesHitEffect(factory, audio));
        hitEffects.add(new CryoRingHitEffect(factory, audio));
        hitEffects.add(new ChainLightningHitEffect(factory, enemyGrid, audio));
        hitEffects.add(new CannonImpactHitEffect(factory, enemyGrid, audio));
        hitEffects.add(new GravityWellHitEffect(factory, audio));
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

        if (hit.outcome == HitOutcome.DAMAGED) {
            var bulletComp = Mappers.bullet.get(bullet);
            if (bulletComp != null && bulletComp.bonusKnockback > 0f) {
                var enemy = Mappers.enemy.get(hit.target);
                var vel = Mappers.velocity.get(bullet);
                if (enemy != null && vel != null) {
                    StatusEffectHelper.applyKnockback(
                        enemy, vel.x, vel.y, bulletComp.bonusKnockback);
                }
            }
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
