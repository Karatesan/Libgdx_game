package com.karatesan.game.ecs.systems.economy;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.Gdx;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.perk.PerkDefinition;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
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
            if (!choice.suppressSkipHeal && health != null && config.skipHealPercent > 0f) {
                float prevHp = health.currentHp;
                float intendedHeal = health.maxHp * config.skipHealPercent;
                health.currentHp = Math.min(health.maxHp, health.currentHp + intendedHeal);
                RunStatsComponent stats = context.getRunStats();
                if (stats != null) {
                    float actualHeal = health.currentHp - prevHp;
                    stats.hpHealedSkip += actualHeal;
                    stats.hpOverhealWasted += Math.max(0f, intendedHeal - actualHeal);
                }
            }
            cleanUp(player);
            return;
        }

        PerkInventoryComponent inventory = Mappers.perks.get(player);
        PerkDefinition definition = perkDirector.get(choice.perkId);

        int nextLevel = inventory.getLevel(choice.perkId) + 1;
        if (nextLevel > definition.maxLevel) {
            if (Gdx.app != null) Gdx.app.error(TAG, "Perk already maxed: " + choice.perkId);
            cleanUp(player);
            return;
        }
        perkDirector.grantLevel(player, inventory, definition, nextLevel, getEngine());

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
