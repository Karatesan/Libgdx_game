package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DelayedBoilerBlastComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.render.VfxType;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.systems.core.CameraSystem;
import com.karatesan.game.ecs.systems.render.WorldEffectsLayer;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Resolves queued Volatile Boiler detonations (immediate or 0.10s domino chains),
 * dealing wave-scaled AoE damage to nearby enemies and player damage if inside the blast radius.
 */
public class BoilerDetonationSystem extends IteratingSystem implements PausableSystem {

    private static final Color BLAST_COLOR = new Color(1f, 0.42f, 0.12f, 0.95f);
    private static final float BLAST_KNOCKBACK = 180f;

    private final GameContext context;
    private final EntityFactory factory;
    private final EnemySpatialGrid enemyGrid;
    private final CameraSystem cameraSystem;
    private final WorldEffectsLayer effectsLayer;
    private final IntArray candidates = new IntArray(32);

    public BoilerDetonationSystem(GameContext context, EntityFactory factory, EnemySpatialGrid enemyGrid,
                                  CameraSystem cameraSystem, WorldEffectsLayer effectsLayer) {
        super(Family.all(DelayedBoilerBlastComponent.class, TransformComponent.class)
            .exclude(PendingRemovalComponent.class).get());
        this.context = context;
        this.factory = factory;
        this.enemyGrid = enemyGrid;
        this.cameraSystem = cameraSystem;
        this.effectsLayer = effectsLayer;
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        DelayedBoilerBlastComponent blast = Mappers.delayedBoilerBlast.get(entity);
        blast.delayTimer -= deltaTime;
        if (blast.delayTimer > 0f) {
            return;
        }

        TransformComponent pos = Mappers.transform.get(entity);
        float tx = pos.x;
        float ty = pos.y;
        float r = blast.blastRadius;

        // Visual shockwave & feedback
        context.getAudio().playAt(SoundCue.ENEMY_BOILER_EXPLODE, tx, ty);
        factory.effects().createVfx(VfxType.SHOCKWAVE_RING, tx, ty, 0f, r, 0.28f, BLAST_COLOR, 1);
        if (effectsLayer != null) {
            effectsLayer.spawnDeathGoreBurst(tx, ty, 44f);
            effectsLayer.spawnGroundLight(tx, ty, r * 1.45f, 1.0f, 0.45f, 0.12f, 0.45f, 0.28f);
        }
        if (cameraSystem != null) {
            cameraSystem.triggerShake(0.16f, 6f);
        }

        // Enemy AoE (uses current grid built in EnemySeparationSystem)
        if (enemyGrid != null && enemyGrid.size > 0 && blast.enemyDamage > 0f) {
            enemyGrid.queryCircle(tx, ty, r, candidates);
            for (int i = 0; i < candidates.size; i++) {
                int idx = candidates.get(i);
                if (blast.excludedEnemyId != 0 && enemyGrid.entityIds[idx] == blast.excludedEnemyId) {
                    continue;
                }
                Entity target = enemyGrid.entities[idx];
                if (target == null || Mappers.pendingRemoval.has(target) || Mappers.deathEvent.has(target)) {
                    continue;
                }
                float ex = enemyGrid.posX[idx];
                float ey = enemyGrid.posY[idx];
                float maxR = r + enemyGrid.radius[idx];
                float dx = ex - tx;
                float dy = ey - ty;
                if (dx * dx + dy * dy <= maxR * maxR) {
                    factory.effects().createHitEvent(target, entity, blast.creditAttacker, HitSourceType.BOILER_BLAST,
                        blast.enemyDamage, ex, ey, blast.chainDepth);
                    EnemyComponent targetEnemy = Mappers.enemy.get(target);
                    if (targetEnemy != null) {
                        StatusEffectHelper.applyKnockbackFrom(targetEnemy, tx, ty, ex, ey, BLAST_KNOCKBACK);
                    }
                }
            }
        }

        // Player AoE (routes through CombatResolutionSystem so iFrames/Dodge/Armor/ReactiveArmor apply)
        Entity player = context.getPlayer();
        if (player != null && !Mappers.invincibility.has(player) && blast.playerDamage > 0f) {
            TransformComponent pPos = Mappers.transform.get(player);
            HitboxComponent pBox = Mappers.hitbox.get(player);
            if (pPos != null && pBox != null) {
                float dx = pPos.x - tx;
                float dy = pPos.y - ty;
                float maxR = r + pBox.radius;
                if (dx * dx + dy * dy <= maxR * maxR) {
                    factory.effects().createHitEvent(player, entity, entity, HitSourceType.ENEMY_EXPLOSION,
                        blast.playerDamage, tx, ty, 0);
                }
            }
        }

        entity.add(getEngine().createComponent(PendingRemovalComponent.class));
    }
}
