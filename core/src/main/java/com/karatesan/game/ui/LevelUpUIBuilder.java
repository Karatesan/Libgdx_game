package com.karatesan.game.ui;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.data.perk.PerkOffer;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Builds and manages the Steampunk Arcane Level-Up perk offer screen, including
 * MTG-style {@link PerkCardWidget} cards, hotkeys (1-5), action buttons, and the
 * snappy 0.55s pick celebration animation.
 */
public class LevelUpUIBuilder implements Disposable {

    private static final float CARD_HEIGHT = 410f;
    private static final float CELEBRATION_DURATION = 0.55f;
    private static final float FADE_OUT_DURATION = 0.18f;
    private static final float GLIDE_DURATION = 0.28f;
    private static final float CELEBRATION_SCALE = 1.18f;
    private static final int SPARK_COUNT = 18;

    private final BitmapFont titleFont;
    private final BitmapFont bodyFont;
    private final BitmapFont smallFont;
    private final ShapeDrawer shapeDrawer;
    private final Stage stage;
    private final PerkDirector perkDirector;
    private final PerkSelectionListener callback;
    private final GameConfig config;
    private final PerkCardArtBank artBank = new PerkCardArtBank();

    private Array<PerkOffer> currentOffers;
    private final Array<PerkCardWidget> cardWidgets = new Array<>();
    private float currentLuck;
    private int currentOfferCount;
    private int currentWave;
    private PerkInventoryComponent currentInventory;

    private Table rootTable;
    private CelebrationOverlay activeCelebration;
    private InputListener keyListener;
    private boolean celebrating = false;

    public LevelUpUIBuilder(BitmapFont titleFont, BitmapFont bodyFont, BitmapFont smallFont,
                            ShapeDrawer shapeDrawer, Stage stage, PerkDirector perkDirector,
                            PerkSelectionListener callback, GameConfig config) {
        this.titleFont = titleFont;
        this.bodyFont = bodyFont;
        this.smallFont = smallFont;
        this.shapeDrawer = shapeDrawer;
        this.stage = stage;
        this.callback = callback;
        this.perkDirector = perkDirector;
        this.config = config;
    }

    public boolean buildPerkUI(float luck, int offerCount, int currentWave, PerkInventoryComponent inventory) {
        this.currentLuck = luck;
        this.currentOfferCount = offerCount;
        this.currentWave = currentWave;
        this.currentInventory = inventory;
        this.celebrating = false;
        this.activeCelebration = null;
        this.currentOffers = perkDirector.generateOffers(inventory, offerCount, luck, currentWave);

        if (currentOffers.size == 0) {
            return false;
        }

        rebuildStage();
        return true;
    }

    public void clearState() {
        celebrating = false;
        activeCelebration = null;
        cardWidgets.clear();
        if (keyListener != null) {
            stage.removeListener(keyListener);
            keyListener = null;
        }
        stage.clear();
    }

