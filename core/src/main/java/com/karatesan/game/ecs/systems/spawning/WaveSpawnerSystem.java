package com.karatesan.game.ecs.systems.spawning;

import com.badlogic.ashley.core.*;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.physics.TransformComponent;
import com.karatesan.game.ecs.components.physics.VelocityComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.factory.EnemyType;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.utility.PausableSystem;
import com.karatesan.game.spawning.Formation;

public class WaveSpawnerSystem extends EntitySystem implements PausableSystem {

    private static final float ENDLESS_HP_GROWTH_PER_WAVE = 1.18f;
    private static final float ENDLESS_DAMAGE_GROWTH_PER_WAVE = 1.10f;

    private final EntityFactory entityFactory;
    private final GameContext context;
    private final GameConfig config;

    private ImmutableArray<Entity> currentEnemies;
    private float spawnTimer = 0f;
    private float burstTimer = 0f;
    private int burstCycleIndex = 0;
    private int lastProcessedWave = -1;

    private final Vector2 spawnPos = new Vector2();
    private final float[] clusterX = new float[2];
    private final float[] clusterY = new float[2];

    // Current wave parameters — set from wave table on wave change
    private float currentSpawnInterval;
    private int currentSpawnCount;
    private int currentMinEnemies;
    private int currentStandardPct;
    private int currentSwarmerPct;
    private int currentTankPct;
    private float currentHpScale;
    private float currentDamageScale;

    public WaveSpawnerSystem(EntityFactory entityFactory, GameContext context, GameConfig config) {
        this.entityFactory = entityFactory;
        this.context = context;
        this.config = config;
    }

    @Override
    public void addedToEngine(Engine engine) {
        currentEnemies = engine.getEntitiesFor(
            Family.all(EnemyComponent.class).exclude(PendingRemovalComponent.class).get());
    }

    @Override
    public void update(float deltaTime) {
        Entity sessionEntity = context.getSession();
        Entity player = context.getPlayer();
        if (sessionEntity == null || player == null) return;

        SessionComponent session = Mappers.session.get(sessionEntity);
        TransformComponent pTransform = Mappers.transform.get(player);
        VelocityComponent pVel = Mappers.velocity.get(player);

        relocateStrandedEnemies(pTransform, pVel);

        if (session.currentWave != lastProcessedWave) {
            boolean isFirstWave = lastProcessedWave == -1;
            boolean isWaveAdvance = !isFirstWave && session.currentWave > lastProcessedWave;
            if (isFirstWave || session.currentWave < lastProcessedWave) {
                spawnTimer = 0f;
                burstTimer = 0f;
                burstCycleIndex = 0;
            }
            lastProcessedWave = session.currentWave;
            applyWaveDefinition(session.currentWave);

            int availableSlots = config.maxEnemiesOnScreen - currentEnemies.size();
            if (availableSlots > 0) {
                if (isFirstWave) {
                    int initialCount = Math.min(availableSlots, Math.max(currentSpawnCount, 2));
                    spawnScatter(pTransform, EnemyType.STANDARD, initialCount);
                } else if (isWaveAdvance) {
                    triggerBurstEvent(session.currentWave, pTransform, pVel, availableSlots);
                }
            }
        }

        if (currentSpawnInterval <= 0f) return;

        float rateMultiplier = currentEnemies.size() < currentMinEnemies ? config.pressureFloorSpawnBoost : 1f;
        spawnTimer += deltaTime * rateMultiplier;

        while (spawnTimer >= currentSpawnInterval) {
            spawnTimer -= currentSpawnInterval;

            int availableSlots = config.maxEnemiesOnScreen - currentEnemies.size();
            if (availableSlots <= 0) {
                spawnTimer = 0f;
                break;
            }
            spawnAmbientSquad(pTransform, pVel, availableSlots);
        }

        if (config.burstInterval > 0f && session.currentWave >= 2) {
            burstTimer += deltaTime;
            if (burstTimer >= config.burstInterval) {
                burstTimer -= config.burstInterval;
                int availableSlots = config.maxEnemiesOnScreen - currentEnemies.size();
                if (availableSlots > 0) {
                    triggerBurstEvent(session.currentWave, pTransform, pVel, availableSlots);
                }
            }
        }
    }

    // ── Wave Definition ─────────────────────────────────────────────

