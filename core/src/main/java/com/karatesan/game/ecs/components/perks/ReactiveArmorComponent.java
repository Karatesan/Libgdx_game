package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class ReactiveArmorComponent implements PerkComponent, CooldownTickable, Pool.Poolable {
    public int maxPlates;
    public int currentPlates;
    public float cooldown;
    public float minCooldownFloor;
    public float killCdr;
    public float remainingCooldown;
    public float plateRechargeElapsed;
    public float shockwaveRadius;
    public float shockwaveKnockback;

    /** Recharges plates pre-combat in PerkCooldownSystem so a plate finishing this frame can block hits. */
    @Override
    public void tickCooldowns(float deltaTime) {
        if (currentPlates < maxPlates && cooldown > 0f) {
            plateRechargeElapsed += deltaTime;
            remainingCooldown -= deltaTime;
            if (remainingCooldown <= 0f) {
                currentPlates++;
                if (currentPlates < maxPlates) {
                    remainingCooldown = cooldown;
                    plateRechargeElapsed = 0f;
                } else {
                    remainingCooldown = 0f;
                    plateRechargeElapsed = 0f;
                }
            }
        }
    }

    @Override
    public void reset() {
        maxPlates = 0;
        currentPlates = 0;
        cooldown = 0f;
        minCooldownFloor = 0f;
        killCdr = 0f;
        remainingCooldown = 0f;
        plateRechargeElapsed = 0f;
        shockwaveRadius = 0f;
        shockwaveKnockback = 0f;
    }
}
