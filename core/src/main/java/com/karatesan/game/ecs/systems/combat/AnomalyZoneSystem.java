package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.AnomalyZoneComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.logic.combat.RadialPulseHelper;
import com.karatesan.game.ecs.logic.combat.StatusEffectHelper;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.utility.PausableSystem;

/**
 * Applies Gravity Well inward pull and Time Bubble slow + vulnerability to enemies inside Chaos Theory anomaly zones.
 */
public class AnomalyZoneSystem extends EntitySystem implements PausableSystem {

    private static final float TIME_BUBBLE_EFFECT_DURATION = 0.25f;

    private final EnemySpatialGrid enemyGrid;
    private final IntArray candidates = new IntArray(64);
    private ImmutableArray<Entity> zones;

    public AnomalyZoneSystem(EnemySpatialGrid enemyGrid) {
        this.enemyGrid = enemyGrid;
    }

    @Override
    public void addedToEngine(Engine engine) {
        super.addedToEngine(engine);
        zones = engine.getEntitiesFor(Family.all(AnomalyZoneComponent.class, TransformComponent.class)
            .exclude(PendingRemovalComponent.class).get());
    }

    @Override
    public void update(float deltaTime) {
        if (zones == null || zones.size() == 0 || enemyGrid == null || enemyGrid.size == 0) {
            return;
        }

        for (int i = 0; i < zones.size(); i++) {
            Entity zoneEntity = zones.get(i);
            AnomalyZoneComponent zone = Mappers.anomalyZone.get(zoneEntity);
            TransformComponent zt = Mappers.transform.get(zoneEntity);
            if (zone == null || zt == null || zone.radius <= 0f) continue;

            int hitCount = RadialPulseHelper.collectInCircle(enemyGrid, zt.x, zt.y, zone.radius, 0, candidates);
            for (int k = 0; k < hitCount; k++) {
                int idx = candidates.get(k);
                EnemyComponent enemy = Mappers.enemy.get(enemyGrid.entities[idx]);
                if (enemy == null) continue;

                if (zone.type == AnomalyZoneComponent.AnomalyType.GRAVITY_WELL) {
                    StatusEffectHelper.applyPullToward(enemy, zt.x, zt.y,
                        enemyGrid.posX[idx], enemyGrid.posY[idx], zone.pullSpeed, deltaTime);
                } else {
                    StatusEffectHelper.applySlow(enemy, zone.slowPercent, TIME_BUBBLE_EFFECT_DURATION);
                    StatusEffectHelper.applyVulnerability(enemy, zone.vulnerabilityBonus, TIME_BUBBLE_EFFECT_DURATION);
                }
            }
        }
    }
}
