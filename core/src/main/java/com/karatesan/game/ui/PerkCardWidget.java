package com.karatesan.game.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.karatesan.game.data.perk.PerkOffer;
import com.karatesan.game.data.perk.Rarity;
import space.earlygrey.shapedrawer.ShapeDrawer;

/**
 * Steampunk / Art Deco vertical perk card rendered with procedural {@link ShapeDrawer}
 * stepped double-hairline frames, corner gussets, rivets, keystone medallions,
 * sunburst blueprint art placeholder, level pips, and restrained metallic sheen.
 */
public class PerkCardWidget extends Table {

    private static final float PAD_X = 16f;
    private static final float PAD_TOP = 13f;
    private static final float PAD_BOTTOM = 13f;
    private static final float HOVER_LIFT = 8f;
    private static final float HOVER_SCALE = 1.028f;
    private static final float HOVER_SPEED = 10f;
    private static final float ART_ASPECT_HEIGHT = 0.54f;

    private final PerkOffer offer;
    private final int hotkeyIndex;
    private final PerkCardTheme theme;
    private final TextureRegion artRegion;
    private final ShapeDrawer shapeDrawer;
    private final int emblemSeed;

    private final Actor artSlot;
    private final Table rulesBox;
    private final Actor dividerSlot;
    private final Table headerBar;
    private final Table rarityBar;

    private final Color workColor = new Color();

    private boolean hovered = false;
    private boolean celebrating = false;
    private boolean inputLocked = false;
    private float hoverProgress = 0f;
    private float visualLiftY = 0f;
    private float shimmerTime;
    private float celebrationFlash = 0f;
    private float hoverFlash = 0f;