    private void applyWaveDefinition(int wave) {
        // Clamp to last entry and apply endless HP/damage scaling beyond the wave table
        int index = Math.min(wave - 1, config.waves.size - 1);
        GameConfig.WaveEntry entry = config.waves.get(index);

        currentSpawnInterval = entry.spawnInterval;
        currentSpawnCount = entry.spawnCount;
        currentMinEnemies = entry.minEnemies;
        currentStandardPct = entry.standardPct;
        currentSwarmerPct = entry.swarmerPct;
        currentTankPct = entry.tankPct;
        currentHpScale = entry.hpScale;
        currentDamageScale = entry.damageScale;

        int extraWaves = Math.max(0, wave - config.waves.size);
        if (extraWaves > 0) {
            currentHpScale *= (float) Math.pow(ENDLESS_HP_GROWTH_PER_WAVE, extraWaves);
            currentDamageScale *= (float) Math.pow(ENDLESS_DAMAGE_GROWTH_PER_WAVE, extraWaves);
        }
    }

    private Formation rollFormation() {
        int roll = MathUtils.random(1, 100);

        int scatterCutoff = config.formationScatterWeight;
        int arcCutoff = scatterCutoff + config.formationArcWeight;
        int clusterCutoff = arcCutoff + config.formationClusterWeight;
        int pincerCutoff = clusterCutoff + config.formationPincerWeight;

        if (roll <= scatterCutoff) return Formation.SCATTER;
        if (roll <= arcCutoff) return Formation.ARC;
        if (roll <= clusterCutoff) return Formation.CLUSTER;
        if (roll <= pincerCutoff) return Formation.PINCER;
        return Formation.CIRCLE;
    }

    // ── Spawning Layers ─────────────────────────────────────────────

    private void spawnAmbientSquad(TransformComponent pTransform, VelocityComponent pVel, int availableSlots) {
        EnemyType type = rollEnemyType();
        if (type == EnemyType.TANK && !canSpawnTank()) {
            type = EnemyType.STANDARD;
        }

        if (type == EnemyType.SWARMER) {
            int packCount = Math.min(availableSlots,
                MathUtils.clamp(Math.round(currentSpawnCount * config.swarmerPackMultiplier), 4, 28));
            if (MathUtils.randomBoolean(0.65f)) {
                spawnClusters(pTransform, EnemyType.SWARMER, packCount,
                    getForwardOrRandomAngle(pVel, 55f), MathUtils.random(0f, 360f),
                    packCount >= 10 ? 2 : 1, config.clusterRadius);
            } else {
                spawnArc(pTransform, EnemyType.SWARMER, packCount,
                    getForwardOrRandomAngle(pVel, 45f), Math.min(config.arcStepAngle, 140f / packCount));
            }
            return;
        }

        if (type == EnemyType.TANK) {
            spawnTankPhalanx(pTransform, pVel, currentSpawnCount, availableSlots);
            return;
        }

        int count = Math.min(currentSpawnCount, availableSlots);
        Formation formation = rollFormation();
        if (lastProcessedWave < 2 && formation != Formation.ARC) {
            formation = Formation.SCATTER;
        } else if (lastProcessedWave < 3 && formation == Formation.CIRCLE) {
            formation = Formation.ARC;
        }

        switch (formation) {
            case SCATTER -> spawnScatter(pTransform, EnemyType.STANDARD, count);
            case ARC -> spawnArc(pTransform, EnemyType.STANDARD, count,
                getForwardOrRandomAngle(pVel, 35f), config.arcStepAngle);
            case CLUSTER -> spawnClusters(pTransform, EnemyType.STANDARD, count,
                getForwardOrRandomAngle(pVel, 45f), MathUtils.random(0f, 360f),
                count >= 6 ? 2 : 1, config.clusterRadius);
            case PINCER -> spawnPincerFormation(pTransform, pVel, EnemyType.STANDARD, count);
            case CIRCLE -> {
                int ringCount = Math.min(availableSlots, Math.max(count, Math.min(8 + lastProcessedWave * 2, 28)));
                spawnRing(pTransform, EnemyType.STANDARD, ringCount);
            }
        }
    }

    private void triggerBurstEvent(int wave, TransformComponent pTransform, VelocityComponent pVel, int availableSlots) {
        int pick = burstCycleIndex++;
        int ringBurstCount = Math.min(availableSlots, Math.min(12 + wave * 2, 36));
        if (wave == 2) {
            if (pick % 2 == 0) {
                spawnSwarmerStampede(pTransform, pVel, availableSlots);
            } else {
                spawnPincerFormation(pTransform, pVel, EnemyType.SWARMER,
                    Math.min(availableSlots, Math.max(currentSpawnCount * 2, 6)));
            }
            return;
        }

        if (wave == 3) {
            int mode = pick % 3;
            if (mode == 0) {
                spawnSwarmerStampede(pTransform, pVel, availableSlots);
            } else if (mode == 1) {
                spawnRing(pTransform, EnemyType.STANDARD, ringBurstCount);
            } else {
                spawnPincerFormation(pTransform, pVel, EnemyType.STANDARD,
                    Math.min(availableSlots, Math.max(currentSpawnCount * 2, 10)));
            }
            return;
        }

        int mode = pick % 4;
        if (mode == 0) {
            spawnSwarmerStampede(pTransform, pVel, availableSlots);
        } else if (mode == 1) {
            spawnRing(pTransform, EnemyType.STANDARD, ringBurstCount);
        } else if (mode == 2) {
            spawnPincerFormation(pTransform, pVel, EnemyType.STANDARD,
                Math.min(availableSlots, Math.max(currentSpawnCount * 2, 12)));
        } else if (canSpawnTank()) {
            spawnTankPhalanx(pTransform, pVel, Math.max(currentSpawnCount, 8), availableSlots);
        } else {
            spawnRing(pTransform, EnemyType.STANDARD, ringBurstCount);
        }
    }

