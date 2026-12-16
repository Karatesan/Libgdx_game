package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.Buff;
import com.karatesan.game.ecs.components.perks.OmegaProtocolComponent;

public class OmegaProtocolPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        OmegaProtocolComponent omega = Mappers.omegaProtocol.get(player);
        if (omega == null) {
            omega = engine.createComponent(OmegaProtocolComponent.class);
            omega.sourceId = "omega_protocol";
            omega.timer = 0f;
            player.add(omega);
        }

        omega.buffPool.clear();
        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"PERIODIC_RANDOM_BUFF".equals(effectNode.getString("type", ""))) continue;

                omega.interval = effectNode.getFloat("interval");
                omega.buffDuration = effectNode.getFloat("buffDuration");
                omega.buffCount = effectNode.getInt("buffCount");

                JsonValue poolNode = effectNode.get("buffPool");
                if (poolNode != null) {
                    for (JsonValue entry = poolNode.child; entry != null; entry = entry.next) {
                        omega.buffPool.add(new Buff(
                            omega.sourceId,
                            entry.getFloat("value"),
                            entry.getString("target")
                        ));
                    }
                }
            }
        }
    }
}
