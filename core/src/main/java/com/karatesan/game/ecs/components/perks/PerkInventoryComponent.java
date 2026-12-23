package com.karatesan.game.ecs.components.perks;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectIntMap;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.Pool;

public class PerkInventoryComponent implements Component, Pool.Poolable {
    public final ObjectIntMap<String> acquiredPerks = new ObjectIntMap<>();
    public final Array<String> acquisitionOrder = new Array<>();
    public final ObjectSet<String> banished = new ObjectSet<>();
    public final ObjectSet<String> guaranteedOffersShown = new ObjectSet<>();
    public int rerolls;
    public int banishes;

    public int getLevel(String perkId) {
        return acquiredPerks.get(perkId, 0);
    }

    public boolean isMaxed(String perkId, int maxLevel) {
        return getLevel(perkId) >= maxLevel;
    }

    public boolean isBanished(String perkId) {
        return banished.contains(perkId);
    }

    @Override
    public void reset() {
        acquiredPerks.clear();
        acquisitionOrder.clear();
        banished.clear();
        guaranteedOffersShown.clear();
        rerolls = 0;
        banishes = 0;
    }
}
