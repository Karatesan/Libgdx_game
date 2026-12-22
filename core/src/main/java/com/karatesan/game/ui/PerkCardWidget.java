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
import java.util.Locale;
import space.earlygrey.shapedrawer.ShapeDrawer;

/** Enamel-and-metal Art Deco perk card with a stepped silhouette and rarity crest. */
public class PerkCardWidget extends Table {

    private static final float PAD_X = 20f;
    private static final float STEP = 6f;
    private static final float PLAQUE_H = 22f;
    private static final float ART_RATIO = 0.56f;
    private static final float PIP_SPACING = 12f;
    private static final float CREST_R = 15f;
    private static final float CREST_DROP = 4f;
    private static final float HOVER_LIFT = 10f;
    private static final float HOVER_SCALE = 1.035f;
    private static final float HOVER_SPEED = 12f;

    private final PerkOffer offer;
    private final PerkCardTheme theme;
    private final TextureRegion artRegion;
    private final DecoPainter deco;
    private final ShapeDrawer sd;
    private final int seed;

    private final Actor artSlot = new Actor();
    private final Actor pipSlot = new Actor();
    private final Actor dividerSlot = new Actor();
    private final Table plaque = new Table();
    private final Table levelRow = new Table();

    private final Color metalTop;
    private final Color metalBottom;

    private boolean hovered;
    private boolean celebrating;
    private boolean inputLocked;
    private float hoverProgress;
    private float visualLiftY;
    private float time;
    private float celebrationFlash;
    private float hoverFlash;

