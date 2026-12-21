package com.karatesan.game.ecs.factory;

public enum EnemyType {
    STANDARD, // Medium speed, medium health
    SWARMER,  // Very fast, low health, small hitbox (Creates panic)
    TANK,     // Very slow, massive health, huge hitbox (Acts as a meat-shield)
    BOILER,   // Volatile chain-detonator (W4+)
    GUNNER,   // Mid-range molten slag shooter (W6+)
    CHARGER   // Telegraphed bulldozer rammer (W8+)
}
