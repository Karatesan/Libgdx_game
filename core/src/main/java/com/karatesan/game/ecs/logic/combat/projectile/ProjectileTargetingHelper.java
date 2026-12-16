package com.karatesan.game.ecs.logic.combat.projectile;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileHitHistoryComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;

public final class ProjectileTargetingHelper {

    private final EnemySpatialGrid grid;
    private final IntArray queryCandidates = new IntArray(64);

    public ProjectileTargetingHelper(EnemySpatialGrid grid) {
        this.grid = grid;
    }

    public Entity findNearestValidTarget(Entity bullet, Entity excludedTarget) {
        return findNearestValidTarget(bullet, excludedTarget, Float.MAX_VALUE);
    }

    public Entity findNearestValidTarget(Entity bullet, Entity excludedTarget, float maxRange) {
        return findTarget(bullet, excludedTarget, maxRange, 0f, 0f, -2f);
    }

    /**
     * Finds the nearest valid enemy inside a forward cone defined by unit direction {@code (dirX, dirY)}
     * and {@code cosHalfCone = cos(halfAngle)}. Values {@code <= -1} disable the cone filter (360 degrees).
     */
    public Entity findNearestValidTargetInCone(Entity bullet, Entity excludedTarget, float maxRange,
                                               float dirX, float dirY, float cosHalfCone) {
        return findTarget(bullet, excludedTarget, maxRange, dirX, dirY, cosHalfCone);
    }

    private Entity findTarget(Entity bullet, Entity excludedTarget, float maxRange,
                              float dirX, float dirY, float cosHalfCone) {
        if (grid == null || grid.size == 0) {
            return null;
        }

        TransformComponent bulletTransform = Mappers.transform.get(bullet);
        ProjectileHitHistoryComponent history = Mappers.hitHistory.get(bullet);

        Entity bestTarget = null;
        float bestDistance2 = maxRange < Float.MAX_VALUE ? maxRange * maxRange : Float.MAX_VALUE;

        if (maxRange < Float.MAX_VALUE) {
            grid.queryCircle(bulletTransform.x, bulletTransform.y, maxRange, queryCandidates);
            for (int i = 0; i < queryCandidates.size; i++) {
                int idx = queryCandidates.get(i);
                float dist2 = evaluateCandidate(idx, bulletTransform.x, bulletTransform.y,
                    excludedTarget, history, bestDistance2, dirX, dirY, cosHalfCone);
                if (dist2 >= 0f) {
                    bestDistance2 = dist2;
                    bestTarget = grid.entities[idx];
                }
            }
        } else {
            int count = grid.size;
            for (int idx = 0; idx < count; idx++) {
                float dist2 = evaluateCandidate(idx, bulletTransform.x, bulletTransform.y,
                    excludedTarget, history, bestDistance2, dirX, dirY, cosHalfCone);
                if (dist2 >= 0f) {
                    bestDistance2 = dist2;
                    bestTarget = grid.entities[idx];
                }
            }
        }

        return bestTarget;
    }

    private float evaluateCandidate(int idx, float bx, float by, Entity excludedTarget,
                                    ProjectileHitHistoryComponent history, float bestDistance2,
                                    float dirX, float dirY, float cosHalfCone) {
        Entity candidate = grid.entities[idx];
        if (candidate == excludedTarget) {
            return -1f;
        }

        if (Mappers.pendingRemoval.has(candidate) || Mappers.deathEvent.has(candidate)) {
            return -1f;
        }

        HealthComponent health = Mappers.health.get(candidate);
        if (health != null && health.currentHp <= 0f) {
            return -1f;
        }

        int enemyId = grid.entityIds[idx];
        if (enemyId != 0 && history != null && history.hitTargetIds.contains(enemyId)) {
            return -1f;
        }

        float dx = grid.posX[idx] - bx;
        float dy = grid.posY[idx] - by;
        float distance2 = dx * dx + dy * dy;
        if (distance2 >= bestDistance2) {
            return -1f;
        }

        if (cosHalfCone > -1f && distance2 > 1e-4f) {
            float dot = dx * dirX + dy * dirY;
            if (cosHalfCone >= 0f) {
                if (dot <= 0f || dot * dot < cosHalfCone * cosHalfCone * distance2) {
                    return -1f;
                }
            } else if (dot < 0f && dot * dot > cosHalfCone * cosHalfCone * distance2) {
                return -1f;
            }
        }

        return distance2;
    }
}