    public PerkCardWidget(PerkOffer offer, int hotkeyIndex, float cardWidth, float cardHeight,
                          BitmapFont titleFont, BitmapFont bodyFont, BitmapFont smallFont,
                          ShapeDrawer shapeDrawer, TextureRegion artRegion, Runnable onSelect) {
        this.offer = offer;
        this.theme = PerkCardTheme.forRarity(offer.definition.rarity);
        this.artRegion = artRegion;
        this.sd = shapeDrawer;
        this.deco = new DecoPainter(shapeDrawer);
        this.seed = offer.definition.id != null ? offer.definition.id.hashCode() : 0;
        this.time = Math.abs(seed % 100) * 0.037f;
        this.metalTop = new Color(theme.frameHighlight).lerp(theme.frameOuter, 0.25f);
        this.metalBottom = new Color(theme.frameOuter).lerp(theme.frameShadow, 0.45f);

        setTransform(true);
        setTouchable(Touchable.enabled);
        setSize(cardWidth, cardHeight);
        setOrigin(Align.center);
        pad(23f, PAD_X, 21f, PAD_X);
        top();

        float innerW = cardWidth - PAD_X * 2f;

        // Title: measured, then scaled to fit
        String name = offer.definition.name != null ? offer.definition.name : "";
        Label title = label(name.toUpperCase(Locale.ROOT), titleFont, PerkCardTheme.CREAM_TEXT);
        title.setFontScale(1f);
        float fit = innerW / Math.max(1f, title.getPrefWidth());
        title.setFontScale(MathUtils.clamp(fit, 0.62f, 1f));
        title.setEllipsis(true);
        add(title).width(innerW).height(28f).padBottom(5f).row();

        // The art window extends behind the upper half of the plaque
        add(artSlot).width(innerW).height(Math.round(innerW * ART_RATIO)).row();

        Label rarity = label(rarityText(), smallFont, theme.badgeText);
        float plaqueW = Math.min(innerW, rarity.getPrefWidth() + 40f);
        rarity.setEllipsis(true);
        plaque.add(rarity).minWidth(0f).expandX().fillX().pad(0f, 14f, 0f, 14f);
        add(plaque).width(plaqueW).height(PLAQUE_H).padBottom(8f).row();

        Label level = label(levelText(), smallFont,
            offer.nextLevel <= 1 ? PerkCardTheme.BRASS_BRIGHT : PerkCardTheme.CREAM_TEXT);
        levelRow.add(level).padRight(8f);
        levelRow.add(pipSlot).width(maxLevel() * PIP_SPACING).height(14f);
        add(levelRow).height(16f).padBottom(9f).row();

        Label rules = new Label(PerkDescriptionFormatter.format(offer.levelData.levelUpDescription),
            new Label.LabelStyle(bodyFont, Color.WHITE));
        rules.setWrap(true);
        rules.setAlignment(Align.topLeft);
        add(rules).width(innerW - 4f).expandY().top().row();

        add(dividerSlot).width(innerW).height(8f).padTop(5f).padBottom(5f).row();

        Label flavor = label(offer.definition.description, smallFont, PerkCardTheme.FLAVOR_TEXT);
        flavor.setWrap(true);
        add(flavor).width(innerW - 8f);

        // Free-positioned hotkey numeral inside the crest
        Label hotkey = label(String.valueOf(hotkeyIndex), smallFont, PerkCardTheme.BRASS_BRIGHT);
        hotkey.setBounds(cardWidth * 0.5f - CREST_R, cardHeight - CREST_DROP - CREST_R,
            CREST_R * 2f, CREST_R * 2f);
        hotkey.setTouchable(Touchable.disabled);
        addActor(hotkey);

        addListener(new ClickListener() {
            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                super.enter(event, x, y, pointer, fromActor);
                if (inputLocked || celebrating || pointer != -1) return;
                if (fromActor != null && isAscendantOf(fromActor)) return;
                if (!hovered) {
                    hovered = true;
                    hoverFlash = 1f;
                }
            }

            @Override
            public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                super.exit(event, x, y, pointer, toActor);
                if (pointer != -1) return;
                if (toActor != null && isAscendantOf(toActor)) return;
                hovered = false;
                hoverFlash = 0f;
            }

            @Override
            public void clicked(InputEvent event, float x, float y) {
                if (!inputLocked && !celebrating && onSelect != null) onSelect.run();
            }
        });
    }

    private static Label label(String text, BitmapFont font, Color color) {
        Label l = new Label(text, new Label.LabelStyle(font, color));
        l.setAlignment(Align.center);
        return l;
    }

    public PerkOffer getOffer() {
        return offer;
    }

    public PerkCardTheme getTheme() {
        return theme;
    }

    public float getVisualLiftY() {
        return visualLiftY;
    }

    public void setInputLocked(boolean locked) {
        inputLocked = locked;
        if (locked) {
            hovered = false;
            hoverFlash = 0f;
        }
    }

    public void beginCelebration() {
        celebrating = true;
        setInputLocked(true);
    }

    public void setCelebrationFlash(float flash) {
        celebrationFlash = MathUtils.clamp(flash, 0f, 1f);
    }

    /** Unscaled bottom-left position, so the picked card starts without a jump. */
    public Vector2 getStagePosition(Vector2 out) {
        out.set(getOriginX(), getOriginY());
        localToStageCoordinates(out);
        return out.sub(getOriginX(), getOriginY() - visualLiftY);
    }

    @Override
    protected void sizeChanged() {
        super.sizeChanged();
        setOrigin(Align.center);
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        time += delta;
        hoverFlash = Math.max(0f, hoverFlash - delta * 2.4f);
        if (!celebrating) {
            hoverProgress = MathUtils.lerp(hoverProgress, hovered ? 1f : 0f,
                MathUtils.clamp(delta * HOVER_SPEED, 0f, 1f));
            visualLiftY = HOVER_LIFT * hoverProgress;
            setScale(1f + (HOVER_SCALE - 1f) * hoverProgress);
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        validate();
        float alpha = parentAlpha * getColor().a;
        if (alpha <= 0.001f) return;

        float w = getWidth();
        float h = getHeight();
        float previousY = getY();
        if (!celebrating) setY(previousY + visualLiftY);
        if (isTransform()) applyTransform(batch, computeTransform());

        drawGlowAndShadow(w, h, alpha);
        drawCrestRays(w, h, alpha);
        drawBody(w, h, alpha);
        drawArt(batch, alpha);
        drawPlaque(alpha);
        drawPips(alpha);
        drawDivider(alpha);
        drawCrest(w, h, alpha);

        batch.setColor(Color.WHITE);
        drawChildren(batch, parentAlpha);
        drawGleam(w, h, alpha);
        batch.setColor(Color.WHITE);

        if (isTransform()) resetTransform(batch);
        if (!celebrating) setY(previousY);
    }

    private void drawGlowAndShadow(float w, float h, float alpha) {
        float drop = 7f + hoverProgress * 6f;
        deco.stepped(3f, -drop, w, h, STEP, Color.BLACK, Color.BLACK, 0.5f * alpha);

        float glow = Math.max(hoverProgress * 0.75f, celebrationFlash);
        if (theme.hasEmberAccent) {
            glow = Math.max(glow, 0.38f + 0.14f * MathUtils.sin(time * 2.2f));
        }
        if (glow <= 0.01f) return;
        for (int i = 5; i >= 1; i--) {
            float e = i * 2.4f;
            deco.stepped(-e, -e, w + e * 2f, h + e * 2f, STEP,
                theme.glowColor, theme.glowColor, glow * 0.10f * alpha);
        }
    }

    private void drawBody(float w, float h, float alpha) {
        // Dark edge, metal rail, dark channel, enamel field
        deco.stepped(0f, 0f, w, h, STEP, theme.frameShadow, theme.frameShadow, alpha);
        deco.stepped(1.5f, 1.5f, w - 3f, h - 3f, STEP, metalBottom, metalTop, alpha);
        deco.stepped(7.5f, 7.5f, w - 15f, h - 15f, STEP,
            theme.frameShadow, theme.frameShadow, alpha);
        deco.stepped(9.5f, 9.5f, w - 19f, h - 19f, STEP, theme.recessFill, theme.bodyFill, alpha);

        deco.color(theme.innerBezel, 0.6f * alpha);
        deco.steppedOutline(13.5f, 13.5f, w - 27f, h - 27f, STEP, 1f);

        rivet(4.6f, 26f, alpha);
        rivet(w - 4.6f, 26f, alpha);
        rivet(4.6f, h - 26f, alpha);
        rivet(w - 4.6f, h - 26f, alpha);

        // Bottom keystone
        deco.color(theme.frameShadow, alpha);
        deco.diamond(w * 0.5f, 5f, 10f);
        deco.color(theme.frameHighlight, alpha);
        deco.diamond(w * 0.5f, 5f, 7.5f);
        deco.color(theme.glowColor, alpha);
        deco.diamond(w * 0.5f, 5f, 4.5f);
    }

    private void rivet(float x, float y, float alpha) {
        deco.color(theme.frameShadow, alpha);
        sd.filledCircle(x, y, 2.3f);
        deco.color(theme.frameHighlight, alpha);
        sd.filledCircle(x - 0.3f, y + 0.3f, 1.3f);
    }

    private int crestRayCount() {
        if (theme == PerkCardTheme.LEGENDARY) return 7;
        if (theme == PerkCardTheme.RARE) return 5;
        return theme == PerkCardTheme.UNCOMMON ? 3 : 0;
    }

    private void drawCrestRays(float w, float h, float alpha) {
        int count = crestRayCount();
        float cx = w * 0.5f;
        float cy = h - CREST_DROP;
        for (int i = 0; i < count; i++) {
            float offset = i - (count - 1) * 0.5f;
            float angle = 90f + offset * 20f;
            float length = 29f - Math.abs(offset) * 2.2f;
            deco.color(theme.frameShadow, alpha);
            ray(cx, cy, angle, length + 2f, 8.5f);
            deco.color(i % 2 == 0 ? theme.frameHighlight : theme.frameOuter, alpha);
            ray(cx, cy, angle, length, 6.5f);
        }
    }

    private void ray(float cx, float cy, float angle, float length, float halfAngle) {
        sd.filledTriangle(cx, cy,
            cx + MathUtils.cosDeg(angle - halfAngle) * length,
            cy + MathUtils.sinDeg(angle - halfAngle) * length,
            cx + MathUtils.cosDeg(angle + halfAngle) * length,
            cy + MathUtils.sinDeg(angle + halfAngle) * length);
    }

    private void drawCrest(float w, float h, float alpha) {
        float cx = w * 0.5f;
        float cy = h - CREST_DROP;
        deco.color(theme.frameShadow, alpha);
        sd.filledCircle(cx, cy, CREST_R);
        deco.color(metalTop, alpha);
        sd.filledCircle(cx, cy, CREST_R - 1.5f);
        deco.color(theme.recessFill, alpha);
        sd.filledCircle(cx, cy, CREST_R - 4f);
    }

    private void drawArt(Batch batch, float alpha) {
        float x = artSlot.getX();
        float y = artSlot.getY() - PLAQUE_H * 0.5f;
        float w = artSlot.getWidth();
        float h = artSlot.getHeight() + PLAQUE_H * 0.5f;

        deco.color(theme.frameShadow, alpha);
        sd.filledRectangle(x - 1f, y - 1f, w + 2f, h + 2f);
        deco.color(theme.frameOuter, alpha);
        sd.filledRectangle(x, y, w, h);
        x += 2.5f;
        y += 2.5f;
        w -= 5f;
        h -= 5f;
        deco.color(theme.recessFill, alpha);
        sd.filledRectangle(x, y, w, h);
        deco.color(theme.glowColor, (0.17f + 0.08f * hoverProgress) * alpha);
        deco.sunburst(x, y, w, h, 19);

        if (artRegion == null) {
            drawGears(x, y, w, h, alpha);
            return;
        }
        // Preserve aspect ratio; transparent art shows the sunburst behind it
        float scale = Math.min(w / artRegion.getRegionWidth(), h / artRegion.getRegionHeight());
        float aw = artRegion.getRegionWidth() * scale;
        float ah = artRegion.getRegionHeight() * scale;
        batch.setColor(1f, 1f, 1f, alpha);
        batch.draw(artRegion, x + (w - aw) * 0.5f, y + (h - ah) * 0.5f, aw, ah);
        batch.setColor(Color.WHITE);
    }

    private void drawGears(float x, float y, float w, float h, float alpha) {
        int bigTeeth = 16;
        int smallTeeth = 10;
        float r = h * 0.27f;
        float smallR = r * smallTeeth / bigTeeth;
        float side = (seed & 1) == 0 ? 1f : -1f;
        float cx = x + w * 0.5f - side * r * 0.45f;
        float cy = y + h * 0.56f;
        float contact = side > 0 ? 25f : 155f;
        float distance = (r + smallR) * 1.05f;
        float rotation = time * (theme.hasShimmer ? 14f : 7f);
        float smallRotation = contact + 180f + 180f / smallTeeth
            - (rotation - contact) * bigTeeth / smallTeeth;

        gear(cx + MathUtils.cosDeg(contact) * distance,
            cy + MathUtils.sinDeg(contact) * distance,
            smallR, smallTeeth, smallRotation, metalBottom, alpha);
        gear(cx, cy, r, bigTeeth, rotation, theme.frameOuter, alpha);
    }

    private void gear(float cx, float cy, float r, int teeth, float rotation,
                      Color metal, float alpha) {
        deco.color(metal, alpha);
        float toothW = MathUtils.PI2 * r / teeth * 0.48f;
        for (int i = 0; i < teeth; i++) {
            spoke(cx, cy, r * 0.88f, r * 1.12f, rotation + 360f * i / teeth, toothW);
        }
        sd.filledCircle(cx, cy, r * 0.96f);
        deco.color(theme.recessFill, alpha);
        sd.filledCircle(cx, cy, r * 0.70f);
        deco.color(metal, alpha);
        for (int i = 0; i < 6; i++) {
            spoke(cx, cy, 0f, r * 0.74f, rotation + i * 60f, r * 0.13f);
        }
        sd.filledCircle(cx, cy, r * 0.30f);
        deco.color(theme.glowColor, alpha);
        sd.filledCircle(cx, cy, r * 0.15f);
    }

    private void spoke(float cx, float cy, float from, float to, float angle, float width) {
        float c = MathUtils.cosDeg(angle);
        float s = MathUtils.sinDeg(angle);
        sd.line(cx + c * from, cy + s * from, cx + c * to, cy + s * to, width);
    }

    private void drawPlaque(float alpha) {
        float x = plaque.getX();
        float y = plaque.getY();
        float w = plaque.getWidth();
        float h = plaque.getHeight();
        deco.color(theme.frameShadow, alpha);
        deco.plaque(x - 2f, y - 2f, w + 4f, h + 4f);
        deco.color(metalTop, alpha);
        deco.plaque(x, y, w, h);
        deco.color(theme.badgeBg, alpha);
        deco.plaque(x + 3f, y + 2f, w - 6f, h - 4f);
    }

    private void drawPips(float alpha) {
        float x = levelRow.getX() + pipSlot.getX() + PIP_SPACING * 0.5f;
        float y = levelRow.getY() + pipSlot.getY() + pipSlot.getHeight() * 0.5f;
        for (int i = 0; i < maxLevel(); i++) {
            float px = x + i * PIP_SPACING;
            boolean next = i == offer.nextLevel - 1;
            if (next) {
                float pulse = 0.35f + 0.2f * MathUtils.sin(time * 3.6f);
                deco.color(theme.glowColor, pulse * alpha);
                deco.diamond(px, y, 7f);
            }
            deco.color(theme.frameOuter, alpha);
            deco.diamond(px, y, 5f);
            if (next) {
                deco.color(PerkCardTheme.BRASS_BRIGHT, alpha);
                deco.diamond(px, y, 4f);
            } else if (i >= offer.nextLevel) {
                deco.color(theme.recessFill, alpha);
                deco.diamond(px, y, 3.5f);
            }
        }
    }

    private void drawDivider(float alpha) {
        float x = dividerSlot.getX();
        float y = dividerSlot.getY() + dividerSlot.getHeight() * 0.5f;
        float w = dividerSlot.getWidth();
        float cx = x + w * 0.5f;
        deco.color(theme.frameOuter, 0.65f * alpha);
        sd.line(x + 12f, y, cx - 12f, y, 1f);
        sd.line(cx + 12f, y, x + w - 12f, y, 1f);
        deco.color(theme.frameHighlight, 0.9f * alpha);
        deco.diamond(cx, y, 3.5f);
    }

    private void drawGleam(float w, float h, float alpha) {
        float phase;
        float strength;
        if (celebrationFlash > 0.01f) {
            phase = 1f - celebrationFlash;
            strength = celebrationFlash * 0.30f;
        } else if (hoverFlash > 0.01f) {
            phase = 1f - hoverFlash;
            strength = hoverFlash * 0.13f;
        } else if (theme.hasShimmer && time % 4.4f < 0.85f) {
            phase = (time % 4.4f) / 0.85f;
            strength = 0.11f * MathUtils.sin(phase * MathUtils.PI);
        } else {
            return;
        }

        float bottom = 10f + STEP * 2f;
        int slices = 40;
        float sliceH = (h - bottom * 2f) / slices;
        float center = MathUtils.lerp(-0.3f * w, 1.3f * w, phase);
        deco.color(PerkCardTheme.BRASS_BRIGHT, strength * alpha);
        for (int i = 0; i < slices; i++) {
            float cx = center + ((i + 0.5f) / slices - 0.5f) * h * 0.28f;
            float x0 = Math.max(10f, cx - w * 0.09f);
            float x1 = Math.min(w - 10f, cx + w * 0.09f);
            if (x1 > x0) sd.filledRectangle(x0, bottom + i * sliceH, x1 - x0, sliceH);
        }
    }

    private int maxLevel() {
        return Math.max(1, offer.definition.maxLevel);
    }

    private String rarityText() {
        if (offer.definition.tags != null) {
            if (offer.definition.tags.contains("WEAPON_ARCHETYPE", false)) {
                return theme.label + " - WEAPON";
            }
            if (offer.definition.tags.contains("ECONOMY", false)) {
                return theme.label + " - ECONOMY";
            }
        }
        return theme.label;
    }

    private String levelText() {
        if (offer.nextLevel <= 1) return "NEW";
        if (offer.nextLevel >= maxLevel()) return "MAX LEVEL";
        return "LEVEL " + offer.nextLevel;
    }
}
