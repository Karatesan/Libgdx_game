package com.karatesan.game.ecs.systems.movement;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DelayedBoilerBlastComponent;
import com.karatesan.game.ecs.components.combat.projectile.EnemyProjectileComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.economy.PullableComponent;
import com.karatesan.game.ecs.components.economy.XpComponent;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.components.weapon.WeaponStateComponent;
import com.karatesan.game.ecs.factory.EnemyType;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Headless/test replacement for {@link PlayerInputSystem}.
 * Drives the player via {@link InputComponent} using inverse-square enemy repulsion,
 * stampede sidestepping, tangential kiting, danger-gated XP attraction,
 * cluster-aware target selection, and lead aiming.
 * Zero per-frame heap allocations.
 */
public class BotInputSystem extends EntitySystem implements PausableSystem {

    public static final float DEFAULT_ENEMY_REPULSION_RADIUS = 160f;
    public static final float DEFAULT_ENEMY_REPULSION_WEIGHT = 12000f;
    public static final float DEFAULT_TANGENT_WEIGHT = 0.45f;
    public static final float DEFAULT_XP_ATTRACT_RADIUS = 350f;
    public static final float DEFAULT_XP_ATTRACT_WEIGHT = 0.65f;
    public static final float DEFAULT_XP_DANGER_RADIUS = 160f;

    private static final float MIN_DIST_SQ = 25f;
    private static final float SHOOT_RANGE_MARGIN = 15f;
    private static final float CLUSTER_RADIUS_SQ = 95f * 95f;
    private static final float EMERGENCY_DIST_SQ = 130f * 130f;
    private static final float SIEGE_HOLD_DIST_SQ = 115f * 115f;
    private static final float MAX_LEAD_SECONDS = 0.65f;
    private static final int MAX_CLUSTER_SAMPLES = 48;

    private final GameContext context;
    private final float enemyRepulsionRadius;
    private final float enemyRepulsionWeight;
    private final float tangentWeight;
    private final float xpAttractRadiusSq;
    private final float xpAttractWeight;
    private final float xpDangerRadius;

    private final float[] candX = new float[MAX_CLUSTER_SAMPLES];
    private final float[] candY = new float[MAX_CLUSTER_SAMPLES];
    private final float[] candVx = new float[MAX_CLUSTER_SAMPLES];
    private final float[] candVy = new float[MAX_CLUSTER_SAMPLES];
    private final float[] candDistSq = new float[MAX_CLUSTER_SAMPLES];

    private ImmutableArray<Entity> enemies;
    private ImmutableArray<Entity> xpOrbs;
    private ImmutableArray<Entity> enemyProjectiles;
    private ImmutableArray<Entity> delayedBlasts;

    private boolean botCoolingGatling = false;
    private boolean botReloadingShotgun = false;

    public BotInputSystem(GameContext context) {
        this(context, DEFAULT_ENEMY_REPULSION_RADIUS, DEFAULT_ENEMY_REPULSION_WEIGHT,
            DEFAULT_TANGENT_WEIGHT, DEFAULT_XP_ATTRACT_RADIUS, DEFAULT_XP_ATTRACT_WEIGHT, DEFAULT_XP_DANGER_RADIUS);
    }

    public BotInputSystem(GameContext context, float enemyRepulsionRadius, float enemyRepulsionWeight,
                          float tangentWeight, float xpAttractRadius, float xpAttractWeight, float xpDangerRadius) {
        this.context = context;
        this.enemyRepulsionRadius = enemyRepulsionRadius;
        this.enemyRepulsionWeight = enemyRepulsionWeight;
        this.tangentWeight = tangentWeight;
        this.xpAttractRadiusSq = xpAttractRadius * xpAttractRadius;
        this.xpAttractWeight = xpAttractWeight;
        this.xpDangerRadius = xpDangerRadius;
    }

