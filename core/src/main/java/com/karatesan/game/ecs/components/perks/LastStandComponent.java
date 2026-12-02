package com.karatesan.game.ecs.components.perks;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

public class LastStandComponent implements Component, Pool.Poolable {
    public String sourceId;
    public float hpThreshold;
    public boolean isActive;
    public Array<Buff> buffs = new Array<>();

    @Override
    public void reset() {
        sourceId = "";
        hpThreshold = 0;
        isActive = false;
        buffs.clear();
    }
}
