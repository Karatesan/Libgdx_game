package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.LuckyStrikesComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;

/**
 * Triggers Lucky Strikes bonus shots on resolved primary player critical hits.
 */
public class LuckyStrikesHitEffect implements ProjectileHitEffect {

    private static final Color BONUS_SHOT_COLOR = new Color(1f, 0.92f, 0.35f, 1f);

    private final EntityFactory factory;
    private final AudioService audio;

    public LuckyStrikesHitEffect(EntityFactory factory) {
        this(factory, null);
    }

    public LuckyStrikesHitEffect(EntityFactory factory, AudioService audio) {
        this.factory = factory;
        this.audio = audio != null ? audio : NoOpAudioService.INSTANCE;
    }

    @Override
    public void apply(ProjectileImpactContext context) {
        if (!context.hit.crit || context.hit.procDepth != 0) {
            return;
        }
        if (context.hit.outcome != HitOutcome.DAMAGED && context.hit.outcome != HitOutcome.KILLED) {
            return;
        }
        if (context.hit.attacker == null || !Mappers.player.has(context.hit.attacker)) {
            return;
        }

        LuckyStrikesComponent lucky = Mappers.luckyStrikes.get(context.hit.attacker);
        if (lucky == null || lucky.triggerChance <= 0f || lucky.cooldownTimer > 0f) {
            return;
        }

        if (MathUtils.random() < lucky.triggerChance) {
            lucky.cooldownTimer = lucky.internalCooldown;
            TransformComponent pos = Mappers.transform.get(context.hit.attacker);
            if (pos != null) {
                factory.projectiles().createSecondaryBullet(context.hit.attacker, pos.x, pos.y, pos.rotation,
                    lucky.damagePercent, 1, true, true, 1.0f, BONUS_SHOT_COLOR, ProjectileOrigin.BONUS_SHOT);
                audio.play(SoundCue.PERK_LUCKY_BONUS_SHOT);
                RunStatsComponent stats = factory.getRunStats();
                if (stats != null) {
                    stats.bonusShotProcs++;
                }
            }
        }
    }
}
