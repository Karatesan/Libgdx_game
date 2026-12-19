package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.LuckyStrikesComponent;

public class LuckyStrikesPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel currentLevel, Engine engine) {
        LuckyStrikesComponent comp = Mappers.luckyStrikes.get(player);
        if (comp == null) {
            comp = engine.createComponent(LuckyStrikesComponent.class);
            player.add(comp);
        }

        if (currentLevel.behavioralConfig == null) return;
        for (JsonValue effectNode = currentLevel.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if ("ON_CRIT_EFFECT".equals(effectNode.getString("type", ""))
                && "BONUS_SHOT".equals(effectNode.getString("effect", ""))) {
                comp.triggerChance = effectNode.getFloat("triggerChance", 0f);
                comp.damagePercent = effectNode.getFloat("damagePercent", 0f);
                comp.internalCooldown = effectNode.getFloat("internalCooldown", 0.08f);
            }
        }
    }
}
