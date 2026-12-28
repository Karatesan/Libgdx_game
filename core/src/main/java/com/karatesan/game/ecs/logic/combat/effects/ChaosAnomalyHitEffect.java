package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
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
            factory.markPendingRemoval(overlapping);
            factory.effects().createAnomalyZone(context.hit.attacker,
                AnomalyZoneComponent.AnomalyType.PARADOX_COLLAPSE, mx, my, chaos, carriedAbsorb);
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
