package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.Buff;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.systems.perks.RuntimeBuffHelper;

/**
 * Applies Siege Protocol config and refreshes deployed buffs on upgrade.
 */
public class SiegeProtocolPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        if (siege == null) {
            siege = engine.createComponent(SiegeProtocolComponent.class);
            player.add(siege);
        }

        siege.stationaryBuffs.clear();
        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"SIEGE_MODE".equals(effectNode.getString("type", ""))) continue;

                siege.deployDelay = effectNode.getFloat("deployDelay", 0.4f);
                siege.repulseRadius = effectNode.getFloat("repulseRadius", 0f);
                siege.repulseKnockback = effectNode.getFloat("repulseKnockback", 0f);
                siege.repulseCooldown = effectNode.getFloat("repulseCooldown", 5f);
                siege.mineInterval = effectNode.getFloat("mineInterval", 0f);
                siege.maxMines = effectNode.getInt("maxMines", 0);
                siege.mineLifetime = effectNode.getFloat("mineLifetime", 20f);
                siege.mineTriggerRadius = effectNode.getFloat("mineTriggerRadius", 32f);
                siege.mineBlastRadius = effectNode.getFloat("mineBlastRadius", 75f);
                siege.mineDamagePercent = effectNode.getFloat("mineDamagePercent", 1.2f);
                siege.mineKnockback = effectNode.getFloat("mineKnockback", 220f);
                siege.mineSlowPercent = effectNode.getFloat("mineSlowPercent", 0f);
                siege.mineSlowDuration = effectNode.getFloat("mineSlowDuration", 2f);
                siege.cannonShockwaveRadius = effectNode.getFloat("cannonShockwaveRadius", 0f);
                siege.cannonShockwaveDamagePercent = effectNode.getFloat("cannonShockwaveDamagePercent", 0f);

                JsonValue buffs = effectNode.get("stationaryBuffs");
                if (buffs != null) {
                    for (JsonValue buff = buffs.child; buff != null; buff = buff.next) {
                        siege.stationaryBuffs.add(new Buff(
                            SiegeProtocolComponent.SOURCE_ID,
                            buff.getFloat("value"),
                            buff.getString("target")
                        ));
                    }
                }
            }
        }

        if (siege.mineInterval > 0f) {
            siege.mineSpawnTimer = Math.min(siege.mineSpawnTimer, siege.mineInterval);
        }
        if (siege.repulseCooldown > 0f) {
            siege.repulseCooldownTimer = Math.min(siege.repulseCooldownTimer, siege.repulseCooldown);
        }

        if (siege.deployed) {
            RuntimeBuffHelper.replaceSource(player, SiegeProtocolComponent.SOURCE_ID, siege.stationaryBuffs, 1f, engine);
        }
    }
}
