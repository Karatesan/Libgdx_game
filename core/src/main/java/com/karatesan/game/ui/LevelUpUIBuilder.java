package com.karatesan.game.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.data.perk.PerkOffer;
import com.karatesan.game.data.registry.PerkRegistry;
import space.earlygrey.shapedrawer.ShapeDrawer;

public class LevelUpUIBuilder {
    private final Label.LabelStyle styleWhite;
    private final Label.LabelStyle styleGray;
    private final Label.LabelStyle styleDarkGray;
    private final Label.LabelStyle styleCyan;
    private final Label.LabelStyle styleGreen;
    private final Label.LabelStyle styleYellow;
    private final Label.LabelStyle styleRed;

    private final Stage stage;
    private final PerkRegistry perkRegistry;
    private final PerkSelectionListener callback;
    private final GameConfig config;

    private final Drawable cardBg;
    private final Drawable cardHoverBg;
    private final Drawable separatorBg;
    private final Drawable buttonBg;
    private final Drawable buttonHoverBg;
    private final Drawable buttonDisabledBg;
    private final Drawable banishBg;
    private final Drawable banishHoverBg;

    private Array<PerkOffer> currentOffers;
    private float currentLuck;
    private int currentOfferCount;
    private int currentWave;
    private PerkInventoryComponent currentInventory;

    private static final float CARD_WIDTH = 220f;
    private static final float CARD_PAD = 12f;
    private static final float PERK_FONT_SCALE = 0.35f;

    public LevelUpUIBuilder(BitmapFont font, ShapeDrawer shapeDrawer, Stage stage, PerkRegistry perkRegistry,
                            PerkSelectionListener callback, GameConfig config) {
        this.stage = stage;
        this.callback = callback;
        this.perkRegistry = perkRegistry;
        this.config = config;

        TextureRegionDrawable base = new TextureRegionDrawable(shapeDrawer.getRegion());
        cardBg = base.tint(new Color(0.15f, 0.15f, 0.2f, 0.95f));
        cardHoverBg = base.tint(new Color(0.25f, 0.25f, 0.35f, 0.95f));
        separatorBg = base.tint(Color.GRAY);
        buttonBg = base.tint(new Color(0.20f, 0.22f, 0.28f, 0.95f));
        buttonHoverBg = base.tint(new Color(0.32f, 0.35f, 0.45f, 0.95f));
        buttonDisabledBg = base.tint(new Color(0.12f, 0.12f, 0.14f, 0.70f));
        banishBg = base.tint(new Color(0.35f, 0.14f, 0.14f, 0.95f));
        banishHoverBg = base.tint(new Color(0.50f, 0.20f, 0.20f, 0.95f));

        styleWhite = new Label.LabelStyle(font, Color.WHITE);
        styleGray = new Label.LabelStyle(font, Color.LIGHT_GRAY);
        styleDarkGray = new Label.LabelStyle(font, Color.DARK_GRAY);
        styleCyan = new Label.LabelStyle(font, Color.CYAN);
        styleGreen = new Label.LabelStyle(font, Color.GREEN);
        styleYellow = new Label.LabelStyle(font, Color.YELLOW);
        styleRed = new Label.LabelStyle(font, Color.SALMON);
    }


    public boolean buildPerkUI(float luck, int offerCount, int currentWave, PerkInventoryComponent inventory) {
        this.currentLuck = luck;
        this.currentOfferCount = offerCount;
        this.currentWave = currentWave;
        this.currentInventory = inventory;
        this.currentOffers = perkRegistry.generateOffers(inventory, offerCount, luck, currentWave);

        // Edge case: all perks maxed or no slots
        if (currentOffers.size == 0) {
            return false;
        }

        rebuildStage();
        return true;
    }

