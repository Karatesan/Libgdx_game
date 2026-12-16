package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.event.StatsRecalculationFlag;
import com.karatesan.game.ecs.components.perks.Buff;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;
import com.karatesan.game.ecs.systems.economy.StatRecalculationSystem;

public final class RuntimeBuffHelper {

    private RuntimeBuffHelper() {}

    public static void flagRecalc(Entity player, Engine engine) {
        if (!Mappers.recalcFlag.has(player)) {
            player.add(engine.createComponent(StatsRecalculationFlag.class));
        }
    }

    public static void flushRecalc(Entity player, Engine engine) {
        StatRecalculationSystem recalcSystem = engine.getSystem(StatRecalculationSystem.class);
        if (recalcSystem != null) {
            recalcSystem.recalculateIfFlagged(player);
        }
    }

    public static void clearSource(Entity player, String sourceId, Engine engine) {
        RuntimeStatBuffsComponent runtimeBuffs = Mappers.runtimeBuffs.get(player);
        if (runtimeBuffs == null) return;

        runtimeBuffs.removeBySource(sourceId);
        flagRecalc(player, engine);
    }

    public static void replaceSource(Entity player, String sourceId, Array<Buff> buffs, float scale, Engine engine) {
        RuntimeStatBuffsComponent runtimeBuffs = Mappers.runtimeBuffs.get(player);
        if (runtimeBuffs == null) return;

        runtimeBuffs.removeBySource(sourceId);
        if (scale > 0f && buffs != null) {
            for (int i = 0; i < buffs.size; i++) {
                Buff b = buffs.get(i);
                runtimeBuffs.setBuff(sourceId, b.stat, b.value * scale);
            }
        }
        flagRecalc(player, engine);
    }
}