    @Override
    public void addedToEngine(Engine engine) {
        enemies = engine.getEntitiesFor(
            Family.all(EnemyComponent.class, TransformComponent.class)
                .exclude(PendingRemovalComponent.class)
                .get());
        xpOrbs = engine.getEntitiesFor(
            Family.all(XpComponent.class, TransformComponent.class)
                .exclude(PendingRemovalComponent.class)
                .get());
        enemyProjectiles = engine.getEntitiesFor(
            Family.all(EnemyProjectileComponent.class, TransformComponent.class, VelocityComponent.class)
                .exclude(PendingRemovalComponent.class)
                .get());
        delayedBlasts = engine.getEntitiesFor(
            Family.all(DelayedBoilerBlastComponent.class, TransformComponent.class)
                .exclude(PendingRemovalComponent.class)
                .get());
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        TransformComponent playerTransform = Mappers.transform.get(player);
        InputComponent input = Mappers.input.get(player);
        if (playerTransform == null || input == null) return;

        float px = playerTransform.x;
        float py = playerTransform.y;

        WeaponComponent weapon = Mappers.weapon.get(player);
        ProjectileTemplateComponent tmpl = Mappers.template.get(player);
        float dynRepulsionRadius = enemyRepulsionRadius;
        if (weapon != null && weapon.range > 0f) {
            float rangeCap = Math.max(200f, weapon.range * 0.72f);
            float spreadFactor = weapon.spreadAngle > 15f
                ? Math.max(0.55f, 1f - (weapon.spreadAngle - 15f) / 80f)
                : 1f;
            dynRepulsionRadius = Math.min(enemyRepulsionRadius, Math.max(200f, rangeCap * spreadFactor));
        }
        if (tmpl != null && tmpl.armingDistance > 0f) {
            dynRepulsionRadius = Math.max(dynRepulsionRadius, tmpl.armingDistance + 30f);
        }
        float dynRepulsionRadiusSq = dynRepulsionRadius * dynRepulsionRadius;
        float dynXpDangerRadius = Math.max(120f, Math.min(xpDangerRadius, dynRepulsionRadius * 0.55f));
        float dynXpDangerRadiusSq = dynXpDangerRadius * dynXpDangerRadius;

        boolean prefersCluster = ((weapon != null && weapon.spreadAngle >= 15f)
            || (tmpl != null && (tmpl.pierceCount > 0 || tmpl.explosionChance > 0f)))
            && enemies.size() >= 3;
        float maxAimRange = (weapon != null && weapon.range > 0f) ? weapon.range + SHOOT_RANGE_MARGIN : 500f;
        float maxAimRangeSq = maxAimRange * maxAimRange;

        // 1. Enemy repulsion (1 / distSq) + stampede pack centroid + nearest enemy + in-range cluster samples
        float repelX = 0f;
        float repelY = 0f;
        float stampedeWeightSum = 0f;
        float stampedeCenterDx = 0f;
        float stampedeCenterDy = 0f;
        float stampedeDirXSum = 0f;
        float stampedeDirYSum = 0f;
        float stampedeAwayX = 0f;
        float stampedeAwayY = 0f;

        float nearestEnemyDistSq = Float.MAX_VALUE;
        float nearestEnemyX = px;
        float nearestEnemyY = py;
        Entity nearestEnemy = null;

        int candCount = 0;
        int farthestCandIdx = -1;
        float farthestCandDistSq = -1f;

        for (int i = 0, n = enemies.size(); i < n; i++) {
            Entity enemy = enemies.get(i);
            TransformComponent et = Mappers.transform.get(enemy);
            float dx = px - et.x;
            float dy = py - et.y;
            float distSq = dx * dx + dy * dy;

            if (distSq < nearestEnemyDistSq) {
                nearestEnemyDistSq = distSq;
                nearestEnemyX = et.x;
                nearestEnemyY = et.y;
                nearestEnemy = enemy;
            }

            if (prefersCluster && distSq <= maxAimRangeSq) {
                if (candCount < MAX_CLUSTER_SAMPLES) {
                    VelocityComponent ev = Mappers.velocity.get(enemy);
                    candX[candCount] = et.x;
                    candY[candCount] = et.y;
                    candVx[candCount] = ev != null ? ev.x : 0f;
                    candVy[candCount] = ev != null ? ev.y : 0f;
                    candDistSq[candCount] = distSq;
                    if (distSq > farthestCandDistSq) {
                        farthestCandDistSq = distSq;
                        farthestCandIdx = candCount;
                    }
                    candCount++;
                } else if (distSq < farthestCandDistSq) {
                    VelocityComponent ev = Mappers.velocity.get(enemy);
                    candX[farthestCandIdx] = et.x;
                    candY[farthestCandIdx] = et.y;
                    candVx[farthestCandIdx] = ev != null ? ev.x : 0f;
                    candVy[farthestCandIdx] = ev != null ? ev.y : 0f;
                    candDistSq[farthestCandIdx] = distSq;
                    farthestCandDistSq = -1f;
                    for (int c = 0; c < MAX_CLUSTER_SAMPLES; c++) {
                        if (candDistSq[c] > farthestCandDistSq) {
                            farthestCandDistSq = candDistSq[c];
                            farthestCandIdx = c;
                        }
                    }
                }
            }

            if (distSq < dynRepulsionRadiusSq) {
                float safeDistSq = Math.max(distSq, MIN_DIST_SQ);
                float invDist = 1f / (float) Math.sqrt(safeDistSq);
                float weight = enemyRepulsionWeight / safeDistSq;
                EnemyComponent ec = Mappers.enemy.get(enemy);

                if (ec != null && ec.isStampede) {
                    float along = dx * ec.stampedeDirX + dy * ec.stampedeDirY;
                    if (along > -30f) {
                        stampedeWeightSum += weight;
                        stampedeCenterDx += dx * weight;
                        stampedeCenterDy += dy * weight;
                        stampedeDirXSum += ec.stampedeDirX * weight;
                        stampedeDirYSum += ec.stampedeDirY * weight;
                        stampedeAwayX += (dx * invDist) * 0.35f * weight;
                        stampedeAwayY += (dy * invDist) * 0.35f * weight;
                    } else {
                        repelX += (dx * invDist) * 0.35f * weight;
                        repelY += (dy * invDist) * 0.35f * weight;
                    }
                } else {
                    float threatMult = 1.0f;
                    if (ec != null) {
                        threatMult = switch (ec.type) {
                            case SWARMER -> 1.25f;
                            case TANK -> 0.8f;
                            case BOILER -> 1.35f;
                            case GUNNER -> 0.90f;
                            case CHARGER -> 1.15f;
                            case STANDARD -> 1.0f;
                        };
                    }
                    repelX += (dx * invDist) * weight * threatMult;
                    repelY += (dy * invDist) * weight * threatMult;
                }
            }

            // Extra tactical threat avoidance for Boilers fusing and Chargers telegraphing/dashing
            EnemyComponent ecThreat = Mappers.enemy.get(enemy);
            if (ecThreat != null) {
                if (ecThreat.type == EnemyType.BOILER && ecThreat.isTelegraphing()) {
                    float safeR = 130f;
                    if (distSq < safeR * safeR) {
                        float dist = (float) Math.sqrt(Math.max(distSq, MIN_DIST_SQ));
                        float f = (1f - dist / safeR) * 3.8f;
                        repelX += (dx / dist) * f;
                        repelY += (dy / dist) * f;
                    }
                } else if (ecThreat.type == EnemyType.CHARGER
                    && (ecThreat.isTelegraphing() || ecThreat.isChargerDashing())) {
                    float toPx = px - et.x;
                    float toPy = py - et.y;
                    float along = toPx * ecThreat.aimDirX + toPy * ecThreat.aimDirY;
                    if (along > -20f && along < 265f) {
                        float perpX = -ecThreat.aimDirY;
                        float perpY = ecThreat.aimDirX;
                        float lat = toPx * perpX + toPy * perpY;
                        float absLat = Math.abs(lat);
                        if (absLat < 58f) {
                            float side = lat >= 0f ? 1f : -1f;
                            float f = (1f - absLat / 58f) * 4.5f;
                            repelX += perpX * side * f;
                            repelY += perpY * side * f;
                        }
                    }
                }
            }
        }

        // Dodge incoming Gunner slag orbs
        if (enemyProjectiles != null && enemyProjectiles.size() > 0) {
            HitboxComponent pBox = Mappers.hitbox.get(player);
            float pRad = pBox != null ? pBox.radius : 12f;
            for (int i = 0, n = enemyProjectiles.size(); i < n; i++) {
                Entity proj = enemyProjectiles.get(i);
                TransformComponent pt = Mappers.transform.get(proj);
                VelocityComponent pv = Mappers.velocity.get(proj);
                HitboxComponent pb = Mappers.hitbox.get(proj);
                float spdSq = pv.x * pv.x + pv.y * pv.y;
                if (spdSq < 1f) continue;
                float spd = (float) Math.sqrt(spdSq);
                float vx = pv.x / spd;
                float vy = pv.y / spd;
                float toPx = px - pt.x;
                float toPy = py - pt.y;
                float along = toPx * vx + toPy * vy;
                float lookAhead = spd * 0.65f;
                if (along < -10f || along > lookAhead) continue;
                float perpX = -vy;
                float perpY = vx;
                float lat = toPx * perpX + toPy * perpY;
                float dangerW = pRad + (pb != null ? pb.radius : 7f) + 28f;
                float absLat = Math.abs(lat);
                if (absLat < dangerW) {
                    float side = lat >= 0f ? 1f : -1f;
                    float f = (1f - absLat / dangerW) * 4.2f;
                    repelX += perpX * side * f;
                    repelY += perpY * side * f;
                }
            }
        }

        // Flee pending domino-chain Boiler blast rings
        if (delayedBlasts != null && delayedBlasts.size() > 0) {
            for (int i = 0, n = delayedBlasts.size(); i < n; i++) {
                Entity b = delayedBlasts.get(i);
                DelayedBoilerBlastComponent db = Mappers.delayedBoilerBlast.get(b);
                TransformComponent bt = Mappers.transform.get(b);
                float safeR = db.blastRadius + 35f;
                float dx = px - bt.x;
                float dy = py - bt.y;
                float dSq = dx * dx + dy * dy;
                if (dSq < safeR * safeR) {
                    float d = (float) Math.sqrt(Math.max(dSq, MIN_DIST_SQ));
                    float f = (1f - d / safeR) * 4.2f;
                    repelX += (dx / d) * f;
                    repelY += (dy / d) * f;
                }
            }
        }

        if (stampedeWeightSum > 0f) {
            float dirLenSq = stampedeDirXSum * stampedeDirXSum + stampedeDirYSum * stampedeDirYSum;
            if (dirLenSq > 1e-6f) {
                float invDirLen = 1f / (float) Math.sqrt(dirLenSq);
                float sDirX = stampedeDirXSum * invDirLen;
                float sDirY = stampedeDirYSum * invDirLen;
                float perpX = -sDirY;
                float perpY = sDirX;
                float side = (stampedeCenterDx * perpX + stampedeCenterDy * perpY) >= 0f ? 1f : -1f;
                repelX += perpX * side * 1.6f * stampedeWeightSum + stampedeAwayX;
                repelY += perpY * side * 1.6f * stampedeWeightSum + stampedeAwayY;
            } else {
                repelX += stampedeAwayX;
                repelY += stampedeAwayY;
            }
        }

        boolean hasEnemy = nearestEnemy != null;

        // 2. Light tangential vector perpendicular to nearest enemy (orbit/kite the horde)
        float tangentX = 0f;
        float tangentY = 0f;
        float awayNearestX = 0f;
        float awayNearestY = 0f;
        boolean enemyInRepulsionRange = hasEnemy && nearestEnemyDistSq < dynRepulsionRadiusSq;
        if (enemyInRepulsionRange) {
            float safeDistSq = Math.max(nearestEnemyDistSq, MIN_DIST_SQ);
            float invDist = 1f / (float) Math.sqrt(safeDistSq);
            awayNearestX = (px - nearestEnemyX) * invDist;
            awayNearestY = (py - nearestEnemyY) * invDist;
            tangentX = -awayNearestY * tangentWeight;
            tangentY = awayNearestX * tangentWeight;
        }

        // 3. Weak attraction toward nearest unmagnetized XP crystal, suppressed when in danger
        float xpAttractX = 0f;
        float xpAttractY = 0f;
        boolean inImmediateDanger = hasEnemy && nearestEnemyDistSq < dynXpDangerRadiusSq;
        if (!inImmediateDanger) {
            float nearestXpDistSq = xpAttractRadiusSq;
            float nearestXpDx = 0f;
            float nearestXpDy = 0f;
            boolean hasXp = false;

            for (int i = 0, n = xpOrbs.size(); i < n; i++) {
                Entity orb = xpOrbs.get(i);
                PullableComponent pull = Mappers.pullable.get(orb);
                if (pull != null && pull.attracted) continue;

                TransformComponent xt = Mappers.transform.get(orb);
                float dx = xt.x - px;
                float dy = xt.y - py;
                float distSq = dx * dx + dy * dy;
                if (distSq < nearestXpDistSq) {
                    nearestXpDistSq = distSq;
                    nearestXpDx = dx;
                    nearestXpDy = dy;
                    hasXp = true;
                }
            }

            if (hasXp && nearestXpDistSq > 1f) {
                float invDist = 1f / (float) Math.sqrt(nearestXpDistSq);
                float xpDirX = nearestXpDx * invDist;
                float xpDirY = nearestXpDy * invDist;
                // Do not chase XP directly toward a nearby enemy
                boolean leadsIntoEnemy = enemyInRepulsionRange
                    && (xpDirX * awayNearestX + xpDirY * awayNearestY) < -0.25f;
                if (!leadsIntoEnemy) {
                    xpAttractX = xpDirX * xpAttractWeight;
                    xpAttractY = xpDirY * xpAttractWeight;
                }
            }
        }

        // 3b. Siege Protocol: hold position to deploy cannon & mines when no enemy is in emergency range
        PerkInventoryComponent inv = Mappers.perks.get(player);
        boolean hasSiege = inv != null && inv.acquiredPerks.containsKey("siege_protocol");
        boolean holdForSiege = hasSiege && hasEnemy
            && nearestEnemyDistSq > SIEGE_HOLD_DIST_SQ
            && stampedeWeightSum == 0f;

        // 4. Combine and normalize movement vector
        if (holdForSiege) {
            input.moveX = 0f;
            input.moveY = 0f;
        } else {
            float moveX = repelX + tangentX + xpAttractX;
            float moveY = repelY + tangentY + xpAttractY;
            float moveLenSq = moveX * moveX + moveY * moveY;
            if (moveLenSq > 0.0001f) {
                float invLen = 1f / (float) Math.sqrt(moveLenSq);
                input.moveX = moveX * invLen;
                input.moveY = moveY * invLen;
            } else {
                input.moveX = 0f;
                input.moveY = 0f;
            }
        }

        // 5. Cluster-aware target selection + lead aiming within weapon range
        if (hasEnemy) {
            float targetX = nearestEnemyX;
            float targetY = nearestEnemyY;
            float targetDistSq = nearestEnemyDistSq;
            VelocityComponent nearestVel = Mappers.velocity.get(nearestEnemy);
            float targetVx = nearestVel != null ? nearestVel.x : 0f;
            float targetVy = nearestVel != null ? nearestVel.y : 0f;

            if (prefersCluster && nearestEnemyDistSq > EMERGENCY_DIST_SQ && candCount >= 2) {
                int bestIdx = -1;
                float bestScore = -1f;
                for (int a = 0; a < candCount; a++) {
                    int neighbors = 0;
                    float ax = candX[a];
                    float ay = candY[a];
                    for (int b = 0; b < candCount; b++) {
                        if (a == b) continue;
                        float ndx = ax - candX[b];
                        float ndy = ay - candY[b];
                        if (ndx * ndx + ndy * ndy <= CLUSTER_RADIUS_SQ) {
                            neighbors++;
                        }
                    }
                    if (neighbors == 0) {
                        continue;
                    }
                    float score = (1f + neighbors) / (1f + (float) Math.sqrt(candDistSq[a]) / 300f);
                    if (score > bestScore) {
                        bestScore = score;
                        bestIdx = a;
                    }
                }
                if (bestIdx >= 0) {
                    targetX = candX[bestIdx];
                    targetY = candY[bestIdx];
                    targetVx = candVx[bestIdx];
                    targetVy = candVy[bestIdx];
                    targetDistSq = candDistSq[bestIdx];
                }
            }

            float aimX = targetX;
            float aimY = targetY;
            if (weapon != null && weapon.projectileSpeed > 10f && (targetVx != 0f || targetVy != 0f)) {
                float dist = (float) Math.sqrt(targetDistSq);
                float t = Math.min(dist / weapon.projectileSpeed, MAX_LEAD_SECONDS);
                float px1 = targetX + targetVx * t;
                float py1 = targetY + targetVy * t;
                float predDist = (float) Math.sqrt((px1 - px) * (px1 - px) + (py1 - py) * (py1 - py));
                t = Math.min(predDist / weapon.projectileSpeed, MAX_LEAD_SECONDS);
                aimX = targetX + targetVx * t;
                aimY = targetY + targetVy * t;
            }

            input.aimX = aimX;
            input.aimY = aimY;
            if (weapon != null && weapon.range > 0f) {
                float effectiveRange = weapon.range + SHOOT_RANGE_MARGIN;
                float effectiveRangeSq = effectiveRange * effectiveRange;
                float aimDx = aimX - px;
                float aimDy = aimY - py;
                float aimDistSq = aimDx * aimDx + aimDy * aimDy;
                input.shooting = aimDistSq <= effectiveRangeSq;
            } else {
                input.shooting = true;
            }

            WeaponStateComponent ws = Mappers.weaponState.get(player);
            if (ws != null && weapon != null) {
                if (weapon.chargeEnabled && input.shooting) {
                    boolean emergency = nearestEnemyDistSq <= EMERGENCY_DIST_SQ;
                    float targetCharge = emergency ? 0.35f : 1.0f;
                    if (ws.isCharging && ws.chargeProgress >= targetCharge) {
                        input.shooting = false;
                    }
                }
                if (weapon.heatEnabled) {
                    if (ws.overheated || ws.barrelHeat >= 0.93f) {
                        botCoolingGatling = true;
                    } else if (botCoolingGatling && !ws.overheated && ws.barrelHeat <= 0.70f) {
                        botCoolingGatling = false;
                    }
                    if (botCoolingGatling) {
                        input.shooting = false;
                    }
                } else {
                    botCoolingGatling = false;
                }
                if (weapon.maxAmmo > 0) {
                    int minReady = nearestEnemyDistSq <= EMERGENCY_DIST_SQ ? 1 : 3;
                    if (ws.ammoInitialized && ws.currentAmmo == 0) {
                        botReloadingShotgun = true;
                    } else if (botReloadingShotgun && ws.currentAmmo >= minReady) {
                        botReloadingShotgun = false;
                    }
                    if (botReloadingShotgun) {
                        input.shooting = false;
                    }
                } else {
                    botReloadingShotgun = false;
                }
            }
        } else {
            input.shooting = false;
        }
    }
}
