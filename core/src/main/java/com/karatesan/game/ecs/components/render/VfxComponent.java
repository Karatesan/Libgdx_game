package com.karatesan.game.ecs.components.render;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Pool.Poolable;
import com.karatesan.game.ecs.systems.render.IsoProjection;

/**
 * Data for transient procedural VFX entities managed by LifeTimeSystem.
 */
public class VfxComponent implements Component, Poolable {
    public VfxType type = VfxType.MUZZLE_FLASH;
    public Color color = Color.WHITE;
    public float endX = 0f;
    public float endY = 0f;
    public float size = 0f;
    public int tier = 1;
    public float seed = 0f;
    public WeaponVisualType weaponVisual = WeaponVisualType.BASIC;
    public float visualZ = IsoProjection.WEAPON_HOVER_Z;
    public boolean followPlayerMuzzle = false;

    @Override
    public void reset() {
        type = VfxType.MUZZLE_FLASH;
        color = Color.WHITE;
        endX = 0f;
        endY = 0f;
        size = 0f;
        tier = 1;
        seed = 0f;
        weaponVisual = WeaponVisualType.BASIC;
        visualZ = IsoProjection.WEAPON_HOVER_Z;
        followPlayerMuzzle = false;
    }
}
