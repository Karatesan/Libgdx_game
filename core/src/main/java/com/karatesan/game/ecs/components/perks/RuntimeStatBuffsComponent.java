package com.karatesan.game.ecs.components.perks;

import com.badlogic.ashley.core.Component;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;

public class RuntimeStatBuffsComponent implements Component, Pool.Poolable {
    public Array<Buff> activeBuffs = new Array<>();

    public boolean setBuff(String sourceId, String stat, float value) {
        for (int i = 0; i < activeBuffs.size; i++) {
            Buff buff = activeBuffs.get(i);
            if (sourceId.equals(buff.sourceId) && stat.equals(buff.stat)) {
                if (Float.compare(buff.value, value) == 0) {
                    return false;
                }
                buff.value = value;
                return true;
            }
        }
        activeBuffs.add(new Buff(sourceId, value, stat));
        return true;
    }

    public void removeBySource(String sourceId) {
        for (int i = activeBuffs.size - 1; i >= 0; i--) {
            if (sourceId.equals(activeBuffs.get(i).sourceId)) {
                activeBuffs.removeIndex(i);
            }
        }
    }

    @Override
    public void reset() {
        activeBuffs.clear();
    }
}
