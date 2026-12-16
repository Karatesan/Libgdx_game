package com.karatesan.game.ecs.components.tag;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;
import com.karatesan.game.ecs.factory.EnemyType;

public class EnemyComponent implements Component, Pool.Poolable {

    public EnemyType type = EnemyType.STANDARD;
    public int entityId;
    public boolean isStampede = false;
    public float stampedeDirX = 0f;
    public float stampedeDirY = 0f;
    public float leadFactor = 0f;
    public float trailDamageCooldown = 0f;
    public float slowPercent = 0f;
    public float slowTimer = 0f;

    @Override
    public void reset() {
        type = EnemyType.STANDARD;
        entityId = 0;
        isStampede = false;
        stampedeDirX = 0f;
        stampedeDirY = 0f;
        leadFactor = 0f;
        trailDamageCooldown = 0f;
        slowPercent = 0f;
        slowTimer = 0f;
    }
}
