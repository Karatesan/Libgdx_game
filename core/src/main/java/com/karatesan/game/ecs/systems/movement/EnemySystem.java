package com.karatesan.game.ecs.systems.movement;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.blueprints.EnemyBlueprint;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.ContactDamageComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent.EnemyBehaviorState;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.factory.EnemyType;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.utility.PausableSystem;

public class EnemySystem extends IteratingSystem implements PausableSystem {

    private static final float KNOCKBACK_DAMPING = 8.0f;
    private static final float KNOCKBACK_STOP_SQ = 4.0f;

    private final GameContext context;
    private final EntityFactory entityFactory;
    private float playerX;
    private float playerY;
    private float playerVelX;
    private float playerVelY;

    public EnemySystem(GameContext context, EntityFactory entityFactory) {
        super(Family.all(EnemyComponent.class, TransformComponent.class, VelocityComponent.class, MovementComponent.class).get());
        this.context = context;
        this.entityFactory = entityFactory;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        TransformComponent playerPos = Mappers.transform.get(player);
        VelocityComponent playerVel = Mappers.velocity.get(player);
        playerX = playerPos.x;
        playerY = playerPos.y;
        playerVelX = playerVel != null ? playerVel.x : 0f;
        playerVelY = playerVel != null ? playerVel.y : 0f;

        super.update(deltaTime);
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        EnemyComponent enemy = Mappers.enemy.get(entity);
        VelocityComponent enemyVel = Mappers.velocity.get(entity);
        MovementComponent movement = Mappers.movement.get(entity);

        float effectiveSpeed = movement.maxSpeed;
        if (enemy.slowTimer > 0f) {
            enemy.slowTimer -= deltaTime;
            if (enemy.slowTimer <= 0f) {
                enemy.slowTimer = 0f;
                enemy.slowPercent = 0f;
            }
        }
        if (enemy.chillTimer > 0f) {
            enemy.chillTimer -= deltaTime;
            if (enemy.chillTimer <= 0f) {
                enemy.chillTimer = 0f;
                enemy.chillSlowPercent = 0f;
            }
        }
        float activeSlow = Math.max(enemy.slowPercent, enemy.chillSlowPercent);
        if (activeSlow > 0f) {
            effectiveSpeed *= Math.max(1f - StatusEffectHelper.MAX_SLOW_PERCENT, 1f - activeSlow);
        }
        if (enemy.freezeTimer > 0f) {
            enemy.freezeTimer -= deltaTime;
            if (enemy.freezeTimer <= 0f) {
                enemy.freezeTimer = 0f;
                enemy.frozenCritMultBonus = 0f;
            }
        }
        if (enemy.freezeImmunityTimer > 0f) {
            enemy.freezeImmunityTimer = Math.max(0f, enemy.freezeImmunityTimer - deltaTime);
        }
        if (enemy.stunTimer > 0f) {
            enemy.stunTimer = Math.max(0f, enemy.stunTimer - deltaTime);
        }
        if (enemy.stunImmunityTimer > 0f) {
            enemy.stunImmunityTimer = Math.max(0f, enemy.stunImmunityTimer - deltaTime);
        }
        if (enemy.vulnerabilityTimer > 0f) {
            enemy.vulnerabilityTimer -= deltaTime;
            if (enemy.vulnerabilityTimer <= 0f) {
                enemy.vulnerabilityTimer = 0f;
                enemy.vulnerabilityBonus = 0f;
            }
        }

        TransformComponent enemyPos = Mappers.transform.get(entity);
        boolean ccLocked = enemy.isFrozen() || enemy.isStunned();
        boolean lockFacing = false;
        boolean skipKnockback = false;

        if (ccLocked) {
            enemyVel.x = 0f;
            enemyVel.y = 0f;
            if (enemy.type == EnemyType.GUNNER && enemy.behaviorState == EnemyBehaviorState.WINDUP) {
                EnemyBlueprint bp = entityFactory.getEnemyBlueprint(EnemyType.GUNNER);
                enemy.behaviorState = EnemyBehaviorState.CHASE;
                enemy.stateTimer = 0f;
                enemy.actionCooldown = bp != null ? bp.fireCooldown * 0.6f : 1.6f;
            } else if (enemy.type == EnemyType.CHARGER
                && (enemy.behaviorState == EnemyBehaviorState.WINDUP || enemy.behaviorState == EnemyBehaviorState.ACTION)) {
                EnemyBlueprint bp = entityFactory.getEnemyBlueprint(EnemyType.CHARGER);
                enemy.behaviorState = EnemyBehaviorState.CHASE;
                enemy.stateTimer = 0f;
                ContactDamageComponent contact = Mappers.contactDamage.get(entity);
                if (contact != null) contact.damage = enemy.baseContactDamage;
                enemy.actionCooldown = bp != null ? bp.chargeCooldown * 0.65f : 1.6f;
            }
            // Boiler proximity fuse pauses automatically while frozen/stunned
        } else if (enemy.isStampede) {
            enemyVel.x = enemy.stampedeDirX * effectiveSpeed;
            enemyVel.y = enemy.stampedeDirY * effectiveSpeed;
        } else if (enemy.type == EnemyType.BOILER) {
            lockFacing = processBoiler(entity, enemy, enemyPos, enemyVel, effectiveSpeed, deltaTime);
        } else if (enemy.type == EnemyType.GUNNER) {
            lockFacing = processGunner(entity, enemy, enemyPos, enemyVel, effectiveSpeed, deltaTime);
        } else if (enemy.type == EnemyType.CHARGER) {
            lockFacing = processCharger(entity, enemy, enemyPos, enemyVel, effectiveSpeed, activeSlow, deltaTime);
            skipKnockback = enemy.isChargerDashing();
        } else {
            chasePlayer(enemy, enemyPos, enemyVel, effectiveSpeed);
        }

        // Update visual facing from chase/stampede intent before knockback is added.
        if (!ccLocked && !lockFacing
            && enemyVel.x * enemyVel.x + enemyVel.y * enemyVel.y > 1f) {
            enemyPos.rotation = MathUtils.atan2(enemyVel.y, enemyVel.x) * MathUtils.radiansToDegrees;
        }

        if (!skipKnockback && (enemy.knockbackVelX != 0f || enemy.knockbackVelY != 0f)) {
            enemyVel.x += enemy.knockbackVelX;
            enemyVel.y += enemy.knockbackVelY;
            float decay = (float) Math.exp(-KNOCKBACK_DAMPING * deltaTime);
            enemy.knockbackVelX *= decay;
            enemy.knockbackVelY *= decay;
            if (enemy.knockbackVelX * enemy.knockbackVelX + enemy.knockbackVelY * enemy.knockbackVelY < KNOCKBACK_STOP_SQ) {
                enemy.knockbackVelX = 0f;
                enemy.knockbackVelY = 0f;
            }
        }
    }

