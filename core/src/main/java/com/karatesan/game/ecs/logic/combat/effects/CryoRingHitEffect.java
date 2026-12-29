package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.CryoShatterComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;

/**
 * Spawns Frost Ring zones on primary hits and triggers Cryo Singularity fusion when overlapping a Gravity Well.
 */
public class CryoRingHitEffect implements ProjectileHitEffect {

    private final EntityFactory factory;
    private final AudioService audio;

    public CryoRingHitEffect(EntityFactory factory, AudioService audio) {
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

        CryoShatterComponent cryo = Mappers.cryoShatter.get(context.hit.attacker);
        if (cryo == null || cryo.triggerChance <= 0f || cryo.cooldownTimer > 0f) {
            return;
        }
        if (MathUtils.random() >= cryo.triggerChance) {
            return;
        }

        if (!AnomalyFusionHelper.tryTriggerFusion(factory, audio, context.hit.attacker, false,
            context.hit.x, context.hit.y, cryo.frostRingRadius)) {
            factory.effects().createFrostRing(context.hit.attacker, context.hit.x, context.hit.y, cryo);
            audio.playAt(SoundCue.PERK_CHAOS_RIFT, context.hit.x, context.hit.y);
        }

        cryo.cooldownTimer = cryo.internalCooldown;
        RunStatsComponent stats = factory.getRunStats();
        if (stats != null) {
            stats.chaosAnomalyProcs++;
        }
    }
}
