package com.karatesan.game.data.registry;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectSet;
import com.karatesan.game.data.perk.PerkDefinition;
import com.karatesan.game.data.perk.PerkEffect;
import com.karatesan.game.data.perk.PerkEffectType;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.data.perk.Rarity;
import com.karatesan.game.data.perk.ScalingStatEffect;
import com.karatesan.game.data.perk.StatKeys;

/**
 * Immutable registry of perk definitions loaded from JSON.
 * <p>
 * Value convention: {@code STAT_MODIFIER} and {@code TRAIT_ADDITION} values are additive deltas across levels;
 * all behavioral effects are full per-level snapshots.
 */
public class PerkRegistry {
    private static final ObjectSet<String> VALID_SCALING_SOURCES = ObjectSet.with("maxHp", "playerLevel");
    private static final ObjectSet<String> VALID_SCALING_TARGETS = ObjectSet.with("damageMultiplier");

    private final ObjectMap<String, PerkDefinition> byId = new ObjectMap<>();
    private final Array<PerkDefinition> all = new Array<>();

    public PerkRegistry(FileHandle file) {
        JsonValue root = new JsonReader().parse(file);

        for (JsonValue perkNode = root.child; perkNode != null; perkNode = perkNode.next) {
            PerkDefinition def = parsePerk(perkNode);
            validate(def);
            byId.put(def.id, def);
            all.add(def);
        }

        for (int i = 0; i < all.size; i++) {
            PerkDefinition def = all.get(i);
            validateReferences(def.id, "requiresAny", def.requiresAny);
            validateReferences(def.id, "incompatibleWith", def.incompatibleWith);
        }
    }

    public PerkDefinition get(String id) {
        PerkDefinition def = byId.get(id);
        if (def == null) {
            throw new GdxRuntimeException("Unknown perk id: '" + id + "'");
        }
        return def;
    }

    public Array<PerkDefinition> all() {
        return all;
    }

    private void validate(PerkDefinition def) {
        if (byId.containsKey(def.id)) {
            throw new GdxRuntimeException("Perk validation error: duplicate id '" + def.id + "'");
        }
        if (def.levels.length != def.maxLevel) {
            throw new GdxRuntimeException(
                "Perk '" + def.id + "': maxLevel=" + def.maxLevel + " but has " + def.levels.length + " levels");
        }
        for (int i = 0; i < def.levels.length; i++) {
            PerkLevel l = def.levels[i];
            if (l.level != i + 1) {
                throw new GdxRuntimeException("Perk '" + def.id + "': level index " + i + " has level=" + l.level);
            }
            if (l.statEffects.size == 0 && l.statOverrides.size == 0 && l.onAcquireEffects.size == 0
                && l.scalingEffects.size == 0 && l.behavioralConfig == null) {
                throw new GdxRuntimeException("Perk '" + def.id + "' L" + l.level + ": level has no effects");
            }
            for (int j = 0; j < l.statEffects.size; j++) {
                PerkEffect e = l.statEffects.get(j);
                boolean valid = e.type == PerkEffectType.STAT_MODIFIER ? StatKeys.STATS.contains(
                    e.target) || StatKeys.PLANNED_STATS.contains(e.target) : StatKeys.TRAITS.contains(
                    e.target) || StatKeys.PLANNED_TRAITS.contains(e.target);
                if (!valid) {
                    throw new GdxRuntimeException(
                        "Perk '" + def.id + "' L" + l.level + ": unknown " + e.type + " target '" + e.target + "'");
                }
            }
            for (int j = 0; j < l.statOverrides.size; j++) {
                PerkEffect e = l.statOverrides.get(j);
                if (!StatKeys.STATS.contains(e.target) && !StatKeys.PLANNED_STATS.contains(e.target)) {
                    throw new GdxRuntimeException(
                        "Perk '" + def.id + "' L" + l.level + ": unknown STAT_OVERRIDE target '" + e.target + "'");
                }
            }
            for (int j = 0; j < l.onAcquireEffects.size; j++) {
                PerkEffect e = l.onAcquireEffects.get(j);
                if (!StatKeys.ON_ACQUIRE_EFFECTS.contains(e.target)) {
                    throw new GdxRuntimeException(
                        "Perk '" + def.id + "' L" + l.level + ": unknown ON_ACQUIRE effect '" + e.target + "'");
                }
            }
            for (int j = 0; j < l.scalingEffects.size; j++) {
                ScalingStatEffect s = l.scalingEffects.get(j);
                if (!VALID_SCALING_SOURCES.contains(s.sourceStat())) {
                    throw new GdxRuntimeException(
                        "Perk '" + def.id + "' L" + l.level + ": unknown SCALING_STAT sourceStat '" + s.sourceStat() + "'");
                }
                if (s.sourceInterval() <= 0f) {
                    throw new GdxRuntimeException(
                        "Perk '" + def.id + "' L" + l.level + ": SCALING_STAT sourceInterval must be > 0");
                }
                if (!VALID_SCALING_TARGETS.contains(s.target())) {
                    throw new GdxRuntimeException(
                        "Perk '" + def.id + "' L" + l.level + ": unsupported SCALING_STAT target '" + s.target() + "'");
                }
            }
            if (l.behavioralConfig != null) {
                validateBehavioralBuffTargets(def.id, l.level, l.behavioralConfig);
            }
        }
    }

