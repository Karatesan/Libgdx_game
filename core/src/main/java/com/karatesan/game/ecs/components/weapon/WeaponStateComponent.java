package com.karatesan.game.ecs.components.weapon;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;

public class WeaponStateComponent implements Component, Pool.Poolable {
    public float shootTimer;
    public boolean isShooting = false;
    public float recoilTimer = 0f;
    public float recoilDuration = 0.09f;
    public float barrelHeat = 0f;
    public float coolSmokeTimer = 0f;
    public int shotSequence = 0;
    public int currentAmmo = 0;
    public float shellReloadTimer = 0f;
    public boolean ammoInitialized = false;
    public float chargeProgress = 0f;
    public boolean wasShooting = false;
    public boolean isCharging = false;
    public boolean overheated = false;
    public boolean inRedline = false;

    @Override
    public void reset() {
        shootTimer = 0;
        isShooting = false;
        recoilTimer = 0f;
        recoilDuration = 0.09f;
        barrelHeat = 0f;
        coolSmokeTimer = 0f;
        shotSequence = 0;
        currentAmmo = 0;
        shellReloadTimer = 0f;
        ammoInitialized = false;
        chargeProgress = 0f;
        wasShooting = false;
        isCharging = false;
        overheated = false;
        inRedline = false;
    }
}
