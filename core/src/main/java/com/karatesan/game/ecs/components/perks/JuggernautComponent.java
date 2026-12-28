package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.IntFloatMap;
import com.badlogic.gdx.utils.Pool;

public class JuggernautComponent implements PerkComponent, CooldownTickable, Pool.Poolable {

    public float minSpeedRatio;
    public float cooldown;
    public float knockbackForce;
    public float baseDamage;
    public float armorScaling;

    public float elapsedTime;
    public final IntFloatMap nextHitTimeByEnemyId = new IntFloatMap(64);

    @Override
    public void tickCooldowns(float deltaTime) {
        elapsedTime += deltaTime;
    }

    @Override
    public void reset() {
        minSpeedRatio = 0f;
        cooldown = 0f;
        knockbackForce = 0f;
        baseDamage = 0f;
        armorScaling = 0f;
        elapsedTime = 0f;
        nextHitTimeByEnemyId.clear();
    }
}
