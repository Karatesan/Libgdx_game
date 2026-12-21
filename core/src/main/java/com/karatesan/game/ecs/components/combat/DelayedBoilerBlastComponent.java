package com.karatesan.game.ecs.components.combat;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;

/**
 * Queued detonation for a Volatile Boiler (immediate on player kill/fuse end,
 * or 0.10s staggered domino ripple on chain-killed Boilers).
 */
public class DelayedBoilerBlastComponent implements Component, Pool.Poolable {

    public float delayTimer = 0f;
    public float maxDelay = 0f;
    public float blastRadius = 0f;
    public float playerDamage = 0f;
    public float enemyDamage = 0f;
    public int chainDepth = 1;
    public int excludedEnemyId = 0;
    public Entity creditAttacker = null;

    @Override
    public void reset() {
        delayTimer = 0f;
        maxDelay = 0f;
        blastRadius = 0f;
        playerDamage = 0f;
        enemyDamage = 0f;
        chainDepth = 1;
        excludedEnemyId = 0;
        creditAttacker = null;
    }
}
