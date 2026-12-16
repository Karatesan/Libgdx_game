package com.karatesan.game.ecs.systems.economy;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.data.perk.PerkOffer;
import com.karatesan.game.data.perk.PerkPicker;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.event.LevelUpComponent;
import com.karatesan.game.ecs.components.perks.PerkChoiceComponent;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.stats.UtilityStatsComponent;

/**
 * Headless / bot counterpart to {@code UISystem}'s level-up flow.
 * When the player levels up, immediately generates offers and delegates selection to {@link PerkPicker}.
 */
public class BotPerkSelectionSystem extends EntitySystem {

    private final GameContext context;
    private final GameConfig config;
    private final PerkDirector perkDirector;
    private final PerkPicker picker;
    private final boolean suppressSkipHeal;

    public BotPerkSelectionSystem(GameContext context, GameConfig config, PerkDirector perkDirector,
                                  PerkPicker picker, boolean suppressSkipHeal) {
        this.context = context;
        this.config = config;
        this.perkDirector = perkDirector;
        this.picker = picker;
        this.suppressSkipHeal = suppressSkipHeal;
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        Entity sessionEntity = context.getSession();
        if (player == null || sessionEntity == null) return;
        if (!Mappers.levelUp.has(player) || Mappers.perkChoice.has(player)) return;

        PerkInventoryComponent inventory = Mappers.perks.get(player);
        UtilityStatsComponent utility = Mappers.utility.get(player);
        SessionComponent session = Mappers.session.get(sessionEntity);

        int offerCount = config.basePerkChoices + utility.extraPerkChoices;
        Array<PerkOffer> offers = perkDirector.generateOffers(inventory, offerCount, utility.luck, session.currentWave);
        if (offers.isEmpty()) {
            player.remove(LevelUpComponent.class);
            return;
        }

        PerkOffer selected = picker.pick(offers, player);
        PerkChoiceComponent choice = getEngine().createComponent(PerkChoiceComponent.class);
        if (selected == null) {
            choice.skipped = true;
            choice.suppressSkipHeal = suppressSkipHeal;
        } else {
            choice.perkId = selected.definition.id;
        }
        player.add(choice);
    }
}
