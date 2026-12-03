package com.karatesan.game.ecs.components.combat;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;

public class DamagePayloadComponent implements Component, Pool.Poolable {
    public Entity owner;

    public float baseDamage;
    public float currentDamage;

    public float critChance;
    public float critMultiplier;
    public int procDepth;

    public boolean canTriggerProcs() {
        return procDepth == 0;
    }

    @Override
    public void reset() {
        owner = null;
        baseDamage = 0f;
        currentDamage = 0f;
        critChance = 0f;
        critMultiplier = 1f;
        procDepth = 0;
    }
}
