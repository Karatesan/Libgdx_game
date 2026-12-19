package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class ReactiveArmorComponent implements PerkComponent, Pool.Poolable {
    public int maxPlates;
    public int currentPlates;
    public float cooldown;
    public float minCooldownFloor;
    public float killCdr;
    public float remainingCooldown;
    public float plateRechargeElapsed;
    public float shockwaveRadius;
    public float shockwaveKnockback;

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
