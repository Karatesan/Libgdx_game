package com.karatesan.game.ecs.systems.perks;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.ReactiveArmorComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class ReactiveArmorSystem extends EntitySystem implements PausableSystem {

    private final GameContext context;

    public ReactiveArmorSystem(GameContext context) {
        this.context = context;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        ReactiveArmorComponent comp = Mappers.reactiveArmor.get(player);
        if (comp == null || comp.ready || comp.cooldown <= 0f) return;

        comp.remainingCooldown -= deltaTime;
        if (comp.remainingCooldown <= 0f) {
            comp.remainingCooldown = 0f;
            comp.ready = true;
        }
    }
}
