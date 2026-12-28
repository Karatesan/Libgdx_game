package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent.OmegaMode;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.RadialPulseHelper;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Cycles Omega Protocol through {@link OmegaMode#PRISM}, {@link OmegaMode#LANCE}, and
 * {@link OmegaMode#REACTOR} with a recharge window between phases, executing Lance strikes
 * and Reactor aura/cooling nova directly.
 */
public class OmegaProtocolSystem extends EntitySystem implements PausableSystem {

    private static final float PRISM_ORBIT_SPEED_RAD = 2.6f;
    private static final float LANCE_MAX_RANGE = 420f;
    private static final float LANCE_RETRY_DELAY = 0.15f;
    private static final float LANCE_INITIAL_DELAY = 0.10f;
    private static final int MAX_CLUSTER_SAMPLES = 24;
    private static final float REACTOR_TICK_INTERVAL = 0.25f;
    private static final float REACTOR_NOVA_STUN_IMMUNITY = 1.5f;

    private static final Color LANCE_BEAM_COLOR = new Color(0.92f, 0.81f, 0.56f, 1f);
    private static final Color REACTOR_NOVA_COLOR = new Color(0.88f, 0.54f, 0.46f, 0.92f);

    private final EntityFactory factory;
    private final GameContext context;
    private final EnemySpatialGrid enemyGrid;
    private final IntArray candidates = new IntArray(64);
    private final IntArray clusterScratch = new IntArray(32);

    public OmegaProtocolSystem(EntityFactory factory, GameContext context, EnemySpatialGrid enemyGrid) {
        this.factory = factory;
        this.context = context;
        this.enemyGrid = enemyGrid;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        OmegaProtocolComponent omega = Mappers.omegaProtocol.get(player);
        if (omega == null || omega.activeDuration <= 0f) return;

        TransformComponent transform = Mappers.transform.get(player);
        WeaponComponent weapon = Mappers.weapon.get(player);
        OffensiveStatsComponent offense = Mappers.offense.get(player);
        if (transform == null || weapon == null || offense == null) return;

        if (omega.active) {
            omega.stateTimer -= deltaTime;

            switch (omega.currentMode) {
                case PRISM -> omega.orbitAngle = (omega.orbitAngle + PRISM_ORBIT_SPEED_RAD * deltaTime) % MathUtils.PI2;
                case LANCE -> {
                    omega.tickTimer -= deltaTime;
                    if (omega.tickTimer <= 0f) {
                        boolean struck = fireOrbitalLance(player, omega, transform, weapon, offense);
                        omega.tickTimer = struck
                            ? Math.max(0f, omega.tickTimer + omega.lanceInterval)
                            : LANCE_RETRY_DELAY;
                    }
                }
                case REACTOR -> {
                    omega.tickTimer -= deltaTime;
                    if (omega.tickTimer <= 0f) {
                        omega.tickTimer = Math.max(0f, omega.tickTimer + REACTOR_TICK_INTERVAL);
                        pulseReactorAura(player, omega, transform, weapon, offense);
                    }
                }
            }

            if (omega.stateTimer <= 0f) {
                if (omega.currentMode == OmegaMode.REACTOR) {
                    triggerCoolingNova(player, omega, transform, weapon, offense);
                }
                omega.currentMode = omega.currentMode.next();
                omega.active = false;
                omega.stateTimer = omega.cooldownDuration;
                omega.tickTimer = 0f;
                context.getAudio().play(SoundCue.PERK_OMEGA_MODE_OFF);
            }
        } else {
            omega.stateTimer -= deltaTime;
            if (omega.stateTimer <= 0f) {
                omega.active = true;
                omega.stateTimer = omega.activeDuration;
                omega.tickTimer = (omega.currentMode == OmegaMode.LANCE) ? LANCE_INITIAL_DELAY : 0f;
                context.getAudio().play(SoundCue.PERK_OMEGA_MODE_ON);
            }
        }
    }

    private boolean fireOrbitalLance(Entity player, OmegaProtocolComponent omega, TransformComponent pt,
                                     WeaponComponent weapon, OffensiveStatsComponent offense) {
        int count = RadialPulseHelper.collectInCircle(enemyGrid, pt.x, pt.y, LANCE_MAX_RANGE, 0, candidates);
        if (count == 0) return false;

        int step = Math.max(1, count / MAX_CLUSTER_SAMPLES);
        int bestCount = -1;
        float bestDistSq = Float.MAX_VALUE;
        float bestX = pt.x;
        float bestY = pt.y;

        for (int i = 0; i < count; i += step) {
            int idx = candidates.get(i);
            float cx = enemyGrid.posX[idx];
            float cy = enemyGrid.posY[idx];
            int clusterCount = RadialPulseHelper.collectInCircle(enemyGrid, cx, cy, omega.lanceRadius, 0, clusterScratch);
            float dx = cx - pt.x;
            float dy = cy - pt.y;
            float distSq = dx * dx + dy * dy;
            if (clusterCount > bestCount || (clusterCount == bestCount && distSq < bestDistSq)) {
                bestCount = clusterCount;
                bestDistSq = distSq;
                bestX = cx;
                bestY = cy;
            }
        }

        int hitCount = RadialPulseHelper.collectInCircle(enemyGrid, bestX, bestY, omega.lanceRadius, 0, clusterScratch);
        if (hitCount == 0) return false;

        float baseDmg = WeaponComponent.averageDamage(weapon, offense) * omega.lanceDamagePercent;

        factory.effects().createVfx(VfxType.OMEGA_LANCE_BEAM, bestX, bestY, 0f, omega.lanceRadius, 0.36f,
            LANCE_BEAM_COLOR, omega.lanceCanCrit ? 3 : 1);
        context.getAudio().playAt(SoundCue.PERK_OMEGA_LANCE_STRIKE, bestX, bestY);

        for (int i = 0; i < hitCount; i++) {
            int tIdx = clusterScratch.get(i);
            Entity target = enemyGrid.entities[tIdx];
            HitEventComponent hit = factory.effects().createHitEvent(target, null, player, HitSourceType.OMEGA_LANCE,
                baseDmg, enemyGrid.posX[tIdx], enemyGrid.posY[tIdx], 1);

            if (omega.lanceCanCrit) {
                hit.critChance = offense.critChance;
                hit.critMultiplier = offense.critMultiplier;
            }
        }
        return true;
    }

    private void pulseReactorAura(Entity player, OmegaProtocolComponent omega, TransformComponent pt,
                                  WeaponComponent weapon, OffensiveStatsComponent offense) {
        if (omega.reactorRadius <= 0f || omega.reactorDpsPercent <= 0f) return;

        int count = RadialPulseHelper.collectInCircle(enemyGrid, pt.x, pt.y, omega.reactorRadius, 0, candidates);
        if (count == 0) return;

        float avgHit = WeaponComponent.averageDamage(weapon, offense);
        float weaponDps = avgHit / Math.max(0.01f, weapon.fireCooldown);
        float tickDmg = weaponDps * omega.reactorDpsPercent * REACTOR_TICK_INTERVAL;

        for (int i = 0; i < count; i++) {
            int idx = candidates.get(i);
            factory.effects().createHitEvent(enemyGrid.entities[idx], null, player, HitSourceType.OMEGA_REACTOR,
                tickDmg, enemyGrid.posX[idx], enemyGrid.posY[idx], 1);
        }
    }

    private void triggerCoolingNova(Entity player, OmegaProtocolComponent omega, TransformComponent pt,
                                    WeaponComponent weapon, OffensiveStatsComponent offense) {
        if (omega.reactorNovaRadius <= 0f) return;

        float novaDmg = WeaponComponent.averageDamage(weapon, offense) * omega.reactorNovaDamagePercent;

        candidates.clear();
        RadialPulseHelper.emitShockwave(factory, enemyGrid, candidates, player, pt.x, pt.y,
            omega.reactorNovaRadius, novaDmg, omega.reactorNovaKnockback, HitSourceType.OMEGA_REACTOR, 1, 0,
            REACTOR_NOVA_COLOR, 0.32f);
        context.getAudio().playAt(SoundCue.PERK_OMEGA_REACTOR_NOVA, pt.x, pt.y);

        if (omega.reactorNovaStunDuration > 0f) {
            if (novaDmg <= 0f && omega.reactorNovaKnockback <= 0f) {
                RadialPulseHelper.collectInCircle(enemyGrid, pt.x, pt.y, omega.reactorNovaRadius, 0, candidates);
            }
            for (int k = 0; k < candidates.size; k++) {
                Entity enemy = enemyGrid.entities[candidates.get(k)];
                StatusEffectHelper.applyStun(Mappers.enemy.get(enemy),
                    omega.reactorNovaStunDuration, REACTOR_NOVA_STUN_IMMUNITY);
            }
        }
    }
}
