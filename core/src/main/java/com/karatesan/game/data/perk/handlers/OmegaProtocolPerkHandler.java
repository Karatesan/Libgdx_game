package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;

/**
 * Parses {@code OMEGA_MODES} behavioral config onto {@link OmegaProtocolComponent}.
 */
public class OmegaProtocolPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        OmegaProtocolComponent omega = Mappers.omegaProtocol.get(player);
        boolean newlyCreated = (omega == null);
        if (newlyCreated) {
            omega = engine.createComponent(OmegaProtocolComponent.class);
            omega.currentMode = OmegaProtocolComponent.OmegaMode.PRISM;
            omega.active = true;
            omega.tickTimer = 0f;
            omega.orbitAngle = 0f;
            player.add(omega);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"OMEGA_MODES".equals(effectNode.getString("type", ""))) continue;

                omega.activeDuration = effectNode.getFloat("activeDuration", 0f);
                omega.cooldownDuration = effectNode.getFloat("cooldownDuration", 0f);

                omega.prismCount = effectNode.getInt("prismCount", 0);
                omega.prismDamagePercent = effectNode.getFloat("prismDamagePercent", 0f);
                omega.prismInheritCrit = effectNode.getBoolean("prismInheritCrit", false);

                omega.lanceInterval = effectNode.getFloat("lanceInterval", 0f);
                omega.lanceRadius = effectNode.getFloat("lanceRadius", 0f);
                omega.lanceDamagePercent = effectNode.getFloat("lanceDamagePercent", 0f);
                omega.lanceCanCrit = effectNode.getBoolean("lanceCanCrit", false);

                omega.reactorRadius = effectNode.getFloat("reactorRadius", 0f);
                omega.reactorDpsPercent = effectNode.getFloat("reactorDpsPercent", 0f);
                omega.reactorNovaRadius = effectNode.getFloat("reactorNovaRadius", 0f);
                omega.reactorNovaDamagePercent = effectNode.getFloat("reactorNovaDamagePercent", 0f);
                omega.reactorNovaKnockback = effectNode.getFloat("reactorNovaKnockback", 0f);
                omega.reactorNovaStunDuration = effectNode.getFloat("reactorNovaStunDuration", 0f);
            }
        }

        if (newlyCreated) {
            omega.stateTimer = omega.activeDuration;
        } else {
            float maxStateTimer = omega.active ? omega.activeDuration : omega.cooldownDuration;
            omega.stateTimer = Math.min(omega.stateTimer, maxStateTimer);
            if (omega.active && omega.currentMode == OmegaProtocolComponent.OmegaMode.LANCE && omega.lanceInterval > 0f) {
                omega.tickTimer = Math.min(omega.tickTimer, omega.lanceInterval);
            }
        }
    }
}
