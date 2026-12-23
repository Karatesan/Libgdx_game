package com.karatesan.game.data.perk;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectIntMap;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Built-in {@link PerkPicker} strategies for headless balance simulations and bot watch mode.
 */
public final class PerkPickers {

    private PerkPickers() {}

    public static final String[] DEFAULT_TARGETED_PERKS = {
        "bouncing_chaos", "pinball_wizard", "explosive_rounds"
    };

    public record StrategyPreset(String name, PerkPicker picker, boolean suppressSkipHeal) {}

    /** Control baseline: always skips perk selection (heals via skipHealPercent, no perks acquired). */
    public static final PerkPicker SKIP_ALL = (offers, player) -> null;

    /** Monte Carlo baseline: picks uniformly at random from available offers. */
    public static final PerkPicker RANDOM = (offers, player) -> {
        if (offers.isEmpty()) return null;
        return offers.get(MathUtils.random(offers.size - 1));
    };

    /** Prioritizes direct damage, fire rate, projectile count, crits, and raw DPS behavioral effects. */
    public static final PerkPicker GREEDY_DPS = (offers, player) -> pickBest(offers, PerkPickers::scoreGreedyDps);

    /** Prioritizes critical hit chance/multiplier, railgun/pierce, and crit-synergizing behaviors. */
    public static final PerkPicker CRIT = (offers, player) -> pickBest(offers, PerkPickers::scoreCrit);

    /** Prioritizes projectile traits (ricochet, explosions, pierce, railgun, homing) and offensive behavioral effects. */
    public static final PerkPicker BEHAVIOR_ON_HIT = (offers, player) -> pickBest(offers, PerkPickers::scoreBehaviorOnHit);

    /** Prioritizes survivability: max HP, armor, dodge, regen, lifesteal, cheat death, and last stand. */
    public static final PerkPicker TANK_SUSTAIN = (offers, player) -> pickBest(offers, PerkPickers::scoreTankSustain);

    /** Prioritizes economy/snowball: XP multiplier, pickup radius, luck, extra perk choices, and move speed. */
    public static final PerkPicker ECONOMY = (offers, player) -> pickBest(offers, PerkPickers::scoreEconomy);

    /**
     * Resolves a strategy specification string (case-insensitive).
     * Supports: NO_PERKS, SKIP_ALL, RANDOM, GREEDY_DPS, CRIT, BEHAVIOR_ON_HIT, TANK_SUSTAIN, ECONOMY,
     * TARGETED, or TARGETED:id1,id2,...
     */
    public static StrategyPreset resolve(String spec) {
        if (spec == null || spec.isBlank()) {
            throw new IllegalArgumentException("Strategy spec must not be empty.");
        }
        String trimmed = spec.trim();
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (upper.startsWith("TARGETED:")) {
            String rawIds = trimmed.substring("TARGETED:".length());
            String[] parts = rawIds.split("[,+]");
            List<String> ids = new ArrayList<>(parts.length);
            for (String p : parts) {
                String clean = p.trim();
                if (!clean.isEmpty()) {
                    ids.add(clean);
                }
            }
            if (ids.isEmpty()) {
                return new StrategyPreset("TARGETED", targeted(DEFAULT_TARGETED_PERKS), false);
            }
            return new StrategyPreset("TARGETED(" + String.join("+", ids) + ")", targeted(ids, RANDOM), false);
        }

        return switch (upper) {
            case "NO_PERKS" -> new StrategyPreset("NO_PERKS", SKIP_ALL, true);
            case "SKIP_ALL" -> new StrategyPreset("SKIP_ALL", SKIP_ALL, false);
            case "RANDOM" -> new StrategyPreset("RANDOM", RANDOM, false);
            case "GREEDY_DPS" -> new StrategyPreset("GREEDY_DPS", GREEDY_DPS, false);
            case "CRIT" -> new StrategyPreset("CRIT", CRIT, false);
            case "BEHAVIOR_ON_HIT" -> new StrategyPreset("BEHAVIOR_ON_HIT", BEHAVIOR_ON_HIT, false);
            case "TANK_SUSTAIN" -> new StrategyPreset("TANK_SUSTAIN", TANK_SUSTAIN, false);
            case "ECONOMY" -> new StrategyPreset("ECONOMY", ECONOMY, false);
            case "TARGETED" -> new StrategyPreset("TARGETED", targeted(DEFAULT_TARGETED_PERKS), false);
            default -> throw new IllegalArgumentException(
                "Unknown strategy '" + spec + "'. Valid options: NO_PERKS, SKIP_ALL, RANDOM, GREEDY_DPS, CRIT, "
                    + "BEHAVIOR_ON_HIT, TANK_SUSTAIN, ECONOMY, TARGETED[:id1,id2,...]");
        };
    }