    // ── Formations & Relocation ─────────────────────────────────────

    private void relocateStrandedEnemies(TransformComponent pTransform, VelocityComponent pVel) {
        float halfW = config.viewportWidth / 2f + config.spawnMargin;
        float halfH = config.viewportHeight / 2f + config.spawnMargin;
        float factor = config.enemyRelocateDistanceFactor;
        float maxDistSq = (halfW * halfW + halfH * halfH) * factor * factor;

        for (int i = 0, n = currentEnemies.size(); i < n; i++) {
            Entity e = currentEnemies.get(i);
            if (Mappers.enemy.get(e).isStampede) continue;

            TransformComponent t = Mappers.transform.get(e);
            float dx = t.x - pTransform.x;
            float dy = t.y - pTransform.y;
            if (dx * dx + dy * dy > maxDistSq) {
                Vector2 pos = calculateSpawnPosition(pTransform, getForwardOrRandomAngle(pVel, 70f));
                t.x = pos.x;
                t.y = pos.y;
                t.prevX = pos.x;
                t.prevY = pos.y;
            }
        }
    }

    private void spawnPincerFormation(TransformComponent pTransform, VelocityComponent pVel,
                                      EnemyType type, int count) {
        float a0;
        float a1;
        if (isPlayerMoving(pVel)) {
            float moveAngle = MathUtils.atan2(pVel.y, pVel.x) * MathUtils.radiansToDegrees;
            a0 = moveAngle + 65f;
            a1 = moveAngle - 65f;
        } else {
            a0 = MathUtils.random(0f, 360f);
            a1 = a0 + 180f;
        }
        spawnClusters(pTransform, type, count, a0, a1, 2, config.clusterRadius);
    }

    private void spawnTankPhalanx(TransformComponent pTransform, VelocityComponent pVel,
                                  int baseCount, int availableSlots) {
        float baseAngle = getForwardOrRandomAngle(pVel, 35f);
        int tanks = Math.min(availableSlots, MathUtils.clamp(baseCount / 4, 1, 4));
        spawnArc(pTransform, EnemyType.TANK, tanks, baseAngle, 12f);

        int escorts = Math.min(availableSlots - tanks, Math.max(3, baseCount / 2));
        if (escorts > 0) {
            spawnClusters(pTransform, EnemyType.STANDARD, escorts,
                baseAngle, baseAngle, 1, config.clusterRadius * 1.4f);
        }
    }

    private void spawnSwarmerStampede(TransformComponent pTransform, VelocityComponent pVel, int availableSlots) {
        int count = Math.min(availableSlots, Math.min(8 + lastProcessedWave * 2, 36));
        float spawnAngle = getForwardOrRandomAngle(pVel, 85f);
        Vector2 c = calculateSpawnPosition(pTransform, spawnAngle);
        float cx = c.x;
        float cy = c.y;

        float targetX = pTransform.x + (pVel != null ? pVel.x * 0.4f : 0f);
        float targetY = pTransform.y + (pVel != null ? pVel.y * 0.4f : 0f);
        float dx = targetX - cx;
        float dy = targetY - cy;
        float lenSq = dx * dx + dy * dy;

        float dirX;
        float dirY;
        if (lenSq > 0.001f) {
            float invLen = 1f / (float) Math.sqrt(lenSq);
            dirX = dx * invLen;
            dirY = dy * invLen;
        } else {
            dirX = -MathUtils.cosDeg(spawnAngle);
            dirY = -MathUtils.sinDeg(spawnAngle);
        }
        float perpX = -dirY;
        float perpY = dirX;

        for (int i = 0; i < count; i++) {
            float along = MathUtils.random(-50f, 50f);
            float across = MathUtils.random(-85f, 85f);
            entityFactory.createStampedeEnemy(
                cx + dirX * along + perpX * across,
                cy + dirY * along + perpY * across,
                EnemyType.SWARMER, currentHpScale, currentDamageScale, dirX, dirY, 10f);
        }
    }

