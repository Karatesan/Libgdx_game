package com.karatesan.game.ecs.components.combat.hit;

public enum HitOutcome {
    PENDING,
    INVALID,
    DODGED,
    BLOCKED,
    IMMUNE,
    DAMAGED,
    KILLED
}