    private void chasePlayer(EnemyComponent enemy, TransformComponent enemyPos, VelocityComponent enemyVel,
                             float effectiveSpeed) {
        float dx = playerX - enemyPos.x;
        float dy = playerY - enemyPos.y;
        float distSq = dx * dx + dy * dy;

        if (enemy.leadFactor > 0f && distSq > 6400f && effectiveSpeed > 0f) {
            float dist = (float) Math.sqrt(distSq);
            float fade = MathUtils.clamp((dist - 80f) / 200f, 0f, 1f);
            float leadTime = Math.min(dist / effectiveSpeed, 0.8f) * enemy.leadFactor * fade;
            dx = (playerX + playerVelX * leadTime) - enemyPos.x;
            dy = (playerY + playerVelY * leadTime) - enemyPos.y;
            distSq = dx * dx + dy * dy;
        }

        if (distSq > 0.0001f) {
            float invDist = effectiveSpeed / (float) Math.sqrt(distSq);
            enemyVel.x = dx * invDist;
            enemyVel.y = dy * invDist;
        } else {
            enemyVel.x = 0f;
            enemyVel.y = 0f;
        }
    }

    private boolean processBoiler(Entity entity, EnemyComponent enemy, TransformComponent enemyPos,
                                  VelocityComponent enemyVel, float effectiveSpeed, float deltaTime) {
        EnemyBlueprint bp = entityFactory.getEnemyBlueprint(EnemyType.BOILER);
        float triggerRadius = bp != null && bp.fuseTriggerRadius > 0f ? bp.fuseTriggerRadius : 60f;
        float fuseDuration = bp != null && bp.fuseDuration > 0f ? bp.fuseDuration : 0.65f;

        if (enemy.behaviorState == EnemyBehaviorState.WINDUP) {
            enemyVel.x = 0f;
            enemyVel.y = 0f;
            enemy.stateTimer += deltaTime;
            if (enemy.stateTimer >= enemy.stateDuration && !enemy.detonationQueued) {
                enemy.detonationQueued = true;
                HealthComponent hp = Mappers.health.get(entity);
                float maxHp = hp != null ? hp.maxHp : (bp != null ? bp.maxHp : 20f);
                float blastRadius = bp != null ? bp.blastRadius : 95f;
                float enemyDmg = maxHp * (bp != null ? bp.blastEnemyHpMult : 1.8f);
                float playerDmg = (bp != null ? bp.blastPlayerDamage : 26f) * enemy.damageScale;
                entityFactory.effects().createDelayedBoilerBlast(enemyPos.x, enemyPos.y, 0f, blastRadius,
                    playerDmg, enemyDmg, 1, enemy.entityId, null);
                entity.add(getEngine().createComponent(PendingRemovalComponent.class));
            }
            return true;
        }

        float dx = playerX - enemyPos.x;
        float dy = playerY - enemyPos.y;
        float distSq = dx * dx + dy * dy;
        if (distSq <= triggerRadius * triggerRadius) {
            enemy.behaviorState = EnemyBehaviorState.WINDUP;
            enemy.stateTimer = 0f;
            enemy.stateDuration = fuseDuration;
            enemyVel.x = 0f;
            enemyVel.y = 0f;
            context.getAudio().playAt(SoundCue.ENEMY_BOILER_FUSE, enemyPos.x, enemyPos.y);
            return true;
        }
        chasePlayer(enemy, enemyPos, enemyVel, effectiveSpeed);
        return false;
    }

