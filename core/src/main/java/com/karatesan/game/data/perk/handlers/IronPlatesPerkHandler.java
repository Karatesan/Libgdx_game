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
            comp.ready = true;
            comp.remainingCooldown = 0f;
            player.add(comp);
        }
        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if ("PASSIVE_TRIGGER".equals(effectNode.getString("type", ""))
                    && "BLOCK_HIT".equals(effectNode.getString("effect", ""))) {
                    comp.cooldown = effectNode.getFloat("cooldown", 0f);
                    if (!isNew) {
                        comp.remainingCooldown = Math.min(comp.remainingCooldown, comp.cooldown);
                    }
                }
            }
        }
    }
}
