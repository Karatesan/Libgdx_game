package com.karatesan.game.ecs.components.perks;

import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;

public class AssassinsMarkComponent implements PerkComponent, CooldownTickable, Pool.Poolable {

    public static final String SOURCE_ID = "assassins_mark";
    public float markDuration;
    public float markExpireCooldown;
    public float markRange;
    public float markBonusCritChance;
    public float markBonusCritMult;
    public float focusDuration;
    public float focusCritChanceBonus;
    public float vitalBurstRadius;
    public float vitalBurstDamagePercent;

    public Entity markedTarget;
    public int markedEntityId;
    public float markTimer;
    public float markCooldownTimer;
    public float focusTimer;

    @Override
    public void tickCooldowns(float deltaTime) {
        markCooldownTimer = CooldownTickable.countdown(markCooldownTimer, deltaTime);
    }

    @Override
    public void reset() {
        markDuration = 0f;
        markExpireCooldown = 0f;
        markRange = 0f;
        markBonusCritChance = 0f;
        markBonusCritMult = 0f;
        focusDuration = 0f;
        focusCritChanceBonus = 0f;
        vitalBurstRadius = 0f;
        vitalBurstDamagePercent = 0f;
        markedTarget = null;
        markedEntityId = 0;
        markTimer = 0f;
        markCooldownTimer = 0f;
        focusTimer = 0f;
    }
}
