package com.karatesan.game.data.perk;

import com.badlogic.gdx.utils.Array;

public class PerkDefinition {
    public String id;
    public String name;
    public String description;
    public Rarity rarity;
    public int maxLevel;
    public PerkLevel[] levels;
    public Array<String> requiresAny = new Array<>();
    public int requiresMinLevels = 1;
    public int requiresMinDistinct = 1;
    public Array<String> incompatibleWith = new Array<>();
    public Array<String> tags = new Array<>();

    public PerkLevel getLevel(int level) {
        return levels[level - 1];
    }
}

