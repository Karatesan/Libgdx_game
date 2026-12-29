package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.CryoSingularityComponent;

/**
 * Applies Cryo Singularity fusion configuration while preserving active cooldowns on upgrade.
 */
public class CryoSingularityPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        CryoSingularityComponent comp = Mappers.cryoSingularity.get(player);
        if (comp == null) {
            comp = engine.createComponent(CryoSingularityComponent.class);
            player.add(comp);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"PARADOX_FUSION".equals(effectNode.getString("type", ""))) continue;

                comp.buildUpDuration = effectNode.getFloat("buildUpDuration", 0f);
                comp.radius = effectNode.getFloat("radius", 0f);
                comp.damagePercent = effectNode.getFloat("damagePercent", 0f);
                comp.absorbMultiplier = effectNode.getFloat("absorbMultiplier", 1f);
                comp.stunDuration = effectNode.getFloat("stunDuration", 0f);
                comp.cooldown = effectNode.getFloat("cooldown", 0f);
            }
        }
        comp.cooldownTimer = Math.min(comp.cooldownTimer, comp.cooldown);
    }
}
