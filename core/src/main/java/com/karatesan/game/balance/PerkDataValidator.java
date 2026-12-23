package com.karatesan.game.balance;

import com.badlogic.gdx.utils.Array;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.data.blueprints.PlayerBlueprint;
import com.karatesan.game.data.perk.PerkDefinition;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.data.perk.PerkEffect;
import com.karatesan.game.data.perk.PerkEffectType;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.data.registry.PerkRegistry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Static consistency and edge-case validator for perk definitions before running headless balance sweeps.
 */
public final class PerkDataValidator {

    private PerkDataValidator() {}

    public static void validateAndReport(PerkRegistry registry, PerkDirector director,
                                         BlueprintRegistry blueprints, GameConfig config) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> infos = new ArrayList<>();

        Array<PerkDefinition> all = registry.all();
        Array<PerkDefinition> active = director.getActivePerks();
        Set<String> activeIds = new HashSet<>();
        for (int i = 0; i < active.size; i++) {
            activeIds.add(active.get(i).id);
        }

        for (int i = 0; i < all.size; i++) {
            PerkDefinition def = all.get(i);
            if (!activeIds.contains(def.id)) {
                warnings.add("Perk '" + def.id + "' is NOT active in PerkDirector (unimplemented or filtered).");
            }

            if (def.requiresAny.contains(def.id, false)) {
                errors.add("Perk '" + def.id + "' references itself in requiresAny.");
            }
            if (def.incompatibleWith.contains(def.id, false)) {
                errors.add("Perk '" + def.id + "' references itself in incompatibleWith.");
            }

            int maxPossibleReqLevels = 0;
            for (int r = 0; r < def.requiresAny.size; r++) {
                String reqId = def.requiresAny.get(r);
                try {
                    PerkDefinition reqDef = registry.get(reqId);
                    if (reqDef == null) {
                        errors.add("Perk '" + def.id + "' requires unknown perk '" + reqId + "'.");
                    } else {
                        maxPossibleReqLevels += reqDef.maxLevel;
                    }
                } catch (RuntimeException ex) {
                    errors.add("Perk '" + def.id + "' requires unknown perk '" + reqId + "'.");
                }
                if (def.incompatibleWith.contains(reqId, false)) {
                    errors.add("Perk '" + def.id + "' lists '" + reqId + "' in both requiresAny and incompatibleWith.");
                }
            }
            if (def.requiresMinLevels > 1) {
                if (def.requiresAny.size == 0) {
                    errors.add("Perk '" + def.id + "' has requiresMinLevels=" + def.requiresMinLevels
                        + " but requiresAny is empty.");
                } else if (maxPossibleReqLevels < def.requiresMinLevels) {
                    errors.add("Perk '" + def.id + "' has requiresMinLevels=" + def.requiresMinLevels
                        + " but requiresAny perks sum to maxLevel=" + maxPossibleReqLevels + ".");
                }
            }
            if (def.requiresMinDistinct > 1) {
                if (def.requiresAny.size == 0) {
                    errors.add("Perk '" + def.id + "' has requiresMinDistinct=" + def.requiresMinDistinct
                        + " but requiresAny is empty.");
                } else if (def.requiresAny.size < def.requiresMinDistinct) {
                    errors.add("Perk '" + def.id + "' has requiresMinDistinct=" + def.requiresMinDistinct
                        + " but requiresAny only lists " + def.requiresAny.size + " perks.");
                }
            }

            for (int k = 0; k < def.incompatibleWith.size; k++) {
                String otherId = def.incompatibleWith.get(k);
                PerkDefinition other = registry.get(otherId);
                if (!other.incompatibleWith.contains(def.id, false)) {
                    errors.add("Asymmetric incompatibleWith: '" + def.id + "' excludes '" + otherId
                        + "', but '" + otherId + "' does not exclude '" + def.id + "'.");
                }
            }

            for (int lvlIdx = 0; lvlIdx < def.levels.length; lvlIdx++) {
                PerkLevel lvl = def.levels[lvlIdx];
                if (lvl.levelUpDescription == null || lvl.levelUpDescription.isBlank()) {
                    warnings.add("Perk '" + def.id + "' L" + lvl.level + " has empty levelUpDescription.");
                }
                for (int e = 0; e < lvl.statOverrides.size; e++) {
                    PerkEffect eff = lvl.statOverrides.get(e);
                    if (!"projectileCount".equals(eff.target)) {
                        errors.add("Perk '" + def.id + "' L" + lvl.level + " uses unsupported STAT_OVERRIDE target '"
                            + eff.target + "'.");
                    }
                }
            }
        }

        checkCumulativeModifiers(all, blueprints, config, errors, warnings, infos);

        System.out.printf(Locale.US, "PerkDataValidator: %d perks (%d active) | errors=%d, warnings=%d, info=%d%n",
            all.size, active.size, errors.size(), warnings.size(), infos.size());
        for (String msg : errors) {
            System.out.println("  [ERROR] " + msg);
        }
        for (String msg : warnings) {
            System.out.println("  [WARN]  " + msg);
        }
        for (String msg : infos) {
            System.out.println("  [INFO]  " + msg);
        }

