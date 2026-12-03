package com.karatesan.game.ecs.logic.combat;

import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;

/**
 * Shared damage formulas for secondary damage sources (fragments, darts, ring bullets, trails).
 * Explosions remain separate and scale from the triggering hit's final damage.
 */
public final class CombatDamageHelper {

    private CombatDamageHelper() {
    }

    /**
     * Returns average weapon damage: {@code ((minDamage + maxDamage) / 2) * damageMultiplier}.
     */
    public static float averageWeaponDamage(WeaponComponent weapon, OffensiveStatsComponent offense) {
        if (weapon == null || offense == null) {
            return 0f;
        }
        return ((weapon.minDamage + weapon.maxDamage) * 0.5f) * offense.damageMultiplier;
    }

    /**
     * Returns expected weapon DPS: {@code averageWeaponDamage * (1 / fireCooldown) * projectileCount}.
     */
    public static float weaponDps(WeaponComponent weapon, OffensiveStatsComponent offense) {
        if (weapon == null || offense == null || weapon.fireCooldown <= 0f) {
            return 0f;
        }
        return averageWeaponDamage(weapon, offense) * (1f / weapon.fireCooldown) * Math.max(1, weapon.projectileCount);
    }
}
