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
import com.karatesan.game.data.perk.handlers.AssassinsMarkPerkHandler;
import com.karatesan.game.data.perk.handlers.BloodthirstPerkHandler;
import com.karatesan.game.data.perk.handlers.BulletTrailPerkHandler;
import com.karatesan.game.data.perk.handlers.ChainReactionPerkHandler;
import com.karatesan.game.data.perk.handlers.CryoSingularityPerkHandler;
import com.karatesan.game.data.perk.handlers.GravityWellPerkHandler;
import com.karatesan.game.data.perk.handlers.CheatDeathHandler;
import com.karatesan.game.data.perk.handlers.CryoShatterPerkHandler;
import com.karatesan.game.data.perk.handlers.DeathBlossomPerkHandler;
import com.karatesan.game.data.perk.handlers.IronPlatesPerkHandler;
import com.karatesan.game.data.perk.handlers.JuggernautPerkHandler;
import com.karatesan.game.data.perk.handlers.LastStandPerkHandler;
import com.karatesan.game.data.perk.handlers.LuckyStrikesPerkHandler;
import com.karatesan.game.data.perk.handlers.OmegaProtocolPerkHandler;
import com.karatesan.game.data.perk.handlers.OverchargePerkHandler;
import com.karatesan.game.data.perk.handlers.PainEnginePerkHandler;
import com.karatesan.game.data.perk.handlers.PerkHandler;
import com.karatesan.game.data.perk.handlers.RampagePerkHandler;
import com.karatesan.game.data.perk.handlers.ShrapnelBurstPerkHandler;
import com.karatesan.game.data.perk.handlers.ShrapnelCarapacePerkHandler;
import com.karatesan.game.data.perk.handlers.SiegeProtocolPerkHandler;
import com.karatesan.game.data.perk.handlers.SoulHarvestPerkHandler;
import com.karatesan.game.data.perk.handlers.StaticOverloadPerkHandler;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.data.registry.PerkRegistry;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.event.StatsRecalculationFlag;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.systems.economy.StatRecalculationSystem;

/**
 * Handles runtime perk interactions: active pools, eligibility, offer generation, and behavioral handler dispatch.
 */
public class PerkDirector {
    public static final String WEAPON_ARCHETYPE_TAG = "WEAPON_ARCHETYPE";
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

    // Debug-only filter: leave empty for normal play, or add perk IDs to test only those perks.
    private final String[] archetype_weapons = {"wall_of_lead", "gatling_core", "railgun_tech", "siege_protocol"};
    private final ObjectSet<String> debugFilter = ObjectSet.with();
    // Debug-only starting perks: leave empty for normal play.
    // Entries use "perk_id" (level 1) or "perk_id:level", e.g. {"bloodthirst", "railgun_tech:2"}.
    private final String[] debugStartingPerks = {"gravity_well", "cryo_shatter", "cryo_singularity"};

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
        handlers.put("chain_reaction", new ChainReactionPerkHandler());
        handlers.put("rampage", new RampagePerkHandler());
        handlers.put("omega_protocol", new OmegaProtocolPerkHandler());
        handlers.put("overcharge", new OverchargePerkHandler());
        handlers.put("gravity_well", new GravityWellPerkHandler());
        handlers.put("cryo_singularity", new CryoSingularityPerkHandler());
        handlers.put("death_blossom", new DeathBlossomPerkHandler());
        handlers.put("shrapnel_burst", new ShrapnelBurstPerkHandler());
        handlers.put("soul_harvest", new SoulHarvestPerkHandler());
        handlers.put("bullet_trail", new BulletTrailPerkHandler());
        handlers.put("iron_plates", new IronPlatesPerkHandler());
        handlers.put("juggernaut", new JuggernautPerkHandler());
        handlers.put("assassins_mark", new AssassinsMarkPerkHandler());
        handlers.put("lucky_strikes", new LuckyStrikesPerkHandler());
        handlers.put("pain_engine", new PainEnginePerkHandler());
        handlers.put("cryo_shatter", new CryoShatterPerkHandler());
        handlers.put("static_overload", new StaticOverloadPerkHandler());
        handlers.put("siege_protocol", new SiegeProtocolPerkHandler());
        handlers.put("shrapnel_carapace", new ShrapnelCarapacePerkHandler());

