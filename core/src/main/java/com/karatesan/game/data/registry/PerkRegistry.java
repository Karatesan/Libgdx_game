package com.karatesan.game.data.registry;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.*;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.data.perk.*;
import com.karatesan.game.data.perk.handlers.BloodthirstPerkHandler;
import com.karatesan.game.data.perk.handlers.LastStandPerkHandler;
import com.karatesan.game.data.perk.handlers.PerkHandler;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;

import java.util.HashMap;
import java.util.Map;

/**
 * Registry of perk definitions loaded from JSON.
 * <p>
 * Value convention: {@code STAT_MODIFIER} and {@code TRAIT_ADDITION} values are additive deltas across levels;
 * all behavioral effects are full per-level snapshots.
 */
public class PerkRegistry {
    private final GameConfig config;
    private final ObjectMap<String, PerkDefinition> perks = new ObjectMap<>();
    private final Map<String, PerkHandler> handlers = new HashMap<>();
    private final ObjectMap<Rarity, Array<PerkDefinition>> byRarity = new ObjectMap<>();
    private final Array<PerkDefinition> candidates = new Array<>();
    private final FloatArray candWeights = new FloatArray();
    private final float[] rarityWeights = new float[Rarity.values().length];
    private final ObjectSet<String> taken = new ObjectSet<>();
    // Debug-only filter: leave empty for normal play, or add perk IDs to test only those perks.
    private final ObjectSet<String> debugFilter = ObjectSet.with(
        // "emergency_repair"
    );

    public PerkRegistry(FileHandle file, BlueprintRegistry blueprints, GameConfig config) {
        this.config = config;
        for (Rarity r : Rarity.values()) {
            byRarity.put(r, new Array<>());
        }
        registerHandler("bloodthirst", new BloodthirstPerkHandler(blueprints.getPlayer()));
        registerHandler("last_stand", new LastStandPerkHandler());

        JsonValue root = new JsonReader().parse(file);
        ObjectSet<String> seenIds = new ObjectSet<>();
        Array<PerkDefinition> allDefs = new Array<>();

        for (JsonValue perkNode = root.child; perkNode != null; perkNode = perkNode.next) {
            PerkDefinition def = parsePerk(perkNode);
            validate(def, seenIds);
            allDefs.add(def);

            if (!isImplemented(def)) {
                Gdx.app.log("PerkRegistry", "Disabled (not implemented): " + def.id);
            } else if (debugFilter.size > 0 && !debugFilter.contains(def.id)) {
                Gdx.app.log("PerkRegistry", "Skipped by debugFilter: " + def.id);
            } else {
                perks.put(def.id, def);
                byRarity.get(def.rarity).add(def);
            }
        }

        for (PerkDefinition def : allDefs) {
            validateReferences(def.id, "requiresAny", def.requiresAny, seenIds);
            validateReferences(def.id, "incompatibleWith", def.incompatibleWith, seenIds);
        }
    }

    private void validateReferences(String perkId, String field, Array<String> ids, ObjectSet<String> seenIds) {
        for (int i = 0; i < ids.size; i++) {
            String refId = ids.get(i);
            if (!seenIds.contains(refId)) {
                throw new GdxRuntimeException("Perk '" + perkId + "': unknown id '" + refId + "' in " + field);
            }
        }
    }

    public void registerHandler(String perkId, PerkHandler handler) {
        handlers.put(perkId, handler);
    }

    public void applyPerk(Entity player, String perkId, int level, Engine engine) {
        PerkHandler perkHandler = handlers.get(perkId);
        PerkDefinition def = perks.get(perkId);
        if (perkHandler == null) {
            throw new GdxRuntimeException("Missing PerkHandler for behavioral perk: " + perkId);
        }
        perkHandler.onAcquire(player, def.getLevel(level), engine);
    }

