package com.karatesan.game.ecs.components.perks;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

public class OmegaProtocolComponent implements PerkComponent, Pool.Poolable {
    public String sourceId = "omega_protocol";
    public float interval;
    public float buffDuration;
    public int buffCount;
    public Array<Buff> buffPool = new Array<>();
    public float timer;
    public float activeBuffTimer;
    public boolean buffsActive;

    @Override
    public void reset() {
        sourceId = "omega_protocol";
        interval = 0f;
        buffDuration = 0f;
        buffCount = 0;
        buffPool.clear();
        timer = 0f;
        activeBuffTimer = 0f;
        buffsActive = false;
    }
}