    public PerkCardWidget(PerkOffer offer, int hotkeyIndex, float cardWidth, float cardHeight,
                          BitmapFont titleFont, BitmapFont bodyFont, BitmapFont smallFont,
                          ShapeDrawer shapeDrawer, TextureRegion artRegion, Runnable onSelect) {
        this.offer = offer;
        this.hotkeyIndex = hotkeyIndex;
        this.theme = PerkCardTheme.forRarity(offer.definition.rarity);
        this.artRegion = artRegion;
        this.shapeDrawer = shapeDrawer;
        this.emblemSeed = offer.definition.id != null ? offer.definition.id.hashCode() : 0;
        this.shimmerTime = Math.abs(emblemSeed % 100) * 0.037f;

        setTransform(true);
        setTouchable(Touchable.enabled);
        setSize(cardWidth, cardHeight);
        setOrigin(Align.center);
        pad(PAD_TOP, PAD_X, PAD_BOTTOM, PAD_X);
        top();

        float innerW = cardWidth - PAD_X * 2f;
        float artH = Math.round(innerW * ART_ASPECT_HEIGHT);

        // ── 1. Top Nameplate: [hotkey]  Name  ● ● ○ ──
        this.headerBar = new Table();
        Label hotkeyLbl = new Label("[" + hotkeyIndex + "]", new Label.LabelStyle(smallFont, PerkCardTheme.BRASS_GOLD));
        hotkeyLbl.setAlignment(Align.left);
        headerBar.add(hotkeyLbl).left().padRight(5f).top().padTop(3f);

        Label nameLbl = new Label(offer.definition.name, new Label.LabelStyle(titleFont, PerkCardTheme.CREAM_TEXT));
        nameLbl.setAlignment(Align.left);
        nameLbl.setWrap(false);
        nameLbl.setEllipsis(true);
        nameLbl.setFontScale(computeTitleScale(offer.definition.name, cardWidth));
        float pipReserve = offer.definition.maxLevel * 10f + 6f;
        float nameMaxW = Math.max(80f, innerW - 22f - pipReserve);
        headerBar.add(nameLbl).width(nameMaxW).left().expandX().top();

        Actor pipSpacer = new Actor();
        headerBar.add(pipSpacer).width(pipReserve).height(18f).right().top().padTop(3f);

        add(headerBar).width(innerW).height(25f).padBottom(6f);
        row();

        // ── 2. 16:10 Art Window ──
        this.artSlot = new Actor();
        add(artSlot).width(innerW).height(artH).padBottom(7f);
        row();

        // ── 3. Rarity & Tag Strip + NEW / LV / MAX pill ──
        this.rarityBar = new Table();
        String stripText = buildRarityStripText(offer);
        Label rarityLbl = new Label(stripText, new Label.LabelStyle(smallFont, theme.badgeText));
        rarityLbl.setAlignment(Align.left);
        rarityLbl.setEllipsis(true);
        rarityBar.add(rarityLbl).left().expandX().padLeft(9f);

        String pillText = buildLevelBadgeText(offer);
        Color pillTextColor = offer.nextLevel == 1
            ? PerkCardTheme.BRASS_BRIGHT
            : (offer.nextLevel >= offer.definition.maxLevel ? theme.frameHighlight : PerkCardTheme.CREAM_TEXT);
        Label pillLbl = new Label(pillText, new Label.LabelStyle(smallFont, pillTextColor));
        pillLbl.setAlignment(Align.center);
        Table pillCell = new Table();
        pillCell.add(pillLbl).pad(1f, 8f, 1f, 8f);
        rarityBar.add(pillCell).right();

        add(rarityBar).width(innerW).height(20f).padBottom(7f);
        row();

        // ── 4. Recessed Effect Rules Box ──
        this.rulesBox = new Table();
        rulesBox.top().left().pad(9f, 10f, 8f, 10f);
        String formattedRules = PerkDescriptionFormatter.format(offer.levelData.levelUpDescription);
        Label rulesLbl = new Label(formattedRules, new Label.LabelStyle(bodyFont, Color.WHITE));
        rulesLbl.setWrap(true);
        rulesLbl.setAlignment(Align.topLeft);
        rulesBox.add(rulesLbl).width(innerW - 20f).top().left().expandY();

        add(rulesBox).width(innerW).expandY().fill().top().padBottom(6f);
        row();

        // ── 5. Etched Art Deco Divider + Flavor Footer ──
        this.dividerSlot = new Actor();
        add(dividerSlot).width(innerW - 16f).height(4f).padBottom(4f);
        row();

        Label flavorLbl = new Label(offer.definition.description,
            new Label.LabelStyle(smallFont, PerkCardTheme.FLAVOR_TEXT));
        flavorLbl.setWrap(true);
        flavorLbl.setAlignment(Align.center);
        add(flavorLbl).width(innerW - 8f).bottom().padBottom(2f);

        addListener(new ClickListener() {
            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                if (inputLocked || celebrating || pointer != -1) return;
                // Ignore transitions coming from child labels/actors inside this card
                if (fromActor != null && isAscendantOf(fromActor)) return;
                if (!hovered) {
                    hovered = true;
                    hoverFlash = 1f;
                }
            }

            @Override
            public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                if (pointer != -1) return;
                // Ignore transitions going into child labels/actors inside this card
                if (toActor != null && isAscendantOf(toActor)) return;
                hovered = false;
                hoverFlash = 0f;
            }

            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (inputLocked || celebrating) return;
                if (onSelect != null) {
                    onSelect.run();
                }
            }
        });
    }

    public PerkOffer getOffer() {
        return offer;
    }

    public PerkCardTheme getTheme() {
        return theme;
    }

    public void setInputLocked(boolean locked) {
        this.inputLocked = locked;
        if (locked) {
            hovered = false;
            hoverFlash = 0f;
        }
    }

    public void beginCelebration() {
        this.celebrating = true;
        this.inputLocked = true;
        this.hovered = false;
        this.hoverFlash = 0f;
    }

    public void setCelebrationFlash(float flash) {
        this.celebrationFlash = MathUtils.clamp(flash, 0f, 1f);
    }

    public float getVisualLiftY() {
        return visualLiftY;
    }

    @Override
    protected void sizeChanged() {
        super.sizeChanged();
        setOrigin(Align.center);
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        shimmerTime += delta;
        if (hoverFlash > 0f) {
            hoverFlash = Math.max(0f, hoverFlash - delta * 2.8f);
        }
        if (!celebrating) {
            float target = hovered ? 1f : 0f;
            hoverProgress = MathUtils.lerp(hoverProgress, target, MathUtils.clamp(delta * HOVER_SPEED, 0f, 1f));
            visualLiftY = HOVER_LIFT * hoverProgress;
            setScale(1f + (HOVER_SCALE - 1f) * hoverProgress);
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        float w = getWidth();
        float h = getHeight();
        float alpha = parentAlpha * getColor().a;
        if (alpha <= 0.001f) return;

        float prevY = getY();
        if (!celebrating && visualLiftY != 0f) {
            setY(prevY + visualLiftY);
        }

        if (isTransform()) {
            applyTransform(batch, computeTransform());
        }

        drawCardBackdropAndFrame(batch, w, h, alpha);
        drawLevelPips(alpha);
        drawArtWindow(batch, alpha);
        drawRarityStripBackdrop(alpha);
        drawRulesBoxBackdrop(alpha);
        drawFlavorDivider(alpha);
        batch.setColor(Color.WHITE);

        drawChildren(batch, parentAlpha);
        drawGleamOverlay(w, h, alpha);
        batch.setColor(Color.WHITE);

        if (isTransform()) {
            resetTransform(batch);
        }

        if (!celebrating && visualLiftY != 0f) {
            setY(prevY);
        }
    }

    private void drawCardBackdropAndFrame(Batch batch, float w, float h, float alpha) {
        // Soft grounded drop shadow (no harsh neon bloom)
        float shadowOff = 6f + hoverProgress * 4f;
        setSDColor(0f, 0f, 0f, (0.52f + 0.14f * hoverProgress) * alpha);
        shapeDrawer.filledRectangle(5f, -shadowOff, w, h);

        // Restrained warm brass rim halo on hover or Legendary
        float rimGlow = hoverProgress * 0.22f + celebrationFlash * 0.35f;
        if (theme.hasEmberAccent) {
            rimGlow = Math.max(rimGlow, 0.14f + 0.06f * MathUtils.sin(shimmerTime * 2.4f));
        }
        if (rimGlow > 0.01f) {
            Color rimColor = theme.hasEmberAccent ? theme.glowColor : theme.frameHighlight;
            setSDColor(rimColor, rimGlow * 0.45f * alpha);
            shapeDrawer.filledRectangle(-3f, -3f, w + 6f, h + 6f);
        }

        // Solid dark bronze backing shell
        setSDColor(theme.frameShadow, alpha);
        shapeDrawer.filledRectangle(0f, 0f, w, h);

        // Main dark oiled-metal card face
        setSDColor(theme.bodyFill, 0.99f * alpha);
        shapeDrawer.filledRectangle(4f, 4f, w - 8f, h - 8f);

        // Subtle warm gradient vignette band in nameplate area
        float headerBottom = headerBar.getY() - 3f;
        setSDColor(theme.frameShadow, 0.42f * alpha);
        shapeDrawer.filledRectangle(6f, headerBottom, w - 12f, h - headerBottom - 6f);
        // Subtle aged bottom foot band
        setSDColor(theme.recessFill, 0.52f * alpha);
        shapeDrawer.filledRectangle(6f, 6f, w - 12f, 26f);

        // Outer metallic rail (antique beveled double frame)
        setSDColor(theme.frameOuter, 0.96f * alpha);
        shapeDrawer.rectangle(2f, 2f, w - 4f, h - 4f, 2.2f);

        // Crisp subtle top/left light catch
        setSDColor(theme.frameHighlight, (0.55f + 0.25f * hoverProgress) * alpha);
        shapeDrawer.line(2f, h - 2f, w - 2f, h - 2f, 1.1f);
        shapeDrawer.line(2f, 2f, 2f, h - 2f, 1.1f);

        // Recessed channel + inner Art Deco hairline
        setSDColor(theme.innerBezel, 0.85f * alpha);
        shapeDrawer.rectangle(6.5f, 6.5f, w - 13f, h - 13f, 1.1f);

        // Fine nameplate bottom separator with tiny diamond center accent
        setSDColor(theme.frameOuter, 0.65f * alpha);
        shapeDrawer.line(12f, headerBottom, w * 0.5f - 8f, headerBottom, 1f);
        shapeDrawer.line(w * 0.5f + 8f, headerBottom, w - 12f, headerBottom, 1f);
        setSDColor(theme.innerBezel, 0.9f * alpha);
        shapeDrawer.filledPolygon(w * 0.5f, headerBottom, 4, 2.6f, MathUtils.PI * 0.25f);

        // ── Stepped Art Deco Corner Gussets & Rivets ──
        drawArtDecoCorner(0f, h, 1f, -1f, alpha);       // top-left
        drawArtDecoCorner(w, h, -1f, -1f, alpha);      // top-right
        drawArtDecoCorner(0f, 0f, 1f, 1f, alpha);        // bottom-left
        drawArtDecoCorner(w, 0f, -1f, 1f, alpha);        // bottom-right

        // ── Top & Bottom Centered Art Deco Keystone Medallions ──
        drawKeystoneMedallion(w * 0.5f, h - 2.5f, 1f, alpha);
        drawKeystoneMedallion(w * 0.5f, 2.5f, -1f, alpha);

        // Side midpoint tiny Art Deco notches for Rare & Legendary
        if (offer.definition.rarity == Rarity.RARE || offer.definition.rarity == Rarity.LEGENDARY) {
            float midY = h * 0.5f;
            setSDColor(theme.innerBezel, 0.9f * alpha);
            shapeDrawer.filledPolygon(2.5f, midY, 4, 3.2f, MathUtils.PI * 0.25f);
            shapeDrawer.filledPolygon(w - 2.5f, midY, 4, 3.2f, MathUtils.PI * 0.25f);
        }

        batch.setColor(Color.WHITE);
    }

    private void drawArtDecoCorner(float ox, float oy, float dx, float dy, float alpha) {
        // Stepped outer brass gusset block
        float s1 = 10f;
        float x0 = dx > 0 ? ox + 1f : ox - 1f - s1;
        float y0 = dy > 0 ? oy + 1f : oy - 1f - s1;
        setSDColor(theme.frameShadow, 0.95f * alpha);
        shapeDrawer.filledRectangle(x0, y0, s1, s1);

        // Stepped Art Deco double-chevron lines
        Color accent = (offer.definition.rarity == Rarity.LEGENDARY || offer.definition.rarity == Rarity.RARE)
            ? theme.innerBezel : theme.frameOuter;
        setSDColor(theme.frameOuter, 0.95f * alpha);
        shapeDrawer.line(ox + dx * 2f, oy + dy * 18f, ox + dx * 18f, oy + dy * 18f, 1f);
        shapeDrawer.line(ox + dx * 18f, oy + dy * 2f, ox + dx * 18f, oy + dy * 18f, 1f);

        setSDColor(accent, 0.88f * alpha);
        shapeDrawer.line(ox + dx * 2f, oy + dy * 12f, ox + dx * 12f, oy + dy * 12f, 1.3f);
        shapeDrawer.line(ox + dx * 12f, oy + dy * 2f, ox + dx * 12f, oy + dy * 12f, 1.3f);

        // Diagonal Art Deco miter line across the step
        setSDColor(theme.frameHighlight, 0.65f * alpha);
        shapeDrawer.line(ox + dx * 2f, oy + dy * 11f, ox + dx * 11f, oy + dy * 2f, 1.1f);

        // Antique brass rivet nestled inside the corner gusset
        drawRivet(ox + dx * 6f, oy + dy * 6f, alpha);
    }

    private void drawKeystoneMedallion(float cx, float cy, float dirY, float alpha) {
        boolean ornate = (offer.definition.rarity == Rarity.RARE || offer.definition.rarity == Rarity.LEGENDARY);
        float wingW = ornate ? 30f : 18f;

        // Flanking stepped horizontal bars
        setSDColor(theme.frameShadow, alpha);
        shapeDrawer.filledRectangle(cx - wingW, cy - 2.5f, wingW * 2f, 5f);
        setSDColor(theme.frameOuter, 0.95f * alpha);
        shapeDrawer.line(cx - wingW, cy, cx + wingW, cy, 1.4f);

        if (ornate) {
            setSDColor(theme.innerBezel, 0.95f * alpha);
            shapeDrawer.line(cx - 18f, cy + dirY * 2.5f, cx + 18f, cy + dirY * 2.5f, 1.2f);
            shapeDrawer.filledPolygon(cx - wingW, cy, 4, 2.4f, MathUtils.PI * 0.25f);
            shapeDrawer.filledPolygon(cx + wingW, cy, 4, 2.4f, MathUtils.PI * 0.25f);
        }

        // Central diamond keystone
        setSDColor(theme.frameShadow, alpha);
        shapeDrawer.filledPolygon(cx, cy, 4, 5.8f, MathUtils.PI * 0.25f);
        setSDColor(ornate ? PerkCardTheme.BRASS_GOLD : theme.frameOuter, alpha);
        shapeDrawer.filledPolygon(cx, cy, 4, 4.2f, MathUtils.PI * 0.25f);
        setSDColor(ornate ? PerkCardTheme.BRASS_BRIGHT : theme.frameHighlight, 0.92f * alpha);
        shapeDrawer.filledCircle(cx, cy, 1.3f);
    }

    private void drawRivet(float cx, float cy, float alpha) {
        setSDColor(theme.frameShadow, alpha);
        shapeDrawer.filledCircle(cx, cy, 2.6f);
        setSDColor(theme.frameOuter, 0.95f * alpha);
        shapeDrawer.filledCircle(cx, cy, 1.9f);
        setSDColor(theme.frameHighlight, 0.72f * alpha);
        shapeDrawer.filledCircle(cx - 0.5f, cy + 0.5f, 0.75f);
    }

    private void drawLevelPips(float alpha) {
        int maxLvl = Math.max(1, offer.definition.maxLevel);
        int nextLvl = offer.nextLevel;
        float spacing = 9.5f;
        float startX = headerBar.getX() + headerBar.getWidth() - (maxLvl - 1) * spacing - 4f;
        float cy = headerBar.getY() + headerBar.getHeight() * 0.52f;

        for (int i = 0; i < maxLvl; i++) {
            float px = startX + i * spacing;
            if (i < nextLvl - 1) {
                setSDColor(theme.frameOuter, alpha);
                shapeDrawer.filledCircle(px, cy, 3.2f);
                setSDColor(theme.frameHighlight, 0.75f * alpha);
                shapeDrawer.filledCircle(px - 0.7f, cy + 0.7f, 1.0f);
            } else if (i == nextLvl - 1) {
                float pulse = 0.6f + 0.4f * MathUtils.sin(shimmerTime * 3.6f);
                setSDColor(PerkCardTheme.BRASS_BRIGHT, pulse * 0.35f * alpha);
                shapeDrawer.filledCircle(px, cy, 4.8f);
                setSDColor(PerkCardTheme.BRASS_GOLD, alpha);
                shapeDrawer.filledCircle(px, cy, 3.3f);
                setSDColor(PerkCardTheme.BRASS_BRIGHT, 0.9f * alpha);
                shapeDrawer.filledCircle(px - 0.6f, cy + 0.6f, 1.0f);
            } else {
                setSDColor(theme.recessFill, alpha);
                shapeDrawer.filledCircle(px, cy, 3.0f);
                setSDColor(theme.innerBezel, 0.85f * alpha);
                shapeDrawer.circle(px, cy, 3.0f, 1.0f);
            }
        }
    }

    private void drawArtWindow(Batch batch, float alpha) {
        float x = artSlot.getX();
        float y = artSlot.getY();
        float w = artSlot.getWidth();
        float h = artSlot.getHeight();

        setSDColor(theme.recessFill, alpha);
        shapeDrawer.filledRectangle(x, y, w, h);

        if (artRegion != null) {
            batch.setColor(1f, 1f, 1f, alpha);
            batch.draw(artRegion, x + 2f, y + 2f, w - 4f, h - 4f);
            batch.setColor(Color.WHITE);
        } else {
            drawProceduralPlaceholderEmblem(x + 2f, y + 2f, w - 4f, h - 4f, alpha);
        }

        // Antique recessed double frame
        setSDColor(theme.frameShadow, alpha);
        shapeDrawer.rectangle(x, y, w, h, 2.2f);
        setSDColor(theme.frameOuter, 0.88f * alpha);
        shapeDrawer.rectangle(x + 1.5f, y + 1.5f, w - 3f, h - 3f, 1.1f);

        // Stepped inner Art Deco corner brackets
        setSDColor(theme.innerBezel, 0.9f * alpha);
        float c = 9f;
        shapeDrawer.line(x + 3f, y + h - 3f - c, x + 3f + c, y + h - 3f, 1.2f);
        shapeDrawer.line(x + w - 3f - c, y + h - 3f, x + w - 3f, y + h - 3f - c, 1.2f);
        shapeDrawer.line(x + 3f, y + 3f + c, x + 3f + c, y + 3f, 1.2f);
        shapeDrawer.line(x + w - 3f - c, y + 3f, x + w - 3f, y + 3f + c, 1.2f);
    }

    private void drawProceduralPlaceholderEmblem(float x, float y, float w, float h, float alpha) {
        float cx = x + w * 0.5f;
        float cy = y + h * 0.5f;
        float baseR = Math.min(w, h) * 0.35f;

        // Warm dark vignette wash
        setSDColor(theme.frameShadow, 0.28f * alpha);
        shapeDrawer.filledRectangle(x, y, w, h * 0.42f);
        setSDColor(theme.glowColor, 0.08f * alpha);
        shapeDrawer.filledCircle(cx, cy, baseR * 1.4f);

        // Subtle Art Deco sunburst rays radiating from center
        int rays = 12;
        setSDColor(theme.innerBezel, 0.20f * alpha);
        for (int i = 0; i < rays; i++) {
            float ang = (360f / rays) * i;
            float dx = MathUtils.cosDeg(ang);
            float dy = MathUtils.sinDeg(ang);
            float rayLen = baseR * 1.65f;
            float ex = MathUtils.clamp(cx + dx * rayLen, x + 4f, x + w - 4f);
            float ey = MathUtils.clamp(cy + dy * rayLen, y + 4f, y + h - 4f);
            shapeDrawer.line(cx + dx * baseR * 0.72f, cy + dy * baseR * 0.72f, ex, ey, 1f);
        }

        // Victorian brass astrolabe & slow clockwork gear
        int teeth = 8 + (Math.abs(emblemSeed) % 3) * 2;
        float rotDeg = shimmerTime * (theme.hasShimmer ? 12f : 4.5f) * ((emblemSeed & 1) == 0 ? 1f : -1f);
        setSDColor(theme.frameOuter, 0.50f * alpha);
        shapeDrawer.circle(cx, cy, baseR * 0.98f, 1.6f);
        for (int i = 0; i < teeth; i++) {
            float ang = rotDeg + (360f / teeth) * i;
            float cos = MathUtils.cosDeg(ang);
            float sin = MathUtils.sinDeg(ang);
            shapeDrawer.line(
                cx + cos * (baseR * 0.95f), cy + sin * (baseR * 0.95f),
                cx + cos * (baseR * 1.16f), cy + sin * (baseR * 1.16f),
                3.4f
            );
        }

        // Inner concentric brass hairline
        setSDColor(theme.innerBezel, 0.68f * alpha);
        shapeDrawer.circle(cx, cy, baseR * 0.70f, 1.2f);

        // Central crest jewel varied by rarity
        setSDColor(theme.glowColor, 0.18f * alpha);
        shapeDrawer.filledCircle(cx, cy, baseR * 0.48f);
        setSDColor(theme.frameHighlight, 0.85f * alpha);
        switch (offer.definition.rarity) {
            case COMMON -> shapeDrawer.polygon(cx, cy, 4, baseR * 0.40f, 0f);
            case UNCOMMON -> shapeDrawer.polygon(cx, cy, 6, baseR * 0.44f, MathUtils.PI / 6f);
            case RARE -> {
                shapeDrawer.polygon(cx, cy, 4, baseR * 0.46f, MathUtils.PI * 0.25f);
                setSDColor(PerkCardTheme.BRASS_GOLD, 0.9f * alpha);
                shapeDrawer.filledCircle(cx, cy, baseR * 0.15f);
            }
            case LEGENDARY -> {
                shapeDrawer.polygon(cx, cy, 4, baseR * 0.50f, MathUtils.PI * 0.25f);
                setSDColor(theme.glowColor, 0.85f * alpha);
                shapeDrawer.polygon(cx, cy, 4, baseR * 0.34f, 0f);
                setSDColor(PerkCardTheme.BRASS_BRIGHT, alpha);
                shapeDrawer.filledCircle(cx, cy, baseR * 0.15f);
            }
        }
    }

    private void drawRarityStripBackdrop(float alpha) {
        float x = rarityBar.getX();
        float y = rarityBar.getY();
        float w = rarityBar.getWidth();
        float h = rarityBar.getHeight();
        float cy = y + h * 0.5f;

        // Antique ribbon bar with top/bottom brass hairlines and diamond end-caps
        setSDColor(theme.badgeBg, 0.92f * alpha);
        shapeDrawer.filledRectangle(x, y, w, h);
        setSDColor(theme.innerBezel, 0.85f * alpha);
        shapeDrawer.line(x, y, x + w, y, 1.1f);
        shapeDrawer.line(x, y + h, x + w, y + h, 1.1f);
        setSDColor(theme.frameOuter, 0.95f * alpha);
        shapeDrawer.filledPolygon(x + 4f, cy, 4, 2.5f, MathUtils.PI * 0.25f);
        shapeDrawer.filledPolygon(x + w - 4f, cy, 4, 2.5f, MathUtils.PI * 0.25f);
    }

    private void drawRulesBoxBackdrop(float alpha) {
        float x = rulesBox.getX();
        float y = rulesBox.getY();
        float w = rulesBox.getWidth();
        float h = rulesBox.getHeight();

        setSDColor(theme.recessFill, 0.92f * alpha);
        shapeDrawer.filledRectangle(x, y, w, h);
        setSDColor(theme.innerBezel, 0.58f * alpha);
        shapeDrawer.rectangle(x, y, w, h, 1f);

        // Subtle Art Deco corner ticks inside rules plaque
        float t = 6f;
        setSDColor(theme.frameOuter, 0.72f * alpha);
        shapeDrawer.line(x + 1f, y + h - 1f, x + 1f + t, y + h - 1f, 1.2f);
        shapeDrawer.line(x + 1f, y + h - 1f, x + 1f, y + h - 1f - t, 1.2f);
        shapeDrawer.line(x + w - 1f, y + h - 1f, x + w - 1f - t, y + h - 1f, 1.2f);
        shapeDrawer.line(x + w - 1f, y + h - 1f, x + w - 1f, y + h - 1f - t, 1.2f);
        shapeDrawer.line(x + 1f, y + 1f, x + 1f + t, y + 1f, 1.2f);
        shapeDrawer.line(x + 1f, y + 1f, x + 1f, y + 1f + t, 1.2f);
        shapeDrawer.line(x + w - 1f, y + 1f, x + w - 1f - t, y + 1f, 1.2f);
        shapeDrawer.line(x + w - 1f, y + 1f, x + w - 1f, y + 1f + t, 1.2f);
    }

    private void drawFlavorDivider(float alpha) {
        float x = dividerSlot.getX();
        float y = dividerSlot.getY() + dividerSlot.getHeight() * 0.5f;
        float w = dividerSlot.getWidth();
        float cx = x + w * 0.5f;

        setSDColor(theme.innerBezel, 0.72f * alpha);
        shapeDrawer.line(x, y, cx - 10f, y, 1f);
        shapeDrawer.line(cx + 10f, y, x + w, y, 1f);
        setSDColor(theme.frameOuter, 0.9f * alpha);
        shapeDrawer.filledPolygon(cx, y, 4, 3.0f, MathUtils.PI * 0.25f);
        setSDColor(theme.frameHighlight, 0.75f * alpha);
        shapeDrawer.filledCircle(cx - 8f, y, 1.1f);
        shapeDrawer.filledCircle(cx + 8f, y, 1.1f);
    }

    private void drawGleamOverlay(float w, float h, float alpha) {
        float sweepStrength = 0f;
        float phase = 0f;

        if (celebrationFlash > 0.01f) {
            sweepStrength = celebrationFlash * 0.34f;
            phase = 1f - celebrationFlash;
        } else if (hoverFlash > 0.01f) {
            sweepStrength = hoverFlash * 0.14f;
            phase = 1f - hoverFlash;
        } else if (theme.hasShimmer) {
            float loop = shimmerTime % 4.4f;
            if (loop < 0.85f) {
                phase = loop / 0.85f;
                sweepStrength = 0.12f * MathUtils.sin(phase * MathUtils.PI);
            }
        }

        if (sweepStrength <= 0.005f) return;

        float bandCenter = MathUtils.lerp(-0.25f * w, 1.25f * w, phase);
        float bandW = w * 0.18f;
        float skew = h * 0.26f;

        setSDColor(PerkCardTheme.BRASS_BRIGHT, sweepStrength * alpha);

        int slices = 12;
        float sliceH = (h - 8f) / slices;
        for (int i = 0; i < slices; i++) {
            float y0 = 4f + i * sliceH;
            float frac = (y0 + sliceH * 0.5f) / h;
            float cx = bandCenter + (frac - 0.5f) * skew;
            float x0 = Math.max(4f, cx - bandW * 0.5f);
            float x1 = Math.min(w - 4f, cx + bandW * 0.5f);
            if (x1 > x0) {
                shapeDrawer.filledRectangle(x0, y0, x1 - x0, sliceH + 0.5f);
            }
        }
    }

    private void setSDColor(Color c, float alpha) {
        workColor.set(c.r, c.g, c.b, c.a * alpha);
        shapeDrawer.setColor(workColor);
    }

    private void setSDColor(float r, float g, float b, float alpha) {
        workColor.set(r, g, b, alpha);
        shapeDrawer.setColor(workColor);
    }

    private static float computeTitleScale(String name, float cardWidth) {
        int len = name != null ? name.length() : 0;
        if (cardWidth <= 215f) {
            return len > 13 ? 0.78f : 0.86f;
        }
        if (cardWidth <= 240f) {
            return len > 15 ? 0.84f : 0.92f;
        }
        return len > 17 ? 0.88f : 0.98f;
    }

    private static String buildRarityStripText(PerkOffer offer) {
        String rarity = offer.definition.rarity != null ? offer.definition.rarity.name() : "COMMON";
        if (offer.definition.tags != null) {
            if (offer.definition.tags.contains("WEAPON_ARCHETYPE", false)) {
                return rarity + "  |  WEAPON";
            }
            if (offer.definition.tags.contains("ECONOMY", false)) {
                return rarity + "  |  ECONOMY";
            }
        }
        return rarity;
    }

    private static String buildLevelBadgeText(PerkOffer offer) {
        if (offer.nextLevel <= 1) return "NEW";
        if (offer.nextLevel >= offer.definition.maxLevel) return "MAX";
        return "LV " + offer.nextLevel;
    }

    public Vector2 getStagePosition(Vector2 out) {
        out.set(0f, visualLiftY);
        return localToStageCoordinates(out);
    }
}
