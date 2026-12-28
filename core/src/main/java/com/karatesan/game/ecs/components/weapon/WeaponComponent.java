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

    // Archetype mechanic configs (populated by StatRecalculationSystem)
    public int maxAmmo = 0;
    public float shellReloadStartDelay = 0f;
    public float shellReloadInterval = 0f;
    public boolean chargeEnabled = false;
    public float chargeDuration = 0f;
    public float fullChargeDamageMultiplier = 1f;
    public float chargeMoveSpeedMultiplier = 1f;
    public boolean heatEnabled = false;
    public float heatPerShot = 0f;
    public float redlineThreshold = 0.65f;
    public float redlineFireRateBonus = 0f;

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
        maxAmmo = 0;
        shellReloadStartDelay = 0f;
        shellReloadInterval = 0f;
        chargeEnabled = false;
        chargeDuration = 0f;
        fullChargeDamageMultiplier = 1f;
        chargeMoveSpeedMultiplier = 1f;
        heatEnabled = false;
        heatPerShot = 0f;
        redlineThreshold = 0.65f;
        redlineFireRateBonus = 0f;
    }
}
