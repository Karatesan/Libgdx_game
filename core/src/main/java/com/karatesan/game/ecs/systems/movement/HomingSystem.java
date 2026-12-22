package com.karatesan.game.ecs.systems.movement;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.HomingComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileHitHistoryComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.logic.combat.projectile.ProjectileTargetingHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.systems.render.IsoProjection;
import com.karatesan.game.ecs.utility.PausableSystem;

public class HomingSystem extends IteratingSystem implements PausableSystem {

    private static final float RETARGET_INTERVAL = 0.10f;
    private static final float OVERSHOOT_BREAK_ANGLE_DEG = 100f;

    private final ProjectileTargetingHelper targetingHelper;

    public HomingSystem(EnemySpatialGrid grid) {
        super(Family.all(BulletComponent.class, HomingComponent.class, TransformComponent.class, VelocityComponent.class)
            .exclude(PendingRemovalComponent.class).get());
        this.targetingHelper = new ProjectileTargetingHelper(grid);
    }

    @Override
    protected void processEntity(Entity bullet, float deltaTime) {
        BulletComponent bComp = Mappers.bullet.get(bullet);
        if (bComp != null && !bComp.armed) {
            return;
        }
        HomingComponent homing = Mappers.homing.get(bullet);
        VelocityComponent velocity = Mappers.velocity.get(bullet);
        if (homing.range <= 0f || homing.turnRateDeg <= 0f || velocity.speed <= 0f) {
            return;
        }

        TransformComponent transform = Mappers.transform.get(bullet);

        if (!isValidTarget(bullet, homing.lockedTarget, homing.lockedTargetId, homing.range)) {
            homing.lockedTarget = null;
            homing.lockedTargetId = 0;

            homing.retargetCooldown -= deltaTime;
            if (homing.retargetCooldown > 0f) {
                return;
            }

            Entity found;
            if (homing.coneHalfAngleDeg < 180f) {
                float dirX = MathUtils.cosDeg(transform.rotation);
                float dirY = MathUtils.sinDeg(transform.rotation);
                float cosHalfCone = MathUtils.cosDeg(homing.coneHalfAngleDeg);
                found = targetingHelper.findNearestValidTargetInCone(
                    bullet, null, homing.range, dirX, dirY, cosHalfCone);
            } else {
                found = targetingHelper.findNearestValidTarget(bullet, null, homing.range);
            }
            if (found == null) {
                homing.retargetCooldown = RETARGET_INTERVAL;
                return;
            }
            homing.lockedTarget = found;
            EnemyComponent enemy = Mappers.enemy.get(found);
            homing.lockedTargetId = enemy != null ? enemy.entityId : 0;
        }

        Entity target = homing.lockedTarget;
        TransformComponent targetTransform = Mappers.transform.get(target);

        float targetAimY = targetTransform.y;
        HitboxComponent tBox = Mappers.hitbox.get(target);
        if (bComp != null && tBox != null && tBox.bodyMaxZ > tBox.bodyMinZ) {
            targetAimY += IsoProjection.displayToWorldY(tBox.bodyCenterZ() - bComp.spawnVisualZ);
        }

        float desiredAngleDeg = MathUtils.atan2(targetAimY - transform.y, targetTransform.x - transform.x)
            * MathUtils.radiansToDegrees;
        float diff = (desiredAngleDeg - transform.rotation) % 360f;
        if (diff > 180f) diff -= 360f;
        else if (diff < -180f) diff += 360f;

        if (homing.coneHalfAngleDeg < 180f && Math.abs(diff) > OVERSHOOT_BREAK_ANGLE_DEG) {
            homing.lockedTarget = null;
            homing.lockedTargetId = 0;
            return;
        }

        float maxTurn = homing.turnRateDeg * deltaTime;
        float newAngleDeg = transform.rotation + MathUtils.clamp(diff, -maxTurn, maxTurn);

        transform.rotation = newAngleDeg;
        velocity.x = MathUtils.cosDeg(newAngleDeg) * velocity.speed;
        velocity.y = MathUtils.sinDeg(newAngleDeg) * velocity.speed;
    }

    private boolean isValidTarget(Entity bullet, Entity target, int expectedId, float maxRange) {
        if (target == null || Mappers.pendingRemoval.has(target) || Mappers.deathEvent.has(target)) {
            return false;
        }
        EnemyComponent enemy = Mappers.enemy.get(target);
        if (enemy == null || enemy.entityId != expectedId) {
            return false;
        }
        HealthComponent health = Mappers.health.get(target);
        if (health != null && health.currentHp <= 0f) {
            return false;
        }
        ProjectileHitHistoryComponent history = Mappers.hitHistory.get(bullet);
        if (history != null && history.hitTargetIds.contains(enemy.entityId)) {
            return false;
        }
        TransformComponent bulletPos = Mappers.transform.get(bullet);
        TransformComponent targetPos = Mappers.transform.get(target);
        if (targetPos == null) {
            return false;
        }
        float dx = targetPos.x - bulletPos.x;
        float dy = targetPos.y - bulletPos.y;
        float hysteresisRange = maxRange * 1.25f;
        return dx * dx + dy * dy <= hysteresisRange * hysteresisRange;
    }
}
