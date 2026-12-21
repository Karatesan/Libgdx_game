package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;
import com.karatesan.game.ecs.factory.EnemyType;

/**
 * Pooled enemy-fired projectile kept separate from player {@link BulletComponent}
 * so player projectile perks never affect enemy shots.
 */
public class EnemyProjectileComponent implements Component, Pool.Poolable {

    public float damage = 0f;
    public float remainingRange = 0f;
    public EnemyType sourceEnemyType = EnemyType.GUNNER;
    public Entity sourceEnemy = null;

    @Override
    public void reset() {
        damage = 0f;
        remainingRange = 0f;
        sourceEnemyType = EnemyType.GUNNER;
        sourceEnemy = null;
    }
}
