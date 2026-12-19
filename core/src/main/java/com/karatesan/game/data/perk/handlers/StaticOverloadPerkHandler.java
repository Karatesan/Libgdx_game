package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.StaticOverloadComponent;

public class StaticOverloadPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel currentLevel, Engine engine) {
        StaticOverloadComponent comp = Mappers.staticOverload.get(player);
        if (comp == null) {
            comp = engine.createComponent(StaticOverloadComponent.class);
            player.add(comp);
        }

        if (currentLevel.behavioralConfig == null) return;
        for (JsonValue effectNode = currentLevel.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if ("ON_HIT_EFFECT".equals(effectNode.getString("type", ""))
                && "CHAIN_LIGHTNING".equals(effectNode.getString("effect", ""))) {
                comp.triggerChance = effectNode.getFloat("triggerChance", 0f);
                comp.chainTargets = effectNode.getInt("chainTargets", 0);
                comp.chainRange = effectNode.getFloat("chainRange", 0f);
                comp.damagePercent = effectNode.getFloat("damagePercent", 0f);
                comp.stunDuration = effectNode.getFloat("stunDuration", 0f);
                comp.stunImmunity = effectNode.getFloat("stunImmunity", 1.2f);
                comp.internalCooldown = effectNode.getFloat("internalCooldown", 0.15f);
                comp.cooldownTimer = Math.min(comp.cooldownTimer, comp.internalCooldown);
            }
        }
    }
}
