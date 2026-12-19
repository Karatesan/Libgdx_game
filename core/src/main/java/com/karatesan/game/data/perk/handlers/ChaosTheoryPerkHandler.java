package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.ChaosTheoryComponent;

/**
 * Applies Chaos Theory battlefield anomaly configuration while preserving active ICD on upgrade.
 */
public class ChaosTheoryPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        ChaosTheoryComponent chaos = Mappers.chaosTheory.get(player);
        if (chaos == null) {
            chaos = engine.createComponent(ChaosTheoryComponent.class);
            player.add(chaos);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"CHAOS_ANOMALY".equals(effectNode.getString("type", ""))) continue;

                chaos.triggerChance = effectNode.getFloat("triggerChance", 0f);
                chaos.internalCooldown = effectNode.getFloat("internalCooldown", 0f);
                chaos.maxZonesPerType = effectNode.getInt("maxZonesPerType", 0);

                chaos.singularityRadius = effectNode.getFloat("singularityRadius", 0f);
                chaos.singularityDuration = effectNode.getFloat("singularityDuration", 0f);
                chaos.singularityPullSpeed = effectNode.getFloat("singularityPullSpeed", 0f);

                chaos.timeBubbleRadius = effectNode.getFloat("timeBubbleRadius", 0f);
                chaos.timeBubbleDuration = effectNode.getFloat("timeBubbleDuration", 0f);
                chaos.timeBubbleSlowPercent = effectNode.getFloat("timeBubbleSlowPercent", 0f);
                chaos.timeBubbleVulnerability = effectNode.getFloat("timeBubbleVulnerability", 0f);

                chaos.cloneCount = effectNode.getInt("cloneCount", 0);
                chaos.cloneDamagePercent = effectNode.getFloat("cloneDamagePercent", 0f);
                chaos.cloneInheritCrit = effectNode.getBoolean("cloneInheritCrit", false);
                chaos.cloneInheritPierce = effectNode.getBoolean("cloneInheritPierce", false);

                chaos.quantumMarkDuration = effectNode.getFloat("quantumMarkDuration", 0f);
                chaos.quantumRadius = effectNode.getFloat("quantumRadius", 0f);
                chaos.quantumDamagePercent = effectNode.getFloat("quantumDamagePercent", 0f);
                chaos.quantumPullImpulse = effectNode.getFloat("quantumPullImpulse", 0f);
            }
        }
        chaos.cooldownTimer = Math.min(chaos.cooldownTimer, chaos.internalCooldown);
    }
}
