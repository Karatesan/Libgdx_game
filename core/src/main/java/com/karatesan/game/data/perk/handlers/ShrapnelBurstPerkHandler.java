package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.ShrapnelBurstComponent;

public class ShrapnelBurstPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        ShrapnelBurstComponent shrapnel = Mappers.shrapnelBurst.get(player);
        if (shrapnel == null) {
            shrapnel = engine.createComponent(ShrapnelBurstComponent.class);
            player.add(shrapnel);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"ON_EXPLOSION_EFFECT".equals(effectNode.getString("type", ""))) continue;
                if (!"SPAWN_FRAGMENTS".equals(effectNode.getString("effect", ""))) continue;

                shrapnel.fragmentCount = effectNode.getInt("fragmentCount");
                shrapnel.fragmentDamagePercent = effectNode.getFloat("fragmentDamagePercent");

                boolean inherit = effectNode.getBoolean("fragmentInheritEffects", false);
                shrapnel.inheritCrit = false;
                shrapnel.inheritPierce = false;
                if (inherit) {
                    JsonValue inheritedNode = effectNode.get("inheritedEffects");
                    if (inheritedNode != null) {
                        for (JsonValue entry = inheritedNode.child; entry != null; entry = entry.next) {
                            String tag = entry.asString();
                            if ("CRIT".equals(tag)) shrapnel.inheritCrit = true;
                            else if ("PIERCE".equals(tag)) shrapnel.inheritPierce = true;
                        }
                    }
                }
            }
        }
    }
}
