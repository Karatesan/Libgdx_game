package com.karatesan.game.ecs.logic.combat.effects;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.audio.AudioService;
import com.karatesan.game.audio.NoOpAudioService;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.StaticOverloadComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileImpactContext;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;

/**
 * Triggers Static Overload chain lightning jumps across nearby enemies on primary player hits.
 */
public class ChainLightningHitEffect implements ProjectileHitEffect {

    private static final Color LIGHTNING_COLOR = new Color(0.55f, 0.90f, 1f, 0.95f);

    private final EntityFactory factory;
    private final EnemySpatialGrid enemyGrid;
    private final AudioService audio;
    private final IntArray candidates = new IntArray(64);
    private final IntArray visitedIds = new IntArray(8);

    public ChainLightningHitEffect(EntityFactory factory, EnemySpatialGrid enemyGrid, AudioService audio) {
        this.factory = factory;
        this.enemyGrid = enemyGrid;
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
        if (enemyGrid == null || enemyGrid.size == 0) {
            return;
        }

        StaticOverloadComponent bolt = Mappers.staticOverload.get(context.hit.attacker);
        if (bolt == null || bolt.triggerChance <= 0f || bolt.chainTargets <= 0
            || bolt.chainRange <= 0f || bolt.cooldownTimer > 0f) {
            return;
        }
        if (MathUtils.random() >= bolt.triggerChance) {
            return;
        }

        WeaponComponent wpn = Mappers.weapon.get(context.hit.attacker);
        OffensiveStatsComponent off = Mappers.offense.get(context.hit.attacker);
        if (wpn == null || off == null) {
            return;
        }

        float chainDmg = WeaponComponent.averageDamage(wpn, off) * bolt.damagePercent;
        float rangeSq = bolt.chainRange * bolt.chainRange;

        visitedIds.clear();
        EnemyComponent initialEnemy = context.target != null ? Mappers.enemy.get(context.target) : null;
        if (initialEnemy != null && initialEnemy.entityId != 0) {
            visitedIds.add(initialEnemy.entityId);
        }

        float curX = context.hit.x;
        float curY = context.hit.y;
        int hops = 0;
        boolean stunnedAny = false;
        float stunX = 0f;
        float stunY = 0f;

        for (int h = 0; h < bolt.chainTargets; h++) {
            enemyGrid.queryCircle(curX, curY, bolt.chainRange, candidates);

            Entity bestTarget = null;
            int bestId = 0;
            float bestX = 0f;
            float bestY = 0f;
            float bestDistSq = Float.MAX_VALUE;

            for (int i = 0; i < candidates.size; i++) {
                int idx = candidates.get(i);
                int id = enemyGrid.entityIds[idx];
                if (id == 0 || visitedIds.contains(id)) {
                    continue;
                }
                Entity candidate = enemyGrid.entities[idx];
                if (candidate == null || Mappers.pendingRemoval.has(candidate) || Mappers.deathEvent.has(candidate)) {
                    continue;
                }

                float dx = enemyGrid.posX[idx] - curX;
                float dy = enemyGrid.posY[idx] - curY;
                float dSq = dx * dx + dy * dy;
                if (dSq <= rangeSq && dSq < bestDistSq) {
                    bestDistSq = dSq;
                    bestTarget = candidate;
                    bestId = id;
                    bestX = enemyGrid.posX[idx];
                    bestY = enemyGrid.posY[idx];
                }
            }

            if (bestTarget == null) {
                break;
            }

            visitedIds.add(bestId);
            factory.effects().createHitEvent(bestTarget, null, context.hit.attacker, HitSourceType.LIGHTNING,
                chainDmg, bestX, bestY, 1);
            if (bolt.stunDuration > 0f
                && StatusEffectHelper.applyStun(Mappers.enemy.get(bestTarget), bolt.stunDuration, bolt.stunImmunity)) {
                stunnedAny = true;
                stunX = bestX;
                stunY = bestY;
            }
            factory.effects().createLineVfx(VfxType.LIGHTNING_ARC, curX, curY, bestX, bestY, 2.4f, 0.14f, LIGHTNING_COLOR, 1);

            curX = bestX;
            curY = bestY;
            hops++;
        }

        if (hops > 0) {
            bolt.cooldownTimer = bolt.internalCooldown;
            float hopPitch = Math.min(0.18f, (hops - 1) * 0.04f);
            audio.playAt(SoundCue.PERK_LIGHTNING, context.hit.x, context.hit.y, 1f, hopPitch);
            if (stunnedAny) {
                audio.playAt(SoundCue.PERK_LIGHTNING_STUN, stunX, stunY);
            }
            RunStatsComponent stats = factory.getRunStats();
            if (stats != null) {
                stats.chainLightningProcs++;
            }
        }
    }
}
