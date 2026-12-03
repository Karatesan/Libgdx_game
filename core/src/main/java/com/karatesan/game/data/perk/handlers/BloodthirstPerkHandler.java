package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.blueprints.PlayerBlueprint;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.LifeStealComponent;

public class BloodthirstPerkHandler implements PerkHandler {

    private final PlayerBlueprint playerBlueprint;

    public BloodthirstPerkHandler(PlayerBlueprint playerBlueprint) {
        this.playerBlueprint = playerBlueprint;
    }

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        LifeStealComponent lifeStealComponent = Mappers.lifeSteal.get(player);
        if (lifeStealComponent == null) {
            lifeStealComponent = engine.createComponent(LifeStealComponent.class);
            player.add(lifeStealComponent);
        }
        lifeStealComponent.flatHpPerKill = playerBlueprint.flatHpPerKill;
        lifeStealComponent.maxHealPerSecond = 0f;
        if (current.behavioralConfig == null) return;
        for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if ("ON_KILL_EFFECT".equals(effectNode.getString("type", ""))
                && "HEAL_FLAT".equals(effectNode.getString("effect", ""))) {
                lifeStealComponent.flatHpPerKill += effectNode.getInt("value");
                lifeStealComponent.maxHealPerSecond = effectNode.getFloat("maxHealPerSecond", 0f);
            }
        }
    }
}
