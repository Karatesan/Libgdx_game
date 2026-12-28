package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.*;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.*;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.EnemyProjectileComponent;
import com.karatesan.game.ecs.components.combat.projectile.ExplosionComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileHitHistoryComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.ShrapnelBurstComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.systems.render.IsoProjection;
import com.karatesan.game.ecs.utility.PausableSystem;

public class CollisionSystem extends EntitySystem implements PausableSystem {

    private static final Color SHRAPNEL_COLOR = new Color(1f, 0.72f, 0.25f, 1f);
    private static final int MAX_SHRAPNEL_PROC_DEPTH = 12;

    // We define the two groups we want to compare
    private final Family bulletFamily = Family.all(BulletComponent.class, TransformComponent.class,
        HitboxComponent.class, DamagePayloadComponent.class, ProjectileHitHistoryComponent.class)
        .exclude(PendingRemovalComponent.class).get();
    private final Family enemyFamily = Family.all(EnemyComponent.class, TransformComponent.class, HitboxComponent.class,
        HealthComponent.class).exclude(PendingRemovalComponent.class).get();
    private final Family explosionFamily = Family.all(ExplosionComponent.class, TransformComponent.class,
        HitboxComponent.class, DamagePayloadComponent.class).exclude(PendingRemovalComponent.class).get();
    private final Family enemyProjectileFamily = Family.all(EnemyProjectileComponent.class, TransformComponent.class,
        HitboxComponent.class).exclude(PendingRemovalComponent.class).get();

    private final GameContext context;
    private final EntityFactory factory;
    private final EnemySpatialGrid grid;
    private final Array<Entity> sweptHitEnemies = new Array<>(16);
    private final FloatArray sweptHitTs = new FloatArray(16);
    private final IntArray queryCandidates = new IntArray(64);

    private ImmutableArray<Entity> bullets;
    private ImmutableArray<Entity> enemies;
    private ImmutableArray<Entity> explosions;
    private ImmutableArray<Entity> enemyProjectiles;


    public CollisionSystem(GameContext context, EntityFactory factory, EnemySpatialGrid grid) {
        this.context = context;
        this.factory = factory;
        this.grid = grid;
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        bullets = engine.getEntitiesFor(bulletFamily);
        enemies = engine.getEntitiesFor(enemyFamily);
        explosions = engine.getEntitiesFor(explosionFamily);
        enemyProjectiles = engine.getEntitiesFor(enemyProjectileFamily);
    }

    @Override
    public void update(float deltaTime) {
        grid.rebuild(enemies);
        checkBulldoze();
        checkPlayerEnemyCollisions();
        checkEnemyProjectileCollisions();
        checkBulletEnemyCollisions();
        checkExplosionEnemyCollisions();
    }

    private void checkBulldoze() {
        Entity player = context.getPlayer();
        if (player == null || grid.size == 0) return;

        var jug = Mappers.juggernaut.get(player);
        if (jug == null) return;

        var pVel = Mappers.velocity.get(player);
        var pMov = Mappers.movement.get(player);
        if (pVel == null || pMov == null || pMov.maxSpeed <= 0f) return;

        float speedSq = pVel.x * pVel.x + pVel.y * pVel.y;
        float minSpeed = pMov.maxSpeed * jug.minSpeedRatio;
        if (speedSq <= minSpeed * minSpeed) return;

        TransformComponent pPos = Mappers.transform.get(player);
        HitboxComponent pBox = Mappers.hitbox.get(player);
        if (pPos == null || pBox == null) return;

        var def = Mappers.defense.get(player);
        float armor = def != null ? Math.max(0f, def.armor) : 0f;
        float damage = jug.baseDamage + armor * jug.armorScaling;

        if (jug.nextHitTimeByEnemyId.size > 256) {
            jug.nextHitTimeByEnemyId.clear();
        }

        grid.queryCircle(pPos.x, pPos.y, pBox.radius, queryCandidates);
        for (int i = 0; i < queryCandidates.size; i++) {
            int idx = queryCandidates.get(i);
            Entity enemy = grid.entities[idx];
            EnemyComponent enemyComp = Mappers.enemy.get(enemy);
            if (enemyComp == null) continue;

            float ex = grid.posX[idx];
            float ey = grid.posY[idx];
            if (!checkCollision(pPos.x, pPos.y, ex, ey, pBox.radius, grid.radius[idx])) continue;

            int enemyId = grid.entityIds[idx];
            if (jug.nextHitTimeByEnemyId.get(enemyId, -1f) > jug.elapsedTime) continue;
            jug.nextHitTimeByEnemyId.put(enemyId, jug.elapsedTime + jug.cooldown);

            if (jug.knockbackForce > 0f) {
                StatusEffectHelper.applyKnockbackFrom(
                    enemyComp, pPos.x, pPos.y, ex, ey, jug.knockbackForce);
            }
            if (damage > 0f) {
                factory.effects().createHitEvent(enemy, player, player, HitSourceType.BULLDOZE, damage, ex, ey, 0);
                if (context != null) {
                    context.getAudio().playAt(SoundCue.PERK_JUGGERNAUT_RAM, ex, ey);
                }
            }
        }
    }

