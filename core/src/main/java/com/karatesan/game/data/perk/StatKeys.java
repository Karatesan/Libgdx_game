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
        "damageMultiplier", "armor", "armorMultiplier", "dodgeChance", "pickupRadius", "xpMultiplier",
        "luck", "moveSpeedMultiplier", "playerSizeMultiplier", "pierceDamageRetention", "ricochetDamageRetention",
        "explosionRadiusMultiplier", "explosionDamageRatio", "knockbackForce", "homingRange",
        "maxHp", "hpRegen", "hpRegenMultiplier", "projectileSizeMultiplier"
    );

    public static final ObjectSet<String> TRAITS = ObjectSet.with(
        "PIERCE", "RICOCHET_CHANCE", "RICOCHET_COUNT", "EXPLOSION_CHANCE", "EXTRA_PERK_CHOICE",
        "RAILGUN_VISUAL", "HOMING", "SIEGE_CANNON_VISUAL"
    );

    public static final ObjectSet<String> PLANNED_STATS = new ObjectSet<>();

    public static final ObjectSet<String> PLANNED_TRAITS = new ObjectSet<>();

    public static final ObjectSet<String> ON_ACQUIRE_EFFECTS = ObjectSet.with(
        "GRANT_REROLL", "GRANT_BANISH"
    );
}
