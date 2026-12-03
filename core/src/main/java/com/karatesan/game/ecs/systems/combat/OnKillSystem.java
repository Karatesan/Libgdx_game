package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.systems.IteratingSystem;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.hit.HitEventComponent;
import com.karatesan.game.ecs.components.combat.hit.HitOutcome;
import com.karatesan.game.ecs.components.combat.hit.ResolvedHitComponent;
import com.karatesan.game.ecs.components.perks.LifeStealComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;

/**
 * Post kill attacker effects - what happens to a killer
 */
public class OnKillSystem extends IteratingSystem {
//TODO try to merge with onDeathSystem - but after dot system is ceated to check if it ll have attacker set in hiteventcomponent
    private float elapsedTime = 0f;

    public OnKillSystem() {
        super(Family.all(HitEventComponent.class, ResolvedHitComponent.class).get());
    }

    @Override
    public void update(float deltaTime) {
        elapsedTime += deltaTime;
        super.update(deltaTime);
    }

    @Override
    protected void processEntity(Entity entity, float deltaTime) {
        HitEventComponent hitEvent = Mappers.hitEvent.get(entity);

        if (hitEvent.outcome == HitOutcome.KILLED && hitEvent.attacker != null && Mappers.player.has(hitEvent.attacker)) {
            LifeStealComponent lifeSteal = Mappers.lifeSteal.get(hitEvent.attacker);
            HealthComponent health = Mappers.health.get(hitEvent.attacker);

            if (lifeSteal != null && health != null) {
                if (lifeSteal.maxHealPerSecond > 0f) {
                    if (lifeSteal.windowStartTime < 0f
                        || elapsedTime - lifeSteal.windowStartTime >= 1f
                        || elapsedTime < lifeSteal.windowStartTime) {
                        lifeSteal.windowStartTime = elapsedTime;
                        lifeSteal.healedInWindow = 0f;
                    }
                    float remaining = lifeSteal.maxHealPerSecond - lifeSteal.healedInWindow;
                    if (remaining > 0f) {
                        float heal = Math.min(lifeSteal.flatHpPerKill, remaining);
                        health.currentHp = Math.min(health.maxHp, health.currentHp + heal);
                        lifeSteal.healedInWindow += heal;
                    }
                } else {
                    health.currentHp = Math.min(health.maxHp, health.currentHp + lifeSteal.flatHpPerKill);
                }
            }
        }
    }
}

