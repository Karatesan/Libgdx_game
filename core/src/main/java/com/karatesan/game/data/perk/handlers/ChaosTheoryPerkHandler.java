package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.ChaosTheoryComponent;
import com.karatesan.game.ecs.components.perks.ChaosTheoryComponent.EffectEntry;
import com.karatesan.game.ecs.components.perks.ChaosTheoryComponent.EffectKind;

public class ChaosTheoryPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        ChaosTheoryComponent chaos = Mappers.chaosTheory.get(player);
        if (chaos == null) {
            chaos = engine.createComponent(ChaosTheoryComponent.class);
            player.add(chaos);
        }

        chaos.pool.clear();
        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"RANDOM_BULLET_EFFECT".equals(effectNode.getString("type", ""))) continue;

                chaos.count = effectNode.getInt("count", 1);
                JsonValue poolNode = effectNode.get("pool");
                if (poolNode != null) {
                    for (JsonValue entry = poolNode.child; entry != null; entry = entry.next) {
                        EffectKind kind = EffectKind.valueOf(entry.getString("name"));
                        int value = entry.getInt("value", 0);
                        float critMultBonus = entry.getFloat("critMultBonus", 0f);
                        float radiusBonus = entry.getFloat("radiusBonus", 0f);
                        chaos.pool.add(new EffectEntry(kind, value, critMultBonus, radiusBonus));
                    }
                }
            }
        }
    }
}
