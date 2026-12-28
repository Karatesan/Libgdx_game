package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.karatesan.game.audio.SoundCue;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.RampageComponent;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class RampageSystem extends EntitySystem implements PausableSystem {

    private final GameContext context;

    public RampageSystem(GameContext context) {
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        RampageComponent rampage = Mappers.rampage.get(player);
        if (rampage == null || rampage.currentStacks <= 0) return;

        rampage.decayTimer -= deltaTime;
        if (rampage.decayTimer <= 0f) {
            rampage.currentStacks = 0;
            rampage.decayTimer = 0f;
            syncBuffs(player, rampage, getEngine());
            context.getAudio().play(SoundCue.PERK_RAMPAGE_EXPIRE);
        }
    }

    public static void syncBuffs(Entity player, RampageComponent rampage, Engine engine) {
        if (rampage.currentStacks <= 0 || rampage.stackStat == null) {
            RuntimeBuffHelper.clearSource(player, rampage.sourceId, engine);
            return;
        }

        RuntimeStatBuffsComponent runtimeBuffs = Mappers.runtimeBuffs.get(player);
        if (runtimeBuffs == null) return;

        runtimeBuffs.removeBySource(rampage.sourceId);
        runtimeBuffs.setBuff(rampage.sourceId, rampage.stackStat, rampage.stackValue * rampage.currentStacks);
        if (rampage.currentStacks >= rampage.maxStacks && rampage.maxStackBonusStat != null) {
            runtimeBuffs.setBuff(rampage.sourceId, rampage.maxStackBonusStat, rampage.maxStackBonusValue);
        }

        RuntimeBuffHelper.flagRecalc(player, engine);
    }
}
