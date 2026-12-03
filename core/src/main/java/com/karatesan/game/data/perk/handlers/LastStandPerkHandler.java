package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.Buff;
import com.karatesan.game.ecs.components.perks.LastStandComponent;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;

public class LastStandPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        LastStandComponent lastStand = Mappers.lastStand.get(player);
        if (lastStand == null) {
            lastStand = engine.createComponent(LastStandComponent.class);
            lastStand.sourceId = "lastStand";
            player.add(lastStand);
        }

        RuntimeStatBuffsComponent runtimeBuffs = Mappers.runtimeBuffs.get(player);
        if (lastStand.isActive && runtimeBuffs != null) {
            runtimeBuffs.removeBySource(lastStand.sourceId);
        }

        lastStand.buffs.clear();
        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"CONDITIONAL_BUFF".equals(effectNode.getString("type", ""))) continue;

                lastStand.hpThreshold = effectNode.getFloat("conditionValue");
                JsonValue buffs = effectNode.get("buffs");

                for (JsonValue buff = buffs.child; buff != null; buff = buff.next) {
                    lastStand.buffs.add(new Buff(
                        lastStand.sourceId,
                        buff.getFloat("value"),
                        buff.getString("target")
                    ));
                }
            }
        }

        if (lastStand.isActive && runtimeBuffs != null) {
            for (int i = 0; i < lastStand.buffs.size; i++) {
                Buff b = lastStand.buffs.get(i);
                runtimeBuffs.setBuff(b.sourceId, b.stat, b.value);
            }
        }
    }
}