        buildActivePools();
    }

    private void buildActivePools() {
        Array<PerkDefinition> all = registry.all();
        for (int i = 0; i < all.size; i++) {
            PerkDefinition def = all.get(i);
            if (!isImplemented(def)) {
                if (Gdx.app != null) Gdx.app.log("PerkDirector", "Disabled (not implemented): " + def.id);
                continue;
            }
            if (debugFilter.size > 0 && !debugFilter.contains(def.id)) {
                if (Gdx.app != null) Gdx.app.log("PerkDirector", "Skipped by debugFilter: " + def.id);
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

    public void grantLevel(Entity player, PerkInventoryComponent inventory, PerkDefinition def, int level,
                           Engine engine) {
        if (!inventory.acquiredPerks.containsKey(def.id)) {
            inventory.acquisitionOrder.add(def.id);
        }
        inventory.acquiredPerks.put(def.id, level);
        applyPerk(player, def.id, level, engine);

        PerkLevel levelData = def.getLevel(level);
        if (levelData != null) {
            for (PerkEffect effect : levelData.onAcquireEffects) {
                switch (effect.target) {
                    case "GRANT_REROLL" -> inventory.rerolls += (int) effect.value;
                    case "GRANT_BANISH" -> inventory.banishes += (int) effect.value;
                }
            }
        }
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

    public void applyDebugStartingPerks(Entity player, Engine engine) {
        if (debugStartingPerks.length == 0) return;

        PerkInventoryComponent inventory = Mappers.perks.get(player);
        for (String entry : debugStartingPerks) {
            String trimmed = entry.trim();
            if (trimmed.isEmpty()) continue;

            int colon = trimmed.indexOf(':');
            String perkId = colon >= 0 ? trimmed.substring(0, colon).trim() : trimmed;
            int requestedLevel = colon >= 0 ? Integer.parseInt(trimmed.substring(colon + 1).trim()) : 1;

            PerkDefinition def = registry.get(perkId);
            int targetLevel = Math.max(1, Math.min(requestedLevel, def.maxLevel));
            for (int lvl = 1; lvl <= targetLevel; lvl++) {
                grantLevel(player, inventory, def, lvl, engine);
            }
            if (Gdx.app != null) {
                Gdx.app.log("PerkDirector", "Applied debug starting perk: " + def.id + " (lvl " + targetLevel + ")");
            }
        }

        if (!Mappers.recalcFlag.has(player)) {
            player.add(engine.createComponent(StatsRecalculationFlag.class));
        }
        StatRecalculationSystem recalc = engine.getSystem(StatRecalculationSystem.class);
        if (recalc != null) {
            recalc.recalculateIfFlagged(player);
        }
        HealthComponent health = Mappers.health.get(player);
        if (health != null) {
            health.currentHp = health.maxHp;
        }
    }

    public static boolean areIncompatible(PerkDefinition a, PerkDefinition b) {
        if (a == null || b == null || a.id.equals(b.id)) return false;
        if (a.incompatibleWith.contains(b.id, false) || b.incompatibleWith.contains(a.id, false)) {
            return true;
        }
        return a.tags.contains(WEAPON_ARCHETYPE_TAG, false) && b.tags.contains(WEAPON_ARCHETYPE_TAG, false);
    }

    public boolean isEligible(PerkDefinition def, PerkInventoryComponent inv) {
        int lvl = inv.getLevel(def.id);
        if (lvl >= def.maxLevel) return false;
        if (inv.isBanished(def.id)) return false;
        if (lvl == 0) {
            if (inv.acquiredPerks.size >= config.maxPerkSlots) return false;
            if (def.requiresAny.size > 0
                && (totalLevels(inv, def.requiresAny) < def.requiresMinLevels
                    || countOwned(inv, def.requiresAny) < def.requiresMinDistinct)) return false;
            if (ownsAny(inv, def.incompatibleWith)) return false;
            if (def.tags.contains(WEAPON_ARCHETYPE_TAG, false) && ownsTag(inv, WEAPON_ARCHETYPE_TAG)) return false;
        }
        return true;
    }

    private int totalLevels(PerkInventoryComponent inv, Array<String> ids) {
        int sum = 0;
        for (int i = 0; i < ids.size; i++) {
            sum += inv.getLevel(ids.get(i));
        }
        return sum;
    }

    private int countOwned(PerkInventoryComponent inv, Array<String> ids) {
        int count = 0;
        for (int i = 0; i < ids.size; i++) {
            if (inv.getLevel(ids.get(i)) > 0) count++;
        }
        return count;
    }

    private boolean ownsAny(PerkInventoryComponent inv, Array<String> ids) {
        for (int i = 0; i < ids.size; i++) {
            if (inv.getLevel(ids.get(i)) > 0) return true;
        }
        return false;
    }

    private boolean ownsTag(PerkInventoryComponent inv, String tag) {
        for (int i = 0; i < inv.acquisitionOrder.size; i++) {
            String id = inv.acquisitionOrder.get(i);
            if (inv.getLevel(id) > 0 && registry.get(id).tags.contains(tag, false)) {
                return true;
            }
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
        if (exclude == null && count > 0) {
            PerkDefinition guaranteed = pickGuaranteedArchetype(inv);
            if (guaranteed != null) {
                inv.guaranteedOffersShown.add(guaranteed.id);
                taken.add(guaranteed.id);
                offers.add(new PerkOffer(guaranteed, inv.getLevel(guaranteed.id) + 1));
            }
        }
        while (offers.size < count) {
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

    private PerkDefinition pickGuaranteedArchetype(PerkInventoryComponent inv) {
        candidates.clear();
        for (int i = 0; i < activePerks.size; i++) {
            PerkDefinition def = activePerks.get(i);
            if (def.requiresAny.size == 0) continue;
            if (!def.tags.contains(WEAPON_ARCHETYPE_TAG, false)) continue;
            if (inv.guaranteedOffersShown.contains(def.id)) continue;
            if (!isEligible(def, inv)) continue;
            candidates.add(def);
        }
        if (candidates.isEmpty()) return null;
        return candidates.get(MathUtils.random(candidates.size - 1));
    }

    private PerkDefinition pickOne(PerkInventoryComponent inv, float luck, int currentWave) {
        float totalRarityWeight = 0f;
        for (int r = 0; r < RARITIES.length; r++) {
            if (hasEligible(r, inv)) {
                int ownedEligible = countOwnedEligible(r, inv);
                rarityWeights[r] = rarityWeight(RARITIES[r], luck) + ownedEligible * config.ownedRarityWeightBonus;
            } else {
                rarityWeights[r] = 0f;
            }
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

    private int countOwnedEligible(int rarityIdx, PerkInventoryComponent inv) {
        int count = 0;
        Array<PerkDefinition> pool = byRarity[rarityIdx];
        for (int i = 0; i < pool.size; i++) {
            PerkDefinition def = pool.get(i);
            if (!taken.contains(def.id) && inv.getLevel(def.id) > 0 && isEligible(def, inv)) {
                count++;
            }
        }
        return count;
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

    public Array<PerkDefinition> getActivePerks() {
        return activePerks;
    }
}


