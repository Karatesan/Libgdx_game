package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.ShrapnelCarapaceComponent;

public class ShrapnelCarapacePerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        ShrapnelCarapaceComponent comp = Mappers.shrapnelCarapace.get(player);
        if (comp == null) {
            comp = engine.createComponent(ShrapnelCarapaceComponent.class);
            player.add(comp);
        }
        if (current.behavioralConfig == null) return;
        for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if ("PASSIVE_TRIGGER".equals(effectNode.getString("type", ""))
                && "SHRAPNEL_AEGIS".equals(effectNode.getString("effect", ""))) {
                comp.internalCooldown = effectNode.getFloat("internalCooldown", 4.5f);
                comp.projectileCount = effectNode.getInt("projectileCount", 6);
                comp.baseDamage = effectNode.getFloat("baseDamage", 10f);
                comp.armorScaling = effectNode.getFloat("armorScaling", 0.25f);
                comp.procDepth = effectNode.getInt("procDepth", 1);
                comp.cooldownTimer = Math.min(comp.cooldownTimer, comp.internalCooldown);
            }
        }
    }
}
