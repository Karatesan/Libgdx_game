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

public class LastStandPerkSystem extends EntitySystem {

    private GameContext context;

    public LastStandPerkSystem(GameContext context) {
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        LastStandComponent lastStand = Mappers.lastStand.get(player);
        if (lastStand == null) return;
        HealthComponent health = Mappers.health.get(player);

        boolean previousState = lastStand.isActive;
        lastStand.isActive = health.currentHp / health.maxHp <= lastStand.hpThreshold;

        //nothing changed, no need to process anything
        if (previousState == lastStand.isActive) {
            return;
        }

        //state changed
        player.add(getEngine().createComponent(StatsRecalculationFlag.class));
        RuntimeStatBuffsComponent runtimeStatBuffsComponent = Mappers.runtimeBuffs.get(player);

        if (lastStand.isActive) {
            for (int i = 0; i < lastStand.buffs.size; i++) {
                runtimeStatBuffsComponent.activeBuffs.add(new Buff(lastStand.buffs.get(i)));
            }
        } else {
            for (int i = runtimeStatBuffsComponent.activeBuffs.size - 1; i >= 0; i--) {
                if (runtimeStatBuffsComponent.activeBuffs.get(i).sourceId.equals(lastStand.sourceId)) {
                    runtimeStatBuffsComponent.activeBuffs.removeIndex(i);
                }
            }
        }
    }
}