    private void spawnScatter(TransformComponent pTransform, EnemyType type, int count) {
        for (int i = 0; i < count; i++) {
            Vector2 pos = calculateSpawnPosition(pTransform, MathUtils.random(0f, 360f));
            entityFactory.createEnemy(pos.x, pos.y, type, currentHpScale, currentDamageScale);
        }
    }

    private void spawnArc(TransformComponent pTransform, EnemyType type, int count, float baseAngle, float stepAngle) {
        for (int i = 0; i < count; i++) {
            float angle = baseAngle + (i - (count - 1) / 2f) * stepAngle;
            Vector2 pos = calculateSpawnPosition(pTransform, angle);
            entityFactory.createEnemy(pos.x, pos.y, type, currentHpScale, currentDamageScale);
        }
    }

    private void spawnRing(TransformComponent pTransform, EnemyType type, int count) {
        if (count <= 0) return;
        float baseAngle = MathUtils.random(0f, 360f);
        float step = 360f / count;
        for (int i = 0; i < count; i++) {
            Vector2 pos = calculateSpawnPosition(pTransform, baseAngle + i * step);
            entityFactory.createEnemy(pos.x, pos.y, type, currentHpScale, currentDamageScale);
        }
    }

    private void spawnClusters(TransformComponent pTransform, EnemyType type, int count,
                               float angle0, float angle1, int clusterCount, float radius) {
        for (int i = 0; i < clusterCount; i++) {
            Vector2 center = calculateSpawnPosition(pTransform, i == 0 ? angle0 : angle1);
            clusterX[i] = center.x;
            clusterY[i] = center.y;
        }

        for (int i = 0; i < count; i++) {
            int clusterIndex = i % clusterCount;
            float jitterAngle = MathUtils.random(0f, 360f);
            float jitterDistance = MathUtils.random(0f, radius);
            float x = clusterX[clusterIndex] + MathUtils.cosDeg(jitterAngle) * jitterDistance;
            float y = clusterY[clusterIndex] + MathUtils.sinDeg(jitterAngle) * jitterDistance;
            entityFactory.createEnemy(x, y, type, currentHpScale, currentDamageScale);
        }
    }

    private Vector2 calculateSpawnPosition(TransformComponent playerTransform, float angle) {
        float dx = MathUtils.cosDeg(angle);
        float dy = MathUtils.sinDeg(angle);

        float halfWidth = config.viewportWidth / 2f;
        float halfHeight = config.viewportHeight / 2f;

        float left = playerTransform.x - halfWidth - config.spawnMargin;
        float right = playerTransform.x + halfWidth + config.spawnMargin;
        float bottom = playerTransform.y - halfHeight - config.spawnMargin;
        float top = playerTransform.y + halfHeight + config.spawnMargin;

        float distance = Float.MAX_VALUE;

        if (dx > 0f) {
            distance = Math.min(distance, (right - playerTransform.x) / dx);
        } else if (dx < 0f) {
            distance = Math.min(distance, (left - playerTransform.x) / dx);
        }

        if (dy > 0f) {
            distance = Math.min(distance, (top - playerTransform.y) / dy);
        } else if (dy < 0f) {
            distance = Math.min(distance, (bottom - playerTransform.y) / dy);
        }

        return spawnPos.set(playerTransform.x + dx * distance, playerTransform.y + dy * distance);
    }

    private float getForwardOrRandomAngle(VelocityComponent pVel, float spreadDeg) {
        if (isPlayerMoving(pVel)) {
            return MathUtils.atan2(pVel.y, pVel.x) * MathUtils.radiansToDegrees + MathUtils.random(-spreadDeg, spreadDeg);
        }
        return MathUtils.random(0f, 360f);
    }

    private boolean isPlayerMoving(VelocityComponent pVel) {
        return pVel != null && (pVel.x * pVel.x + pVel.y * pVel.y) > 100f;
    }

    private boolean canSpawnTank() {
        int total = currentEnemies.size();
        if (total < 10) return true;
        int tanks = 0;
        for (int i = 0; i < total; i++) {
            if (Mappers.enemy.get(currentEnemies.get(i)).type == EnemyType.TANK) {
                tanks++;
            }
        }
        return (float) tanks / total < config.maxTankRatio;
    }

    private EnemyType rollEnemyType() {
        int roll = MathUtils.random(1, 100);

        if (roll <= currentStandardPct) {
            return EnemyType.STANDARD;
        }
        if (roll <= currentStandardPct + currentSwarmerPct) {
            return EnemyType.SWARMER;
        }
        return EnemyType.TANK;
    }
}