    private void validate(PerkDefinition def, ObjectSet<String> seenIds) {
        if (!seenIds.add(def.id)) {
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
            if (l.statEffects.size == 0 && l.statOverrides.size == 0 && l.onAcquireEffects.size == 0 && l.behavioralConfig == null) {
                throw new GdxRuntimeException("Perk '" + def.id + "' L" + l.level + ": level has no effects");
            }
            for (PerkEffect e : l.statEffects) {
                boolean valid = e.type == PerkEffectType.STAT_MODIFIER ? StatKeys.STATS.contains(
                    e.target) || StatKeys.PLANNED_STATS.contains(e.target) : StatKeys.TRAITS.contains(
                    e.target) || StatKeys.PLANNED_TRAITS.contains(e.target);
                if (!valid) {
                    throw new GdxRuntimeException(
                        "Perk '" + def.id + "' L" + l.level + ": unknown " + e.type + " target '" + e.target + "'");
                }
            }
            for (PerkEffect e : l.statOverrides) {
                if (!StatKeys.STATS.contains(e.target) && !StatKeys.PLANNED_STATS.contains(e.target)) {
                    throw new GdxRuntimeException(
                        "Perk '" + def.id + "' L" + l.level + ": unknown STAT_OVERRIDE target '" + e.target + "'");
                }
            }
            for (PerkEffect e : l.onAcquireEffects) {
                if (!StatKeys.ON_ACQUIRE_EFFECTS.contains(e.target)) {
                    throw new GdxRuntimeException(
                        "Perk '" + def.id + "' L" + l.level + ": unknown ON_ACQUIRE effect '" + e.target + "'");
                }
            }
            if (l.behavioralConfig != null) {
                validateBehavioralBuffTargets(def.id, l.level, l.behavioralConfig);
            }
        }
    }

    private void validateBehavioralBuffTargets(String perkId, int level, JsonValue behavioralConfig) {
        String[] keys = {"buffs", "stackBuffs", "buffPool"};
        for (JsonValue effectNode = behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
            for (String key : keys) {
                JsonValue arr = effectNode.get(key);
                if (arr == null) continue;
                for (JsonValue entry = arr.child; entry != null; entry = entry.next) {
                    String target = entry.getString("target", null);
                    if (target != null && !StatKeys.STATS.contains(target) && !StatKeys.TRAITS.contains(
                        target) && !StatKeys.PLANNED_STATS.contains(target) && !StatKeys.PLANNED_TRAITS.contains(
                        target)) {
                        throw new GdxRuntimeException(
                            "Perk '" + perkId + "' L" + level + ": unknown runtime buff target '" + target + "'");
                    }
                }
            }
        }
    }

    private boolean isImplemented(PerkDefinition def) {
        for (PerkLevel l : def.levels) {
            if (l.behavioralConfig != null && !handlers.containsKey(def.id)) {
                return false;
            }
            for (PerkEffect e : l.statEffects) {
                boolean planned = e.type == PerkEffectType.STAT_MODIFIER ? StatKeys.PLANNED_STATS.contains(
                    e.target) : StatKeys.PLANNED_TRAITS.contains(e.target);
                if (planned) {
                    return false;
                }
            }
            for (PerkEffect e : l.statOverrides) {
                if (StatKeys.PLANNED_STATS.contains(e.target)) {
                    return false;
                }
            }
        }
        return true;
    }

