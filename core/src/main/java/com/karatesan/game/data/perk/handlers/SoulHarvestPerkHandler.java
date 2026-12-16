package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.SoulHarvestComponent;

public class SoulHarvestPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        SoulHarvestComponent soul = Mappers.soulHarvest.get(player);
        if (soul == null) {
            soul = engine.createComponent(SoulHarvestComponent.class);
            player.add(soul);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"ON_KILL_EFFECT".equals(effectNode.getString("type", ""))) continue;
                if (!"SPAWN_HOMING_DART".equals(effectNode.getString("effect", ""))) continue;

                soul.triggerChance = effectNode.getFloat("triggerChance", 1f);
                soul.dartCount = effectNode.getInt("dartCount");
                soul.dartDamagePercent = effectNode.getFloat("dartDamagePercent");
                soul.dartInheritCrit = effectNode.getBoolean("dartInheritCrit", false);
            }
        }
    }
}
