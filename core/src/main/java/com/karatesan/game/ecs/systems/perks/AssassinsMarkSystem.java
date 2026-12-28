package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.AssassinsMarkComponent;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.utility.PausableSystem;

public class AssassinsMarkSystem extends EntitySystem implements PausableSystem {

    private final GameContext context;
    private final EnemySpatialGrid enemyGrid;
    private final IntArray candidates = new IntArray(64);

    public AssassinsMarkSystem(GameContext context, EnemySpatialGrid enemyGrid) {
        this.context = context;
        this.enemyGrid = enemyGrid;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        AssassinsMarkComponent mark = Mappers.assassinsMark.get(player);
        TransformComponent playerPos = Mappers.transform.get(player);
        if (mark == null || playerPos == null) return;

        if (mark.focusTimer > 0f) {
            mark.focusTimer -= deltaTime;
            if (mark.focusTimer <= 0f) {
                mark.focusTimer = 0f;
                RuntimeBuffHelper.clearSource(player, AssassinsMarkComponent.SOURCE_ID, getEngine());
            }
        }

        if (mark.markedTarget != null) {
            Entity t = mark.markedTarget;
            EnemyComponent ec = Mappers.enemy.get(t);
            HealthComponent hc = Mappers.health.get(t);
            TransformComponent tp = Mappers.transform.get(t);
            float maxDist = mark.markRange * 1.15f;
            boolean valid = !Mappers.pendingRemoval.has(t)
                && !Mappers.deathEvent.has(t)
                && ec != null && ec.entityId == mark.markedEntityId
                && hc != null && hc.currentHp > 0f
                && tp != null
                && distSq(playerPos.x, playerPos.y, tp.x, tp.y) <= maxDist * maxDist;

            if (valid) {
                mark.markTimer -= deltaTime;
                if (mark.markTimer <= 0f) {
                    ec.isAssassinsMarked = false;
                    clearMark(mark);
                    mark.markCooldownTimer = mark.markExpireCooldown;
                    context.getAudio().playAt(SoundCue.PERK_MARK_EXPIRE, tp.x, tp.y);
                }
            } else {
                if (ec != null && ec.entityId == mark.markedEntityId) {
                    ec.isAssassinsMarked = false;
                }
                clearMark(mark);
            }
        }

        if (mark.markedTarget == null && mark.markCooldownTimer <= 0f && mark.markRange > 0f
            && enemyGrid != null && enemyGrid.size > 0) {
            enemyGrid.queryCircle(playerPos.x, playerPos.y, mark.markRange, candidates);
            float rangeSq = mark.markRange * mark.markRange;
            Entity best = null;
            EnemyComponent bestEc = null;
            float bestMaxHp = -1f;
            float bestDistSq = Float.MAX_VALUE;

            for (int i = 0; i < candidates.size; i++) {
                int idx = candidates.get(i);
                Entity candidate = enemyGrid.entities[idx];
                if (candidate == null || Mappers.pendingRemoval.has(candidate) || Mappers.deathEvent.has(candidate)) {
                    continue;
                }
                EnemyComponent ec = Mappers.enemy.get(candidate);
                HealthComponent hc = Mappers.health.get(candidate);
                if (ec == null || hc == null || hc.currentHp <= 0f) continue;

                float dSq = distSq(playerPos.x, playerPos.y, enemyGrid.posX[idx], enemyGrid.posY[idx]);
                if (dSq > rangeSq) continue;

                if (hc.maxHp > bestMaxHp || (hc.maxHp == bestMaxHp && dSq < bestDistSq)) {
                    bestMaxHp = hc.maxHp;
                    bestDistSq = dSq;
                    best = candidate;
                    bestEc = ec;
                }
            }

            if (best != null) {
                bestEc.isAssassinsMarked = true;
                mark.markedTarget = best;
                mark.markedEntityId = bestEc.entityId;
                mark.markTimer = mark.markDuration;
                TransformComponent bt = Mappers.transform.get(best);
                if (bt != null) {
                    context.getAudio().playAt(SoundCue.PERK_MARK_ACQUIRE, bt.x, bt.y);
                } else {
                    context.getAudio().play(SoundCue.PERK_MARK_ACQUIRE);
                }
            }
        }
    }

    public static void triggerFocusBuff(Entity player, AssassinsMarkComponent mark, Engine engine) {
        if (mark.focusDuration <= 0f || mark.focusCritChanceBonus <= 0f) return;
        boolean wasActive = mark.focusTimer > 0f;
        mark.focusTimer = mark.focusDuration;
        if (!wasActive) {
            syncFocusBuff(player, mark, engine);
        }
    }

    public static void syncFocusBuff(Entity player, AssassinsMarkComponent mark, Engine engine) {
        RuntimeStatBuffsComponent runtimeBuffs = Mappers.runtimeBuffs.get(player);
        if (runtimeBuffs == null) return;

        runtimeBuffs.removeBySource(AssassinsMarkComponent.SOURCE_ID);
        if (mark.focusTimer > 0f && mark.focusCritChanceBonus > 0f) {
            runtimeBuffs.setBuff(AssassinsMarkComponent.SOURCE_ID, "critChance", mark.focusCritChanceBonus);
        }
        RuntimeBuffHelper.flagRecalc(player, engine);
    }

    public static void clearMark(AssassinsMarkComponent mark) {
        mark.markedTarget = null;
        mark.markedEntityId = 0;
        mark.markTimer = 0f;
    }

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        return dx * dx + dy * dy;
    }
}
