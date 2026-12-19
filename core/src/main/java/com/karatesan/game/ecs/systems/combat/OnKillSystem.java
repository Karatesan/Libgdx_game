package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileOrigin;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.perks.AssassinsMarkComponent;
import com.karatesan.game.ecs.components.perks.ChainReactionComponent;
import com.karatesan.game.ecs.components.perks.ChaosTheoryComponent;
import com.karatesan.game.ecs.components.perks.CryoShatterComponent;
import com.karatesan.game.ecs.components.perks.LifeStealComponent;
import com.karatesan.game.ecs.components.perks.RampageComponent;
import com.karatesan.game.ecs.components.perks.ReactiveArmorComponent;
import com.karatesan.game.ecs.components.perks.SoulHarvestComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.RadialPulseHelper;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.systems.perks.AssassinsMarkSystem;
import com.karatesan.game.ecs.systems.perks.RampageSystem;

/**
 * Post kill attacker effects - what happens to a killer
 */
public class OnKillSystem extends IteratingSystem {
//TODO try to merge with onDeathSystem - but after dot system is ceated to check if it ll have attacker set in hiteventcomponent
    private static final int MAX_CHAIN_PROC_DEPTH = 12;
    private static final int MAX_SOUL_HARVEST_DEPTH = 12;
    private static final float SOUL_DART_MIN_HOMING_RANGE = 360f;
    private static final float SOUL_DART_TURN_RATE_DEG = 840f;
    private static final float SOUL_DART_SPEED = 440f;
    private static final float SOUL_DART_MIN_RANGE = 650f;
    private static final Color SOUL_DART_COLOR = new Color(0.92f, 0.45f, 1f, 1f);
    private static final Color VITAL_BURST_COLOR = new Color(1f, 0.18f, 0.28f, 0.95f);
    private static final Color CRYO_SHATTER_COLOR = new Color(0.50f, 0.92f, 1f, 0.95f);
    private static final Color QUANTUM_IMPLOSION_COLOR = new Color(0.85f, 0.25f, 1f, 0.95f);

    private final EntityFactory factory;
    private final GameContext context;
    private final EnemySpatialGrid enemyGrid;
    private final IntArray burstCandidates = new IntArray(32);
    private float elapsedTime = 0f;

    public OnKillSystem(EntityFactory factory, GameContext context, EnemySpatialGrid enemyGrid) {
        super(Family.all(HitEventComponent.class, ResolvedHitComponent.class).get());
        this.factory = factory;
        this.context = context;
        this.enemyGrid = enemyGrid;
    }

