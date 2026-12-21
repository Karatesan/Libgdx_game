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

    @Override
    public void reset() {
        shootTimer = 0;
        isShooting = false;
        recoilTimer = 0f;
        recoilDuration = 0.09f;
        barrelHeat = 0f;
        coolSmokeTimer = 0f;
        shotSequence = 0;
    }
}
