package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

public class FocusFireComponent implements PerkComponent, Pool.Poolable {
    public String sourceId = "focus_fire";
    public float tickInterval;
    public int maxStacks;
    public boolean resetOnMove;
    public int retainStacksForShots;
    public Array<Buff> stackBuffs = new Array<>();
    public int currentStacks;
    public float stillTimer;
    public boolean movingWithRetainedStacks;
    public int retainedShotsRemaining;

    @Override
    public void reset() {
        sourceId = "focus_fire";
        tickInterval = 0f;
        maxStacks = 0;
        resetOnMove = false;
        retainStacksForShots = 0;
        stackBuffs.clear();
        currentStacks = 0;
        stillTimer = 0f;
        movingWithRetainedStacks = false;
        retainedShotsRemaining = 0;
    }
}
