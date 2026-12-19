package com.karatesan.game.ecs.components.weapon;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool.Poolable;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;

public class WeaponComponent implements Component, Poolable {
    public float minDamage;
    public float maxDamage;
    public float fireCooldown;
    public int projectileCount = 1;
    public float spreadAngle = 0;
    public float inaccuracy = 0;
    public float projectileSpeed;
    public float range;

    public static float averageDamage(WeaponComponent weapon, OffensiveStatsComponent offense) {
        if (weapon == null || offense == null) return 0f;
        return 0.5f * (weapon.minDamage + weapon.maxDamage) * offense.damageMultiplier;
    }

    @Override
    public void reset() {
        minDamage = 0f;
        maxDamage = 0f;
        fireCooldown = 0f;
        projectileCount = 1;
        spreadAngle = 0f;
        inaccuracy = 0f;
        projectileSpeed = 0f;
        range = 0f;
    }
}