        if (!errors.isEmpty()) {
            throw new IllegalStateException("Perk data validation failed with " + errors.size() + " error(s).");
        }
    }

    private static void checkCumulativeModifiers(Array<PerkDefinition> all, BlueprintRegistry blueprints,
                                                 GameConfig config, List<String> errors,
                                                 List<String> warnings, List<String> infos) {
        PlayerBlueprint pb = blueprints.getPlayer();
        int maxSlots = Math.max(1, config.maxPerkSlots);

        float worstMoveDelta = sumWorstCompatibleDeltas(all, "moveSpeedMultiplier", maxSlots, true);
        float worstMoveSpeed = pb.moveSpeed * (1f + worstMoveDelta);
        if (worstMoveSpeed <= 0f) {
            errors.add(String.format(Locale.US,
                "Worst-case moveSpeedMultiplier delta (%.2f) reduces player moveSpeed to <= 0 (%.1f).",
                worstMoveDelta, worstMoveSpeed));
        } else if (worstMoveSpeed < 50f) {
            warnings.add(String.format(Locale.US,
                "Worst-case moveSpeedMultiplier delta (%.2f) drops player moveSpeed to %.1f (< 50).",
                worstMoveDelta, worstMoveSpeed));
        }

        float worstDmgDelta = sumWorstCompatibleDeltas(all, "damageMultiplier", maxSlots, true);
        float worstDmgMult = pb.damageMultiplier + worstDmgDelta;
        if (worstDmgMult <= 0f) {
            errors.add(String.format(Locale.US,
                "Worst-case damageMultiplier delta (%.2f) reduces player damageMultiplier to <= 0 (%.2f).",
                worstDmgDelta, worstDmgMult));
        } else if (worstDmgMult < 0.25f) {
            warnings.add(String.format(Locale.US,
                "Worst-case damageMultiplier delta (%.2f) drops player damageMultiplier to %.2f (< 0.25).",
                worstDmgDelta, worstDmgMult));
        }

        float maxRicoRetentionDelta = sumWorstCompatibleDeltas(all, "ricochetDamageRetention", maxSlots, false);
        float maxRicoRetention = config.ricochetBaseRetention + maxRicoRetentionDelta;
        if (maxRicoRetention > 1.0f) {
            infos.add(String.format(Locale.US,
                "Max ricochetDamageRetention reaches %.2f (> 1.00): ricochet damage scales exponentially per bounce.",
                maxRicoRetention));
        }

        float maxCritDelta = sumWorstCompatibleDeltas(all, "critChance", maxSlots, false);
        float maxCritChance = pb.critChance + maxCritDelta;
        if (maxCritChance > config.critChanceCeiling) {
            infos.add(String.format(Locale.US,
                "Achievable critChance (%.2f) exceeds critChanceCeiling (%.2f) — excess crit chance is capped.",
                maxCritChance, config.critChanceCeiling));
        }

        float worstMinDmgDelta = sumWorstCompatibleDeltas(all, "minDamage", maxSlots, true);
        if (worstMinDmgDelta <= -8f) {
            infos.add(String.format(Locale.US,
                "Worst-case flat minDamage delta reaches %.1f (verify clamping so minDamage stays > 0 and <= maxDamage).",
                worstMinDmgDelta));
        }

        float worstSpeedDelta = sumWorstCompatibleDeltas(all, "projectileSpeed", maxSlots, true);
        if (worstSpeedDelta <= -200f) {
            infos.add(String.format(Locale.US,
                "Worst-case flat projectileSpeed delta reaches %.1f (verify minimum bullet speed clamp).",
                worstSpeedDelta));
        }
    }

    private record PerkStatDelta(PerkDefinition def, float totalDelta) {}

    private static float sumWorstCompatibleDeltas(Array<PerkDefinition> all, String statKey,
                                                  int maxSlots, boolean mostNegative) {
        List<PerkStatDelta> entries = new ArrayList<>();
        for (int i = 0; i < all.size; i++) {
            PerkDefinition def = all.get(i);
            float sum = 0f;
            for (int lvlIdx = 0; lvlIdx < def.levels.length; lvlIdx++) {
                PerkLevel lvl = def.levels[lvlIdx];
                for (int e = 0; e < lvl.statEffects.size; e++) {
                    PerkEffect eff = lvl.statEffects.get(e);
                    if (eff.type == PerkEffectType.STAT_MODIFIER && statKey.equals(eff.target)) {
                        sum += eff.value;
                    }
                }
            }
            if ((mostNegative && sum < 0f) || (!mostNegative && sum > 0f)) {
                entries.add(new PerkStatDelta(def, sum));
            }
        }

        entries.sort(mostNegative
            ? Comparator.comparingDouble(PerkStatDelta::totalDelta)
            : Comparator.comparingDouble(PerkStatDelta::totalDelta).reversed());

        List<PerkDefinition> picked = new ArrayList<>();
        float total = 0f;
        for (PerkStatDelta candidate : entries) {
            if (picked.size() >= maxSlots) break;
            if (!isCompatibleWithAll(candidate.def, picked)) continue;
            picked.add(candidate.def);
            total += candidate.totalDelta;
        }
        return total;
    }

    private static boolean isCompatibleWithAll(PerkDefinition candidate, List<PerkDefinition> chosen) {
        for (PerkDefinition other : chosen) {
            if (PerkDirector.areIncompatible(candidate, other)) {
                return false;
            }
        }
        return true;
    }
}
