package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.CryoShatterComponent;

public class CryoShatterPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel currentLevel, Engine engine) {
        CryoShatterComponent comp = Mappers.cryoShatter.get(player);
        if (comp == null) {
            comp = engine.createComponent(CryoShatterComponent.class);
            player.add(comp);
        }

        if (currentLevel.behavioralConfig == null) return;
        for (JsonValue effectNode = currentLevel.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if (!"CRYO_SHATTER_EFFECT".equals(effectNode.getString("type", ""))) continue;

            comp.chillSlowPercent = effectNode.getFloat("chillSlowPercent", 0f);
            comp.chillDuration = effectNode.getFloat("chillDuration", 0f);
            comp.freezeChance = effectNode.getFloat("freezeChance", 0f);
            comp.freezeDuration = effectNode.getFloat("freezeDuration", 0f);
            comp.freezeImmunity = effectNode.getFloat("freezeImmunity", 3.5f);
            comp.frozenCritMultBonus = effectNode.getFloat("frozenCritMultBonus", 0f);
            comp.shatterRadius = effectNode.getFloat("shatterRadius", 0f);
            comp.shatterDamagePercent = effectNode.getFloat("shatterDamagePercent", 0f);
            comp.shatterSpreadsChill = effectNode.getBoolean("shatterSpreadsChill", false);
        }
    }
}
