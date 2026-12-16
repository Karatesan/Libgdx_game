package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.Buff;
import com.karatesan.game.ecs.components.perks.FocusFireComponent;
import com.karatesan.game.ecs.systems.perks.FocusFireSystem;

public class FocusFirePerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        FocusFireComponent focus = Mappers.focusFire.get(player);
        if (focus == null) {
            focus = engine.createComponent(FocusFireComponent.class);
            focus.sourceId = "focus_fire";
            player.add(focus);
        }

        focus.stackBuffs.clear();
        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"STANDING_STILL_STACK".equals(effectNode.getString("type", ""))) continue;

                focus.tickInterval = effectNode.getFloat("tickInterval");
                focus.maxStacks = effectNode.getInt("maxStacks");
                focus.resetOnMove = effectNode.getBoolean("resetOnMove", true);
                focus.retainStacksForShots = effectNode.getInt("retainStacksForShots", 0);

                JsonValue buffsNode = effectNode.get("stackBuffs");
                if (buffsNode != null) {
                    for (JsonValue entry = buffsNode.child; entry != null; entry = entry.next) {
                        focus.stackBuffs.add(new Buff(
                            focus.sourceId,
                            entry.getFloat("value"),
                            entry.getString("target")
                        ));
                    }
                }
            }
        }

        if (focus.currentStacks > 0) {
            focus.currentStacks = Math.min(focus.currentStacks, focus.maxStacks);
            FocusFireSystem.syncBuffs(player, focus, engine);
        }
    }
}
