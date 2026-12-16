package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.OverchargeComponent;

public class OverchargePerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        OverchargeComponent overcharge = Mappers.overcharge.get(player);
        if (overcharge == null) {
            overcharge = engine.createComponent(OverchargeComponent.class);
            player.add(overcharge);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"SHOT_COUNTER_EFFECT".equals(effectNode.getString("type", ""))) continue;

                overcharge.interval = effectNode.getInt("interval");
                JsonValue mega = effectNode.get("megaBullet");
                if (mega != null) {
                    overcharge.damageMultiplier = mega.getFloat("damageMultiplier", 1f);
                    overcharge.bonusPierce = mega.getInt("bonusPierce", 0);
                    overcharge.sizeMultiplier = mega.getFloat("sizeMultiplier", 1f);
                    overcharge.guaranteedCrit = mega.getBoolean("guaranteedCrit", false);
                }
            }
        }
    }
}
