package com.karatesan.game.ecs.systems.spawning;

import com.badlogic.ashley.core.*;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.ObjectMap;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.blueprints.EnemyBlueprint;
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
    private final EnemyType[] enemyTypes = EnemyType.values();
    private final int[] currentWeights = new int[EnemyType.values().length];
    private int currentTotalWeight;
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
        currentHpScale = entry.hpScale;
        currentDamageScale = entry.damageScale;

        currentTotalWeight = 0;
        for (int i = 0; i < currentWeights.length; i++) {
            currentWeights[i] = 0;
        }
        if (entry.weights != null && entry.weights.size > 0) {
            for (ObjectMap.Entry<String, Integer> kv : entry.weights.entries()) {
                if (kv.key == null || kv.value == null || kv.value <= 0) continue;
                try {
                    EnemyType t = EnemyType.valueOf(kv.key.toUpperCase());
                    currentWeights[t.ordinal()] += kv.value;
                    currentTotalWeight += kv.value;
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        if (currentTotalWeight <= 0) {
            currentWeights[EnemyType.STANDARD.ordinal()] = Math.max(0, entry.standardPct);
            currentWeights[EnemyType.SWARMER.ordinal()] = Math.max(0, entry.swarmerPct);
            currentWeights[EnemyType.TANK.ordinal()] = Math.max(0, entry.tankPct);
            currentTotalWeight = currentWeights[EnemyType.STANDARD.ordinal()]
                + currentWeights[EnemyType.SWARMER.ordinal()]
                + currentWeights[EnemyType.TANK.ordinal()];
            if (currentTotalWeight <= 0) {
                currentWeights[EnemyType.STANDARD.ordinal()] = 100;
                currentTotalWeight = 100;
            }
        }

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
        if (!canSpawnType(type)) {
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

        if (type == EnemyType.BOILER) {
            int count = Math.min(availableSlots, MathUtils.clamp(currentSpawnCount / 2, 2, 6));
            spawnClusters(pTransform, EnemyType.BOILER, count,
                getForwardOrRandomAngle(pVel, 50f), MathUtils.random(0f, 360f),
                1, config.clusterRadius * 0.85f);
            return;
        }

        if (type == EnemyType.GUNNER) {
            int count = Math.min(availableSlots, MathUtils.clamp(currentSpawnCount / 3, 2, 5));
            spawnArc(pTransform, EnemyType.GUNNER, count, getForwardOrRandomAngle(pVel, 40f), 22f);
            return;
        }

        if (type == EnemyType.CHARGER) {
            int count = Math.min(availableSlots, MathUtils.clamp(currentSpawnCount / 4, 1, 3));
            spawnPincerFormation(pTransform, pVel, EnemyType.CHARGER, count);
            int escorts = Math.min(availableSlots - count, Math.max(2, count * 2));
            if (escorts > 0) {
                spawnScatter(pTransform, EnemyType.STANDARD, escorts);
            }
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

        if (wave <= 5) {
            int mode = pick % 5;
            if (mode == 0) {
                spawnSwarmerStampede(pTransform, pVel, availableSlots);
            } else if (mode == 1 && canSpawnType(EnemyType.BOILER)) {
                spawnBoilerClusterRush(pTransform, pVel, availableSlots);
            } else if (mode == 2) {
                spawnRing(pTransform, EnemyType.STANDARD, ringBurstCount);
            } else if (mode == 3 && canSpawnType(EnemyType.TANK)) {
                spawnTankPhalanx(pTransform, pVel, Math.max(currentSpawnCount, 8), availableSlots);
            } else {
                spawnPincerFormation(pTransform, pVel, EnemyType.STANDARD,
                    Math.min(availableSlots, Math.max(currentSpawnCount * 2, 12)));
            }
            return;
        }

        if (wave <= 7) {
            int mode = pick % 6;
            if (mode == 0) {
                spawnSwarmerStampede(pTransform, pVel, availableSlots);
            } else if (mode == 1 && canSpawnType(EnemyType.BOILER)) {
                spawnBoilerClusterRush(pTransform, pVel, availableSlots);
            } else if (mode == 2 && canSpawnType(EnemyType.GUNNER)) {
                spawnGunnerFiringLine(pTransform, pVel, availableSlots);
            } else if (mode == 3) {
                spawnRing(pTransform, EnemyType.STANDARD, ringBurstCount);
            } else if (mode == 4 && canSpawnType(EnemyType.TANK)) {
                spawnTankPhalanx(pTransform, pVel, Math.max(currentSpawnCount, 8), availableSlots);
            } else {
                spawnPincerFormation(pTransform, pVel, EnemyType.STANDARD,
                    Math.min(availableSlots, Math.max(currentSpawnCount * 2, 12)));
            }
            return;
        }

        int mode = pick % 7;
        if (mode == 0) {
            spawnSwarmerStampede(pTransform, pVel, availableSlots);
        } else if (mode == 1 && canSpawnType(EnemyType.BOILER)) {
            spawnBoilerClusterRush(pTransform, pVel, availableSlots);
        } else if (mode == 2 && canSpawnType(EnemyType.GUNNER)) {
            spawnGunnerFiringLine(pTransform, pVel, availableSlots);
        } else if (mode == 3 && canSpawnType(EnemyType.CHARGER)) {
            spawnChargerBlitz(pTransform, pVel, availableSlots);
        } else if (mode == 4) {
            spawnRing(pTransform, EnemyType.STANDARD, ringBurstCount);
        } else if (mode == 5 && canSpawnType(EnemyType.TANK)) {
            spawnTankPhalanx(pTransform, pVel, Math.max(currentSpawnCount, 8), availableSlots);
        } else {
            spawnRing(pTransform, EnemyType.STANDARD, ringBurstCount);
        }
    }

    private void spawnBoilerClusterRush(TransformComponent pTransform, VelocityComponent pVel, int availableSlots) {
        int boilers = Math.min(availableSlots, MathUtils.clamp(4 + lastProcessedWave / 3, 4, 8));
        float angle = getForwardOrRandomAngle(pVel, 45f);
        spawnClusters(pTransform, EnemyType.BOILER, boilers, angle, angle, 1, config.clusterRadius * 0.75f);
        int escorts = Math.min(availableSlots - boilers, MathUtils.clamp(4 + lastProcessedWave / 5, 4, 6));
        if (escorts > 0) {
            spawnClusters(pTransform, EnemyType.STANDARD, escorts, angle, angle, 1, config.clusterRadius * 1.4f);
        }
    }

    private void spawnGunnerFiringLine(TransformComponent pTransform, VelocityComponent pVel, int availableSlots) {
        int gunners = Math.min(availableSlots, MathUtils.clamp(4 + lastProcessedWave / 4, 4, 7));
        float angle = getForwardOrRandomAngle(pVel, 40f);
        spawnArc(pTransform, EnemyType.GUNNER, gunners, angle, 18f);
    }

    private void spawnChargerBlitz(TransformComponent pTransform, VelocityComponent pVel, int availableSlots) {
        int chargers = Math.min(availableSlots, MathUtils.clamp(2 + lastProcessedWave / 5, 2, 4));
        spawnPincerFormation(pTransform, pVel, EnemyType.CHARGER, chargers);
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

    private boolean canSpawnType(EnemyType type) {
        EnemyBlueprint bp = entityFactory.getEnemyBlueprint(type);
        float maxRatio = bp != null ? bp.maxScreenRatio : 0f;
        if (maxRatio <= 0f && type == EnemyType.TANK) {
            maxRatio = config.maxTankRatio;
        }
        int total = currentEnemies.size();
        if (maxRatio <= 0f || total < 10) return true;
        int count = 0;
        for (int i = 0; i < total; i++) {
            if (Mappers.enemy.get(currentEnemies.get(i)).type == type) {
                count++;
            }
        }
        return (float) count / total < maxRatio;
    }

    private EnemyType rollEnemyType() {
        if (currentTotalWeight <= 0) return EnemyType.STANDARD;
        int roll = MathUtils.random(1, currentTotalWeight);
        int accum = 0;
        for (int i = 0; i < currentWeights.length; i++) {
            accum += currentWeights[i];
            if (roll <= accum) {
                return enemyTypes[i];
            }
        }
        return EnemyType.STANDARD;
    }
}
