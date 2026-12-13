package com.karatesan.game.ecs.systems.combat;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.InvincibilityComponent;
import com.karatesan.game.ecs.components.event.FatalDamageComponent;
import com.karatesan.game.ecs.components.perks.CheatDeathComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.utility.PausableSystem;

public class CheatDeathSystem extends EntitySystem implements PausableSystem {

    private GameContext gameContext;

    public CheatDeathSystem(GameContext gameContext) {
        this.gameContext = gameContext;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = gameContext.getPlayer();

        CheatDeathComponent cheatDeathComponent = Mappers.cheatDeath.get(player);
        if (cheatDeathComponent == null) return;
        cheatDeathComponent.remainingCooldown = Math.max(0, cheatDeathComponent.remainingCooldown - deltaTime);
        if (cheatDeathComponent.remainingCooldown > 0) return;

        //check if player got hit to death
        if (!Mappers.fatalDamage.has(player)) return;

        HealthComponent healthComponent = Mappers.health.get(player);

//we dont have to check for existing iframe as after fatal damage it wont be attached and with it we would not have died
        InvincibilityComponent invincibility = getEngine().createComponent(InvincibilityComponent.class);
        invincibility.timer = cheatDeathComponent.invincibilityDuration;
        player.add(invincibility);

        healthComponent.currentHp = Math.max(cheatDeathComponent.restoreHpPercent * healthComponent.maxHp, 1);
        cheatDeathComponent.remainingCooldown = cheatDeathComponent.cooldown;
        player.remove(FatalDamageComponent.class);
    }
}
