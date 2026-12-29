package com.karatesan.game.ecs.systems.economy;


import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.EntitySystem;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ObjectMap;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.blueprints.PlayerBlueprint;
import com.karatesan.game.data.blueprints.WeaponBlueprint;
import com.karatesan.game.data.perk.PerkDefinition;
import com.karatesan.game.data.perk.PerkEffect;
import com.karatesan.game.data.perk.PerkEffectType;
import com.karatesan.game.data.perk.PerkLevel;
import com.karatesan.game.data.perk.ScalingStatEffect;
import com.karatesan.game.data.perk.StatKeys;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.data.registry.PerkRegistry;
import com.karatesan.game.debug.DebugDisplay;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.ProjectileTemplateComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.economy.LevelDataComponent;
import com.karatesan.game.ecs.components.event.StatsRecalculationFlag;
import com.karatesan.game.ecs.components.perks.Buff;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.perks.RuntimeStatBuffsComponent;
import com.karatesan.game.ecs.components.perks.SiegeProtocolComponent;
import com.karatesan.game.ecs.components.physics.MovementComponent;
import com.karatesan.game.ecs.components.render.VisualId;
import com.karatesan.game.ecs.components.render.WeaponVisualType;
import com.karatesan.game.ecs.components.stats.DefenseStatsComponent;
import com.karatesan.game.ecs.components.stats.HealthComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.stats.UtilityStatsComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;

    public class StatRecalculationSystem extends EntitySystem {

    private static final String TAG = "StatRecalculationSystem";
    private static final float MIN_SPREAD_PER_EXTRA_PROJ = 3f;
    private static final float MAX_FALLBACK_SPREAD = 15f;
    private static final float MIN_MULTI_PROJ_SPREAD = 6f;

    private final GameContext context;
    private final GameConfig config;
    private final BlueprintRegistry blueprints;
    private final PerkRegistry perkRegistry;

    private final ObjectMap<String, Float> statDeltas = new ObjectMap<>();
    private final ObjectMap<String, Float> traitDeltas = new ObjectMap<>();
    private final ObjectMap<String, Float> statOverrides = new ObjectMap<>();
    private final Array<ScalingStatEffect> scalingEffects = new Array<>();

    private static final float DELTA_DISPLAY_SECONDS = 10f;
    private final StringBuilder deltaSb = new StringBuilder(48);

    // FOR DEBUG
    private final FloatArray snapshot = new FloatArray(32);
    private boolean debugSnapshotOnly;
    private int debugIdx;

    public StatRecalculationSystem(GameContext context, GameConfig config, BlueprintRegistry blueprints,
                                   PerkRegistry perkRegistry) {
        this.context = context;
        this.config = config;
        this.blueprints = blueprints;
        this.perkRegistry = perkRegistry;
    }

    @Override
    public void update(float deltaTime) {
        recalculateIfFlagged(context.getPlayer());
    }

    public void recalculateIfFlagged(Entity player) {
        if (player == null || !Mappers.recalcFlag.has(player)) return;

        recalculate(player);
        player.remove(StatsRecalculationFlag.class);
    }

    private void recalculate(Entity player) {
        // ── 0. Grab components ──────────────────────────────

        WeaponComponent wpn = Mappers.weapon.get(player);
        OffensiveStatsComponent off = Mappers.offense.get(player);
        DefenseStatsComponent def = Mappers.defense.get(player);
        UtilityStatsComponent util = Mappers.utility.get(player);
        MovementComponent mov = Mappers.movement.get(player);
        ProjectileTemplateComponent tmpl = Mappers.template.get(player);
        HealthComponent hp = Mappers.health.get(player);
        RuntimeStatBuffsComponent runtimeStats = Mappers.runtimeBuffs.get(player);

        // ── 0b. Snapshot current values if debug overlay is on ──

        boolean logging = DebugDisplay.isEnabled();
        if (logging) {
            snapshot.clear();
            debugSnapshotOnly = true;
            visitDebugStats(wpn, off, def, util, mov, tmpl, hp);
        }

        // ── 1. Load base values ─────────────────────────────────

        PlayerBlueprint pb = blueprints.getPlayer();
        WeaponBlueprint wb = blueprints.getWeapon();

        // ── 2. Clear accumulators ───────────────────────────────

        statDeltas.clear();
        traitDeltas.clear();
        statOverrides.clear();
        scalingEffects.clear();

        // ── 3. Accumulate all perk effects ──────────────────────

        PerkInventoryComponent inv = Mappers.perks.get(player);
        boolean hasSpreadModifier = false;
        for (int i = 0; i < inv.acquisitionOrder.size; i++) {
            String perkId = inv.acquisitionOrder.get(i);
            int currentLevel = inv.getLevel(perkId);
            if (currentLevel <= 0) continue;

            PerkDefinition perkDef = perkRegistry.get(perkId);

            int cappedLevel = Math.min(currentLevel, perkDef.maxLevel);
            for (int lvl = 1; lvl <= cappedLevel; lvl++) {
                PerkLevel levelData = perkDef.getLevel(lvl);
                if (levelData == null) continue;

                for (PerkEffect effect : levelData.statEffects) {
                    if (effect.type == PerkEffectType.STAT_MODIFIER) {
                        statDeltas.put(effect.target, statDeltas.get(effect.target, 0f) + effect.value);
                        if ("spreadAngle".equals(effect.target)) {
                            hasSpreadModifier = true;
                        }
                    } else if (effect.type == PerkEffectType.TRAIT_ADDITION) {
                        traitDeltas.put(effect.target, traitDeltas.get(effect.target, 0f) + effect.value);
                    }
                }
            }

            PerkLevel currentData = perkDef.getLevel(cappedLevel);
            if (currentData != null) {
                for (PerkEffect effect : currentData.statOverrides) {
                    if (statOverrides.containsKey(effect.target) && Gdx.app != null) {
                        Gdx.app.log(TAG,
                            "Override conflict on '" + effect.target + "': '" + perkId + "' overrides previous value");
                    }
                    statOverrides.put(effect.target, effect.value);
                }
                if (currentData.scalingEffects != null && currentData.scalingEffects.size > 0) {
                    scalingEffects.addAll(currentData.scalingEffects);
                }
            }
        }

        float permanentMaxHpDelta = d("maxHp");

        // ── 3b. Accumulate active runtime buffs ─────────────────

        if (runtimeStats != null) {
            for (int i = 0; i < runtimeStats.activeBuffs.size; i++) {
                Buff buff = runtimeStats.activeBuffs.get(i);
                if (StatKeys.TRAITS.contains(buff.stat)) {
                    traitDeltas.put(buff.stat, traitDeltas.get(buff.stat, 0f) + buff.value);
                } else if (StatKeys.STATS.contains(buff.stat)) {
                    statDeltas.put(buff.stat, statDeltas.get(buff.stat, 0f) + buff.value);
                    if ("spreadAngle".equals(buff.stat)) {
                        hasSpreadModifier = true;
                    }
                } else {
                    if (Gdx.app != null) Gdx.app.error(TAG, "Unknown runtime buff stat: " + buff.stat);
                }
            }
        }

        // ── 4. Write weapon stats ───────────────────────────────

        wpn.minDamage = Math.max(0f, wb.minDamage + d("minDamage"));
        wpn.maxDamage = Math.max(wpn.minDamage, wb.maxDamage + d("maxDamage"));
        float fireRateDenom = Math.max(0.01f, 1f + d("fireRateBonus"));
        wpn.fireCooldown = MathUtils.clamp(
            wb.fireCooldown * (1f + d("fireCooldownPenalty")) / fireRateDenom,
            config.minFireCooldown, config.maxFireCooldown);
        wpn.projectileCount = Math.max(1, wb.projectileCount + (int) d("projectileCount"));
        wpn.spreadAngle = Math.max(0f, wb.spreadAngle + d("spreadAngle"));
        wpn.inaccuracy = Math.max(0f, wb.inaccuracy + d("inaccuracy"));
        wpn.projectileSpeed = Math.max(0f, wb.projectileSpeed + d("projectileSpeed"));
        wpn.range = Math.max(50f, wb.range + d("range"));

        wpn.maxAmmo = 0;
        wpn.shellReloadStartDelay = 0f;
        wpn.shellReloadInterval = 0f;
        wpn.chargeEnabled = false;
        wpn.chargeDuration = 0f;
        wpn.fullChargeDamageMultiplier = 1f;
        wpn.chargeMoveSpeedMultiplier = 1f;
        wpn.heatEnabled = false;
        wpn.heatPerShot = 0f;
        wpn.redlineThreshold = config.gatlingRedlineThreshold;
        wpn.redlineFireRateBonus = 0f;

        if (inv != null) {
            int shotgunLvl = inv.getLevel("wall_of_lead");
            if (shotgunLvl > 0) {
                wpn.maxAmmo = 6;
                float reloadScale = Math.max(0.5f, 1f + 0.5f * d("fireRateBonus"));
                wpn.shellReloadStartDelay = 0.35f / reloadScale;
                float baseReload = shotgunLvl == 1 ? 0.30f : (shotgunLvl == 2 ? 0.26f : 0.22f);
                wpn.shellReloadInterval = baseReload / reloadScale;
            }
            int railLvl = inv.getLevel("railgun_tech");
            if (railLvl > 0) {
                wpn.chargeEnabled = true;
                wpn.chargeDuration = MathUtils.clamp(0.35f / fireRateDenom, 0.18f, 0.85f);
                wpn.fullChargeDamageMultiplier = railLvl == 1 ? 1.75f : (railLvl == 2 ? 2.00f : 2.30f);
                wpn.chargeMoveSpeedMultiplier = 0.80f;
            }
            int gatlingLvl = inv.getLevel("gatling_core");
            if (gatlingLvl > 0) {
                wpn.heatEnabled = true;
                wpn.heatPerShot = gatlingLvl == 1 ? config.gatlingHeatPerShotLv1
                    : (gatlingLvl == 2 ? config.gatlingHeatPerShotLv2 : config.gatlingHeatPerShotLv3);
                wpn.redlineThreshold = config.gatlingRedlineThreshold;
                wpn.redlineFireRateBonus = gatlingLvl == 1 ? config.gatlingRedlineFireRateBonusLv1
                    : (gatlingLvl == 2 ? config.gatlingRedlineFireRateBonusLv2 : config.gatlingRedlineFireRateBonusLv3);
            }
        }

        // ── 5. Write offensive stats ────────────────────────────

        off.critChance = MathUtils.clamp(pb.critChance + d("critChance"), config.critChanceFloor,
            config.critChanceCeiling);
        off.critMultiplier = Math.max(1f, pb.critMultiplier + d("critMultiplier"));
        off.damageMultiplier = Math.max(0f, pb.damageMultiplier + d("damageMultiplier"));

        // ── 6. Write defensive stats ────────────────────────────

        def.armor = Math.max(0f, (pb.armor + d("armor")) * (1f + d("armorMultiplier")));
        def.dodgeChance = MathUtils.clamp(pb.dodgeChance + d("dodgeChance"), 0f, 1f);

        // ── 7. Write utility stats ──────────────────────────────

        util.pickupRadius = pb.pickupRadius * (1.0f + d("pickupRadius"));
        util.xpMultiplier = pb.xpMultiplier * (1.0f + d("xpMultiplier"));
        util.luck = pb.luck + d("luck");
        util.extraPerkChoices = (int) t("EXTRA_PERK_CHOICE");

        // ── 8. Write movement & player size ─────────────────────

        mov.maxSpeed = Math.max(0f, pb.moveSpeed * (1.0f + d("moveSpeedMultiplier")));
        float playerSizeScale = Math.max(0.5f, 1.0f + d("playerSizeMultiplier"));
        var playerTransform = Mappers.transform.get(player);
        var playerHitbox = Mappers.hitbox.get(player);
        if (playerTransform != null) {
            playerTransform.size = pb.size * playerSizeScale;
        }
        if (playerHitbox != null) {
            playerHitbox.radius = (pb.size * playerSizeScale) * 0.5f;
        }

        // ── 9. Write projectile template ────────────────────────

        tmpl.pierceCount = (int) t("PIERCE");
        tmpl.pierceDamageRetention = Math.min(1f, config.pierceDamageRetention + d("pierceDamageRetention"));
        tmpl.ricochetChance = t("RICOCHET_CHANCE");
        tmpl.ricochetCount = (int) t("RICOCHET_COUNT");
        tmpl.ricochetDamageRetention = config.ricochetBaseRetention + d("ricochetDamageRetention");
        tmpl.explosionChance = t("EXPLOSION_CHANCE");
        tmpl.explosionRadius = config.explosionRadius * (1f + d("explosionRadiusMultiplier"));
        tmpl.explosionDamageRatio = config.explosionDamageRatio + d("explosionDamageRatio");
        tmpl.knockbackForce = d("knockbackForce");
        tmpl.homingLevel = (int) t("HOMING");
        tmpl.homingRange = Math.max(0f, d("homingRange"));
        tmpl.armingDistance = 0f;
        tmpl.unarmedDamageMultiplier = 1f;
        tmpl.homingConeHalfAngleDeg = 55f;
        if (inv != null && inv.getLevel("seeker_barrage") > 0) {
            tmpl.armingDistance = 80f;
            tmpl.unarmedDamageMultiplier = 0.60f;
            tmpl.homingConeHalfAngleDeg = 180f;
        }
        tmpl.projectileSizeMultiplier = Math.max(0.5f, 1f + d("projectileSizeMultiplier"));

        int railgunVisual = (int) t("RAILGUN_VISUAL");
        int siegeCannonVisual = (int) t("SIEGE_CANNON_VISUAL");

        if (railgunVisual > 0 || (inv != null && inv.getLevel("railgun_tech") > 0)) {
            tmpl.weaponVisual = WeaponVisualType.RAILGUN;
        } else if (siegeCannonVisual > 0) {
            tmpl.weaponVisual = WeaponVisualType.SIEGE;
        } else if (inv != null && inv.getLevel("gatling_core") > 0) {
            tmpl.weaponVisual = WeaponVisualType.MINIGUN;
        } else if (inv != null && inv.getLevel("wall_of_lead") > 0) {
            tmpl.weaponVisual = WeaponVisualType.SHOTGUN;
        } else {
            tmpl.weaponVisual = WeaponVisualType.BASIC;
        }

        switch (tmpl.weaponVisual) {
            case RAILGUN -> {
                tmpl.projectileVisual = VisualId.BULLET_RAILGUN;
                tmpl.projectileVisualTier = Math.max(1, railgunVisual);
            }
            case SIEGE -> {
                tmpl.projectileVisual = VisualId.BULLET_CANNON;
                tmpl.projectileVisualTier = Math.max(1, siegeCannonVisual);
            }
            case MINIGUN -> {
                tmpl.projectileVisual = VisualId.BULLET_MINIGUN;
                tmpl.projectileVisualTier = 0;
            }
            case SHOTGUN -> {
                tmpl.projectileVisual = VisualId.BULLET_SHOTGUN;
                tmpl.projectileVisualTier = 0;
            }
            default -> {
                tmpl.projectileVisual = VisualId.BULLET_BASIC;
                tmpl.projectileVisualTier = 0;
            }
        }

        // ── 10. Handle maxHp (permanent gains heal, losses clamp) ─

        float prevPermanentMax = hp.permanentMaxHp;
        float newPermanentMax = Math.max(1f, pb.maxHp + permanentMaxHpDelta);
        float finalMax = Math.max(1f, pb.maxHp + d("maxHp"));
        hp.permanentMaxHp = newPermanentMax;
        hp.maxHp = finalMax;
        if (newPermanentMax > prevPermanentMax) {
            float prevHp = hp.currentHp;
            float gain = newPermanentMax - prevPermanentMax;
            hp.currentHp += gain;
            hp.currentHp = Math.min(hp.currentHp, hp.maxHp);
            RunStatsComponent stats = context.getRunStats();
            if (stats != null) {
                stats.hpHealedMaxHpGain += Math.max(0f, hp.currentHp - prevHp);
            }
        } else {
            hp.currentHp = Math.min(hp.currentHp, hp.maxHp);
        }

        // ── 11. Write health regen ──────────────────────────────

        hp.hpRegen = pb.hpRegen + d("hpRegen");
        hp.hpRegenMultiplier = Math.max(0f, pb.hpRegenMultiplier + d("hpRegenMultiplier"));

        // ── 11b. Apply SCALING_STAT rules (after maxHp is finalized) ──

        if (scalingEffects.size > 0) {
            LevelDataComponent levelData = Mappers.level.get(player);
            for (int i = 0; i < scalingEffects.size; i++) {
                ScalingStatEffect rule = scalingEffects.get(i);
                if (rule.sourceInterval() <= 0f) continue;

                float sourceVal;
                switch (rule.sourceStat()) {
                    case "maxHp" -> sourceVal = hp.maxHp;
                    case "playerLevel" -> sourceVal = levelData != null ? (float) levelData.currentLevel : 1f;
                    default -> {
                        if (Gdx.app != null) {
                            Gdx.app.error(TAG, "Unknown SCALING_STAT sourceStat: " + rule.sourceStat());
                        }
                        continue;
                    }
                }

                float bonus = (float) Math.floor(sourceVal / rule.sourceInterval()) * rule.valuePerInterval();
                switch (rule.target()) {
                    case "damageMultiplier" -> off.damageMultiplier = Math.max(0f, off.damageMultiplier + bonus);
                    default -> {
                        if (Gdx.app != null) {
                            Gdx.app.error(TAG, "Unsupported SCALING_STAT target: " + rule.target());
                        }
                    }
                }
            }
        }

        // ── 12. Apply STAT_OVERRIDE last (wins over perks + buffs) ─

        applyStatOverrides(wpn);

        SiegeProtocolComponent siege = Mappers.siegeProtocol.get(player);
        if (siege != null && siege.deployed) {
            wpn.projectileCount = 1;
        }

        // Apply fallback spread for multi-projectile weapons only when no spread was defined or modified
        float rawSpread = wb.spreadAngle + d("spreadAngle");
        if (wpn.projectileCount > 1) {
            if (rawSpread <= 0f && wb.spreadAngle <= 0f && !hasSpreadModifier) {
                wpn.spreadAngle = Math.min(MAX_FALLBACK_SPREAD, (wpn.projectileCount - 1) * MIN_SPREAD_PER_EXTRA_PROJ);
            } else {
                wpn.spreadAngle = Math.max(MIN_MULTI_PROJ_SPREAD, rawSpread);
            }
        } else {
            wpn.spreadAngle = Math.max(0f, rawSpread);
        }

        // FOR DEBUG
        if (logging) {
            debugIdx = 0;
            debugSnapshotOnly = false;
            visitDebugStats(wpn, off, def, util, mov, tmpl, hp);
        }
    }

    private void applyStatOverrides(WeaponComponent wpn) {
        for (ObjectMap.Entry<String, Float> entry : statOverrides) {
            switch (entry.key) {
                case "projectileCount" -> wpn.projectileCount = Math.max(1, (int) (float) entry.value);
                default -> {
                    if (Gdx.app != null) Gdx.app.log(TAG, "Unsupported STAT_OVERRIDE target: " + entry.key);
                }
            }
        }
    }

    // ── Delta helpers ───────────────────────────────────

    private void logDelta(String name, float oldVal, float newVal) {
        if (Float.compare(oldVal, newVal) == 0) return;
        deltaSb.setLength(0);
        appendFloat(oldVal, 2);
        deltaSb.append(" → ");
        appendFloat(newVal, 2);
        DebugDisplay.logTimed(name, deltaSb.toString(), DELTA_DISPLAY_SECONDS);
    }

    private void logDelta(String name, int oldVal, int newVal) {
        if (oldVal == newVal) return;
        deltaSb.setLength(0);
        deltaSb.append(oldVal).append(" → ").append(newVal);
        DebugDisplay.logTimed(name, deltaSb.toString(), DELTA_DISPLAY_SECONDS);
    }

    private void appendFloat(float value, int decimals) {
        if (value < 0) {
            deltaSb.append('-');
            value = -value;
        }
        int whole = (int) value;
        deltaSb.append(whole).append('.');
        float frac = value - whole;
        for (int i = 0; i < decimals; i++) {
            frac *= 10;
            deltaSb.append((int) frac % 10);
        }
    }

    private float d(String key) {return statDeltas.get(key, 0f);}

    private float t(String key) {return traitDeltas.get(key, 0f);}

    // FOR DEBUG

    private void track(String label, float val) {
        if (debugSnapshotOnly) snapshot.add(val);
        else logDelta(label, snapshot.get(debugIdx++), val);
    }

    private void trackInt(String label, int val) {
        if (debugSnapshotOnly) snapshot.add(val);
        else logDelta(label, (int) snapshot.get(debugIdx++), val);
    }

    private void visitDebugStats(WeaponComponent wpn, OffensiveStatsComponent off, DefenseStatsComponent def,
                                 UtilityStatsComponent util, MovementComponent mov, ProjectileTemplateComponent tmpl,
                                 HealthComponent hp) {
        track("minDamage", wpn.minDamage);
        track("maxDamage", wpn.maxDamage);
        track("fireCooldown", wpn.fireCooldown);
        trackInt("projCount", wpn.projectileCount);
        track("spreadAngle", wpn.spreadAngle);
        track("inaccuracy", wpn.inaccuracy);
        track("projSpeed", wpn.projectileSpeed);
        track("range", wpn.range);
        track("critChance", off.critChance);
        track("critMult", off.critMultiplier);
        track("dmgMult", off.damageMultiplier);
        track("armor", def.armor);
        track("dodgeChance", def.dodgeChance);
        track("pickupRadius", util.pickupRadius);
        track("xpMult", util.xpMultiplier);
        track("luck", util.luck);
        trackInt("extraChoices", util.extraPerkChoices);
        track("moveSpeed", mov.maxSpeed);
        trackInt("pierce", tmpl.pierceCount);
        track("pierceRetention", tmpl.pierceDamageRetention);
        track("ricoChance", tmpl.ricochetChance);
        trackInt("ricoCount", tmpl.ricochetCount);
        track("ricoRetention", tmpl.ricochetDamageRetention);
        track("explosionChance", tmpl.explosionChance);
        track("explosionRadius", tmpl.explosionRadius);
        track("explosionDmgRatio", tmpl.explosionDamageRatio);
        trackInt("homingLevel", tmpl.homingLevel);
        track("homingRange", tmpl.homingRange);
        track("maxHp", hp.maxHp);
        track("hpRegen", hp.hpRegen * hp.hpRegenMultiplier);
    }
}