    private void rebuildStage() {
        if (keyListener != null) {
            stage.removeListener(keyListener);
            keyListener = null;
        }
        stage.clear();
        cardWidgets.clear();
        celebrating = false;
        activeCelebration = null;

        rootTable = new Table();
        rootTable.setFillParent(true);
        rootTable.center();

        int offerCount = currentOffers.size;
        int cols = Math.max(1, offerCount);
        float cardWidth = computeCardWidth(offerCount);
        float cardPad = offerCount >= 5 ? 7f : (offerCount == 4 ? 9f : 12f);

        // ── Header ──
        Label title = new Label("LEVEL UP  -  CHOOSE AN UPGRADE",
            new Label.LabelStyle(titleFont, PerkCardTheme.BRASS_BRIGHT));
        title.setFontScale(1.15f);
        title.setAlignment(Align.center);
        rootTable.add(title).colspan(cols).padBottom(4f);
        rootTable.row();

        float ruleWidth = Math.min(720f, cols * (cardWidth + cardPad * 2f) - 40f);
        rootTable.add(new HeaderRule()).colspan(cols).width(ruleWidth).height(10f).padBottom(4f);
        rootTable.row();

        String slotsText = "SLOTS  " + currentInventory.acquiredPerks.size + " / " + config.maxPerkSlots
            + "   |   WAVE " + currentWave;
        Label slotsLabel = new Label(slotsText, new Label.LabelStyle(smallFont, PerkCardTheme.MUTED_SLATE));
        slotsLabel.setAlignment(Align.center);
        rootTable.add(slotsLabel).colspan(cols).padBottom(16f);
        rootTable.row();

        // ── Cards + Optional Banish Button ──
        for (int i = 0; i < offerCount; i++) {
            final int index = i;
            final PerkOffer offer = currentOffers.get(i);
            Table column = new Table();

            PerkCardWidget card = new PerkCardWidget(
                offer,
                i + 1,
                cardWidth,
                CARD_HEIGHT,
                titleFont,
                bodyFont,
                smallFont,
                shapeDrawer,
                artBank.getArt(offer.definition.id),
                () -> startPickCelebration(index)
            );
            cardWidgets.add(card);
            column.add(card).size(cardWidth, CARD_HEIGHT);

            if (currentInventory.banishes > 0) {
                column.row();
                SteampunkButton banishBtn = new SteampunkButton(
                    "BANISH (" + currentInventory.banishes + ")",
                    smallFont,
                    PerkCardTheme.CORAL_PENALTY,
                    PerkCardTheme.BANISH_BURGUNDY,
                    PerkCardTheme.BANISH_HOVER,
                    Color.valueOf("A6633C"),
                    true,
                    () -> onBanishClicked(index, offer)
                );
                column.add(banishBtn).width(cardWidth).height(32f).padTop(8f);
            }

            rootTable.add(column).pad(0f, cardPad, 0f, cardPad).top();
        }
        rootTable.row();

        // ── Bottom Action Bar (Reroll + Skip) ──
        Table actions = new Table();
        boolean canReroll = currentInventory.rerolls > 0;
        SteampunkButton rerollBtn = new SteampunkButton(
            "REROLL (" + currentInventory.rerolls + ")",
            smallFont,
            canReroll ? PerkCardTheme.AETHER_CYAN : PerkCardTheme.MUTED_SLATE,
            canReroll ? PerkCardTheme.BUTTON_NAVY : PerkCardTheme.BUTTON_DISABLED,
            PerkCardTheme.BUTTON_HOVER,
            canReroll ? PerkCardTheme.AETHER_CYAN : Color.valueOf("3E4754"),
            canReroll,
            this::onRerollClicked
        );
        actions.add(rerollBtn).width(190f).height(38f).pad(0f, 10f, 0f, 10f);

        String skipText = "SKIP  (+" + Math.round(config.skipHealPercent * 100f) + "% HP)";
        SteampunkButton skipBtn = new SteampunkButton(
            skipText,
            smallFont,
            PerkCardTheme.CREAM_TEXT,
            PerkCardTheme.BUTTON_NAVY,
            PerkCardTheme.BUTTON_HOVER,
            PerkCardTheme.BRASS_GOLD,
            true,
            () -> {
                if (!celebrating) callback.perkSkipCallback();
            }
        );
        actions.add(skipBtn).width(190f).height(38f).pad(0f, 10f, 0f, 10f);

        rootTable.add(actions).colspan(cols).padTop(18f);
        stage.addActor(rootTable);

        // ── Keyboard Hotkeys (1-5 to select, Space/Enter to fast-skip celebration) ──
        keyListener = new InputListener() {
            @Override
            public boolean keyDown(InputEvent event, int keycode) {
                if (celebrating && activeCelebration != null) {
                    if (keycode == Input.Keys.SPACE || keycode == Input.Keys.ENTER) {
                        activeCelebration.finishImmediately();
                        return true;
                    }
                    return false;
                }
                int idx = switch (keycode) {
                    case Input.Keys.NUM_1 -> 0;
                    case Input.Keys.NUM_2 -> 1;
                    case Input.Keys.NUM_3 -> 2;
                    case Input.Keys.NUM_4 -> 3;
                    case Input.Keys.NUM_5 -> 4;
                    default -> -1;
                };
                if (idx >= 0 && idx < cardWidgets.size) {
                    startPickCelebration(idx);
                    return true;
                }
                return false;
            }
        };
        stage.addListener(keyListener);
        stage.setKeyboardFocus(rootTable);
    }

