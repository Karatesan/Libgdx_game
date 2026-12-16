package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.ChainReactionComponent;

public class ChainReactionPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        ChainReactionComponent comp = Mappers.chainReaction.get(player);
        if (comp == null) {
            comp = engine.createComponent(ChainReactionComponent.class);
            player.add(comp);
        }
        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if ("ON_EXPLOSION_KILL".equals(effectNode.getString("type", ""))
                    && "TRIGGER_EXPLOSION".equals(effectNode.getString("effect", ""))) {
                    comp.chance = effectNode.getFloat("chance", 0f);
                }
            }
        }
    }
}