    @Override
    public void update(float deltaTime) {
        elapsedTime += deltaTime;
        super.update(deltaTime);
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        HitEventComponent hitEvent = Mappers.hitEvent.get(entity);

        if (hitEvent.outcome == HitOutcome.KILLED && hitEvent.attacker != null && Mappers.player.has(hitEvent.attacker)) {
            RunStatsComponent stats = context != null ? context.getRunStats() : null;
            LifeStealComponent lifeSteal = Mappers.lifeSteal.get(hitEvent.attacker);
            HealthComponent health = Mappers.health.get(hitEvent.attacker);

            if (lifeSteal != null && health != null && !Mappers.fatalDamage.has(hitEvent.attacker)) {
                float heal = 0f;
                if (lifeSteal.maxHealPerSecond > 0f) {
                    if (lifeSteal.windowStartTime < 0f
                        || elapsedTime - lifeSteal.windowStartTime >= 1f
                        || elapsedTime < lifeSteal.windowStartTime) {
                        lifeSteal.windowStartTime = elapsedTime;
                        lifeSteal.healedInWindow = 0f;
                    }
                    float remaining = lifeSteal.maxHealPerSecond - lifeSteal.healedInWindow;
                    if (remaining > 0f) {
                        heal = Math.min(lifeSteal.flatHpPerKill, remaining);
                        lifeSteal.healedInWindow += heal;
                    }
                } else {
                    heal = lifeSteal.flatHpPerKill;
                }

                if (heal > 0f) {
                    float prevHp = health.currentHp;
                    health.currentHp = Math.min(health.maxHp, health.currentHp + heal);
                    if (stats != null) {
                        float actualHeal = health.currentHp - prevHp;
                        stats.hpHealedLifesteal += actualHeal;
                        stats.hpOverhealWasted += Math.max(0f, heal - actualHeal);
                    }
                }
            }

            if (hitEvent.sourceType == HitSourceType.EXPLOSION && hitEvent.procDepth <= MAX_CHAIN_PROC_DEPTH) {
                ChainReactionComponent chain = Mappers.chainReaction.get(hitEvent.attacker);
                if (chain != null && MathUtils.random() < chain.chance) {
                    ProjectileTemplateComponent tmpl = Mappers.template.get(hitEvent.attacker);
                    float radius = tmpl != null ? tmpl.explosionRadius : 80f;
                    float damage = hitEvent.rawDamage > 0f ? hitEvent.rawDamage : hitEvent.finalDamage;
                    factory.createExplosion(hitEvent.x, hitEvent.y, radius, damage, hitEvent.attacker, hitEvent.procDepth);
                    if (stats != null) {
                        stats.chainExplosionProcs++;
                    }
                }
            }

            RampageComponent rampage = Mappers.rampage.get(hitEvent.attacker);
            if (rampage != null) {
                rampage.decayTimer = rampage.decayDuration;
                int prev = rampage.currentStacks;
                rampage.currentStacks = Math.min(rampage.maxStacks, rampage.currentStacks + 1);
                if (rampage.currentStacks != prev) {
                    RampageSystem.syncBuffs(hitEvent.attacker, rampage, getEngine());
                }
            }

            ReactiveArmorComponent reactive = Mappers.reactiveArmor.get(hitEvent.attacker);
            if (reactive != null && reactive.currentPlates < reactive.maxPlates && reactive.killCdr > 0f) {
                float minRemaining = Math.max(0f, reactive.minCooldownFloor - reactive.plateRechargeElapsed);
                reactive.remainingCooldown = Math.max(minRemaining, reactive.remainingCooldown - reactive.killCdr);
            }

            if (hitEvent.sourceType == HitSourceType.PROJECTILE && hitEvent.source != null) {
                var bullet = Mappers.bullet.get(hitEvent.source);
                if (bullet != null && bullet.painHealOnKill > 0f) {
                    HealthComponent attackerHp = Mappers.health.get(hitEvent.attacker);
                    if (attackerHp != null && attackerHp.currentHp > 0f && attackerHp.currentHp < attackerHp.maxHp) {
                        attackerHp.currentHp = Math.min(attackerHp.maxHp, attackerHp.currentHp + bullet.painHealOnKill);
                    }
                }
            }

            EnemyComponent killedEnemy = hitEvent.target != null ? Mappers.enemy.get(hitEvent.target) : null;
            if (killedEnemy != null && killedEnemy.isAssassinsMarked) {
                killedEnemy.isAssassinsMarked = false;
                if (stats != null) {
                    stats.markKills++;
                }
                AssassinsMarkComponent mark = Mappers.assassinsMark.get(hitEvent.attacker);
                if (mark != null) {
                    AssassinsMarkSystem.clearMark(mark);
                    AssassinsMarkSystem.triggerFocusBuff(hitEvent.attacker, mark, getEngine());
                    if (mark.vitalBurstRadius > 0f && mark.vitalBurstDamagePercent > 0f
                        && hitEvent.procDepth <= MAX_CHAIN_PROC_DEPTH) {
                        WeaponComponent wpn = Mappers.weapon.get(hitEvent.attacker);
                        OffensiveStatsComponent off = Mappers.offense.get(hitEvent.attacker);
                        if (wpn != null && off != null) {
                            float burstDmg = WeaponComponent.averageDamage(wpn, off) * mark.vitalBurstDamagePercent;
                            RadialPulseHelper.emitShockwave(factory, enemyGrid, burstCandidates,
                                hitEvent.attacker, hitEvent.x, hitEvent.y, mark.vitalBurstRadius, burstDmg, 0f,
                                HitSourceType.VITAL_BURST, hitEvent.procDepth + 1, killedEnemy.entityId,
                                VITAL_BURST_COLOR, 0.25f);
                        }
                    }
                }
            }

            if (killedEnemy != null && (killedEnemy.isChilled() || killedEnemy.isFrozen())
                && hitEvent.procDepth <= MAX_CHAIN_PROC_DEPTH) {
                CryoShatterComponent cryo = Mappers.cryoShatter.get(hitEvent.attacker);
                if (cryo != null && cryo.shatterRadius > 0f && cryo.shatterDamagePercent > 0f) {
                    WeaponComponent wpn = Mappers.weapon.get(hitEvent.attacker);
                    OffensiveStatsComponent off = Mappers.offense.get(hitEvent.attacker);
                    if (wpn != null && off != null) {
                        float shatterDmg = WeaponComponent.averageDamage(wpn, off) * cryo.shatterDamagePercent;
                        factory.createVfx(VfxType.CRYO_SHATTER, hitEvent.x, hitEvent.y, MathUtils.random(360f),
                            cryo.shatterRadius, 0.26f, CRYO_SHATTER_COLOR, 1);
                        int hitCount = RadialPulseHelper.collectInCircle(enemyGrid, hitEvent.x, hitEvent.y,
                            cryo.shatterRadius, killedEnemy.entityId, burstCandidates);
                        for (int i = 0; i < hitCount; i++) {
                            int idx = burstCandidates.get(i);
                            Entity target = enemyGrid.entities[idx];
                            factory.createHitEvent(target, null, hitEvent.attacker, HitSourceType.SHATTER,
                                shatterDmg, enemyGrid.posX[idx], enemyGrid.posY[idx], hitEvent.procDepth + 1);
                            if (cryo.shatterSpreadsChill) {
                                StatusEffectHelper.applyChill(Mappers.enemy.get(target),
                                    cryo.chillSlowPercent, cryo.chillDuration);
                            }
                        }
                    }
                }
            }

            if (killedEnemy != null && killedEnemy.isQuantumMarked()
                && hitEvent.procDepth <= MAX_CHAIN_PROC_DEPTH) {
                killedEnemy.quantumMarkTimer = 0f;
                ChaosTheoryComponent chaos = Mappers.chaosTheory.get(hitEvent.attacker);
                if (chaos != null && chaos.quantumRadius > 0f && chaos.quantumDamagePercent > 0f) {
                    WeaponComponent wpn = Mappers.weapon.get(hitEvent.attacker);
                    OffensiveStatsComponent off = Mappers.offense.get(hitEvent.attacker);
                    if (wpn != null && off != null) {
                        float implosionDmg = WeaponComponent.averageDamage(wpn, off) * chaos.quantumDamagePercent;
                        burstCandidates.clear();
                        RadialPulseHelper.emitShockwave(factory, enemyGrid, burstCandidates, hitEvent.attacker,
                            hitEvent.x, hitEvent.y, chaos.quantumRadius, implosionDmg, 0f,
                            HitSourceType.CHAOS_IMPLOSION, hitEvent.procDepth + 1, killedEnemy.entityId,
                            QUANTUM_IMPLOSION_COLOR, 0.26f);
                        if (chaos.quantumPullImpulse > 0f) {
                            for (int i = 0; i < burstCandidates.size; i++) {
                                int idx = burstCandidates.get(i);
                                StatusEffectHelper.applyPullImpulse(Mappers.enemy.get(enemyGrid.entities[idx]),
                                    hitEvent.x, hitEvent.y, enemyGrid.posX[idx], enemyGrid.posY[idx],
                                    chaos.quantumPullImpulse);
                            }
                        }
                    }
                }
            }

            if (hitEvent.procDepth <= MAX_SOUL_HARVEST_DEPTH) {
                SoulHarvestComponent soul = Mappers.soulHarvest.get(hitEvent.attacker);
                if (soul != null && soul.dartCount > 0 && MathUtils.random() < soul.triggerChance) {
                    if (stats != null) {
                        stats.soulHarvestProcs++;
                    }
                    ProjectileTemplateComponent tmpl = Mappers.template.get(hitEvent.attacker);
                    float homingRange = Math.max(SOUL_DART_MIN_HOMING_RANGE, tmpl != null ? tmpl.homingRange : 0f);
                    float baseAngle = MathUtils.random(360f);
                    float step = 360f / soul.dartCount;
                    int dartProcDepth = hitEvent.procDepth + 1;
                    for (int i = 0; i < soul.dartCount; i++) {
                        factory.createSecondaryBullet(hitEvent.attacker, hitEvent.x, hitEvent.y,
                            baseAngle + i * step, soul.dartDamagePercent, dartProcDepth,
                            soul.dartInheritCrit, false, 1.5f, SOUL_DART_COLOR,
                            homingRange, SOUL_DART_TURN_RATE_DEG,
                            SOUL_DART_SPEED, SOUL_DART_MIN_RANGE, VisualId.BULLET_SOUL_DART,
                            ProjectileOrigin.SOUL_HARVEST);
                    }
                }
            }
        }
    }
}

