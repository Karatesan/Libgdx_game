package com.karatesan.game.data.perk;

import com.badlogic.ashley.core.Engine;
import com.badlogic.ashley.core.Entity;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectSet;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.data.perk.handlers.BloodthirstPerkHandler;
import com.karatesan.game.data.perk.handlers.CheatDeathHandler;
import com.karatesan.game.data.perk.handlers.LastStandPerkHandler;
import com.karatesan.game.data.perk.handlers.PerkHandler;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.data.registry.PerkRegistry;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;

/**
 * Handles runtime perk interactions: active pools, eligibility, offer generation, and behavioral handler dispatch.
 */
public class PerkDirector {
    private static final Rarity[] RARITIES = Rarity.values();

    private final PerkRegistry registry;
    private final GameConfig config;
    private final ObjectMap<String, PerkHandler> handlers = new ObjectMap<>();
    private final Array<PerkDefinition>[] byRarity = new Array[RARITIES.length];
    private final Array<PerkDefinition> activePerks = new Array<>();

    // Scratch buffers for offer generation
    private final Array<PerkDefinition> candidates = new Array<>();
    private final FloatArray candWeights = new FloatArray();
    private final float[] rarityWeights = new float[RARITIES.length];
    private final ObjectSet<String> taken = new ObjectSet<>();

    /*
[PerkDirector] Disabled (not implemented): chain_reaction
[PerkDirector] Disabled (not implemented): shrapnel_burst
[PerkDirector] Disabled (not implemented): soul_harvest
[PerkDirector] Disabled (not implemented): rampage
[PerkDirector] Disabled (not implemented): focus_fire
[PerkDirector] Disabled (not implemented): overcharge
[PerkDirector] Disabled (not implemented): homing_instinct
[PerkDirector] Disabled (not implemented): bullet_trail
[PerkDirector] Disabled (not implemented): chaos_theory
[PerkDirector] Disabled (not implemented): death_blossom
[PerkDirector] Disabled (not implemented): omega_protocol
     */

    // Debug-only filter: leave empty for normal play, or add perk IDs to test only those perks.
    private final ObjectSet<String> debugFilter = ObjectSet.with("railgun_tech");

    public PerkDirector(PerkRegistry registry, BlueprintRegistry blueprints, GameConfig config) {
        if (config.waves.size <= 0) {
            throw new GdxRuntimeException("GameConfig.waves must not be empty");
        }
        this.registry = registry;
        this.config = config;

        for (int i = 0; i < RARITIES.length; i++) {
            byRarity[i] = new Array<>();
        }

        handlers.put("bloodthirst", new BloodthirstPerkHandler());
        handlers.put("last_stand", new LastStandPerkHandler());
        handlers.put("cheat_death", new CheatDeathHandler());

        buildActivePools();
    }

    private void buildActivePools() {
        Array<PerkDefinition> all = registry.all();
        for (int i = 0; i < all.size; i++) {
            PerkDefinition def = all.get(i);
            if (!isImplemented(def)) {
                Gdx.app.log("PerkDirector", "Disabled (not implemented): " + def.id);
                continue;
            }
            if (debugFilter.size > 0 && !debugFilter.contains(def.id)) {
                Gdx.app.log("PerkDirector", "Skipped by debugFilter: " + def.id);
                continue;
            }
            activePerks.add(def);
            byRarity[def.rarity.ordinal()].add(def);
        }
    }

    private boolean isImplemented(PerkDefinition def) {
        for (int i = 0; i < def.levels.length; i++) {
            PerkLevel l = def.levels[i];
            if (l.behavioralConfig != null && !handlers.containsKey(def.id)) {
                return false;
            }
            for (int j = 0; j < l.statEffects.size; j++) {
                PerkEffect e = l.statEffects.get(j);
                boolean planned = e.type == PerkEffectType.STAT_MODIFIER ? StatKeys.PLANNED_STATS.contains(
                    e.target) : StatKeys.PLANNED_TRAITS.contains(e.target);
                if (planned) {
                    return false;
                }
            }
            for (int j = 0; j < l.statOverrides.size; j++) {
                if (StatKeys.PLANNED_STATS.contains(l.statOverrides.get(j).target)) {
                    return false;
                }
            }
        }
        return true;
    }

    public void applyPerk(Entity player, String perkId, int level, Engine engine) {
        PerkDefinition def = registry.get(perkId);
        PerkLevel lvl = def.getLevel(level);
        if (lvl.behavioralConfig == null) return;

        PerkHandler handler = handlers.get(perkId);
        if (handler == null) {
            throw new GdxRuntimeException("Missing PerkHandler for behavioral perk: '" + perkId + "'");
        }
        handler.onAcquire(player, lvl, engine);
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

    /** Returns true if at least one active perk is eligible in the inventory. */
    public boolean hasAvailablePerks(PerkInventoryComponent inv) {
        for (int i = 0; i < activePerks.size; i++) {
            if (isEligible(activePerks.get(i), inv)) {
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
        if (currentWave < 1) {
            throw new IllegalArgumentException("currentWave must be >= 1, got: " + currentWave);
        }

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
        float totalRarityWeight = 0f;
        for (int r = 0; r < RARITIES.length; r++) {
            rarityWeights[r] = hasEligible(r, inv) ? rarityWeight(RARITIES[r], luck) : 0f;
            totalRarityWeight += rarityWeights[r];
        }
        if (totalRarityWeight <= 0f) return null;

        int rarityIdx = pickWeighted(rarityWeights, RARITIES.length, totalRarityWeight);

        candidates.clear();
        candWeights.clear();
        float economyDecay = Math.max(0.25f, 1f - (currentWave - 1) / (float) config.waves.size);
        float totalCandWeight = 0f;

        Array<PerkDefinition> pool = byRarity[rarityIdx];
        for (int i = 0; i < pool.size; i++) {
            PerkDefinition def = pool.get(i);
            if (taken.contains(def.id) || !isEligible(def, inv)) continue;
            candidates.add(def);
            float w = inv.getLevel(def.id) > 0 ? config.ownedPerkWeight : 1f;
            if (def.tags.contains("ECONOMY", false)) {
                w *= economyDecay;
            }
            candWeights.add(w);
            totalCandWeight += w;
        }

        return candidates.get(pickWeighted(candWeights.items, candWeights.size, totalCandWeight));
    }

    private boolean hasEligible(int rarityIdx, PerkInventoryComponent inv) {
        Array<PerkDefinition> pool = byRarity[rarityIdx];
        for (int i = 0; i < pool.size; i++) {
            PerkDefinition def = pool.get(i);
            if (!taken.contains(def.id) && isEligible(def, inv)) return true;
        }
        return false;
    }

    private static float rarityWeight(Rarity r, float luck) {
        return switch (r) {
            case COMMON -> Math.max(5f, 45f - luck * 0.30f);
            case UNCOMMON -> 30f + luck * 0.05f;
            case RARE -> 20f + luck * 0.15f;
            case LEGENDARY -> 5f + luck * 0.10f;
        };
    }

    private static int pickWeighted(float[] weights, int count, float total) {
        float roll = MathUtils.random() * total;
        float cumulative = 0f;
        for (int i = 0; i < count; i++) {
            cumulative += weights[i];
            if (roll <= cumulative && weights[i] > 0f) {
                return i;
            }
        }
        for (int i = count - 1; i >= 0; i--) {
            if (weights[i] > 0f) return i;
        }
        throw new IllegalStateException("No positive weights (count=" + count + ", total=" + total + ")");
    }

    public PerkDefinition get(String id) {
        return registry.get(id);
    }
}


