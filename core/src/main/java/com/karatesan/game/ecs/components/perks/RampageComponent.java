package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Pool;

public class RampageComponent implements PerkComponent, Pool.Poolable {
    public String sourceId = "rampage";
    public String stackStat;
    public float stackValue;
    public int maxStacks;
    public float decayDuration;
    public String maxStackBonusStat;
    public float maxStackBonusValue;
    public int currentStacks;
    public float decayTimer;

    @Override
    public void reset() {
        sourceId = "rampage";
        stackStat = null;
        stackValue = 0f;
        maxStacks = 0;
        decayDuration = 0f;
        maxStackBonusStat = null;
        maxStackBonusValue = 0f;
        currentStacks = 0;
        decayTimer = 0f;
    }
}
