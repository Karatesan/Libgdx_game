package com.karatesan.game.ecs.systems.movement;

import com.badlogic.ashley.core.*;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.IntArray;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.physics.HitboxComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.utility.PausableSystem;

public class EnemySeparationSystem extends EntitySystem implements PausableSystem {

    private ImmutableArray<Entity> enemies;
    private final GameConfig config;
    private final EnemySpatialGrid grid;
    private final IntArray neighborCandidates = new IntArray(32);
    private float[] sepX = new float[64];
    private float[] sepY = new float[64];

    public EnemySeparationSystem(GameConfig config, EnemySpatialGrid grid) {
        this.config = config;
        this.grid = grid;
    }

    @Override
    public void addedToEngine(Engine engine) {
        // Grab all enemies that have physical bodies and can move
        enemies = engine.getEntitiesFor(Family.all(
            EnemyComponent.class, TransformComponent.class,
            HitboxComponent.class, VelocityComponent.class)
            .exclude(PendingRemovalComponent.class).get());
    }

    @Override
    public void update(float deltaTime) {
        // Always rebuild so downstream systems (e.g. HomingSystem) see current enemy positions
        grid.rebuild(enemies);

        int count = grid.size;
        if (count < 2 || deltaTime <= 0f) return;

        // Max separation speed (px/s) per enemy.
        float separationForce = config.separationForce;
        if (separationForce <= 0f) return;

        ensureCapacity(count);
        for (int i = 0; i < count; i++) {
            sepX[i] = 0f;
            sepY[i] = 0f;
        }

        float[] posX = grid.posX;
        float[] posY = grid.posY;
        float[] radii = grid.radius;

        for (int i = 0; i < count; i++) {
            float x1 = posX[i];
            float y1 = posY[i];
            float r1 = radii[i];

            grid.queryNeighborsGreater(i, neighborCandidates);
            for (int k = 0; k < neighborCandidates.size; k++) {
                int j = neighborCandidates.get(k);

                float dx = x1 - posX[j];
                float dy = y1 - posY[j];
                float distSq = (dx * dx) + (dy * dy);
                float combinedRadii = r1 + radii[j];

                if (combinedRadii <= 0f || distSq >= (combinedRadii * combinedRadii)) {
                    continue;
                }

                float nx;
                float ny;
                float distance;

                if (distSq > 0.001f) {
                    distance = (float) Math.sqrt(distSq);
                    nx = dx / distance;
                    ny = dy / distance;
                } else {
                    // Stacked on virtually the same spot: fan out deterministically instead of skipping
                    float angle = (i * 2.399963f) + (j * 1.618034f);
                    nx = MathUtils.cos(angle);
                    ny = MathUtils.sin(angle);
                    distance = 0f;
                }

                // Normalized overlap in (0, 1] so push scales with separationForce (px/s)
                float overlapRatio = (combinedRadii - distance) / combinedRadii;
                float pushX = nx * overlapRatio * separationForce;
                float pushY = ny * overlapRatio * separationForce;

                sepX[i] += pushX;
                sepY[i] += pushY;
                sepX[j] -= pushX;
                sepY[j] -= pushY;
            }
        }

        float maxSepSq = separationForce * separationForce;
        for (int i = 0; i < count; i++) {
            float sx = sepX[i];
            float sy = sepY[i];
            float magSq = sx * sx + sy * sy;
            if (magSq <= 0f) continue;

            // Cap accumulated separation velocity so dense clusters don't explode outward
            if (magSq > maxSepSq) {
                float scale = separationForce / (float) Math.sqrt(magSq);
                sx *= scale;
                sy *= scale;
            }

            VelocityComponent v = Mappers.velocity.get(grid.entities[i]);
            v.x += sx;
            v.y += sy;
        }
    }

    private void ensureCapacity(int count) {
        if (sepX.length >= count) return;
        int newCapacity = Math.max(count, sepX.length * 2);
        sepX = new float[newCapacity];
        sepY = new float[newCapacity];
    }
}