    private boolean processGunner(Entity entity, EnemyComponent enemy, TransformComponent enemyPos,
                                  VelocityComponent enemyVel, float effectiveSpeed, float deltaTime) {
        EnemyBlueprint bp = entityFactory.getEnemyBlueprint(EnemyType.GUNNER);
        float prefMin = bp != null && bp.preferredRangeMin > 0f ? bp.preferredRangeMin : 260f;
        float prefMax = bp != null && bp.preferredRangeMax > 0f ? bp.preferredRangeMax : 340f;
        float windup = bp != null && bp.windupDuration > 0f ? bp.windupDuration : 0.55f;
        float fireCd = bp != null && bp.fireCooldown > 0f ? bp.fireCooldown : 2.8f;
        float projSpeed = bp != null && bp.projectileSpeed > 0f ? bp.projectileSpeed : 320f;
        float projDmg = (bp != null && bp.projectileDamage > 0f ? bp.projectileDamage : 14f) * enemy.damageScale;
        float projRadius = bp != null && bp.projectileRadius > 0f ? bp.projectileRadius : 7f;
        float projRange = bp != null && bp.projectileRange > 0f ? bp.projectileRange : 520f;

        if (enemy.actionCooldown > 0f) {
            enemy.actionCooldown = Math.max(0f, enemy.actionCooldown - deltaTime);
        }

        if (enemy.behaviorState == EnemyBehaviorState.WINDUP) {
            enemyVel.x = 0f;
            enemyVel.y = 0f;
            enemy.stateTimer += deltaTime;
            if (enemy.stateTimer >= enemy.stateDuration) {
                float sx = enemyPos.x + enemy.aimDirX * 18f;
                float sy = enemyPos.y + enemy.aimDirY * 18f;
                entityFactory.projectiles().createEnemyProjectile(sx, sy, enemy.aimDirX, enemy.aimDirY,
                    projSpeed, projDmg, projRadius, projRange, EnemyType.GUNNER, entity);
                context.getAudio().playAt(SoundCue.ENEMY_GUNNER_FIRE, sx, sy);
                enemy.behaviorState = EnemyBehaviorState.CHASE;
                enemy.stateTimer = 0f;
                enemy.actionCooldown = fireCd;
            }
            return true;
        }

        float dx = playerX - enemyPos.x;
        float dy = playerY - enemyPos.y;
        float distSq = dx * dx + dy * dy;
        float dist = distSq > 0.0001f ? (float) Math.sqrt(distSq) : 0f;
        float dirX = dist > 0.001f ? dx / dist : 1f;
        float dirY = dist > 0.001f ? dy / dist : 0f;
        enemyPos.rotation = MathUtils.atan2(dirY, dirX) * MathUtils.radiansToDegrees;

        if (enemy.actionCooldown <= 0f && dist <= projRange * 0.92f) {
            enemy.aimDirX = dirX;
            enemy.aimDirY = dirY;
            enemy.behaviorState = EnemyBehaviorState.WINDUP;
            enemy.stateTimer = 0f;
            enemy.stateDuration = windup;
            enemyVel.x = 0f;
            enemyVel.y = 0f;
            return true;
        }

        if (dist > prefMax) {
            enemyVel.x = dirX * effectiveSpeed;
            enemyVel.y = dirY * effectiveSpeed;
        } else if (dist < prefMin * 0.72f) {
            enemyVel.x = -dirX * effectiveSpeed * 0.6f;
            enemyVel.y = -dirY * effectiveSpeed * 0.6f;
        } else {
            enemyVel.x = 0f;
            enemyVel.y = 0f;
        }
        return true;
    }

