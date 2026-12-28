package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.ChaosTheoryComponent;

/**
 * Applies Chaos Theory spacetime anomaly configuration while preserving active cooldowns on upgrade.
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
                chaos.singularityAbsorbRatio = effectNode.getFloat("singularityAbsorbRatio", 0f);
                chaos.singularityBaseDamagePercent = effectNode.getFloat("singularityBaseDamagePercent", 0f);
                chaos.singularityMaxStoredMultiplier = effectNode.getFloat("singularityMaxStoredMultiplier", 0f);
                chaos.singularityCollapsePullImpulse = effectNode.getFloat("singularityCollapsePullImpulse", 0f);

                chaos.timeBubbleRadius = effectNode.getFloat("timeBubbleRadius", 0f);
                chaos.timeBubbleDuration = effectNode.getFloat("timeBubbleDuration", 0f);
                chaos.timeBubbleSlowPercent = effectNode.getFloat("timeBubbleSlowPercent", 0f);
                chaos.timeBubbleVulnerability = effectNode.getFloat("timeBubbleVulnerability", 0f);
                chaos.warpDamageBonus = effectNode.getFloat("warpDamageBonus", 0f);
                chaos.warpSpeedBonus = effectNode.getFloat("warpSpeedBonus", 0f);
                chaos.warpCritChanceBonus = effectNode.getFloat("warpCritChanceBonus", 0f);
                chaos.warpBonusPierce = effectNode.getInt("warpBonusPierce", 0);

                chaos.paradoxBuildUpDuration = effectNode.getFloat("paradoxBuildUpDuration", 0f);
                chaos.paradoxRadius = effectNode.getFloat("paradoxRadius", 0f);
                chaos.paradoxDamagePercent = effectNode.getFloat("paradoxDamagePercent", 0f);
                chaos.paradoxAbsorbMultiplier = effectNode.getFloat("paradoxAbsorbMultiplier", 1f);
                chaos.paradoxStunDuration = effectNode.getFloat("paradoxStunDuration", 0f);
                chaos.paradoxEchoDelay = effectNode.getFloat("paradoxEchoDelay", 0f);
                chaos.paradoxEchoDamageRatio = effectNode.getFloat("paradoxEchoDamageRatio", 0f);
                chaos.paradoxCooldown = effectNode.getFloat("paradoxCooldown", 0f);
            }
        }
        chaos.cooldownTimer = Math.min(chaos.cooldownTimer, chaos.internalCooldown);
        chaos.paradoxCooldownTimer = Math.min(chaos.paradoxCooldownTimer, chaos.paradoxCooldown);
    }
}
