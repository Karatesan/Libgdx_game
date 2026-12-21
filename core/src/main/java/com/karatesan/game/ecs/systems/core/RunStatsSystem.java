package com.karatesan.game.ecs.systems.core;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.LastStandComponent;
import com.karatesan.game.ecs.components.perks.PainEngineComponent;
import com.karatesan.game.ecs.components.perks.RampageComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Aggregates resolved hit events and per-tick player/perk uptime metrics into {@link RunStatsComponent}.
 * Registered right after {@code CombatResolutionSystem} and before {@code ProjectileAfterHitSystem}.
 */
public class RunStatsSystem extends IteratingSystem implements PausableSystem {

    private final GameContext context;

    public RunStatsSystem(GameContext context) {
        super(Family.all(HitEventComponent.class, ResolvedHitComponent.class).get());
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        super.update(deltaTime);

        RunStatsComponent stats = context.getRunStats();
        Entity player = context.getPlayer();
        if (stats == null || player == null) {
            return;
        }

        stats.advanceDpsWindow(deltaTime);

        HealthComponent health = Mappers.health.get(player);
        if (health != null && health.maxHp > 0f) {
            float ratio = Math.max(0f, health.currentHp / health.maxHp);
            stats.hpRatioSum += ratio * deltaTime;
            stats.hpRatioTime += deltaTime;
            if (health.currentHp > 0f && ratio < stats.minHpRatio) {
                stats.minHpRatio = ratio;
            }
            if (ratio < 0.30f) {
                stats.timeBelow30PctHp += deltaTime;
            }
        }

        LastStandComponent lastStand = Mappers.lastStand.get(player);
        if (lastStand != null) {
            stats.lastStandOwnedTime += deltaTime;
            if (lastStand.isActive) {
                stats.lastStandActiveTime += deltaTime;
            }
        }

        RampageComponent rampage = Mappers.rampage.get(player);
        if (rampage != null) {
            stats.rampageOwnedTime += deltaTime;
            stats.rampageStackTimeSum += rampage.currentStacks * deltaTime;
            if (rampage.maxStacks > 0 && rampage.currentStacks >= rampage.maxStacks) {
                stats.rampageMaxStackTime += deltaTime;
            }
        }

        PainEngineComponent painEngine = Mappers.painEngine.get(player);
        if (painEngine != null) {
            stats.painEngineOwnedTime += deltaTime;
            stats.painEngineStackTimeSum += painEngine.storedCharge * deltaTime;
        }

        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        if (siege != null) {
            stats.siegeOwnedTime += deltaTime;
            if (siege.deployed) {
                stats.siegeDeployedTime += deltaTime;
            }
        }
    }

