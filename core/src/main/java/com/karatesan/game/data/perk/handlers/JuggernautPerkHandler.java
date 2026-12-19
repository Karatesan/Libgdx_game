package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.JuggernautComponent;

public class JuggernautPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        JuggernautComponent comp = Mappers.juggernaut.get(player);
        if (comp == null) {
            comp = engine.createComponent(JuggernautComponent.class);
            player.add(comp);
        }
        if (current.behavioralConfig == null) return;

        for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if ("PASSIVE_TRIGGER".equals(effectNode.getString("type", ""))
                && "BULLDOZE".equals(effectNode.getString("effect", ""))) {
                comp.minSpeedRatio = effectNode.getFloat("minSpeedRatio", 0.30f);
                comp.cooldown = effectNode.getFloat("cooldown", 0.80f);
                comp.knockbackForce = effectNode.getFloat("knockbackForce", 320f);
                comp.baseDamage = effectNode.getFloat("baseDamage", 15f);
                comp.armorScaling = effectNode.getFloat("armorScaling", 0.35f);
            }
        }
    }
}
