package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.core.LifeTimeComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.ChaosTheoryComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;

/**
 * Triggers Chaos Theory's 2-pillar spacetime anomalies (Singularity or Chrono Rift) on primary hits,
 * fusing overlapping opposite anomalies into a Paradox Collapse detonation.
 */
public class ChaosAnomalyHitEffect implements ProjectileHitEffect {

    private final EntityFactory factory;
    private final AudioService audio;

    public ChaosAnomalyHitEffect(EntityFactory factory, AudioService audio) {
        this.factory = factory;
        this.audio = audio != null ? audio : NoOpAudioService.INSTANCE;
    }

    @Override
    public void apply(ProjectileImpactContext context) {
        if (!context.hit.canTriggerProcs()) {
            return;
        }
        if (context.hit.outcome != HitOutcome.DAMAGED && context.hit.outcome != HitOutcome.KILLED) {
            return;
        }
        if (context.hit.attacker == null || !Mappers.player.has(context.hit.attacker)) {
            return;
        }

        ChaosTheoryComponent chaos = Mappers.chaosTheory.get(context.hit.attacker);
        if (chaos == null || chaos.triggerChance <= 0f || chaos.cooldownTimer > 0f) {
            return;
        }
        if (MathUtils.random() >= chaos.triggerChance) {
            return;
        }

        boolean spawnGravity = MathUtils.randomBoolean();
        AnomalyZoneComponent.AnomalyType type = spawnGravity
            ? AnomalyZoneComponent.AnomalyType.GRAVITY_WELL
            : AnomalyZoneComponent.AnomalyType.TIME_BUBBLE;
        AnomalyZoneComponent.AnomalyType opposite = spawnGravity
            ? AnomalyZoneComponent.AnomalyType.TIME_BUBBLE
            : AnomalyZoneComponent.AnomalyType.GRAVITY_WELL;
        float newRadius = spawnGravity ? chaos.singularityRadius : chaos.timeBubbleRadius;

        Entity overlapping = (chaos.paradoxCooldownTimer <= 0f && chaos.paradoxRadius > 0f)
            ? factory.effects().findOverlappingAnomaly(opposite, context.hit.x, context.hit.y, newRadius)
            : null;

        if (overlapping != null) {
            TransformComponent ot = Mappers.transform.get(overlapping);
            AnomalyZoneComponent oz = Mappers.anomalyZone.get(overlapping);
            float mx = (context.hit.x + ot.x) * 0.5f;
            float my = (context.hit.y + ot.y) * 0.5f;
            float carriedAbsorb = (oz != null ? oz.absorbedDamage : 0f) * chaos.paradoxAbsorbMultiplier;
            float existingRadius = (oz != null && oz.radius > 0f)
                ? oz.radius
                : (spawnGravity ? chaos.timeBubbleRadius : chaos.singularityRadius);
            float singX = spawnGravity ? context.hit.x : ot.x;
            float singY = spawnGravity ? context.hit.y : ot.y;
            float singR;
            if (spawnGravity) {
                singR = chaos.singularityRadius;
            } else {
                LifeTimeComponent oLife = Mappers.lifeTime.get(overlapping);
                float oProg = (oLife != null && oLife.maxTime > 0f)
                    ? MathUtils.clamp(1f - oLife.timer / oLife.maxTime, 0f, 1f) : 0f;
                singR = MathUtils.lerp(existingRadius, existingRadius * 0.48f, oProg);
            }
            float riftR = spawnGravity ? existingRadius : chaos.timeBubbleRadius;

            float sox = singX - mx;
            float soy = singY - my;
            float halfDist = (float) Math.sqrt(sox * sox + soy * soy);
            float minHalfSep = chaos.paradoxRadius * 0.42f;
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

            factory.markPendingRemoval(overlapping);
            factory.effects().createParadoxCollapse(context.hit.attacker, mx, my, chaos, carriedAbsorb,
                sox, soy, singR, riftR);
            chaos.paradoxCooldownTimer = chaos.paradoxCooldown;
            audio.playAt(SoundCue.PERK_CHAOS_PARADOX, mx, my);
        } else {
            factory.effects().createAnomalyZone(context.hit.attacker, type, context.hit.x, context.hit.y, chaos, 0f);
            audio.playAt(spawnGravity ? SoundCue.PERK_CHAOS_SINGULARITY : SoundCue.PERK_CHAOS_RIFT,
                context.hit.x, context.hit.y);
        }

        chaos.cooldownTimer = chaos.internalCooldown;
        RunStatsComponent stats = factory.getRunStats();
        if (stats != null) {
            stats.chaosAnomalyProcs++;
        }
    }
}
