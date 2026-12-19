package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.ReactiveArmorComponent;

public class IronPlatesPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        ReactiveArmorComponent comp = Mappers.reactiveArmor.get(player);
        boolean isNew = (comp == null);
        if (isNew) {
            comp = engine.createComponent(ReactiveArmorComponent.class);
            comp.remainingCooldown = 0f;
            comp.plateRechargeElapsed = 0f;
            player.add(comp);
        }
        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if ("PASSIVE_TRIGGER".equals(effectNode.getString("type", ""))
                    && "ABLATIVE_PLATES".equals(effectNode.getString("effect", ""))) {
                    int prevMax = comp.maxPlates;
                    comp.maxPlates = effectNode.getInt("maxPlates", 1);
                    comp.cooldown = effectNode.getFloat("cooldown", 16f);
                    comp.minCooldownFloor = effectNode.getFloat("minCooldownFloor", 6f);
                    comp.killCdr = effectNode.getFloat("killCdr", 0.25f);
                    comp.shockwaveRadius = effectNode.getFloat("radius", 110f);
                    comp.shockwaveKnockback = effectNode.getFloat("knockbackForce", 220f);
                    if (isNew) {
                        comp.currentPlates = comp.maxPlates;
                    } else {
                        if (comp.maxPlates > prevMax) {
                            comp.currentPlates = Math.min(comp.maxPlates, comp.currentPlates + (comp.maxPlates - prevMax));
                        }
                        if (comp.currentPlates < comp.maxPlates) {
                            comp.remainingCooldown = Math.min(comp.remainingCooldown, comp.cooldown);
                        } else {
                            comp.remainingCooldown = 0f;
                            comp.plateRechargeElapsed = 0f;
                        }
                    }
                }
            }
        }
    }
}
