package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.perks.CryoSingularityComponent;
import com.karatesan.game.ecs.components.perks.GravityWellComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.factory.EntityFactory;

/**
 * Shared overlap check that fuses a newly spawned Gravity Well or Frost Ring
 * with an opposite existing zone into a Cryo Singularity collapse when owned.
 */
final class AnomalyFusionHelper {

    private AnomalyFusionHelper() {}

    static boolean tryTriggerFusion(EntityFactory factory, AudioService audio,
                                    Entity owner, boolean spawningGravity,
                                    float x, float y, float newRadius) {
        CryoSingularityComponent fusion = Mappers.cryoSingularity.get(owner);
        if (fusion == null || fusion.cooldownTimer > 0f || fusion.radius <= 0f) {
            return false;
        }

        AnomalyZoneComponent.AnomalyType opposite = spawningGravity
            ? AnomalyZoneComponent.AnomalyType.FROST_RING
            : AnomalyZoneComponent.AnomalyType.GRAVITY_WELL;
        Entity overlapping = factory.effects().findOverlappingAnomaly(opposite, x, y, newRadius);
        if (overlapping == null) {
            return false;
        }

        TransformComponent ot = Mappers.transform.get(overlapping);
        AnomalyZoneComponent oz = Mappers.anomalyZone.get(overlapping);
        float mx = (x + ot.x) * 0.5f;
        float my = (y + ot.y) * 0.5f;
        float carriedAbsorb = (oz != null ? oz.absorbedDamage : 0f) * fusion.absorbMultiplier;
        float existingRadius = (oz != null && oz.radius > 0f) ? oz.radius : newRadius;
        float singX = spawningGravity ? x : ot.x;
        float singY = spawningGravity ? y : ot.y;
        float singR;
        if (spawningGravity) {
            singR = newRadius;
        } else {
            LifeTimeComponent oLife = Mappers.lifeTime.get(overlapping);
            float oProg = (oLife != null && oLife.maxTime > 0f)
                ? MathUtils.clamp(1f - oLife.timer / oLife.maxTime, 0f, 1f) : 0f;
            singR = MathUtils.lerp(existingRadius, existingRadius * 0.48f, oProg);
        }
        float riftR = spawningGravity ? existingRadius : newRadius;

        float sox = singX - mx;
        float soy = singY - my;
        float halfDist = (float) Math.sqrt(sox * sox + soy * soy);
        float minHalfSep = fusion.radius * 0.42f;
        if (halfDist < minHalfSep) {
            if (halfDist > 1f) {
                float scale = minHalfSep / halfDist;
                sox *= scale;
                soy *= scale;
            } else {
                float ang = MathUtils.random(MathUtils.PI2);
                sox = MathUtils.cos(ang) * minHalfSep;
                soy = MathUtils.sin(ang) * minHalfSep;
            }
        }

        GravityWellComponent well = Mappers.gravityWell.get(owner);
        factory.markPendingRemoval(overlapping);
        factory.effects().createParadoxCollapse(owner, mx, my, fusion, well, carriedAbsorb,
            sox, soy, singR, riftR);
        if (audio != null) {
            audio.playAt(SoundCue.PERK_CHAOS_PARADOX, mx, my);
        }
        fusion.cooldownTimer = fusion.cooldown;
        return true;
    }
}
