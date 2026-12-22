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

    // Iron + charcoal enamel
    public static final PerkCardTheme COMMON = new PerkCardTheme("COMMON",
        Color.valueOf("7C7A76"), Color.valueOf("C9C5BB"), Color.valueOf("1E1D1C"),
        Color.valueOf("2B2C31"), Color.valueOf("121316"), Color.valueOf("6A6761"),
        Color.valueOf("A8A499"), Color.valueOf("2E2E32"), Color.valueOf("D9D5CB"),
        false, false);

    // Copper + verdigris enamel
    public static final PerkCardTheme UNCOMMON = new PerkCardTheme("UNCOMMON",
        Color.valueOf("A8673F"), Color.valueOf("E3A878"), Color.valueOf("2B170E"),
        Color.valueOf("1B3C34"), Color.valueOf("0C1916"), Color.valueOf("5F917F"),
        Color.valueOf("6FB59B"), Color.valueOf("1D4238"), Color.valueOf("C4E6D6"),
        false, false);

    // Brass + cobalt enamel
    public static final PerkCardTheme RARE = new PerkCardTheme("RARE",
        Color.valueOf("B08D4A"), Color.valueOf("E8CF93"), Color.valueOf("261C0D"),
        Color.valueOf("1A3557"), Color.valueOf("0B1422"), Color.valueOf("5D89A8"),
        Color.valueOf("6FAEDD"), Color.valueOf("1D3D61"), Color.valueOf("C9E3F7"),
        false, false);

    // Gold + oxblood enamel
    public static final PerkCardTheme LEGENDARY = new PerkCardTheme("LEGENDARY",
        Color.valueOf("D9A441"), Color.valueOf("FFE9A8"), Color.valueOf("351D0A"),
        Color.valueOf("4A171C"), Color.valueOf("180A0B"), Color.valueOf("D4A449"),
        Color.valueOf("F0A040"), Color.valueOf("5E1C1F"), Color.valueOf("FFE3A0"),
        true, true);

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
