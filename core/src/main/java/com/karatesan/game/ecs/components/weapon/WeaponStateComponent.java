package com.karatesan.game.ecs.components.weapon;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;
import com.karatesan.game.ecs.components.perks.OverchargeComponent;
import com.karatesan.game.ecs.components.perks.PainEngineComponent;

public class WeaponStateComponent implements Component, Pool.Poolable {
    public float shootTimer;
    public boolean isShooting = false;
    public float recoilTimer = 0f;
    public float recoilDuration = 0.09f;
    public float barrelHeat = 0f;
    public float coolSmokeTimer = 0f;
    public int shotSequence = 0;
    public int currentAmmo = 0;
    public float reloadStartTimer = 0f;
    public float shellReloadTimer = 0f;
    public boolean ammoInitialized = false;
    public float chargeProgress = 0f;
    public boolean wasShooting = false;
    public boolean isCharging = false;
    public boolean overheated = false;
    public boolean inRedline = false;

    public int salvoRemaining = 0;
    public int salvoTotal = 0;
    public int salvoNextIndex = 0;
    public float salvoTimer = 0f;
    public int salvoMegaIndex = 0;
    public int salvoVisualSeedBase = 0;
    public float salvoDamageMult = 1f;
    public int salvoPierceOverride = -1;
    public float salvoBonusCrit = 0f;
    public OverchargeComponent salvoOvercharge = null;
    public PainEngineComponent salvoPain = null;
    public float salvoKineticCharge = 0f;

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
        reloadStartTimer = 0f;
        shellReloadTimer = 0f;
        ammoInitialized = false;
        chargeProgress = 0f;
        wasShooting = false;
        isCharging = false;
        overheated = false;
        inRedline = false;
        resetSalvo();
    }

    public void resetSalvo() {
        salvoRemaining = 0;
        salvoTotal = 0;
        salvoNextIndex = 0;
        salvoTimer = 0f;
        salvoMegaIndex = 0;
        salvoVisualSeedBase = 0;
        salvoDamageMult = 1f;
        salvoPierceOverride = -1;
        salvoBonusCrit = 0f;
        salvoOvercharge = null;
        salvoPain = null;
        salvoKineticCharge = 0f;
    }
}
