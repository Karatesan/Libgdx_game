package com.karatesan.game.data.perk.handlers;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.utils.JsonValue;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.BulletTrailComponent;

public class BulletTrailPerkHandler implements PerkHandler {

    @Override
    public void onAcquire(Entity player, PerkLevel current, Engine engine) {
        BulletTrailComponent trail = Mappers.bulletTrail.get(player);
        if (trail == null) {
            trail = engine.createComponent(BulletTrailComponent.class);
            player.add(trail);
        }

        if (current.behavioralConfig != null) {
            for (JsonValue effectNode = current.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                if (!"BULLET_TRAIL".equals(effectNode.getString("type", ""))) continue;

                trail.trailDuration = effectNode.getFloat("trailDuration", 0f);
                trail.trailDamagePercent = effectNode.getFloat("trailDamagePercent", 0f);
                trail.trailSlowPercent = effectNode.getFloat("trailSlowPercent", 0f);
            }
        }
    }
}
