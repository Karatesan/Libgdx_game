package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.event.StatsRecalculationFlag;
import com.karatesan.game.ecs.components.perks.Buff;
import com.karatesan.game.ecs.components.perks.LastStandComponent;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class LastStandPerkSystem extends EntitySystem implements PausableSystem {

    private static final float HYSTERESIS_BUFFER = 0.03f;

    private GameContext context;

    public LastStandPerkSystem(GameContext context) {
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        LastStandComponent lastStand = Mappers.lastStand.get(player);
        if (lastStand == null) return;

        HealthComponent health = Mappers.health.get(player);
        RuntimeStatBuffsComponent runtimeStatBuffsComponent = Mappers.runtimeBuffs.get(player);
        if (health == null || runtimeStatBuffsComponent == null || health.maxHp <= 0f) return;

        float hpRatio = health.currentHp / health.maxHp;
        boolean previousState = lastStand.isActive;
        lastStand.isActive = previousState
            ? hpRatio <= lastStand.hpThreshold + HYSTERESIS_BUFFER
            : hpRatio <= lastStand.hpThreshold;

        //nothing changed, no need to process anything
        if (previousState == lastStand.isActive) {
            return;
        }

        //state changed
        if (!Mappers.recalcFlag.has(player)) {
            player.add(getEngine().createComponent(StatsRecalculationFlag.class));
        }

        if (lastStand.isActive) {
            runtimeStatBuffsComponent.removeBySource(lastStand.sourceId);
            for (int i = 0; i < lastStand.buffs.size; i++) {
                Buff b = lastStand.buffs.get(i);
                runtimeStatBuffsComponent.setBuff(b.sourceId, b.stat, b.value);
            }
        } else {
            runtimeStatBuffsComponent.removeBySource(lastStand.sourceId);
        }
    }
}