    private void startPickCelebration(int index) {
        if (celebrating || index < 0 || index >= cardWidgets.size) return;
        celebrating = true;

        PerkCardWidget selectedCard = cardWidgets.get(index);
        PerkOffer selectedOffer = selectedCard.getOffer();

        // Lock all cards and buttons
        rootTable.setTouchable(Touchable.disabled);
        for (int i = 0; i < cardWidgets.size; i++) {
            cardWidgets.get(i).setInputLocked(true);
        }

        Vector2 startStagePos = selectedCard.getStagePosition(new Vector2());
        float startScale = selectedCard.getScaleX();
        float cardW = selectedCard.getWidth();
        float cardH = selectedCard.getHeight();

        selectedCard.beginCelebration();
        selectedCard.remove();

        activeCelebration = new CelebrationOverlay(
            selectedCard, selectedOffer, startStagePos, startScale, cardW, cardH);
        stage.addActor(activeCelebration);
    }

    private void onRerollClicked() {
        if (celebrating || currentInventory.rerolls <= 0) return;
        currentInventory.rerolls--;
        currentOffers = perkDirector.generateOffers(
            currentInventory, currentOfferCount, currentLuck, currentWave, currentOffers);
        if (currentOffers.size == 0) {
            callback.perkSkipCallback();
        } else {
            rebuildStage();
        }
    }

