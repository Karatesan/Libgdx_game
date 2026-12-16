package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.DeathBlossomComponent;

public class DeathBlossomPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        DeathBlossomComponent blossom = Mappers.deathBlossom.get(player);
        if (blossom == null) {
            blossom = engine.createComponent(DeathBlossomComponent.class);
            player.add(blossom);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"PERIODIC_EFFECT".equals(effectNode.getString("type", ""))) continue;
                if (!"FIRE_RING".equals(effectNode.getString("effect", ""))) continue;

                blossom.interval = effectNode.getFloat("interval");
                blossom.bulletCount = effectNode.getInt("bulletCount");
                blossom.damagePercent = effectNode.getFloat("damagePercent");

                boolean inherit = effectNode.getBoolean("inheritEffects", false);
                blossom.inheritCrit = false;
                blossom.inheritPierce = false;
                if (inherit) {
                    JsonValue inheritedNode = effectNode.get("inheritedEffects");
                    if (inheritedNode != null) {
                        for (JsonValue entry = inheritedNode.child; entry != null; entry = entry.next) {
                            String tag = entry.asString();
                            if ("CRIT".equals(tag)) blossom.inheritCrit = true;
                            else if ("PIERCE".equals(tag)) blossom.inheritPierce = true;
                        }
                    }
                }
            }
        }
    }
}
