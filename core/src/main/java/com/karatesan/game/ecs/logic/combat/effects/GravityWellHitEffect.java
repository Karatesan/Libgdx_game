package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.GravityWellComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;

/**
 * Spawns Gravity Well zones on primary hits and triggers Cryo Singularity fusion when overlapping a Frost Ring.
 */
public class GravityWellHitEffect implements ProjectileHitEffect {

    private final EntityFactory factory;
    private final AudioService audio;

    public GravityWellHitEffect(EntityFactory factory, AudioService audio) {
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

        GravityWellComponent well = Mappers.gravityWell.get(context.hit.attacker);
        if (well == null || well.triggerChance <= 0f || well.cooldownTimer > 0f) {
            return;
        }
        if (MathUtils.random() >= well.triggerChance) {
            return;
        }

        if (!AnomalyFusionHelper.tryTriggerFusion(factory, audio, context.hit.attacker, true,
            context.hit.x, context.hit.y, well.radius)) {
            factory.effects().createGravityWell(context.hit.attacker, context.hit.x, context.hit.y, well);
            audio.playAt(SoundCue.PERK_CHAOS_SINGULARITY, context.hit.x, context.hit.y);
        }

        well.cooldownTimer = well.internalCooldown;
        RunStatsComponent stats = factory.getRunStats();
        if (stats != null) {
            stats.chaosAnomalyProcs++;
        }
    }
}
