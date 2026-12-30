package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.projectile.ProximityMineComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.physics.InputComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.RadialPulseHelper;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Handles Siege Protocol deployment, deploy repulse, and proximity mine spawning/detonation.
 */
public class SiegeProtocolSystem extends EntitySystem implements PausableSystem {

    private static final float STATIONARY_EPSILON_SQ = 1e-4f;
    private static final float MINE_RING_RADIUS = 58f;
    private static final float MINE_ARM_DELAY = 0.25f;
    private static final float GOLDEN_ANGLE_RAD = 2.3999632f;
    private static final Color REPULSE_COLOR = new Color(1f, 0.78f, 0.25f, 0.92f);
    private static final Color MINE_BLAST_COLOR = new Color(1f, 0.45f, 0.12f, 0.92f);

    private final EntityFactory factory;
    private final GameContext context;
    private final EnemySpatialGrid enemyGrid;
    private final IntArray queryCandidates = new IntArray(64);

    private ImmutableArray<Entity> mines;

    public SiegeProtocolSystem(EntityFactory factory, GameContext context, EnemySpatialGrid enemyGrid) {
        this.factory = factory;
        this.context = context;
        this.enemyGrid = enemyGrid;
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        mines = engine.getEntitiesFor(Family.all(ProximityMineComponent.class, TransformComponent.class)
            .exclude(PendingRemovalComponent.class).get());
    }

    @Override
    public void update(float deltaTime) {
        updateMines(deltaTime);

        Entity player = context.getPlayer();
        if (player == null) return;

        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        if (siege == null) return;

        // Visual deploy-squash animation timer (kept out of CooldownTickable)
        if (siege.deployAnimTimer > 0f) {
            siege.deployAnimTimer = Math.max(0f, siege.deployAnimTimer - deltaTime);
        }

        InputComponent input = Mappers.input.get(player);
        VelocityComponent vel = Mappers.velocity.get(player);
        boolean moving = (input != null && (input.moveX * input.moveX + input.moveY * input.moveY > STATIONARY_EPSILON_SQ))
            || (vel != null && (vel.x * vel.x + vel.y * vel.y > 1f));

        if (moving) {
            siege.stationaryTimer = 0f;
            if (siege.deployed) {
                siege.deployed = false;
                siege.deployAnimTimer = 0f;
                siege.deployAnimDuration = 0f;
                siege.deploySmokePending = false;
                siege.undeploySmokePending = true;
                context.getAudio().play(SoundCue.SIEGE_UNDEPLOY);
                RuntimeBuffHelper.clearSource(player, SiegeProtocolComponent.SOURCE_ID, getEngine());
            }
            return;
        }

        TransformComponent pt = Mappers.transform.get(player);
        if (pt == null) return;

        if (!siege.deployed) {
            siege.stationaryTimer += deltaTime;
            if (siege.stationaryTimer >= siege.deployDelay) {
                siege.deployed = true;
                siege.deployAnimDuration = SiegeProtocolComponent.DEPLOY_ANIM_DURATION;
                siege.deployAnimTimer = SiegeProtocolComponent.DEPLOY_ANIM_DURATION;
                siege.deploySmokePending = true;
                siege.undeploySmokePending = false;
                context.getAudio().play(SoundCue.SIEGE_DEPLOY);
                RuntimeBuffHelper.replaceSource(player, SiegeProtocolComponent.SOURCE_ID, siege.stationaryBuffs, 1f,
                    getEngine());
                siege.mineSpawnTimer = Math.max(siege.mineSpawnTimer, 0.35f);

                if (siege.repulseCooldownTimer <= 0f && siege.repulseRadius > 0f) {
                    context.getAudio().playAt(SoundCue.SIEGE_REPULSE, pt.x, pt.y);
                    WeaponComponent wpn = Mappers.weapon.get(player);
                    OffensiveStatsComponent off = Mappers.offense.get(player);
                    float repulseDmg = (wpn != null && off != null) ? WeaponComponent.averageDamage(wpn, off) : 10f;
                    RadialPulseHelper.emitShockwave(factory, enemyGrid, queryCandidates, player, pt.x, pt.y,
                        siege.repulseRadius, repulseDmg, siege.repulseKnockback, HitSourceType.SIEGE, 1, 0,
                        REPULSE_COLOR, 0.52f, VfxType.SIEGE_REPULSE);
                    siege.repulseCooldownTimer = siege.repulseCooldown;
                }
            }
            return;
        }

        if (siege.maxMines > 0 && siege.mineInterval > 0f) {
            if (siege.mineSpawnTimer <= 0f && (mines != null ? mines.size() : 0) < siege.maxMines) {
                float angle = siege.mineAngleOffset;
                float mx = pt.x + MathUtils.cos(angle) * MINE_RING_RADIUS;
                float my = pt.y + MathUtils.sin(angle) * MINE_RING_RADIUS;
                siege.mineAngleOffset = (angle + GOLDEN_ANGLE_RAD) % MathUtils.PI2;

                WeaponComponent wpn = Mappers.weapon.get(player);
                OffensiveStatsComponent off = Mappers.offense.get(player);
                float avgDmg = (wpn != null && off != null) ? WeaponComponent.averageDamage(wpn, off) : 10f;
                float mineDmg = avgDmg * siege.mineDamagePercent;

                factory.effects().createProximityMine(player, mx, my, siege.mineTriggerRadius, siege.mineBlastRadius,
                    mineDmg, siege.mineKnockback, siege.mineSlowPercent, siege.mineSlowDuration,
                    MINE_ARM_DELAY, siege.mineLifetime);
                context.getAudio().playAt(SoundCue.SIEGE_MINE_DEPLOY, mx, my);
                siege.mineSpawnTimer = siege.mineInterval;
            }
        }
    }

    private void updateMines(float deltaTime) {
        if (mines == null || mines.size() == 0) return;

        for (int i = mines.size() - 1; i >= 0; i--) {
            Entity mineEntity = mines.get(i);
            ProximityMineComponent mine = Mappers.proximityMine.get(mineEntity);
            if (mine == null) continue;

            if (mine.armTimer > 0f) {
                mine.armTimer = Math.max(0f, mine.armTimer - deltaTime);
                continue;
            }
            if (enemyGrid == null || enemyGrid.size == 0) continue;

            TransformComponent mt = Mappers.transform.get(mineEntity);
            if (mt == null) continue;

            if (RadialPulseHelper.collectInCircle(enemyGrid, mt.x, mt.y, mine.triggerRadius, 0, queryCandidates) > 0) {
                context.getAudio().playAt(SoundCue.SIEGE_MINE_EXPLODE, mt.x, mt.y);
                RadialPulseHelper.emitShockwave(factory, enemyGrid, queryCandidates, mine.owner, mt.x, mt.y,
                    mine.blastRadius, mine.damage, mine.knockbackForce, HitSourceType.SIEGE, 1, 0,
                    MINE_BLAST_COLOR, 0.24f);
                if (mine.slowPercent > 0f && mine.slowDuration > 0f) {
                    for (int k = 0; k < queryCandidates.size; k++) {
                        Entity enemy = enemyGrid.entities[queryCandidates.get(k)];
                        StatusEffectHelper.applySlow(Mappers.enemy.get(enemy), mine.slowPercent, mine.slowDuration);
                    }
                }
                mineEntity.add(getEngine().createComponent(PendingRemovalComponent.class));
            }
        }
    }
}
