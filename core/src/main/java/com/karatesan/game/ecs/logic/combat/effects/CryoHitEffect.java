package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.CryoShatterComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;

/**
 * Applies Cryo Shatter Chill slow (and Freeze chance at Lv 3) on primary player projectile hits.
 */
public class CryoHitEffect implements ProjectileHitEffect {

    private final GameContext gameContext;

    public CryoHitEffect(GameContext gameContext) {
        this.gameContext = gameContext;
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
        EnemyComponent enemy = context.target != null ? Mappers.enemy.get(context.target) : null;
        if (cryo == null || enemy == null) {
            return;
        }

        StatusEffectHelper.applyChill(enemy, cryo.chillSlowPercent, cryo.chillDuration);
        if (gameContext != null && context.hit.outcome == HitOutcome.DAMAGED) {
            gameContext.getAudio().playAt(SoundCue.PERK_CRYO_CHILL, context.hit.x, context.hit.y);
        }

        if (context.hit.outcome == HitOutcome.DAMAGED
            && cryo.freezeChance > 0f && cryo.freezeDuration > 0f
            && MathUtils.random() < cryo.freezeChance
            && StatusEffectHelper.applyFreeze(enemy, cryo.freezeDuration, cryo.freezeImmunity, cryo.frozenCritMultBonus)) {
            if (gameContext != null) {
                gameContext.getAudio().playAt(SoundCue.PERK_CRYO_FREEZE, context.hit.x, context.hit.y);
            }
            RunStatsComponent stats = gameContext != null ? gameContext.getRunStats() : null;
            if (stats != null) {
                stats.cryoFreezeProcs++;
            }
        }
    }
}
