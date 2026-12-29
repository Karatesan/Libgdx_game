package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.GravityWellComponent;

/**
 * Applies Gravity Well configuration while preserving active cooldowns on upgrade.
 */
public class GravityWellPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        GravityWellComponent well = Mappers.gravityWell.get(player);
        if (well == null) {
            well = engine.createComponent(GravityWellComponent.class);
            player.add(well);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"GRAVITY_WELL_EFFECT".equals(effectNode.getString("type", ""))) continue;

                well.triggerChance = effectNode.getFloat("triggerChance", 0f);
                well.internalCooldown = effectNode.getFloat("internalCooldown", 0f);
                well.maxZones = effectNode.getInt("maxZones", 0);
                well.radius = effectNode.getFloat("radius", 0f);
                well.duration = effectNode.getFloat("duration", 0f);
                well.pullSpeed = effectNode.getFloat("pullSpeed", 0f);
                well.absorbRatio = effectNode.getFloat("absorbRatio", 0f);
                well.baseDamagePercent = effectNode.getFloat("baseDamagePercent", 0f);
                well.maxStoredMultiplier = effectNode.getFloat("maxStoredMultiplier", 0f);
                well.collapsePullImpulse = effectNode.getFloat("collapsePullImpulse", 0f);
            }
        }
        well.cooldownTimer = Math.min(well.cooldownTimer, well.internalCooldown);
    }
}
