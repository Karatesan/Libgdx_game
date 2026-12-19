package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.AssassinsMarkComponent;
import com.karatesan.game.ecs.systems.perks.AssassinsMarkSystem;

public class AssassinsMarkPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel currentLevel, Engine engine) {
        AssassinsMarkComponent comp = Mappers.assassinsMark.get(player);
        if (comp == null) {
            comp = engine.createComponent(AssassinsMarkComponent.class);
            player.add(comp);
        }

        if (currentLevel.behavioralConfig == null) return;
        for (JsonValue effectNode = currentLevel.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            if (!"HUNTED_TARGET".equals(effectNode.getString("type", ""))) continue;

            comp.markDuration = effectNode.getFloat("markDuration", 5f);
            comp.markExpireCooldown = effectNode.getFloat("markExpireCooldown", 2f);
            comp.markRange = effectNode.getFloat("markRange", 360f);
            comp.markBonusCritChance = effectNode.getFloat("markBonusCritChance", 0f);
            comp.markBonusCritMult = effectNode.getFloat("markBonusCritMult", 0f);
            comp.focusDuration = effectNode.getFloat("focusDuration", 2.5f);
            comp.focusCritChanceBonus = effectNode.getFloat("focusCritChanceBonus", 0f);
            comp.vitalBurstRadius = effectNode.getFloat("vitalBurstRadius", 0f);
            comp.vitalBurstDamagePercent = effectNode.getFloat("vitalBurstDamagePercent", 0f);
        }

        if (comp.focusTimer > 0f) {
            AssassinsMarkSystem.syncFocusBuff(player, comp, engine);
        }
    }
}
