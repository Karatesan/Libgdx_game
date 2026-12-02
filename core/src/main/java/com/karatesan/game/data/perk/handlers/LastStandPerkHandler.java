package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.Buff;
import com.karatesan.game.ecs.components.perks.LastStandComponent;

public class LastStandPerkHandler implements PerkHandler {
    @Override
    public void create(JsonValue perkData) {

    }

    @Override
    public void onAcquire(Entity player, int level, PerkLevel[] levels, Engine engine) {
        LastStandComponent lastStand = Mappers.lastStand.get(player);
        if (lastStand == null) {
            lastStand = engine.createComponent(LastStandComponent.class);
            lastStand.sourceId = "lastStand";
            player.add(lastStand);
        }
        lastStand.buffs.clear();
        for (int i = 0; i < level; i++) {
            for (JsonValue effectNode = levels[i].behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                lastStand.hpThreshold = effectNode.getFloat("conditionValue");
                JsonValue buffs = effectNode.get("buffs");

                for (JsonValue buff = buffs.child; buff != null; buff = buff.next) {
                    String target = buff.getString("target");
                    float value = buff.getFloat("value");

                    boolean exists = false;

                    for (int u = 0; u < lastStand.buffs.size; ++u) {
                        if (lastStand.buffs.get(u).stat.equals(target)) {
                            lastStand.buffs.get(u).value += value;
                            exists = true;
                            break;
                        }
                    }
                    if (!exists) {
                        lastStand.buffs.add(new Buff("lastStand", value, target));
                    }
                }
            }
        }
        if (lastStand.isActive) {
            // after rebuilding buffs:
            lastStand.isActive = false; // force resync on next update tick
        }
    }
}