    private void checkBulletEnemyCollisions() {
        if (grid.size == 0) {
            return;
        }
        for (int i = 0; i < bullets.size(); ++i) {
            Entity bullet = bullets.get(i);

            TransformComponent bPos = Mappers.transform.get(bullet);
            HitboxComponent bBox = Mappers.hitbox.get(bullet);
            ProjectileHitHistoryComponent history = Mappers.hitHistory.get(bullet);
            BulletComponent bComp = Mappers.bullet.get(bullet);
            float visualZ = bComp != null ? bComp.spawnVisualZ : IsoProjection.WEAPON_HOVER_Z;

            sweptHitEnemies.clear();
            sweptHitTs.clear();

            float y0Disp = IsoProjection.worldToDisplayY(bPos.prevY) + visualZ;
            float y1Disp = IsoProjection.worldToDisplayY(bPos.y) + visualZ;
            float minX = Math.min(bPos.prevX, bPos.x);
            float maxX = Math.max(bPos.prevX, bPos.x);
            float minDispY = Math.min(y0Disp, y1Disp);
            float maxDispY = Math.max(y0Disp, y1Disp);
            grid.queryDisplayAabb(minX, minDispY, maxX, maxDispY, bBox.radius, queryCandidates);

            for (int j = 0; j < queryCandidates.size; ++j) {
                int idx = queryCandidates.get(j);
                if (history.hitTargetIds.contains(grid.entityIds[idx])) {
                    continue;
                }

                float ex = grid.posX[idx];
                float eyDisp = IsoProjection.worldToDisplayY(grid.posY[idx]);
                float bR = grid.bodyRadius[idx];
                float bMinZ = grid.bodyMinZ[idx];
                float bMaxZ = grid.bodyMaxZ[idx];
                float halfSpan = (bMaxZ - bMinZ) * 0.5f;
                float capInset = Math.min(bR, halfSpan);
                float capBotY = eyDisp + bMinZ + capInset;
                float capTopY = eyDisp + bMaxZ - capInset;

                float t = sweptVerticalCapsuleIntersectT(
                    bPos.prevX, y0Disp, bPos.x, y1Disp,
                    ex, capBotY, capTopY, bR + bBox.radius);
                if (t >= 0f) {
                    sweptHitEnemies.add(grid.entities[idx]);
                    sweptHitTs.add(t);
                }
            }

            if (sweptHitEnemies.size == 0) {
                continue;
            }

            if (sweptHitEnemies.size > 1) {
                sortSweptHitsByT();
            }

            DamagePayloadComponent payload = Mappers.damage.get(bullet);
            for (int k = 0; k < sweptHitEnemies.size; k++) {
                Entity enemy = sweptHitEnemies.get(k);
                TransformComponent ePos = Mappers.transform.get(enemy);
                factory.effects().createHitEvent(enemy, bullet, payload.owner, HitSourceType.PROJECTILE, payload.currentDamage,
                    ePos.x, ePos.y, payload.procDepth);
            }
        }
    }

    private void sortSweptHitsByT() {
        for (int i = 1; i < sweptHitEnemies.size; i++) {
            float keyT = sweptHitTs.get(i);
            Entity keyEnemy = sweptHitEnemies.get(i);
            int j = i - 1;
            while (j >= 0 && sweptHitTs.get(j) > keyT) {
                sweptHitTs.set(j + 1, sweptHitTs.get(j));
                sweptHitEnemies.set(j + 1, sweptHitEnemies.get(j));
                j--;
            }
            sweptHitTs.set(j + 1, keyT);
            sweptHitEnemies.set(j + 1, keyEnemy);
        }
    }