    private void onBanishClicked(int index, PerkOffer offer) {
        if (celebrating || currentInventory.banishes <= 0) return;
        currentInventory.banished.add(offer.definition.id);
        currentInventory.banishes--;
        Array<PerkOffer> replacement = perkDirector.generateOffers(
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

    private static float computeCardWidth(int offerCount) {
        if (offerCount <= 3) return 260f;
        if (offerCount == 4) return 235f;
        return 210f;
    }

    @Override
    public void dispose() {
        artBank.dispose();
    }

    // ── Steampunk Beveled Button ──────────────────────────────────────────────

    private final class SteampunkButton extends Table {
        private final Color bgColor;
        private final Color hoverBgColor;
        private final Color borderColor;
        private final boolean enabled;
        private final Color workColor = new Color();
        private boolean isHovered = false;

        SteampunkButton(String text, BitmapFont font, Color textColor, Color bgColor, Color hoverBgColor,
                        Color borderColor, boolean enabled, Runnable onClick) {
            this.bgColor = bgColor;
            this.hoverBgColor = hoverBgColor;
            this.borderColor = borderColor;
            this.enabled = enabled;

            Label label = new Label(text, new Label.LabelStyle(font, textColor));
            label.setAlignment(Align.center);
            add(label).expand().center().pad(4f, 10f, 4f, 10f);

            if (enabled) {
                setTouchable(Touchable.enabled);
                addListener(new ClickListener() {
                    @Override
                    public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                        if (pointer == -1 && !celebrating) isHovered = true;
                    }

                    @Override
                    public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                        if (pointer == -1) isHovered = false;
                    }

                    @Override
                    public void clicked(InputEvent event, float x, float y) {
                        if (!celebrating && onClick != null) {
                            onClick.run();
                        }
                    }
                });
            } else {
                setTouchable(Touchable.disabled);
            }
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            float x = getX();
            float y = getY();
            float w = getWidth();
            float h = getHeight();
            float alpha = parentAlpha * getColor().a;
            if (alpha <= 0.001f) return;

            Color fill = (enabled && isHovered) ? hoverBgColor : bgColor;
            workColor.set(0f, 0f, 0f, 0.35f * alpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.filledRectangle(x + 2f, y - 2f, w, h);

            workColor.set(fill.r, fill.g, fill.b, fill.a * alpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.filledRectangle(x, y, w, h);

            workColor.set(borderColor.r, borderColor.g, borderColor.b,
                (isHovered && enabled ? 0.98f : 0.72f) * alpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.rectangle(x, y, w, h, isHovered && enabled ? 1.8f : 1.3f);

            // Inner Art Deco hairline inset
            workColor.set(borderColor.r, borderColor.g, borderColor.b,
                (isHovered && enabled ? 0.55f : 0.34f) * alpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.rectangle(x + 3.5f, y + 3.5f, w - 7f, h - 7f, 1f);

            // Stepped Art Deco corner ticks
            float t = 5f;
            workColor.set(PerkCardTheme.BRASS_BRIGHT.r, PerkCardTheme.BRASS_BRIGHT.g,
                PerkCardTheme.BRASS_BRIGHT.b, (isHovered && enabled ? 0.85f : 0.45f) * alpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.line(x, y + h, x + t, y + h, 1.5f);
            shapeDrawer.line(x, y + h, x, y + h - t, 1.5f);
            shapeDrawer.line(x + w, y + h, x + w - t, y + h, 1.5f);
            shapeDrawer.line(x + w, y + h, x + w, y + h - t, 1.5f);
            shapeDrawer.line(x, y, x + t, y, 1.5f);
            shapeDrawer.line(x, y, x, y + t, 1.5f);
            shapeDrawer.line(x + w, y, x + w - t, y, 1.5f);
            shapeDrawer.line(x + w, y, x + w, y + t, 1.5f);

            // Tiny brass diamond end-caps
            workColor.set(borderColor.r, borderColor.g, borderColor.b, 0.9f * alpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.filledPolygon(x + 7f, y + h * 0.5f, 4, 2.2f, MathUtils.PI * 0.25f);
            shapeDrawer.filledPolygon(x + w - 7f, y + h * 0.5f, 4, 2.2f, MathUtils.PI * 0.25f);

            batch.setColor(Color.WHITE);
            super.draw(batch, parentAlpha);
        }
    }

    // ── Art Deco Header Rule ─────────────────────────────────────────────────

    private final class HeaderRule extends Actor {
        private final Color workColor = new Color();

        @Override
        public void draw(Batch batch, float parentAlpha) {
            float x = getX();
            float cy = getY() + getHeight() * 0.5f;
            float w = getWidth();
            float cx = x + w * 0.5f;
            float alpha = parentAlpha * getColor().a;

            workColor.set(PerkCardTheme.BRASS_GOLD.r, PerkCardTheme.BRASS_GOLD.g,
                PerkCardTheme.BRASS_GOLD.b, 0.65f * alpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.line(x, cy, cx - 18f, cy, 1.2f);
            shapeDrawer.line(cx + 18f, cy, x + w, cy, 1.2f);

            workColor.set(PerkCardTheme.BRASS_DARK.r, PerkCardTheme.BRASS_DARK.g,
                PerkCardTheme.BRASS_DARK.b, 0.85f * alpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.line(x + 40f, cy - 3f, cx - 22f, cy - 3f, 1f);
            shapeDrawer.line(cx + 22f, cy - 3f, x + w - 40f, cy - 3f, 1f);

            workColor.set(PerkCardTheme.BRASS_BRIGHT.r, PerkCardTheme.BRASS_BRIGHT.g,
                PerkCardTheme.BRASS_BRIGHT.b, 0.9f * alpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.filledPolygon(cx, cy, 4, 4.2f, MathUtils.PI * 0.25f);
            shapeDrawer.filledPolygon(cx - 12f, cy, 4, 2.4f, MathUtils.PI * 0.25f);
            shapeDrawer.filledPolygon(cx + 12f, cy, 4, 2.4f, MathUtils.PI * 0.25f);
            shapeDrawer.filledPolygon(x, cy, 4, 2.2f, MathUtils.PI * 0.25f);
            shapeDrawer.filledPolygon(x + w, cy, 4, 2.2f, MathUtils.PI * 0.25f);

            batch.setColor(Color.WHITE);
        }
    }

    // ── Zero-GC Pick Celebration Overlay ────────────────────────────────────

    private final class CelebrationOverlay extends Group {
        private final PerkCardWidget card;
        private final PerkOffer selectedOffer;
        private final PerkCardTheme theme;
        private final float startX;
        private final float startY;
        private final float startScale;
        private final float cardW;
        private final float cardH;

        private final float[] sparkAngles = new float[SPARK_COUNT];
        private final float[] sparkSpeeds = new float[SPARK_COUNT];
        private final float[] sparkSizes = new float[SPARK_COUNT];
        private final Color workColor = new Color();

        private float elapsed = 0f;
        private boolean finished = false;

        CelebrationOverlay(PerkCardWidget card, PerkOffer selectedOffer, Vector2 startStagePos,
                           float startScale, float cardW, float cardH) {
            this.card = card;
            this.selectedOffer = selectedOffer;
            this.theme = card.getTheme();
            this.startX = startStagePos.x;
            this.startY = startStagePos.y;
            this.startScale = startScale;
            this.cardW = cardW;
            this.cardH = cardH;

            setSize(stage.getWidth(), stage.getHeight());
            setTouchable(Touchable.enabled);

            // Deterministic radial burst parameters (zero GC)
            int seed = selectedOffer.definition.id != null ? selectedOffer.definition.id.hashCode() : 17;
            for (int i = 0; i < SPARK_COUNT; i++) {
                float baseAng = (360f / SPARK_COUNT) * i;
                float jitter = ((seed + i * 73) % 15) - 7f;
                sparkAngles[i] = baseAng + jitter;
                sparkSpeeds[i] = 175f + Math.abs((seed + i * 41) % 140);
                sparkSizes[i] = 3.2f + Math.abs((seed + i * 19) % 4);
            }

            card.setSize(cardW, cardH);
            card.setOrigin(Align.center);
            card.setPosition(startX, startY);
            card.setScale(startScale);
            addActor(card);

            // Allow clicking anywhere during celebration to fast-skip
            addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent event, float x, float y) {
                    finishImmediately();
                }
            });
        }

        void finishImmediately() {
            if (finished) return;
            finished = true;
            celebrating = false;
            activeCelebration = null;
            callback.perkSelectionCallback(selectedOffer);
        }

        @Override
        public void act(float delta) {
            super.act(delta);
            if (finished) return;

            elapsed += delta;
            float viewW = stage.getWidth();
            float viewH = stage.getHeight();
            setSize(viewW, viewH);

            // Fade out unselected cards, header, and buttons
            float fadeT = MathUtils.clamp(elapsed / FADE_OUT_DURATION, 0f, 1f);
            rootTable.getColor().a = 1f - fadeT;

            // Glide selected card to exact center + scale up
            float moveT = Interpolation.pow3Out.apply(MathUtils.clamp(elapsed / GLIDE_DURATION, 0f, 1f));
            float targetX = (viewW - cardW) * 0.5f;
            float targetY = (viewH - cardH) * 0.5f;
            card.setPosition(MathUtils.lerp(startX, targetX, moveT), MathUtils.lerp(startY, targetY, moveT));
            card.setScale(MathUtils.lerp(startScale, CELEBRATION_SCALE, moveT));

            // Bright gleam flash peaking right as card locks into center
            float flashT = MathUtils.clamp((elapsed - 0.08f) / 0.34f, 0f, 1f);
            card.setCelebrationFlash(flashT > 0f && flashT < 1f ? MathUtils.sin(flashT * MathUtils.PI) : 0f);

            if (elapsed >= CELEBRATION_DURATION) {
                finishImmediately();
            }
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            float viewW = getWidth();
            float viewH = getHeight();
            float cx = card.getX() + cardW * 0.5f;
            float cy = card.getY() + cardH * 0.5f;
            float norm = MathUtils.clamp(elapsed / CELEBRATION_DURATION, 0f, 1f);

            // Extra backdrop darkening behind promoted card
            float dimAlpha = 0.38f * MathUtils.clamp(elapsed / FADE_OUT_DURATION, 0f, 1f);
            workColor.set(0.03f, 0.04f, 0.07f, dimAlpha * parentAlpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.filledRectangle(0f, 0f, viewW, viewH);

            // Expanding rarity shockwave ring
            float ringT = MathUtils.clamp(elapsed / 0.45f, 0f, 1f);
            float ringR = MathUtils.lerp(90f, 340f, Interpolation.pow2Out.apply(ringT));
            float ringAlpha = (1f - ringT) * 0.85f * parentAlpha;
            workColor.set(theme.glowColor.r, theme.glowColor.g, theme.glowColor.b, ringAlpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.circle(cx, cy, ringR, MathUtils.lerp(6f, 1.5f, ringT));

            // Secondary brass ring
            if (elapsed > 0.06f) {
                float r2T = MathUtils.clamp((elapsed - 0.06f) / 0.42f, 0f, 1f);
                float r2 = MathUtils.lerp(75f, 275f, Interpolation.pow2Out.apply(r2T));
                workColor.set(PerkCardTheme.BRASS_BRIGHT.r, PerkCardTheme.BRASS_BRIGHT.g,
                    PerkCardTheme.BRASS_BRIGHT.b, (1f - r2T) * 0.65f * parentAlpha);
                shapeDrawer.setColor(workColor);
                shapeDrawer.circle(cx, cy, r2, 2.2f);
            }

            // Rotating brass diamond halo behind card
            float haloFade = MathUtils.sin(norm * MathUtils.PI);
            float haloR = 165f + 35f * norm;
            workColor.set(theme.frameHighlight.r, theme.frameHighlight.g,
                theme.frameHighlight.b, haloFade * 0.42f * parentAlpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.polygon(cx, cy, 4, haloR, MathUtils.PI * 0.25f + elapsed * 1.55f);
            workColor.set(PerkCardTheme.BRASS_GOLD.r, PerkCardTheme.BRASS_GOLD.g,
                PerkCardTheme.BRASS_GOLD.b, haloFade * 0.30f * parentAlpha);
            shapeDrawer.setColor(workColor);
            shapeDrawer.polygon(cx, cy, 4, haloR * 0.86f, -elapsed * 1.15f);

            // 18 deterministic radial sparks
            float sparkFade = (1f - norm) * (1f - norm) * parentAlpha;
            if (sparkFade > 0.01f) {
                for (int i = 0; i < SPARK_COUNT; i++) {
                    float dist = 95f + sparkSpeeds[i] * Interpolation.pow2Out.apply(norm);
                    float ang = sparkAngles[i];
                    float sx = cx + MathUtils.cosDeg(ang) * dist;
                    float sy = cy + MathUtils.sinDeg(ang) * dist;
                    Color sc = (i % 3 == 0) ? PerkCardTheme.BRASS_BRIGHT : theme.glowColor;
                    workColor.set(sc.r, sc.g, sc.b, sparkFade * 0.95f);
                    shapeDrawer.setColor(workColor);
                    shapeDrawer.filledPolygon(sx, sy, 4, sparkSizes[i] * (1f - norm * 0.4f),
                        (ang + 45f) * MathUtils.degreesToRadians);
                }
            }

            batch.setColor(Color.WHITE);
            super.draw(batch, parentAlpha);
        }
    }
}
