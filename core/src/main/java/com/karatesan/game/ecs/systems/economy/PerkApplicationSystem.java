package com.karatesan.game.ecs.systems.economy;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.Gdx;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.perk.PerkDefinition;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.data.perk.PerkEffect;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.event.LevelUpComponent;
import com.karatesan.game.ecs.components.event.StatsRecalculationFlag;
import com.karatesan.game.ecs.components.perks.PerkChoiceComponent;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;

public class PerkApplicationSystem extends EntitySystem {

    private static final String TAG = "PerkApplicationSystem";

    private final PerkDirector perkDirector;
    private final GameContext context;
    private final GameConfig config;

    public PerkApplicationSystem(PerkDirector perkDirector, GameContext context, GameConfig config) {
        this.perkDirector = perkDirector;
        this.context = context;
        this.config = config;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        PerkChoiceComponent choice = Mappers.perkChoice.get(player);
        if (choice == null) return;

        if (choice.skipped) {
            HealthComponent health = Mappers.health.get(player);
            if (health != null && config.skipHealPercent > 0f) {
                health.currentHp = Math.min(health.maxHp, health.currentHp + health.maxHp * config.skipHealPercent);
            }
            cleanUp(player);
            return;
        }

        PerkInventoryComponent inventory = Mappers.perks.get(player);
        PerkDefinition definition = perkDirector.get(choice.perkId);

        int nextLevel = inventory.getLevel(choice.perkId) + 1;
        if (nextLevel > definition.maxLevel) {
            Gdx.app.error(TAG, "Perk already maxed: " + choice.perkId);
            cleanUp(player);
            return;
        }
        // Record in inventory
        if (!inventory.acquiredPerks.containsKey(choice.perkId)) {
            inventory.acquisitionOrder.add(choice.perkId);
        }
        inventory.acquiredPerks.put(choice.perkId, nextLevel);
        perkDirector.applyPerk(player, choice.perkId, nextLevel, getEngine());

        PerkLevel levelData = definition.getLevel(nextLevel);
        for (PerkEffect effect : levelData.onAcquireEffects) {
            switch (effect.target) {
                case "GRANT_REROLL" -> inventory.rerolls += (int) effect.value;
                case "GRANT_BANISH" -> inventory.banishes += (int) effect.value;
            }
        }

        // Flag for stat rebuild — StatRecalculationSystem handles the math
        if (!Mappers.recalcFlag.has(player)) {
            player.add((getEngine()).createComponent(StatsRecalculationFlag.class));
        }
        cleanUp(player);
    }

    private void cleanUp(Entity player) {
        player.remove(PerkChoiceComponent.class);
        player.remove(LevelUpComponent.class);
    }
}