    /**
     * Prioritizes perks matching {@code preferredPerkIds} in the given priority order.
     * Falls back to {@link #RANDOM} if none of the preferred perks is offered.
     */
    public static PerkPicker targeted(String... preferredPerkIds) {
        return targeted(preferredPerkIds, RANDOM);
    }

    /**
     * Prioritizes perks matching {@code preferredPerkIds} in the given priority order,
     * falling back to {@code fallback} when no preferred perk is present in the offer.
     */
    public static PerkPicker targeted(String[] preferredPerkIds, PerkPicker fallback) {
        return targeted(Arrays.asList(preferredPerkIds), fallback);
    }

    /**
     * Prioritizes perks matching {@code preferredPerkIds} in the given priority order,
     * falling back to {@code fallback} when no preferred perk is present in the offer.
     */
    public static PerkPicker targeted(List<String> preferredPerkIds, PerkPicker fallback) {
        ObjectIntMap<String> priorityById = new ObjectIntMap<>(preferredPerkIds.size());
        for (int i = 0; i < preferredPerkIds.size(); i++) {
            String id = preferredPerkIds.get(i);
            if (!priorityById.containsKey(id)) {
                priorityById.put(id, i);
            }
        }
        return targetedFromMap(priorityById, fallback);
    }

    private static PerkPicker targetedFromMap(ObjectIntMap<String> priorityById, PerkPicker fallback) {
        return (offers, player) -> {
            if (offers.isEmpty()) return null;

            PerkOffer best = null;
            int bestRank = Integer.MAX_VALUE;
            for (int i = 0; i < offers.size; i++) {
                PerkOffer offer = offers.get(i);
                int rank = priorityById.get(offer.definition.id, Integer.MAX_VALUE);
                if (rank < bestRank) {
                    bestRank = rank;
                    best = offer;
                }
            }
            if (best != null) {
                return best;
            }
            return fallback != null ? fallback.pick(offers, player) : RANDOM.pick(offers, player);
        };
    }

