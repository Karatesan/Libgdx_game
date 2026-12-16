package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.RampageComponent;
import com.karatesan.game.ecs.systems.perks.RampageSystem;

public class RampagePerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        RampageComponent rampage = Mappers.rampage.get(player);
        if (rampage == null) {
            rampage = engine.createComponent(RampageComponent.class);
            rampage.sourceId = "rampage";
            player.add(rampage);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"ON_KILL_STACK".equals(effectNode.getString("type", ""))) continue;

                JsonValue stackBuff = effectNode.get("stackBuff");
                if (stackBuff != null) {
                    rampage.stackStat = stackBuff.getString("target");
                    rampage.stackValue = stackBuff.getFloat("value");
                }
                rampage.maxStacks = effectNode.getInt("maxStacks");
                rampage.decayDuration = effectNode.getFloat("decayTimer");

                JsonValue maxStackBonus = effectNode.get("maxStackBonus");
                if (maxStackBonus != null) {
                    rampage.maxStackBonusStat = maxStackBonus.getString("target");
                    rampage.maxStackBonusValue = maxStackBonus.getFloat("value");
                } else {
                    rampage.maxStackBonusStat = null;
                    rampage.maxStackBonusValue = 0f;
                }
            }
        }

        if (rampage.currentStacks > 0) {
            rampage.currentStacks = Math.min(rampage.currentStacks, rampage.maxStacks);
            RampageSystem.syncBuffs(player, rampage, engine);
        }
    }
}
