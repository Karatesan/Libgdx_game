package com.karatesan.game.ecs.components.combat.hit;

import com.badlogic.ashley.core.Component;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Pool;

public class HitEventComponent implements Component, Pool.Poolable {
    public Entity target;
    public Entity source;
    public Entity attacker;

    public HitSourceType sourceType;
    public HitOutcome outcome = HitOutcome.PENDING;

    public float rawDamage;
    public float finalDamage;
    public float critChance;
    public float critMultiplier;

    public boolean crit;
    public boolean lethal;
    public boolean fromRicochet;
    public boolean fromPierce;

    public float damageBeforeArmor;
    public float hpBeforeHit;

    public float x;
    public float y;
    public int procDepth;

    public boolean canTriggerProcs() {
        return procDepth == 0;
    }

    @Override
    public void reset() {
        target = null;
        source = null;
        attacker = null;

        sourceType = null;
        outcome = HitOutcome.PENDING;

        rawDamage = 0f;
        finalDamage = 0f;
        critChance = 0f;
        critMultiplier = 0f;

        crit = false;
        lethal = false;
        fromRicochet = false;
        fromPierce = false;

        damageBeforeArmor = 0f;
        hpBeforeHit = 0f;

        x = 0f;
        y = 0f;
        procDepth = 0;
    }

    @Override
    public String toString() {
        return "HitEventComponent{" + "target=" + target + ", source=" + source + ", attacker=" + attacker + ", sourceType=" + sourceType + ", outcome=" + outcome + ", rawDamage=" + rawDamage + ", finalDamage=" + finalDamage + ", crit=" + crit + ", lethal=" + lethal + ", x=" + x + ", y=" + y + ", procDepth=" + procDepth + '}';
    }
}