    private void rebuildStage() {
        stage.clear();

        Table root = new Table();
        root.setFillParent(true);
        root.center();

        int cols = Math.max(1, currentOffers.size);

        // Title
        Label title = createLabel("CHOOSE A PERK", styleYellow);
        root.add(title).colspan(cols).padBottom(8f);
        root.row();

        // Slots indicator
        String slotsText = "Slots " + currentInventory.acquiredPerks.size + " / " + config.maxPerkSlots;
        Label slotsLabel = createLabel(slotsText, styleGray);
        root.add(slotsLabel).colspan(cols).padBottom(20f);
        root.row();

        // Cards + optional Banish button underneath each card
        for (int i = 0; i < currentOffers.size; i++) {
            final int index = i;
            final PerkOffer offer = currentOffers.get(i);
            Table column = new Table();
            column.add(buildCard(offer)).width(CARD_WIDTH).expandY().fillY();

            if (currentInventory.banishes > 0) {
                column.row();
                Table banishBtn = buildActionButton("BANISH (" + currentInventory.banishes + ")",
                    styleRed, banishBg, banishHoverBg, true, () -> onBanishClicked(index, offer));
                column.add(banishBtn).width(CARD_WIDTH).padTop(6f);
            }

            root.add(column).pad(10f).fillY();
        }
        root.row();

        // Action bar (Reroll + Skip)
        Table actions = new Table();
        boolean canReroll = currentInventory.rerolls > 0;
        Table rerollBtn = buildActionButton(
            "REROLL (" + currentInventory.rerolls + ")",
            canReroll ? styleCyan : styleDarkGray,
            canReroll ? buttonBg : buttonDisabledBg,
            buttonHoverBg,
            canReroll,
            this::onRerollClicked
        );
        actions.add(rerollBtn).width(180f).pad(8f);

        String skipText = "SKIP (+" + Math.round(config.skipHealPercent * 100f) + "% HP)";
        Table skipBtn = buildActionButton(
            skipText,
            styleWhite,
            buttonBg,
            buttonHoverBg,
            true,
            callback::perkSkipCallback
        );
        actions.add(skipBtn).width(180f).pad(8f);

        root.add(actions).colspan(cols).padTop(20f);
        stage.addActor(root);
    }

    private void onRerollClicked() {
        if (currentInventory.rerolls <= 0) return;
        currentInventory.rerolls--;
        currentOffers = perkRegistry.generateOffers(
            currentInventory, currentOfferCount, currentLuck, currentWave, currentOffers);
        if (currentOffers.size == 0) {
            callback.perkSkipCallback();
        } else {
            rebuildStage();
        }
    }

    private void onBanishClicked(int index, PerkOffer offer) {
        if (currentInventory.banishes <= 0) return;
        currentInventory.banished.add(offer.definition.id);
        currentInventory.banishes--;
        Array<PerkOffer> replacement = perkRegistry.generateOffers(
            currentInventory, 1, currentLuck, currentWave, currentOffers);
        if (replacement.size > 0) {
            currentOffers.set(index, replacement.get(0));
        } else {
            currentOffers.removeIndex(index);
        }
        if (currentOffers.size == 0) {
            callback.perkSkipCallback();
        } else {
            rebuildStage();
        }
    }

    private Table buildActionButton(String text, Label.LabelStyle style, Drawable bg, Drawable hoverBg,
                                    boolean enabled, Runnable onClick) {
        final Table btn = new Table();
        btn.setBackground(bg);
        btn.pad(10f);
        Label label = createLabel(text, style);
        label.setAlignment(Align.center);
        btn.add(label);

        if (enabled) {
            btn.setTouchable(Touchable.enabled);
            btn.addListener(new ClickListener() {
                @Override
                public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                    btn.setBackground(hoverBg);
                }

                @Override
                public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                    btn.setBackground(bg);
                }

                @Override
                public void clicked(InputEvent event, float x, float y) {
                    onClick.run();
                }
            });
        } else {
            btn.setTouchable(Touchable.disabled);
        }
        return btn;
    }

    private Label createLabel(String text, Label.LabelStyle style) {
        Label label = new Label(text, style);
        label.setFontScale(PERK_FONT_SCALE);
        return label;
    }

    private Table buildCard(final PerkOffer offer) {
        final Table card = new Table();
        card.setBackground(cardBg);
        card.pad(CARD_PAD);
        card.defaults().width(CARD_WIDTH - CARD_PAD * 2);
        card.setTouchable(Touchable.enabled);

        // --- Perk Name ---
        Label name = createLabel(offer.definition.name, styleWhite);
        name.setAlignment(Align.center);
        card.add(name).padBottom(8f);
        card.row();

        // --- Flavor Description ---
        Label desc = createLabel(offer.definition.description, styleGray);
        desc.setWrap(true);
        desc.setAlignment(Align.center);
        card.add(desc).padBottom(12f);
        card.row();

        // --- Level Indicator ---
        String levelText = "Level " + offer.nextLevel + " / " + offer.definition.maxLevel;
        Label level = createLabel(levelText, styleCyan);
        level.setAlignment(Align.center);
        card.add(level).padBottom(8f);
        card.row();

        // --- Separator ---
        Image separator = new Image(separatorBg);
        card.add(separator).height(1f).fillX().padBottom(8f);
        card.row();

        // --- What This Level Does ---
        Label effect = createLabel(offer.levelData.levelUpDescription, styleGreen);
        effect.setWrap(true);
        effect.setAlignment(Align.center);
        card.add(effect).expandY().top();

        // --- Interaction ---
        card.addListener(new ClickListener() {
            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                card.setBackground(cardHoverBg);
            }

            @Override
            public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                card.setBackground(cardBg);
            }

            @Override
            public void clicked(InputEvent event, float x, float y) {
                callback.perkSelectionCallback(offer);
            }
        });
        return card;
    }
}