    /**
     * Bot strategy that chases a specific weapon archetype perk:
     * <ol>
     *   <li>Always picks {@code target} when offered.</li>
     *   <li>Until {@code target}'s {@code requiresAny} / {@code requiresMinLevels} requirement is met,
     *       picks an offered prerequisite (preferring already-owned perks to conserve perk slots).</li>
     *   <li>Never picks a perk incompatible with {@code target} (including rival weapon archetypes);
     *       skips if all offers would lock out {@code target}.</li>
     *   <li>When slots are getting tight before acquiring {@code target}, prefers upgrading an already-owned
     *       safe perk so a slot stays open for {@code target} and its prerequisites.</li>
     *   <li>Otherwise delegates safe offers to {@code fallback} (defaults to {@link #RANDOM}).</li>
     * </ol>
     */
    public static PerkPicker chaseArchetype(PerkDefinition target, int maxPerkSlots, PerkPicker fallback) {
        PerkPicker effectiveFallback = fallback != null ? fallback : RANDOM;
        Array<PerkOffer> safeOffers = new Array<>();
        Array<PerkOffer> safeOwned = new Array<>();
        return (offers, player) -> {
            if (offers.isEmpty()) return null;

            PerkInventoryComponent inv = player != null ? Mappers.perks.get(player) : null;
            boolean ownsTarget = inv != null && inv.getLevel(target.id) > 0;

            // 1. Always pick the target archetype itself.
            for (int i = 0; i < offers.size; i++) {
                PerkOffer offer = offers.get(i);
                if (offer.definition.id.equals(target.id)) {
                    return offer;
                }
            }

            // 2. Prioritize prerequisites until requiresMinLevels and requiresMinDistinct are satisfied.
            if (!ownsTarget && target.requiresAny.size > 0 && inv != null) {
                int currentReqLevels = 0;
                int currentReqDistinct = 0;
                for (int i = 0; i < target.requiresAny.size; i++) {
                    int lvl = inv.getLevel(target.requiresAny.get(i));
                    currentReqLevels += lvl;
                    if (lvl > 0) currentReqDistinct++;
                }
                boolean needDistinct = currentReqDistinct < target.requiresMinDistinct;
                boolean needLevels = currentReqLevels < target.requiresMinLevels;
                if (needDistinct || needLevels) {
                    PerkOffer bestPrereq = null;
                    boolean bestMatchesGoal = false;
                    for (int i = 0; i < offers.size; i++) {
                        PerkOffer offer = offers.get(i);
                        if (!target.requiresAny.contains(offer.definition.id, false)) continue;
                        boolean owned = inv.getLevel(offer.definition.id) > 0;
                        // Prefer unowned prereqs while meeting distinct count; otherwise prefer owned to save slots.
                        boolean matchesGoal = needDistinct ? !owned : owned;
                        if (bestPrereq == null || (matchesGoal && !bestMatchesGoal)) {
                            bestPrereq = offer;
                            bestMatchesGoal = matchesGoal;
                        }
                    }
                    if (bestPrereq != null) {
                        return bestPrereq;
                    }
                }
            }

            // 3. Avoid picking perks incompatible with target (including other WEAPON_ARCHETYPE perks).
            safeOffers.clear();
            safeOwned.clear();
            for (int i = 0; i < offers.size; i++) {
                PerkOffer offer = offers.get(i);
                if (PerkDirector.areIncompatible(offer.definition, target)) continue;
                safeOffers.add(offer);
                if (inv != null && inv.getLevel(offer.definition.id) > 0) {
                    safeOwned.add(offer);
                }
            }

            if (safeOffers.isEmpty()) {
                return null; // Skip rather than locking out the target archetype.
            }

            // 4. Preserve at least one free slot for the archetype (and a prereq if still needed).
            if (!ownsTarget && inv != null && !safeOwned.isEmpty()) {
                int reserveSlots = 1;
                if (target.requiresAny.size > 0) {
                    int reqLevels = 0;
                    int reqDistinct = 0;
                    for (int i = 0; i < target.requiresAny.size; i++) {
                        int lvl = inv.getLevel(target.requiresAny.get(i));
                        reqLevels += lvl;
                        if (lvl > 0) reqDistinct++;
                    }
                    if (reqLevels < target.requiresMinLevels || reqDistinct < target.requiresMinDistinct) {
                        reserveSlots = 2;
                    }
                }
                if (inv.acquiredPerks.size >= maxPerkSlots - reserveSlots) {
                    return effectiveFallback.pick(safeOwned, player);
                }
            }

            return effectiveFallback.pick(safeOffers, player);
        };
    }

    @FunctionalInterface
    private interface OfferScorer {
        float score(PerkOffer offer);
    }

    private static PerkOffer pickBest(Array<PerkOffer> offers, OfferScorer scorer) {
        if (offers.isEmpty()) return null;

        PerkOffer best = offers.get(0);
        float bestScore = scorer.score(best);

        for (int i = 1; i < offers.size; i++) {
            PerkOffer candidate = offers.get(i);
            float score = scorer.score(candidate);
            if (score > bestScore || (score == bestScore
                && candidate.definition.rarity.ordinal() > best.definition.rarity.ordinal())) {
                bestScore = score;
                best = candidate;
            }
        }
        return best;
    }

