package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.DamagePayloadComponent;
import com.karatesan.game.ecs.components.combat.hit.HitSourceType;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.TrailEmitterComponent;
import com.karatesan.game.ecs.components.combat.projectile.TrailSegmentComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.utility.PausableSystem;

public class TrailZoneSystem extends EntitySystem implements PausableSystem {

    private static final float MIN_SEGMENT_LEN_SQ = 30f * 30f;
    private static final float TRAIL_RADIUS = 12f;
    private static final int MAX_ACTIVE_SEGMENTS = 180;
    private static final float TRAIL_TICK_INTERVAL = 0.25f;
    private static final float TRAIL_SLOW_DURATION = 0.35f;

    private final EntityFactory factory;
    private final EnemySpatialGrid grid;
    private final GameContext context;
    private final IntArray queryCandidates = new IntArray(64);
    private ImmutableArray<Entity> emitters;
    private ImmutableArray<Entity> segments;
    private ImmutableArray<Entity> enemies;

    public TrailZoneSystem(EntityFactory factory, EnemySpatialGrid grid, GameContext context) {
        this.factory = factory;
        this.grid = grid;
        this.context = context;
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        emitters = engine.getEntitiesFor(Family.all(BulletComponent.class, TrailEmitterComponent.class,
            TransformComponent.class, DamagePayloadComponent.class).exclude(PendingRemovalComponent.class).get());
        segments = engine.getEntitiesFor(Family.all(TrailSegmentComponent.class)
            .exclude(PendingRemovalComponent.class).get());
        enemies = engine.getEntitiesFor(Family.all(EnemyComponent.class, TransformComponent.class,
            HitboxComponent.class).exclude(PendingRemovalComponent.class).get());
    }

    @Override
    public void update(float deltaTime) {
        emitSegments();

        for (int i = 0; i < enemies.size(); i++) {
            EnemyComponent enemyComp = Mappers.enemy.get(enemies.get(i));
            if (enemyComp.trailDamageCooldown > 0f) {
                enemyComp.trailDamageCooldown = Math.max(0f, enemyComp.trailDamageCooldown - deltaTime);
            }
        }

        if (segments.size() == 0 || grid.size == 0) {
            return;
        }

        boolean playedTickAudio = false;
        for (int j = 0; j < segments.size(); j++) {
            Entity segEntity = segments.get(j);
            TrailSegmentComponent seg = Mappers.trailSegment.get(segEntity);
            if (seg.slowPercent <= 0f && seg.dps <= 0f) {
                continue;
            }

            float minX = Math.min(seg.x1, seg.x2);
            float maxX = Math.max(seg.x1, seg.x2);
            float minY = Math.min(seg.y1, seg.y2);
            float maxY = Math.max(seg.y1, seg.y2);
            grid.queryAabb(minX, minY, maxX, maxY, seg.radius, queryCandidates);

            for (int k = 0; k < queryCandidates.size; k++) {
                int idx = queryCandidates.get(k);
                float ex = grid.posX[idx];
                float ey = grid.posY[idx];
                float r = seg.radius + grid.radius[idx];
                if (pointToSegmentDistSq(ex, ey, seg.x1, seg.y1, seg.x2, seg.y2) > r * r) {
                    continue;
                }

                Entity enemy = grid.entities[idx];
                EnemyComponent enemyComp = Mappers.enemy.get(enemy);
                if (seg.slowPercent > 0f) {
                    StatusEffectHelper.applySlow(enemyComp, seg.slowPercent, TRAIL_SLOW_DURATION);
                }
                if (enemyComp.trailDamageCooldown <= 0f && seg.dps > 0f) {
                    factory.effects().createHitEvent(enemy, segEntity, seg.owner, HitSourceType.TRAIL,
                        seg.dps * TRAIL_TICK_INTERVAL, ex, ey, 1);
                    enemyComp.trailDamageCooldown = TRAIL_TICK_INTERVAL;
                    if (!playedTickAudio && context != null) {
                        context.getAudio().playAt(SoundCue.PERK_BULLET_TRAIL_TICK, ex, ey);
                        playedTickAudio = true;
                    }
                }
            }
        }
    }

    private void emitSegments() {
        boolean playedIgniteAudio = false;
        for (int i = 0; i < emitters.size(); i++) {
            Entity bullet = emitters.get(i);
            TrailEmitterComponent emitter = Mappers.trailEmitter.get(bullet);
            TransformComponent t = Mappers.transform.get(bullet);
            float dx = t.x - emitter.lastEmitX;
            float dy = t.y - emitter.lastEmitY;
            if (dx * dx + dy * dy >= MIN_SEGMENT_LEN_SQ) {
                if (segments.size() < MAX_ACTIVE_SEGMENTS) {
                    Entity owner = Mappers.damage.get(bullet).owner;
                    factory.effects().createTrailSegment(owner, emitter.lastEmitX, emitter.lastEmitY, t.x, t.y,
                        TRAIL_RADIUS, emitter.duration, emitter.dps, emitter.slowPercent);
                    if (!playedIgniteAudio && context != null) {
                        context.getAudio().playAt(SoundCue.PERK_BULLET_TRAIL_IGNITE, t.x, t.y);
                        playedIgniteAudio = true;
                    }
                } else if (context != null) {
                    RunStatsComponent stats = context.getRunStats();
                    if (stats != null) {
                        stats.trailCapHits++;
                    }
                }
                emitter.lastEmitX = t.x;
                emitter.lastEmitY = t.y;
            }
        }
    }

    private static float pointToSegmentDistSq(float px, float py, float x1, float y1, float x2, float y2) {
        float vx = x2 - x1;
        float vy = y2 - y1;
        float lenSq = vx * vx + vy * vy;
        float t = lenSq > 1e-6f ? MathUtils.clamp(((px - x1) * vx + (py - y1) * vy) / lenSq, 0f, 1f) : 0f;
        float dx = px - (x1 + t * vx);
        float dy = py - (y1 + t * vy);
        return dx * dx + dy * dy;
    }
}
