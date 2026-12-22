package com.karatesan.game.ui;

import com.badlogic.gdx.graphics.Color;
import com.karatesan.game.data.perk.Rarity;

/**
 * Warm muted Victorian Steampunk / Art Deco color palette and per-rarity theme definitions.
 * Designed to avoid harsh neon edges while keeping rarities immediately distinguishable:
 * Common (Wrought Iron & Pewter), Uncommon (Oxidized Copper & Verdigris),
 * Rare (Victorian Cobalt-Steel & Brushed Brass), Legendary (Gilded Art Deco Brass & Amber).
 */
public final class PerkCardTheme {

    // Shared steampunk / Art Deco UI colors
    public static final Color BRASS_GOLD = Color.valueOf("C49A45");
    public static final Color BRASS_BRIGHT = Color.valueOf("E2C478");
    public static final Color BRASS_DARK = Color.valueOf("6B4E23");
    public static final Color CREAM_TEXT = Color.valueOf("E5DEC9");
    public static final Color MUTED_SLATE = Color.valueOf("9A9589");
    public static final Color FLAVOR_TEXT = Color.valueOf("9E9688");
    public static final Color PANEL_NAVY = Color.valueOf("191B20");
    public static final Color BUTTON_NAVY = Color.valueOf("21201E");
    public static final Color BUTTON_HOVER = Color.valueOf("2E2A24");
    public static final Color BUTTON_DISABLED = new Color(0.11f, 0.11f, 0.12f, 0.72f);
    public static final Color BANISH_BURGUNDY = Color.valueOf("3E1E22");
    public static final Color BANISH_HOVER = Color.valueOf("56292E");
    public static final Color AETHER_CYAN = Color.valueOf("79A8B8");
    public static final Color MINT_BUFF = Color.valueOf("8BB896");
    public static final Color CORAL_PENALTY = Color.valueOf("D47A6A");

    public static final PerkCardTheme COMMON = new PerkCardTheme(
        "COMMON",
        Color.valueOf("84827D"),
        Color.valueOf("B5B0A6"),
        Color.valueOf("3A3936"),
        Color.valueOf("1D1E21"),
        Color.valueOf("151619"),
        Color.valueOf("54524E"),
        Color.valueOf("9A968E"),
        Color.valueOf("2B2B2E"),
        Color.valueOf("CFCBC2"),
        false,
        false
    );

    public static final PerkCardTheme UNCOMMON = new PerkCardTheme(
        "UNCOMMON",
        Color.valueOf("5F917F"),
        Color.valueOf("97BFA9"),
        Color.valueOf("2D473F"),
        Color.valueOf("19211E"),
        Color.valueOf("121816"),
        Color.valueOf("8C5E3C"),
        Color.valueOf("6D9E8B"),
        Color.valueOf("22302B"),
        Color.valueOf("B5D1C2"),
        false,
        false
    );

    public static final PerkCardTheme RARE = new PerkCardTheme(
        "RARE",
        Color.valueOf("5D89A8"),
        Color.valueOf("9AC0D9"),
        Color.valueOf("273D4F"),
        Color.valueOf("171E28"),
        Color.valueOf("11161F"),
        Color.valueOf("A88442"),
        Color.valueOf("6E9AB8"),
        Color.valueOf("1E2C3B"),
        Color.valueOf("B7D4E8"),
        false,
        false
    );

    public static final PerkCardTheme LEGENDARY = new PerkCardTheme(
        "LEGENDARY",
        Color.valueOf("D4A449"),
        Color.valueOf("F2D894"),
        Color.valueOf("6E471B"),
        Color.valueOf("221B15"),
        Color.valueOf("17120E"),
        Color.valueOf("A65E2E"),
        Color.valueOf("D4873B"),
        Color.valueOf("362516"),
        Color.valueOf("F2D894"),
        true,
        true
    );

    public final String label;
    public final Color frameOuter;
    public final Color frameHighlight;
    public final Color frameShadow;
    public final Color bodyFill;
    public final Color recessFill;
    public final Color innerBezel;
    public final Color glowColor;
    public final Color badgeBg;
    public final Color badgeText;
    public final boolean hasShimmer;
    public final boolean hasEmberAccent;

    private PerkCardTheme(String label, Color frameOuter, Color frameHighlight, Color frameShadow,
                          Color bodyFill, Color recessFill, Color innerBezel, Color glowColor,
                          Color badgeBg, Color badgeText, boolean hasShimmer, boolean hasEmberAccent) {
        this.label = label;
        this.frameOuter = frameOuter;
        this.frameHighlight = frameHighlight;
        this.frameShadow = frameShadow;
        this.bodyFill = bodyFill;
        this.recessFill = recessFill;
        this.innerBezel = innerBezel;
        this.glowColor = glowColor;
        this.badgeBg = badgeBg;
        this.badgeText = badgeText;
        this.hasShimmer = hasShimmer;
        this.hasEmberAccent = hasEmberAccent;
    }

    public static PerkCardTheme forRarity(Rarity rarity) {
        if (rarity == null) return COMMON;
        return switch (rarity) {
            case COMMON -> COMMON;
            case UNCOMMON -> UNCOMMON;
            case RARE -> RARE;
            case LEGENDARY -> LEGENDARY;
        };
    }
}