    private static float scoreGreedyDps(PerkOffer offer) {
        PerkLevel level = offer.levelData;
        if (level == null) return 0f;

        float score = 0f;
        for (int i = 0; i < level.statEffects.size; i++) {
            PerkEffect effect = level.statEffects.get(i);
            if (effect.type != PerkEffectType.STAT_MODIFIER) continue;

            score += switch (effect.target) {
                case "damageMultiplier" -> effect.value * 100f;
                case "fireRateBonus" -> effect.value * 100f;
                case "projectileCount" -> effect.value * 35f;
                case "minDamage", "maxDamage" -> effect.value * 8f;
                case "critChance" -> effect.value * 90f;
                case "critMultiplier" -> effect.value * 35f;
                case "projectileSpeed" -> effect.value * 0.03f;
                case "range" -> effect.value * 0.04f;
                case "fireCooldownPenalty" -> -effect.value * 40f;
                default -> 0f;
            };
        }

        for (int i = 0; i < level.statOverrides.size; i++) {
            PerkEffect override = level.statOverrides.get(i);
            if ("projectileCount".equals(override.target) && override.value <= 1f) {
                score -= 40f;
            }
        }

        if (level.scalingEffects != null && level.scalingEffects.size > 0) {
            score += 35f * level.scalingEffects.size;
        }

        if (level.behavioralConfig != null) {
            for (JsonValue effectNode = level.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                String type = effectNode.getString("type", "");
                if ("ON_KILL_STACK".equals(type) || "SHOT_COUNTER_EFFECT".equals(type)
                    || "OMEGA_MODES".equals(type) || "HUNTED_TARGET".equals(type)
                    || "ON_CRIT_EFFECT".equals(type) || "CRYO_SHATTER_EFFECT".equals(type)
                    || "ON_HIT_EFFECT".equals(type) || "SIEGE_MODE".equals(type)
                    || "CHAOS_ANOMALY".equals(type) || "PERIODIC_EFFECT".equals(type)) {
                    score += 45f;
                }
            }
        }

        if (level.scalingEffects != null && level.scalingEffects.size > 0) {
            score += 35f * level.scalingEffects.size;
        }

        return score;
    }

    private static float scoreCrit(PerkOffer offer) {
        PerkLevel level = offer.levelData;
        if (level == null) return 0f;

        float score = 0f;
        if (offer.definition.incompatibleWith.contains("railgun_tech", false)
            || (!"railgun_tech".equals(offer.definition.id)
                && offer.definition.tags.contains(PerkDirector.WEAPON_ARCHETYPE_TAG, false))) {
            score -= 40f;
        }

        for (int i = 0; i < level.statEffects.size; i++) {
            PerkEffect effect = level.statEffects.get(i);
            if (effect.type == PerkEffectType.STAT_MODIFIER) {
                score += switch (effect.target) {
                    case "critChance" -> effect.value * 420f;
                    case "critMultiplier" -> effect.value * 120f;
                    case "fireRateBonus" -> effect.value * 35f;
                    case "damageMultiplier" -> effect.value * 30f;
                    case "projectileCount" -> effect.value * 10f;
                    case "fireCooldownPenalty" -> -effect.value * 20f;
                    case "maxDamage" -> effect.value * 1.5f;
                    case "luck" -> effect.value * 1.2f;
                    default -> 0f;
                };
            } else if (effect.type == PerkEffectType.TRAIT_ADDITION) {
                score += switch (effect.target) {
                    case "RAILGUN_VISUAL" -> 110f;
                    case "PIERCE" -> 25f;
                    default -> 0f;
                };
            }
        }

        if (level.behavioralConfig != null) {
            for (JsonValue effectNode = level.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                String type = effectNode.getString("type", "");
                score += switch (type) {
                    case "HUNTED_TARGET" -> 95f;
                    case "ON_CRIT_EFFECT" -> 85f;
                    case "SHOT_COUNTER_EFFECT" -> 45f;
                    case "CHAOS_ANOMALY" -> 45f;
                    case "OMEGA_MODES" -> 50f;
                    case "CRYO_SHATTER_EFFECT" -> 35f;
                    default -> 0f;
                };
            }
        }

        if (level.scalingEffects != null && level.scalingEffects.size > 0) {
            score += 35f * level.scalingEffects.size;
        }

        return score;
    }

    private static float scoreBehaviorOnHit(PerkOffer offer) {
        PerkLevel level = offer.levelData;
        if (level == null) return 0f;

        float score = 0f;
        int behavHits = 0;
        if (level.behavioralConfig != null) {
            for (JsonValue effectNode = level.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                String type = effectNode.getString("type", "");
                if (isOffensiveBehavior(type, effectNode)) {
                    behavHits++;
                }
            }
        }
        if (behavHits > 0) {
            score += 100f + (behavHits - 1) * 15f;
        }

        int traitHits = 0;
        for (int i = 0; i < level.statEffects.size; i++) {
            PerkEffect effect = level.statEffects.get(i);
            if (effect.type == PerkEffectType.TRAIT_ADDITION) {
                switch (effect.target) {
                    case "RICOCHET_CHANCE", "RICOCHET_COUNT", "EXPLOSION_CHANCE",
                         "PIERCE", "RAILGUN_VISUAL", "HOMING" -> traitHits++;
                    default -> {}
                }
            } else if (effect.type == PerkEffectType.STAT_MODIFIER) {
                score += switch (effect.target) {
                    case "explosionRadiusMultiplier", "explosionDamageRatio",
                         "ricochetDamageRetention", "pierceDamageRetention" -> effect.value * 60f;
                    case "fireRateBonus" -> effect.value * 55f;
                    case "projectileCount" -> effect.value * 25f;
                    default -> 0f;
                };
            }
        }
        if (traitHits > 0) {
            score += 100f + (traitHits - 1) * 15f;
        }
        if (level.scalingEffects != null && level.scalingEffects.size > 0) {
            score += 35f * level.scalingEffects.size;
        }

        return score;
    }