    private float sweptVerticalCapsuleIntersectT(float x0, float y0, float x1, float y1,
                                                   float cx, float capBotY, float capTopY, float r) {
        float bestT = Float.POSITIVE_INFINITY;
        float tBot = sweptCircleIntersectT(x0, y0, x1, y1, cx, capBotY, r);
        if (tBot >= 0f && tBot < bestT) {
            bestT = tBot;
        }
        if (capTopY > capBotY + 1e-4f) {
            float tTop = sweptCircleIntersectT(x0, y0, x1, y1, cx, capTopY, r);
            if (tTop >= 0f && tTop < bestT) {
                bestT = tTop;
            }
            float tBox = sweptAabbIntersectT(x0, y0, x1, y1, cx - r, capBotY, cx + r, capTopY);
            if (tBox >= 0f && tBox < bestT) {
                bestT = tBox;
            }
        }
        return bestT <= 1f ? bestT : -1f;
    }

    private float sweptAabbIntersectT(float x0, float y0, float x1, float y1,
                                      float minX, float minY, float maxX, float maxY) {
        if (x0 >= minX && x0 <= maxX && y0 >= minY && y0 <= maxY) {
            return 0f;
        }
        float dx = x1 - x0;
        float dy = y1 - y0;
        float tMin = 0f;
        float tMax = 1f;

        if (Math.abs(dx) < 1e-6f) {
            if (x0 < minX || x0 > maxX) return -1f;
        } else {
            float invDx = 1f / dx;
            float t1 = (minX - x0) * invDx;
            float t2 = (maxX - x0) * invDx;
            if (t1 > t2) {
                float tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            if (tMin > tMax) return -1f;
        }

        if (Math.abs(dy) < 1e-6f) {
            if (y0 < minY || y0 > maxY) return -1f;
        } else {
            float invDy = 1f / dy;
            float t1 = (minY - y0) * invDy;
            float t2 = (maxY - y0) * invDy;
            if (t1 > t2) {
                float tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            tMin = Math.max(tMin, t1);
            tMax = Math.min(tMax, t2);
            if (tMin > tMax) return -1f;
        }

        return (tMin >= 0f && tMin <= 1f && tMax >= 0f) ? tMin : -1f;
    }

    private float sweptCircleIntersectT(float x0, float y0, float x1, float y1, float cx, float cy, float r) {
        float fx = x0 - cx;
        float fy = y0 - cy;
        float rSq = r * r;
        float c = fx * fx + fy * fy - rSq;
        if (c <= 0f) {
            return 0f;
        }

        float dx = x1 - x0;
        float dy = y1 - y0;
        float a = dx * dx + dy * dy;
        if (a < 1e-6f) {
            return -1f;
        }

        float b = 2f * (fx * dx + fy * dy);
        float disc = b * b - 4f * a * c;
        if (disc < 0f) {
            return -1f;
        }

        float t = (-b - (float) Math.sqrt(disc)) / (2f * a);
        return (t >= 0f && t <= 1f) ? t : -1f;
    }

    private void checkExplosionEnemyCollisions() {
        for (int i = 0; i < explosions.size(); ++i) {
            Entity explosion = explosions.get(i);

            ExplosionComponent explosionComponent = Mappers.explosionTag.get(explosion);
            if (explosionComponent.damageApplied) {
                continue;
            }

            TransformComponent exPos = Mappers.transform.get(explosion);
            HitboxComponent exBox = Mappers.hitbox.get(explosion);
            DamagePayloadComponent payload = Mappers.damage.get(explosion);

            grid.queryCircle(exPos.x, exPos.y, exBox.radius, queryCandidates);
            for (int j = 0; j < queryCandidates.size; ++j) {
                int idx = queryCandidates.get(j);
                if (explosionComponent.excludedTargetId != 0 && grid.entityIds[idx] == explosionComponent.excludedTargetId) {
                    continue;
                }
                float ex = grid.posX[idx];
                float ey = grid.posY[idx];
                if (checkCollision(exPos.x, exPos.y, ex, ey, exBox.radius, grid.radius[idx])) {
                    factory.effects().createHitEvent(grid.entities[idx], explosion, payload.owner, HitSourceType.EXPLOSION,
                        payload.currentDamage, ex, ey, payload.procDepth);
                }
            }

            explosionComponent.damageApplied = true;
            spawnExplosionShrapnel(payload.owner, exPos.x, exPos.y,
                explosionComponent.procDepth - 1, explosionComponent.excludedTargetId);
        }
    }

    private void spawnExplosionShrapnel(Entity owner, float x, float y, int parentProcDepth, int excludedEnemyId) {
        if (owner == null || parentProcDepth > MAX_SHRAPNEL_PROC_DEPTH) return;
        ShrapnelBurstComponent shrapnel = Mappers.shrapnelBurst.get(owner);
        if (shrapnel == null || shrapnel.fragmentCount <= 0) return;

        RunStatsComponent stats = context != null ? context.getRunStats() : null;
        if (stats != null) {
            stats.shrapnelProcs++;
        }
        if (context != null) {
            context.getAudio().playAt(SoundCue.PERK_SHRAPNEL_BURST, x, y);
        }
        float baseAngle = MathUtils.random(360f);
        float step = 360f / shrapnel.fragmentCount;
        int fragProcDepth = parentProcDepth + 1;
        for (int i = 0; i < shrapnel.fragmentCount; i++) {
            Entity fragment = factory.projectiles().createSecondaryBullet(owner, x, y, baseAngle + i * step,
                shrapnel.fragmentDamagePercent, fragProcDepth,
                shrapnel.inheritCrit, shrapnel.inheritPierce, 0.7f, SHRAPNEL_COLOR,
                ProjectileOrigin.SHRAPNEL);
            if (fragment != null && excludedEnemyId != 0) {
                ProjectileHitHistoryComponent history = Mappers.hitHistory.get(fragment);
                if (history != null) {
                    history.hitTargetIds.add(excludedEnemyId);
                }
            }
        }
    }

    private void checkEnemyProjectileCollisions() {
        if (enemyProjectiles == null || enemyProjectiles.size() == 0) return;

        Entity player = context.getPlayer();
        boolean playerValid = player != null && Mappers.transform.has(player) && Mappers.hitbox.has(player);
        boolean playerImmune = playerValid && Mappers.invincibility.has(player);
        TransformComponent pPos = playerValid ? Mappers.transform.get(player) : null;
        HitboxComponent pBox = playerValid ? Mappers.hitbox.get(player) : null;

        for (int i = 0, n = enemyProjectiles.size(); i < n; i++) {
            Entity proj = enemyProjectiles.get(i);
            EnemyProjectileComponent ep = Mappers.enemyProjectile.get(proj);
            TransformComponent pt = Mappers.transform.get(proj);
            HitboxComponent pb = Mappers.hitbox.get(proj);

            float dx = pt.x - pt.prevX;
            float dy = pt.y - pt.prevY;
            float traveled = (float) Math.sqrt(dx * dx + dy * dy);
            ep.remainingRange -= traveled;
            if (ep.remainingRange <= 0f) {
                proj.add(getEngine().createComponent(PendingRemovalComponent.class));
                continue;
            }

            if (playerValid && sweptCircleIntersectT(pt.prevX, pt.prevY, pt.x, pt.y,
                pPos.x, pPos.y, pBox.radius + pb.radius) >= 0f) {
                proj.add(getEngine().createComponent(PendingRemovalComponent.class));
                if (!playerImmune && ep.damage > 0f) {
                    factory.effects().createHitEvent(player, proj, ep.sourceEnemy, HitSourceType.ENEMY_PROJECTILE,
                        ep.damage, pPos.x, pPos.y, 0);
                    playerImmune = true; // consume player hit cleanly for this frame
                }
            }
        }
    }

    private void checkPlayerEnemyCollisions() {
        Entity player = context.getPlayer();

        if (player == null || grid.size == 0) return;
        if (Mappers.invincibility.has(player)) return; // exit entirely, no loop needed

        TransformComponent pPos = Mappers.transform.get(player);
        HitboxComponent pBox = Mappers.hitbox.get(player);

        grid.queryCircle(pPos.x, pPos.y, pBox.radius, queryCandidates);
        for (int i = 0; i < queryCandidates.size; i++) {
            int idx = queryCandidates.get(i);
            Entity enemy = grid.entities[idx];
            ContactDamageComponent contact = Mappers.contactDamage.get(enemy);
            if (contact == null || contact.damage <= 0f) continue;

            float ex = grid.posX[idx];
            float ey = grid.posY[idx];
            if (checkCollision(pPos.x, pPos.y, ex, ey, pBox.radius, grid.radius[idx])) {
                factory.effects().createHitEvent(player, enemy, enemy, HitSourceType.ENEMY_CONTACT, contact.damage, ex, ey, 0);
                break;
            }
        }
    }

    private boolean checkCollision(float x1, float y1, float x2, float y2, float r1, float r2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        float distanceSquared = (dx * dx) + (dy * dy);

        float combinedRadii = r1 + r2;
        float radiiSquared = combinedRadii * combinedRadii;
        return distanceSquared <= radiiSquared;
    }
}