    private boolean processCharger(Entity entity, EnemyComponent enemy, TransformComponent enemyPos,
                                   VelocityComponent enemyVel, float effectiveSpeed, float activeSlow,
                                   float deltaTime) {
        EnemyBlueprint bp = entityFactory.getEnemyBlueprint(EnemyType.CHARGER);
        float trigMin = bp != null && bp.chargeTriggerMin > 0f ? bp.chargeTriggerMin : 120f;
        float trigMax = bp != null && bp.chargeTriggerMax > 0f ? bp.chargeTriggerMax : 320f;
        float windup = bp != null && bp.chargeWindup > 0f ? bp.chargeWindup : 0.65f;
        float chargeSpeed = bp != null && bp.chargeSpeed > 0f ? bp.chargeSpeed : 460f;
        float chargeDur = bp != null && bp.chargeDuration > 0f ? bp.chargeDuration : 0.55f;
        float recovery = bp != null && bp.chargeRecovery > 0f ? bp.chargeRecovery : 0.90f;
        float chargeCd = bp != null && bp.chargeCooldown > 0f ? bp.chargeCooldown : 2.5f;

        if (enemy.actionCooldown > 0f) {
            enemy.actionCooldown = Math.max(0f, enemy.actionCooldown - deltaTime);
        }

        switch (enemy.behaviorState) {
            case WINDUP -> {
                enemyVel.x = 0f;
                enemyVel.y = 0f;
                enemy.stateTimer += deltaTime;
                if (enemy.stateTimer >= enemy.stateDuration) {
                    enemy.behaviorState = EnemyBehaviorState.ACTION;
                    enemy.stateTimer = 0f;
                    enemy.stateDuration = chargeDur;
                    enemy.knockbackVelX = 0f;
                    enemy.knockbackVelY = 0f;
                    ContactDamageComponent contact = Mappers.contactDamage.get(entity);
                    if (contact != null) contact.damage = enemy.dashContactDamage;
                }
                return true;
            }
            case ACTION -> {
                float slowMult = Math.max(0.70f, 1f - activeSlow * 0.30f);
                enemyVel.x = enemy.aimDirX * chargeSpeed * slowMult;
                enemyVel.y = enemy.aimDirY * chargeSpeed * slowMult;
                enemy.stateTimer += deltaTime;
                if (enemy.stateTimer >= enemy.stateDuration) {
                    enemy.behaviorState = EnemyBehaviorState.RECOVERY;
                    enemy.stateTimer = 0f;
                    enemy.stateDuration = recovery;
                    ContactDamageComponent contact = Mappers.contactDamage.get(entity);
                    if (contact != null) contact.damage = enemy.baseContactDamage;
                }
                return true;
            }
            case RECOVERY -> {
                enemyVel.x = 0f;
                enemyVel.y = 0f;
                enemy.stateTimer += deltaTime;
                if (enemy.stateTimer >= enemy.stateDuration) {
                    enemy.behaviorState = EnemyBehaviorState.CHASE;
                    enemy.stateTimer = 0f;
                    enemy.actionCooldown = chargeCd;
                }
                return true;
            }
            default -> {
                float dx = playerX - enemyPos.x;
                float dy = playerY - enemyPos.y;
                float distSq = dx * dx + dy * dy;
                if (enemy.actionCooldown <= 0f
                    && distSq >= trigMin * trigMin && distSq <= trigMax * trigMax) {
                    float dist = (float) Math.sqrt(distSq);
                    enemy.aimDirX = dx / dist;
                    enemy.aimDirY = dy / dist;
                    enemyPos.rotation = MathUtils.atan2(enemy.aimDirY, enemy.aimDirX) * MathUtils.radiansToDegrees;
                    enemy.behaviorState = EnemyBehaviorState.WINDUP;
                    enemy.stateTimer = 0f;
                    enemy.stateDuration = windup;
                    enemyVel.x = 0f;
                    enemyVel.y = 0f;
                    context.getAudio().playAt(SoundCue.ENEMY_CHARGER_WINDUP, enemyPos.x, enemyPos.y);
                    return true;
                }
                chasePlayer(enemy, enemyPos, enemyVel, effectiveSpeed);
                return false;
            }
        }
    }
}
