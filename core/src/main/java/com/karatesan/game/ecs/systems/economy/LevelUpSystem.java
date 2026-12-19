package com.karatesan.game.ecs.systems.economy;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.economy.LevelDataComponent;
import com.karatesan.game.ecs.components.event.LevelUpComponent;
import com.karatesan.game.ecs.components.event.StatsRecalculationFlag;
import com.karatesan.game.ecs.utility.PausableSystem;

public class LevelUpSystem extends EntitySystem implements PausableSystem {

    private final GameContext context;
    private final GameConfig config;
    private final PerkDirector perkDirector;

    public LevelUpSystem(GameContext context, GameConfig config, PerkDirector perkDirector) {
        this.context = context;
        this.config = config;
        this.perkDirector = perkDirector;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        if (player == null) return;

        // Don't trigger another level-up while one is pending
        if (Mappers.levelUp.has(player)) return;
        if (Mappers.perkChoice.has(player)) return;

        LevelDataComponent levelData = Mappers.level.get(player);
        if (levelData.currentXp >= levelData.xpToNextLevel) {
            levelData.currentXp -= levelData.xpToNextLevel;
            levelData.currentLevel++;
            levelData.xpToNextLevel = config.xpThreshold(levelData.currentLevel);

            if (!Mappers.recalcFlag.has(player)) {
                player.add(getEngine().createComponent(StatsRecalculationFlag.class));
            }

            if (perkDirector.hasAvailablePerks(Mappers.perks.get(player))) {
                player.add(getEngine().createComponent(LevelUpComponent.class));
            }
        }
    }
}
