package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool.Poolable;

public class BulletComponent implements Component, Poolable {
    public float range;
    public float distanceTravelled = 0f;
    public boolean isRicochet = false;
    public boolean isPierce = false;
    public ProjectileOrigin origin = ProjectileOrigin.PRIMARY;
    public boolean hasLandedHit = false;
    public float bonusKnockback = 0f;
    public float painHealOnKill = 0f;

    @Override
    public void reset() {
        range = 0f;
        distanceTravelled = 0f;
        isRicochet = false;
        isPierce = false;
        origin = ProjectileOrigin.PRIMARY;
        hasLandedHit = false;
        bonusKnockback = 0f;
        painHealOnKill = 0f;
    }
}
