package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.PainEngineComponent;

public class PainEnginePerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel currentLevel, Engine engine) {
        PainEngineComponent comp = Mappers.painEngine.get(player);
        if (comp == null) {
            comp = engine.createComponent(PainEngineComponent.class);
            player.add(comp);
        }

        if (currentLevel.behavioralConfig == null) return;
        for (JsonValue effectNode = currentLevel.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if ("PASSIVE_TRIGGER".equals(effectNode.getString("type", ""))
                && "VENGEANCE_CAPACITOR".equals(effectNode.getString("effect", ""))) {
                comp.maxCharge = effectNode.getFloat("maxCharge", 80f);
                comp.minTriggerCharge = effectNode.getFloat("minTriggerCharge", 15f);
                comp.chargeMultiplier = effectNode.getFloat("chargeMultiplier", 2.0f);
                comp.bonusPierce = effectNode.getInt("bonusPierce", 5);
                comp.bonusKnockback = effectNode.getFloat("bonusKnockback", 280f);
                comp.healPercentPerKill = effectNode.getFloat("healPercentPerKill", 0.02f);
                comp.storedCharge = Math.min(comp.storedCharge, comp.maxCharge);
            }
        }
    }
}
