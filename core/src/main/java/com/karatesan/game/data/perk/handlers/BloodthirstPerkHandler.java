package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.LifeStealComponent;

public class BloodthirstPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        LifeStealComponent lifeStealComponent = Mappers.lifeSteal.get(player);
        if (lifeStealComponent == null) {
            lifeStealComponent = engine.createComponent(LifeStealComponent.class);
            player.add(lifeStealComponent);
        }
        for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if ("ON_KILL_EFFECT".equals(effectNode.getString("type", ""))
                && "HEAL_FLAT".equals(effectNode.getString("effect", ""))) {
                lifeStealComponent.flatHpPerKill = effectNode.getFloat("value");
                lifeStealComponent.maxHealPerSecond = effectNode.getFloat("maxHealPerSecond", 0f);
            }
        }
    }
}
