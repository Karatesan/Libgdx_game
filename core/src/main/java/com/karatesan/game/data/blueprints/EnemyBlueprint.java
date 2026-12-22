package com.karatesan.game.data.blueprints;

import com.badlogic.gdx.graphics.Color;

public class EnemyBlueprint {

    public float maxHp = 25f;
    public float moveSpeed = 90f;
    public float hitboxRadius = 15f;
    public float visualSize = 30f;
    // Display-space visual-body projectile hitbox bounds (relative to enemy feet dispY)
    public float bodyHitRadius = 0f;
    public float bodyMinZ = 0f;
    public float bodyMaxZ = 0f;
    public float contactDamage = 15f;
    public float xpDrop = 5f;
    public String color = "FFFFFFFF";
    public transient Color parsedColor = Color.WHITE;

    // Optional wave cap & physics overrides
    public float maxScreenRatio = 0f;
    public float knockbackScale = 1f;

    // Boiler behavior
    public float fuseTriggerRadius = 0f;
    public float fuseDuration = 0f;
    public float blastRadius = 0f;
    public float blastPlayerDamage = 0f;
    public float blastEnemyHpMult = 0f;

    // Gunner behavior
    public float preferredRangeMin = 0f;
    public float preferredRangeMax = 0f;
    public float windupDuration = 0f;
    public float fireCooldown = 0f;
    public float projectileSpeed = 0f;
    public float projectileDamage = 0f;
    public float projectileRadius = 0f;
    public float projectileRange = 0f;

    // Charger behavior
    public float chargeTriggerMin = 0f;
    public float chargeTriggerMax = 0f;
    public float chargeWindup = 0f;
    public float chargeSpeed = 0f;
    public float chargeDuration = 0f;
    public float chargeDamage = 0f;
    public float chargeRecovery = 0f;
    public float chargeCooldown = 0f;
}