    private static boolean isOffensiveBehavior(String type, JsonValue effectNode) {
        return switch (type) {
            case "ON_EXPLOSION_KILL", "ON_EXPLOSION_EFFECT", "BULLET_TRAIL",
                 "CHAOS_ANOMALY", "SHOT_COUNTER_EFFECT",
                 "PERIODIC_EFFECT", "ON_KILL_STACK", "OMEGA_MODES",
                 "HUNTED_TARGET", "ON_CRIT_EFFECT", "ON_HIT_TAKEN_BUFF",
                 "CRYO_SHATTER_EFFECT", "ON_HIT_EFFECT", "SIEGE_MODE" -> true;
            case "ON_KILL_EFFECT" -> !"HEAL_FLAT".equals(effectNode.getString("effect", ""));
            default -> false;
        };
    }

    private static float scoreTankSustain(PerkOffer offer) {
        PerkLevel level = offer.levelData;
        if (level == null) return 0f;

        float score = 0f;
        for (int i = 0; i < level.statEffects.size; i++) {
            PerkEffect effect = level.statEffects.get(i);
            if (effect.type != PerkEffectType.STAT_MODIFIER) continue;

            score += switch (effect.target) {
                case "maxHp" -> effect.value * 1.2f;
                case "armor" -> effect.value * 6.0f;
                case "armorMultiplier" -> effect.value * 250.0f;
                case "hpRegen" -> effect.value * 25.0f;
                case "dodgeChance" -> effect.value * 350.0f;
                case "moveSpeedMultiplier" -> effect.value * 30.0f;
                case "damageMultiplier" -> effect.value * 25.0f;
                case "fireRateBonus" -> effect.value * 25.0f;
                default -> 0f;
            };
        }

        if (level.behavioralConfig != null) {
            for (JsonValue effectNode = level.behavioralConfig.child; effectNode != null; effectNode = effectNode.next) {
                String type = effectNode.getString("type", "");
                switch (type) {
                    case "PASSIVE_TRIGGER" -> score += 110f;
                    case "ON_HIT_TAKEN_BUFF" -> score += 105f;
                    case "CONDITIONAL_BUFF" -> score += 95f;
                    case "SIEGE_MODE" -> score += 85f;
                    case "ON_KILL_EFFECT" -> {
                        if ("HEAL_FLAT".equals(effectNode.getString("effect", ""))) {
                            score += 115f;
                        }
                    }
                    default -> {}
                }
            }
        }

        if (level.scalingEffects != null && level.scalingEffects.size > 0) {
            score += 35f * level.scalingEffects.size;
        }

        return score;
    }

    private static float scoreEconomy(PerkOffer offer) {
        PerkLevel level = offer.levelData;
        if (level == null) return 0f;

        float score = 0f;
        for (int i = 0; i < level.statEffects.size; i++) {
            PerkEffect effect = level.statEffects.get(i);
            if (effect.type == PerkEffectType.STAT_MODIFIER) {
                score += switch (effect.target) {
                    case "xpMultiplier" -> effect.value * 200f;
                    case "pickupRadius" -> effect.value * 120f;
                    case "luck" -> effect.value * 2.8f;
                    case "moveSpeedMultiplier" -> effect.value * 45f;
                    case "damageMultiplier" -> effect.value * 30f;
                    case "fireRateBonus" -> effect.value * 30f;
                    case "projectileCount" -> effect.value * 15f;
                    default -> 0f;
                };
            } else if (effect.type == PerkEffectType.TRAIT_ADDITION) {
                if ("EXTRA_PERK_CHOICE".equals(effect.target)) {
                    score += 120f;
                }
            }
        }

        if (level.scalingEffects != null && level.scalingEffects.size > 0) {
            score += 35f * level.scalingEffects.size;
        }

        return score;
    }
}
