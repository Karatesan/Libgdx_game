package com.karatesan.game.ecs.systems.render;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.viewport.Viewport;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.data.perk.PerkOffer;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.economy.LevelDataComponent;
import com.karatesan.game.ecs.components.event.LevelUpComponent;
import com.karatesan.game.ecs.components.perks.PerkChoiceComponent;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.stats.UtilityStatsComponent;
import com.karatesan.game.ecs.utility.State;
import com.karatesan.game.ui.HudRenderer;
import com.karatesan.game.ui.LevelUpController;
import com.karatesan.game.ui.LevelUpUIBuilder;
import com.karatesan.game.ui.PerkSelectionListener;
import space.earlygrey.shapedrawer.ShapeDrawer;

public class UISystem extends EntitySystem {

    private final SpriteBatch batch;
    private final HudRenderer hudRenderer;
    private final LevelUpController levelUpController;
    private final Viewport viewport;
    private final GameContext context;
    private final GameConfig config;

    public UISystem(SpriteBatch batch, BitmapFont font, BitmapFont cardTitleFont, BitmapFont cardBodyFont,
                    BitmapFont cardSmallFont, ShapeDrawer shapeDrawer, Viewport viewport, Stage stage,
                    PerkDirector perkDirector, GameContext context, GameConfig config) {
        PerkSelectionListener perkSelectionCallback = new PerkSelectionListener() {
            @Override
            public void perkSelectionCallback(PerkOffer offer) {
                onPerkSelected(offer);
            }

            @Override
            public void perkSkipCallback() {
                onPerkSkipped();
            }
        };
        this.hudRenderer = new HudRenderer(batch, font, shapeDrawer);
        this.levelUpController = new LevelUpController(
            new LevelUpUIBuilder(cardTitleFont, cardBodyFont, cardSmallFont, shapeDrawer, stage, perkDirector,
                perkSelectionCallback, config, context.getAudio()),
            stage);
        this.batch = batch;
        this.viewport = viewport;
        this.context = context;
        this.config = config;
    }

    public void dispose() {
        levelUpController.dispose();
    }

    @Override
    public void update(float deltaTime) {
        Entity player = context.getPlayer();
        Entity sessionEntity = context.getSession();
        if (player == null || sessionEntity == null) return;

        // 1. Get the dynamic width and height of the screen
        float screenW = viewport.getWorldWidth();
        float screenH = viewport.getWorldHeight();

        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        batch.setColor(Color.WHITE); // guarantee clean color state each frame
        batch.begin();

        //Draw hp -----------------------------------------------------------
        HealthComponent health = Mappers.health.get(player);
        hudRenderer.drawHP(health.currentHp, health.maxHp, screenW, screenH);

        var reactive = Mappers.reactiveArmor.get(player);
        boolean hasPlates = reactive != null && reactive.maxPlates > 0;
        if (hasPlates) {
            float progress = 0f;
            if (reactive.currentPlates < reactive.maxPlates && reactive.cooldown > 0f) {
                progress = 1f - (reactive.remainingCooldown / reactive.cooldown);
            }
            hudRenderer.drawIronPlates(reactive.currentPlates, reactive.maxPlates, progress, screenH);
        }

        var pain = Mappers.painEngine.get(player);
        if (pain != null && pain.maxCharge > 0f) {
            hudRenderer.drawPainEngineBar(pain.storedCharge, pain.maxCharge, pain.minTriggerCharge, hasPlates, screenH);
        }

        SessionComponent session = Mappers.session.get(sessionEntity);

        // --- DRAW KILL COUNT (Anchored to Top-Right) ---
        hudRenderer.drawKillCounter(session.killCount, screenW, screenH);

        // --- DRAW CLOCK (Top Center) ZERO GC ---
        hudRenderer.drawTimer(session.timeSurvived, screenW, screenH);

        // --- DRAW WAVE ANNOUNCEMENT (Anchored to Dead Center) ---
        if (session.waveTextTimer > 0) {
            hudRenderer.drawWaveAnnouncement(session.currentWave, screenW, screenH);
        }

        // --- DRAW GAME OVER ---
        if (session.currentState == State.GAME_OVER) {
            hudRenderer.drawGameOver(screenW, screenH);
        }

        // --- DRAW XP BAR (Anchored to Top-Center, just below the clock) ---
        LevelDataComponent levelDataComponent = Mappers.level.get(player);
        hudRenderer.drawXpBar(levelDataComponent.currentXp, levelDataComponent.xpToNextLevel, screenW, screenH);

        if (session.currentState == State.LEVEL_UP) {
            hudRenderer.dimBackground(screenW, screenH);
        }

        batch.end();

        PerkInventoryComponent inventory = Mappers.perks.get(player);
        UtilityStatsComponent statsComponent = Mappers.utility.get(player);
        int offerCount = config.basePerkChoices + statsComponent.extraPerkChoices;

        if (!levelUpController.update(session.currentState, inventory, statsComponent.luck, offerCount,
            session.currentWave, deltaTime)) {
            player.remove(LevelUpComponent.class);
        }
    }

    // =========================================================================
    // PERK SELECTION CALLBACK
    // =========================================================================

    private void onPerkSelected(PerkOffer offer) {
        Entity player = context.getPlayer();
        if (player == null || Mappers.perkChoice.has(player)) return;
        PerkChoiceComponent choice = getEngine().createComponent(PerkChoiceComponent.class);
        choice.perkId = offer.definition.id;
        player.add(choice);
    }

    private void onPerkSkipped() {
        Entity player = context.getPlayer();
        if (player == null || Mappers.perkChoice.has(player)) return;
        PerkChoiceComponent choice = getEngine().createComponent(PerkChoiceComponent.class);
        choice.skipped = true;
        player.add(choice);
    }
}
