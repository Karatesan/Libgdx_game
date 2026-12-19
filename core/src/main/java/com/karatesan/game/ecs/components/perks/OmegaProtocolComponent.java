package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Pool;

/**
 * Holds configuration and runtime cycling state for the redesigned Omega Protocol perk.
 */
public class OmegaProtocolComponent implements PerkComponent, Pool.Poolable {

    public enum OmegaMode {
        PRISM,
        LANCE,
        REACTOR;

        public OmegaMode next() {
            OmegaMode[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    public static final float PRISM_ORBIT_RADIUS = 46f;

    public float activeDuration;
    public float cooldownDuration;

    public int prismCount;
    public float prismDamagePercent;
    public boolean prismInheritCrit;

    public float lanceInterval;
    public float lanceRadius;
    public float lanceDamagePercent;
    public boolean lanceCanCrit;

    public float reactorRadius;
    public float reactorDpsPercent;
    public float reactorNovaRadius;
    public float reactorNovaDamagePercent;
    public float reactorNovaKnockback;
    public float reactorNovaStunDuration;

    public OmegaMode currentMode = OmegaMode.PRISM;
    public boolean active;
    public float stateTimer;
    public float tickTimer;
    public float orbitAngle;

    public float prismAngle(int index) {
        return orbitAngle + (MathUtils.PI2 * index / prismCount);
    }

    @Override
    public void reset() {
        activeDuration = 0f;
        cooldownDuration = 0f;

        prismCount = 0;
        prismDamagePercent = 0f;
        prismInheritCrit = false;

        lanceInterval = 0f;
        lanceRadius = 0f;
        lanceDamagePercent = 0f;
        lanceCanCrit = false;

        reactorRadius = 0f;
        reactorDpsPercent = 0f;
        reactorNovaRadius = 0f;
        reactorNovaDamagePercent = 0f;
        reactorNovaKnockback = 0f;
        reactorNovaStunDuration = 0f;

        currentMode = OmegaMode.PRISM;
        active = false;
        stateTimer = 0f;
        tickTimer = 0f;
        orbitAngle = 0f;
    }
}
