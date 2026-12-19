package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.CheatDeathComponent;

public class CheatDeathHandler implements PerkHandler {
    @Override
    public void onAcquire(Entity player, PerkLevel currentLevel, Engine engine) {

        CheatDeathComponent cheatDeathComponent = Mappers.cheatDeath.get(player);
        if (cheatDeathComponent == null) {
            cheatDeathComponent = engine.createComponent(CheatDeathComponent.class);
            player.add(cheatDeathComponent);
        }
        for (JsonValue effectNode = currentLevel.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if ("PASSIVE_TRIGGER".equals(effectNode.getString("type", ""))
                && "CHEAT_DEATH".equals(effectNode.getString("effect", "CHEAT_DEATH"))) {
                cheatDeathComponent.restoreHpPercent = effectNode.getFloat("restoreHpPercent");
                cheatDeathComponent.cooldown = effectNode.getFloat("cooldown");
                cheatDeathComponent.invincibilityDuration = effectNode.getFloat("invincibilityDuration");
            }
        }
    }

}
