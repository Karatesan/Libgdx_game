package com.karatesan.game.ecs.logic.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;

/**
 * Shared zero-GC helper for emitting radial damage/knockback shockwaves and shockwave ring VFX.
 */
public final class RadialPulseHelper {

    private RadialPulseHelper() {}

    public static int collectInCircle(EnemySpatialGrid enemyGrid, float x, float y, float radius,
                                      int excludedEnemyId, IntArray out) {
        out.clear();
        if (enemyGrid == null || enemyGrid.size == 0 || radius <= 0f) {
            return 0;
        }
        enemyGrid.queryCircle(x, y, radius, out);
        int write = 0;
        for (int i = 0; i < out.size; i++) {
            int idx = out.get(i);
            if (excludedEnemyId != 0 && enemyGrid.entityIds[idx] == excludedEnemyId) {
                continue;
            }
            Entity target = enemyGrid.entities[idx];
            if (target == null || Mappers.pendingRemoval.has(target) || Mappers.deathEvent.has(target)) {
                continue;
            }
            float dx = enemyGrid.posX[idx] - x;
            float dy = enemyGrid.posY[idx] - y;
            float maxR = radius + enemyGrid.radius[idx];
            if (dx * dx + dy * dy <= maxR * maxR) {
                out.set(write++, idx);
            }
        }
        out.size = write;
        return write;
    }

    public static void emitShockwave(EntityFactory factory, EnemySpatialGrid enemyGrid, IntArray candidates,
                                     Entity attacker, float x, float y, float radius, float damage,
                                     float knockbackForce, HitSourceType sourceType, int procDepth,
                                     int excludedEnemyId, Color vfxColor, float vfxDuration) {
        emitShockwave(factory, enemyGrid, candidates, attacker, x, y, radius, damage, knockbackForce,
            sourceType, procDepth, excludedEnemyId, vfxColor, vfxDuration, VfxType.SHOCKWAVE_RING);
    }

    public static void emitShockwave(EntityFactory factory, EnemySpatialGrid enemyGrid, IntArray candidates,
                                     Entity attacker, float x, float y, float radius, float damage,
                                     float knockbackForce, HitSourceType sourceType, int procDepth,
                                     int excludedEnemyId, Color vfxColor, float vfxDuration, VfxType vfxType) {
        if (vfxColor != null && vfxDuration > 0f) {
            factory.effects().createVfx(vfxType != null ? vfxType : VfxType.SHOCKWAVE_RING,
                x, y, 0f, radius, vfxDuration, vfxColor, 1);
        }
        if (damage <= 0f && knockbackForce <= 0f) {
            return;
        }

        int count = collectInCircle(enemyGrid, x, y, radius, excludedEnemyId, candidates);
        for (int i = 0; i < count; i++) {
            int idx = candidates.get(i);
            Entity target = enemyGrid.entities[idx];
            if (damage > 0f) {
                factory.effects().createHitEvent(target, null, attacker, sourceType, damage,
                    enemyGrid.posX[idx], enemyGrid.posY[idx], procDepth);
            }
            if (knockbackForce > 0f) {
                StatusEffectHelper.applyKnockbackFrom(Mappers.enemy.get(target),
                    x, y, enemyGrid.posX[idx], enemyGrid.posY[idx], knockbackForce);
            }
        }
    }
}
