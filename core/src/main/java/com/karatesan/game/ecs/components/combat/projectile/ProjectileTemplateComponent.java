package com.karatesan.game.ecs.components.combat.projectile;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Pool;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.render.WeaponVisualType;

public class ProjectileTemplateComponent implements Component, Pool.Poolable {
    //Ricochet-----------------------------------------------
    public float ricochetChance = 0f;
    public int ricochetCount = 0;
    public float ricochetDamageRetention = 0.85f;

    //Pierce------------------------------
    public int pierceCount = 0;
    public float pierceDamageRetention = 0.85f;

    //Explosive------------------------------------
    public float explosionChance;
    public float explosionRadius;
    public float explosionDamageRatio = 0.85f;

    //knockback-----------------------------------
    public float knockbackForce;

    //homing--------------------------------------
    public int homingLevel = 0;
    public float homingRange = 0f;
    public float homingConeHalfAngleDeg = 55f;

    //arming--------------------------------------
    public float armingDistance = 0f;
    public float unarmedDamageMultiplier = 1f;

    //visuals-------------------------------------
    public VisualId projectileVisual = VisualId.BULLET_BASIC;
    public int projectileVisualTier = 0;
    public float projectileSizeMultiplier = 1f;
    public WeaponVisualType weaponVisual = WeaponVisualType.BASIC;

    //future perks

    @Override
    public void reset() {
        ricochetChance = 0f;
        ricochetCount = 0;
        ricochetDamageRetention = 0.85f;

        pierceCount = 0;
        pierceDamageRetention = 0.85f;

        explosionChance = 0f;
        explosionRadius = 0f;
        explosionDamageRatio = 0.85f;

        knockbackForce = 0f;

        homingLevel = 0;
        homingRange = 0f;
        homingConeHalfAngleDeg = 55f;

        armingDistance = 0f;
        unarmedDamageMultiplier = 1f;

        projectileVisual = VisualId.BULLET_BASIC;
        projectileVisualTier = 0;
        projectileSizeMultiplier = 1f;
        weaponVisual = WeaponVisualType.BASIC;
    }
}
