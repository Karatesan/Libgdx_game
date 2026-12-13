package com.karatesan.game.data.perk;

import com.badlogic.gdx.utils.ObjectSet;

/**
 * Single source of truth for stat and trait keys read by StatRecalculationSystem.
 */
public final class StatKeys {
    private StatKeys() {}

    public static final ObjectSet<String> STATS = ObjectSet.with(
        "minDamage", "maxDamage", "fireCooldownPenalty", "fireRateBonus", "projectileCount",
        "spreadAngle", "inaccuracy", "projectileSpeed", "range", "critChance", "critMultiplier",
        "damageMultiplier", "armor", "dodgeChance", "pickupRadius", "xpMultiplier",
        "luck", "moveSpeedMultiplier", "pierceDamageRetention", "ricochetDamageRetention",
        "explosionRadiusMultiplier", "explosionDamageRatio", "knockbackForce",
        "maxHp", "hpRegen", "hpRegenMultiplier"
    );

    public static final ObjectSet<String> TRAITS = ObjectSet.with(
        "PIERCE", "RICOCHET_CHANCE", "RICOCHET_COUNT", "EXPLOSION_CHANCE", "EXTRA_PERK_CHOICE",
        "RAILGUN_VISUAL"
    );

    public static final ObjectSet<String> PLANNED_STATS = ObjectSet.with(
        "homingRange"
    );

    public static final ObjectSet<String> PLANNED_TRAITS = ObjectSet.with(
        "HOMING"
    );

    public static final ObjectSet<String> ON_ACQUIRE_EFFECTS = ObjectSet.with(
        "GRANT_REROLL", "GRANT_BANISH"
    );
}