    private void validateReferences(String perkId, String field, Array<String> ids) {
        for (int i = 0; i < ids.size; i++) {
            String refId = ids.get(i);
            if (!byId.containsKey(refId)) {
                throw new GdxRuntimeException("Perk '" + perkId + "': unknown id '" + refId + "' in " + field);
            }
        }
    }

    private void validateBehavioralBuffTargets(String perkId, int level, JsonValue behavioralConfig) {
        String[] arrayKeys = {"buffs", "stackBuffs", "buffPool", "stationaryBuffs"};
        String[] objectKeys = {"stackBuff", "maxStackBonus"};
        for (JsonValue effectNode = behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            for (String key : arrayKeys) {
                JsonValue arr = effectNode.get(key);
                if (arr == null) continue;
                for (JsonValue entry = arr.child; entry != null; entry = entry.next) {
                    validateBuffTarget(perkId, level, entry.getString("target", null));
                }
            }
            for (String key : objectKeys) {
                JsonValue obj = effectNode.get(key);
                if (obj == null) continue;
                validateBuffTarget(perkId, level, obj.getString("target", null));
            }
        }
    }

    private void validateBuffTarget(String perkId, int level, String target) {
        if (target != null && !StatKeys.STATS.contains(target) && !StatKeys.TRAITS.contains(target)
            && !StatKeys.PLANNED_STATS.contains(target) && !StatKeys.PLANNED_TRAITS.contains(target)) {
            throw new GdxRuntimeException(
                "Perk '" + perkId + "' L" + level + ": unknown runtime buff target '" + target + "'");
        }
    }

    private PerkDefinition parsePerk(JsonValue node) {
        PerkDefinition def = new PerkDefinition();
        def.id = node.getString("id");
        def.name = node.getString("name");
        def.description = node.getString("description");
        def.rarity = Rarity.valueOf(node.getString("rarity"));
        def.maxLevel = node.getInt("maxLevel");
        def.requiresAny = readStringArray(node, "requiresAny");
        def.requiresMinLevels = Math.max(1, node.getInt("requiresMinLevels", 1));
        def.requiresMinDistinct = Math.max(1, node.getInt("requiresMinDistinct", 1));
        def.incompatibleWith = readStringArray(node, "incompatibleWith");
        def.tags = readStringArray(node, "tags");

        JsonValue levelsNode = node.get("levels");
        def.levels = new PerkLevel[levelsNode.size];

        int i = 0;
        for (JsonValue levelNode = levelsNode.child; levelNode != null; levelNode = levelNode.next) {
            def.levels[i++] = parseLevel(levelNode);
        }

        return def;
    }

    private Array<String> readStringArray(JsonValue node, String field) {
        Array<String> result = new Array<>();
        JsonValue arr = node.get(field);
        if (arr != null) {
            for (JsonValue item = arr.child; item != null; item = item.next) {
                result.add(item.asString());
            }
        }
        return result;
    }

    private PerkLevel parseLevel(JsonValue node) {
        PerkLevel level = new PerkLevel();
        level.level = node.getInt("level");
        level.levelUpDescription = node.getString("levelUpDescription");
        level.statEffects = new Array<>();
        level.statOverrides = new Array<>();
        level.onAcquireEffects = new Array<>();
        level.scalingEffects = new Array<>();

        JsonValue effectsNode = node.get("effects");
        boolean hasBehavioral = false;

        for (JsonValue effectNode = effectsNode.child; effectNode != null; effectNode = effectNode.next) {
            String typeStr = effectNode.getString("type");

            if ("STAT_MODIFIER".equals(typeStr) || "TRAIT_ADDITION".equals(typeStr)) {
                level.statEffects.add(new PerkEffect(PerkEffectType.valueOf(typeStr), effectNode.getString("target"),
                    effectNode.getFloat("value")));
            } else if ("STAT_OVERRIDE".equals(typeStr)) {
                level.statOverrides.add(new PerkEffect(PerkEffectType.STAT_OVERRIDE, effectNode.getString("target"),
                    effectNode.getFloat("value")));
            } else if ("ON_ACQUIRE".equals(typeStr)) {
                level.onAcquireEffects.add(new PerkEffect(PerkEffectType.ON_ACQUIRE, effectNode.getString("effect"),
                    effectNode.getFloat("value")));
            } else if ("SCALING_STAT".equals(typeStr)) {
                level.scalingEffects.add(new ScalingStatEffect(
                    effectNode.getString("sourceStat", ""),
                    effectNode.getFloat("sourceInterval", 0f),
                    effectNode.getString("target", ""),
                    effectNode.getFloat("valuePerInterval", 0f)));
            } else {
                hasBehavioral = true;
            }
        }

        // If any behavioral effect existed, hand the whole effects array to the handler.
        // Handlers filter for the types they care about.
        if (hasBehavioral) {
            level.behavioralConfig = effectsNode;
        }

        return level;
    }
}