    @Override
    protected void processEntity(Entity eventEntity, float deltaTime) {
        RunStatsComponent stats = context.getRunStats();
        Entity player = context.getPlayer();
        if (stats == null || player == null) {
            return;
        }

        HitEventComponent hit = Mappers.hitEvent.get(eventEntity);
        if (hit.outcome == HitOutcome.PENDING || hit.outcome == HitOutcome.INVALID) {
            return;
        }

        if (hit.target == player) {
            switch (hit.outcome) {
                case DODGED -> {
                    stats.hitsDodged++;
                    stats.damageDodged += hit.rawDamage;
                }
                case BLOCKED -> {
                    stats.hitsBlocked++;
                    stats.damageBlocked += hit.rawDamage;
                }
                case DAMAGED, KILLED -> {
                    if (hit.finalDamage > 0f) {
                        stats.hitsTaken++;
                        stats.damageTaken += hit.finalDamage;
                        stats.damageMitigatedByArmor += Math.max(0f, hit.damageBeforeArmor - hit.finalDamage);
                        if (hit.outcome == HitOutcome.KILLED) {
                            stats.lastFatalSource = resolveKillerType(hit);
                        }
                    }
                }
                default -> {}
            }
            return;
        }

        if (hit.attacker != player) {
            return;
        }
        if (hit.outcome != HitOutcome.DAMAGED && hit.outcome != HitOutcome.KILLED) {
            return;
        }
        if (hit.finalDamage <= 0f) {
            return;
        }

        float dmg = hit.finalDamage;
        stats.totalHitsDealt++;
        stats.totalDamage += dmg;
        stats.recordDamageForDps(dmg);

        if (hit.procDepth > stats.maxProcDepth) {
            stats.maxProcDepth = hit.procDepth;
        }
        if (dmg > stats.biggestHit) {
            stats.biggestHit = dmg;
            stats.biggestHitWasCrit = hit.crit;
        }
        if (hit.crit) {
            stats.critHits++;
            stats.critBonusDamage += Math.max(0f, hit.damageBeforeArmor - hit.rawDamage);
        }

        if (hit.outcome == HitOutcome.KILLED) {
            stats.overkillDamage += Math.max(0f, dmg - Math.max(0f, hit.hpBeforeHit));
            recordKillByEnemyType(stats, hit.target);
        }

        BulletComponent bullet = (hit.sourceType == HitSourceType.PROJECTILE && hit.source != null)
            ? Mappers.bullet.get(hit.source) : null;
        if (bullet != null && !bullet.hasLandedHit
            && (bullet.origin == ProjectileOrigin.PRIMARY || bullet.origin == ProjectileOrigin.OVERCHARGE)) {
            bullet.hasLandedHit = true;
            stats.primaryBulletsHit++;
        }

        if (hit.sourceType == HitSourceType.EXPLOSION) {
            if (hit.procDepth >= 2) {
                stats.chainExplosionDamage += dmg;
            } else {
                stats.explosionDamage += dmg;
            }
        } else if (hit.sourceType == HitSourceType.TRAIL) {
            stats.trailDamage += dmg;
        } else if (hit.sourceType == HitSourceType.VITAL_BURST) {
            stats.vitalBurstDamage += dmg;
        } else if (hit.sourceType == HitSourceType.SHOCKWAVE) {
            stats.shockwaveDamage += dmg;
        } else if (hit.sourceType == HitSourceType.SHATTER) {
            stats.cryoShatterDamage += dmg;
        } else if (hit.sourceType == HitSourceType.LIGHTNING) {
            stats.chainLightningDamage += dmg;
        } else if (hit.sourceType == HitSourceType.CHAOS_IMPLOSION) {
            stats.chaosAnomalyDamage += dmg;
        } else if (hit.sourceType == HitSourceType.OMEGA_LANCE || hit.sourceType == HitSourceType.OMEGA_REACTOR) {
            stats.omegaProtocolDamage += dmg;
        } else if (hit.sourceType == HitSourceType.SIEGE) {
            stats.siegeDamage += dmg;
        } else if (hit.sourceType == HitSourceType.BULLDOZE) {
            stats.bulldozeDamage += dmg;
        } else if (hit.sourceType == HitSourceType.PROJECTILE) {
            ProjectileOrigin origin = (bullet != null && bullet.origin != null)
                ? bullet.origin : ProjectileOrigin.PRIMARY;
            switch (origin) {
                case DEATH_BLOSSOM -> stats.deathBlossomDamage += dmg;
                case SOUL_HARVEST -> stats.soulHarvestDamage += dmg;
                case SHRAPNEL -> stats.shrapnelDamage += dmg;
                case OVERCHARGE -> stats.overchargeDamage += dmg;
                case BONUS_SHOT -> stats.bonusShotDamage += dmg;
                case CHAOS_CLONE -> stats.chaosAnomalyDamage += dmg;
                case OMEGA_PRISM -> stats.omegaProtocolDamage += dmg;
                case PRIMARY -> {
                    if (hit.fromRicochet) {
                        stats.ricochetDamage += dmg;
                    } else if (hit.fromPierce) {
                        stats.pierceDamage += dmg;
                    } else {
                        stats.baseProjectileDamage += dmg;
                    }
                }
            }
        } else {
            stats.otherDamage += dmg;
        }
    }

    private void recordKillByEnemyType(RunStatsComponent stats, Entity target) {
        if (target == null) return;
        EnemyComponent enemy = Mappers.enemy.get(target);
        if (enemy == null) return;
        if (enemy.isStampede) {
            stats.killsStampede++;
            return;
        }
        switch (enemy.type) {
            case STANDARD -> stats.killsStandard++;
            case SWARMER -> stats.killsSwarmer++;
            case TANK -> stats.killsTank++;
            case BOILER -> stats.killsBoiler++;
            case GUNNER -> stats.killsGunner++;
            case CHARGER -> stats.killsCharger++;
        }
    }

    private String resolveKillerType(HitEventComponent hit) {
        if (hit.sourceType == HitSourceType.ENEMY_PROJECTILE) {
            return "GUNNER";
        }
        if (hit.sourceType == HitSourceType.ENEMY_EXPLOSION) {
            return "BOILER";
        }
        EnemyComponent enemy = hit.attacker != null ? Mappers.enemy.get(hit.attacker) : null;
        if (enemy == null && hit.source != null) {
            enemy = Mappers.enemy.get(hit.source);
        }
        if (enemy != null) {
            return enemy.isStampede ? "STAMPEDE" : enemy.type.name();
        }
        return hit.sourceType != null ? hit.sourceType.name() : "UNKNOWN";
    }
}