    private PerkDefinition parsePerk(JsonValue node) {
        PerkDefinition def = new PerkDefinition();
        def.id = node.getString("id");
        def.name = node.getString("name");
        def.description = node.getString("description");
        def.rarity = Rarity.valueOf(node.getString("rarity"));
        def.maxLevel = node.getInt("maxLevel");
        def.requiresAny = readStringArray(node, "requiresAny");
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

        JsonValue effectsNode = node.get("effects");
        JsonValue behavioralHead = null;  // first behavioral effect, used to detect presence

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
            } else {
                if (behavioralHead == null) behavioralHead = effectNode;
            }
        }

        // If any behavioral effect existed, hand the WHOLE effects array to the handler.
        // Handlers filter for the types they care about.
        if (behavioralHead != null) {
            level.behavioralConfig = effectsNode;
        }

        return level;
    }

    public PerkDefinition get(String id) {
        PerkDefinition def = perks.get(id);
        if (def == null) throw new GdxRuntimeException("Unknown perk id: " + id);
        return def;
    }

    public boolean isEligible(PerkDefinition def, PerkInventoryComponent inv) {
        int lvl = inv.getLevel(def.id);
        if (lvl >= def.maxLevel) return false;
        if (inv.isBanished(def.id)) return false;
        if (lvl == 0) {
            if (inv.acquiredPerks.size >= config.maxPerkSlots) return false;
            if (def.requiresAny.size > 0 && !ownsAny(inv, def.requiresAny)) return false;
            if (ownsAny(inv, def.incompatibleWith)) return false;
        }
        return true;
    }

    private boolean ownsAny(PerkInventoryComponent inv, Array<String> ids) {
        for (int i = 0; i < ids.size; i++) {
            if (inv.getLevel(ids.get(i)) > 0) return true;
        }
        return false;
    }

    /** Returns true if at least one registered perk is eligible in the inventory. */
    public boolean hasAvailablePerks(PerkInventoryComponent inventory) {
        for (PerkDefinition def : perks.values()) {
            if (isEligible(def, inventory)) {
                return true;
            }
        }
        return false;
    }

    public Array<PerkOffer> generateOffers(PerkInventoryComponent inv, int count, float luck, int currentWave) {
        return generateOffers(inv, count, luck, currentWave, null);
    }

    public Array<PerkOffer> generateOffers(PerkInventoryComponent inv, int count, float luck, int currentWave,
                                           Array<PerkOffer> exclude) {
        taken.clear();
        if (exclude != null) {
            for (int i = 0; i < exclude.size; i++) {
                taken.add(exclude.get(i).definition.id);
            }
        }

        Array<PerkOffer> offers = new Array<>(count);
        for (int i = 0; i < count; i++) {
            PerkDefinition def = pickOne(inv, luck, currentWave);
            if (def == null && exclude != null && exclude.size > 0) {
                taken.clear();
                for (int j = 0; j < offers.size; j++) {
                    taken.add(offers.get(j).definition.id);
                }
                exclude = null;
                def = pickOne(inv, luck, currentWave);
            }
            if (def == null) break;
            taken.add(def.id);
            offers.add(new PerkOffer(def, inv.getLevel(def.id) + 1));
        }
        return offers;
    }

    private PerkDefinition pickOne(PerkInventoryComponent inv, float luck, int currentWave) {
        Rarity[] rarities = Rarity.values();
        float total = 0f;
        for (int r = 0; r < rarities.length; r++) {
            rarityWeights[r] = hasEligible(rarities[r], inv) ? rarityWeight(rarities[r], luck) : 0f;
            total += rarityWeights[r];
        }
        if (total <= 0f) return null;

        Rarity rarity = rarities[pickIndex(rarityWeights, total)];
        candidates.clear();
        candWeights.clear();
        int totalWaves = config.waves.size;
        float economyDecay = Math.max(0.25f, 1f - (currentWave - 1) / (float) totalWaves);

        Array<PerkDefinition> pool = byRarity.get(rarity);
        for (int i = 0; i < pool.size; i++) {
            PerkDefinition def = pool.get(i);
            if (taken.contains(def.id) || !isEligible(def, inv)) continue;
            candidates.add(def);
            float w = inv.getLevel(def.id) > 0 ? config.ownedPerkWeight : 1f;
            if (def.tags.contains("ECONOMY", false)) {
                w *= economyDecay;
            }
            candWeights.add(w);
        }
        return candidates.get(pickWeightedRandom(candWeights));
    }

    private boolean hasEligible(Rarity r, PerkInventoryComponent inv) {
        Array<PerkDefinition> pool = byRarity.get(r);
        for (int i = 0; i < pool.size; i++) {
            PerkDefinition def = pool.get(i);
            if (!taken.contains(def.id) && isEligible(def, inv)) return true;
        }
        return false;
    }

    private float rarityWeight(Rarity r, float luck) {
        return switch (r) {
            case COMMON -> Math.max(5f, 45f - luck * 0.30f);
            case UNCOMMON -> 30f + luck * 0.05f;
            case RARE -> 20f + luck * 0.15f;
            case LEGENDARY -> 5f + luck * 0.10f;
        };
    }

    private int pickIndex(float[] weights, float total) {
        float roll = MathUtils.random() * total;
        float cumulative = 0f;
        for (int i = 0; i < weights.length; i++) {
            cumulative += weights[i];
            if (roll <= cumulative && weights[i] > 0f) {
                return i;
            }
        }
        for (int i = weights.length - 1; i >= 0; i--) {
            if (weights[i] > 0f) return i;
        }
        throw new IllegalStateException("No positive weights");
    }

    private int pickWeightedRandom(FloatArray weights) {
        float total = 0;
        for (int i = 0; i < weights.size; i++) {
            total += weights.get(i);
        }

        float roll = MathUtils.random() * total;
        float cumulative = 0;

        for (int i = 0; i < weights.size; i++) {
            cumulative += weights.get(i);
            if (roll <= cumulative) {
                return i;
            }
        }

        return weights.size - 1;
    }
}
