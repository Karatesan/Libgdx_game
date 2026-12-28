package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool.Poolable;
import com.karatesan.game.ecs.systems.render.IsoProjection;

public class BulletComponent implements Component, Poolable {
    public float range;
    public float distanceTravelled = 0f;
    public boolean isRicochet = false;
    public boolean isPierce = false;
    public ProjectileOrigin origin = ProjectileOrigin.PRIMARY;
    public boolean hasLandedHit = false;
    public float bonusKnockback = 0f;
    public float painHealOnKill = 0f;
    public boolean spawnSweepPending = false;
    public float spawnVisualZ = IsoProjection.WEAPON_HOVER_Z;
    public float visualZAge = 0f;
    public int visualSeed = 0;
    public float armingDistance = 0f;
    public float unarmedDamageMultiplier = 1f;
    public boolean armed = true;
    public float armFlashTimer = 0f;
    public boolean isSeekerMissile = false;
    public boolean warpCharged = false;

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
        spawnSweepPending = false;
        spawnVisualZ = IsoProjection.WEAPON_HOVER_Z;
        visualZAge = 0f;
        visualSeed = 0;
        armingDistance = 0f;
        unarmedDamageMultiplier = 1f;
        armed = true;
        armFlashTimer = 0f;
        isSeekerMissile = false;
        warpCharged = false;
    }
}
