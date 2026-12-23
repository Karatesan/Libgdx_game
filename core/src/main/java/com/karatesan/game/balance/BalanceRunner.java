package com.karatesan.game.balance;

import com.badlogic.ashley.core.Entity;
import com.badlogic.ashley.core.Family;
import com.badlogic.ashley.core.PooledEngine;
import com.badlogic.ashley.utils.ImmutableArray;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.MathUtils;
import com.karatesan.game.config.GameConfig;
import com.karatesan.game.config.GameContext;
import com.karatesan.game.data.perk.PerkDefinition;
import com.karatesan.game.data.perk.PerkDirector;
import com.karatesan.game.data.perk.PerkOffer;
import com.karatesan.game.data.perk.PerkPicker;
import com.karatesan.game.data.perk.PerkPickers;
import com.karatesan.game.data.registry.BlueprintRegistry;
import com.karatesan.game.data.registry.PerkRegistry;
import com.karatesan.game.ecs.Mappers;
import com.karatesan.game.ecs.components.combat.projectile.BulletComponent;
import com.karatesan.game.ecs.components.combat.projectile.ExplosionComponent;
import com.karatesan.game.ecs.components.core.RunStatsComponent;
import com.karatesan.game.ecs.components.core.SessionComponent;
import com.karatesan.game.ecs.components.economy.LevelDataComponent;
import com.karatesan.game.ecs.components.economy.XpComponent;
import com.karatesan.game.ecs.components.event.StatsRecalculationFlag;
import com.karatesan.game.ecs.components.perks.PerkInventoryComponent;
import com.karatesan.game.ecs.components.stats.OffensiveStatsComponent;
import com.karatesan.game.ecs.components.tag.EnemyComponent;
import com.karatesan.game.ecs.components.tag.PendingRemovalComponent;
import com.karatesan.game.ecs.components.weapon.WeaponComponent;
import com.karatesan.game.ecs.factory.EntityFactory;
import com.karatesan.game.ecs.spatial.EnemySpatialGrid;
import com.karatesan.game.ecs.systems.combat.AnomalyZoneSystem;
import com.karatesan.game.ecs.systems.combat.BoilerDetonationSystem;
import com.karatesan.game.ecs.systems.combat.BulletRangeSystem;
import com.karatesan.game.ecs.systems.combat.CheatDeathSystem;
import com.karatesan.game.ecs.systems.combat.CollisionSystem;
import com.karatesan.game.ecs.systems.combat.CombatEventFinalizationSystem;
import com.karatesan.game.ecs.systems.combat.CombatResolutionSystem;
import com.karatesan.game.ecs.systems.combat.InvincibilitySystem;
import com.karatesan.game.ecs.systems.combat.OnDeathSystem;
import com.karatesan.game.ecs.systems.combat.OnKillSystem;
import com.karatesan.game.ecs.systems.combat.ProjectileAfterHitSystem;
import com.karatesan.game.ecs.systems.combat.ProjectileImpactSystem;
import com.karatesan.game.ecs.systems.combat.TrailZoneSystem;
import com.karatesan.game.ecs.systems.combat.WeaponSystem;
import com.karatesan.game.ecs.systems.core.CleanupSystem;
import com.karatesan.game.ecs.systems.core.GameStateSystem;
import com.karatesan.game.ecs.systems.core.LifeTimeSystem;
import com.karatesan.game.ecs.systems.core.RunStatsSystem;
import com.karatesan.game.ecs.systems.core.SessionTimerSystem;
import com.karatesan.game.ecs.systems.economy.BotPerkSelectionSystem;
import com.karatesan.game.ecs.systems.economy.LevelUpSystem;
import com.karatesan.game.ecs.systems.economy.MagnetSystem;
import com.karatesan.game.ecs.systems.economy.PerkApplicationSystem;
import com.karatesan.game.ecs.systems.economy.PickupSystem;
import com.karatesan.game.ecs.systems.economy.StatRecalculationSystem;
import com.karatesan.game.ecs.systems.economy.XpConsolidationSystem;
import com.karatesan.game.ecs.systems.economy.XpProcessingSystem;
import com.karatesan.game.ecs.systems.movement.BotInputSystem;
import com.karatesan.game.ecs.systems.movement.EnemySeparationSystem;
import com.karatesan.game.ecs.systems.movement.EnemySystem;
import com.karatesan.game.ecs.systems.movement.HomingSystem;
import com.karatesan.game.ecs.systems.movement.MovementSystem;
import com.karatesan.game.ecs.systems.perks.AssassinsMarkSystem;
import com.karatesan.game.ecs.systems.perks.DeathBlossomSystem;
import com.karatesan.game.ecs.systems.perks.HpRegenSystem;
import com.karatesan.game.ecs.systems.perks.LastStandPerkSystem;
import com.karatesan.game.ecs.systems.perks.OmegaProtocolSystem;
import com.karatesan.game.ecs.systems.perks.RampageSystem;
import com.karatesan.game.ecs.systems.perks.RetaliationSystem;
import com.karatesan.game.ecs.systems.perks.SiegeProtocolSystem;
import com.karatesan.game.ecs.systems.spawning.WaveSpawnerSystem;
import com.karatesan.game.ecs.utility.State;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Standalone headless balance simulator.
 * Runs fixed-timestep (dt = 1/60s) simulations as fast as CPU allows and exports results to CSV.
 */
public class BalanceRunner {

    private static final float DT = 1f / 60f;
    private static final long DEFAULT_SEED_START = 1000L;
    private static final String DEFAULT_LOG_DIR = "balance_logs";

    private static final String DEFAULT_MATRIX_SPEC = String.join(";",
        "RICOCHET_EXPLODE=bouncing_chaos,pinball_wizard,explosive_rounds",
        "EXPLOSION_CHAIN=explosive_rounds,chain_reaction,shrapnel_burst",
        "RAILGUN_CRIT=railgun_tech,lucky_strikes,assassins_mark",
        "RAILGUN_RICOCHET=railgun_tech,bouncing_chaos,pinball_wizard",
        "SHOTGUN_OVERCHARGE=wall_of_lead,overcharge,bullet_hose",
        "SHOTGUN_TRAIL=wall_of_lead,bullet_trail,bullet_hose",
        "SHOTGUN_CHOKE=wall_of_lead,choke_tube,heavy_ordnance",
        "TANK_BLOODTHIRST=juggernaut,iron_plates,bloodthirst,phase_shift",
        "TANK_SUITE=shrapnel_carapace,juggernaut,iron_plates,pain_engine,second_wind",
        "BLOODTHIRST_REGEN_ANTI=bloodthirst,second_wind",
        "SOUL_DEATH_PROCS=soul_harvest,death_blossom,rampage",
        "CHAOS_OMEGA=chaos_theory,omega_protocol",
        "GATLING_PROCS=gatling_core,static_overload,cryo_shatter,lucky_strikes",
        "GATLING_DICE=gatling_core,loaded_dice,extended_barrel", // tests flat min/max dmg interaction
        "SEEKER_HOMING_BOOM=seeker_barrage,homing_instinct,explosive_rounds",
        "SIEGE_FORTRESS=siege_protocol,juggernaut,iron_plates,pain_engine",
        "THORNS_TANK=juggernaut,thick_skin,iron_plates,pain_engine",
        "CRYO_CRIT=cryo_shatter,surgical_precision,assassins_mark,loaded_dice",
        "LUCK_CRIT=jackpot,loaded_dice,lucky_strikes,chaos_theory"
    );

    public enum RunMode {
        STRATEGIES,
        SOLO_PERK_SWEEP,
        SCENARIO_MATRIX,
        ARCHETYPE_CHASE
    }

    private record PerkGrant(String perkId, int level) {}

    private record ScenarioSpec(
        String name,
        PerkPickers.StrategyPreset strategy,
        List<PerkGrant> startingPerks,
        String compareBaseline,
        PerkDefinition chaseTarget
    ) {
        ScenarioSpec(String name, PerkPickers.StrategyPreset strategy, List<PerkGrant> startingPerks,
                     String compareBaseline) {
            this(name, strategy, startingPerks, compareBaseline, null);
        }
    }

    private static final class ArchetypeChaseResult {
        boolean prereqMet;
        int prereqMetLevel = -1;
        float prereqMetTime = -1f;
        boolean achieved;
        int achievedLevel = -1;
        float achievedTime = -1f;
        int offersSeen;
        int offersWithPrereq;
        int offersWithTarget;
    }

    private record CliOptions(
        RunMode mode,
        int runs,
        String outCsv,
        float maxSeconds,
        long seedStart,
        List<String> strategies,
        Set<String> perkFilter,
        Set<Integer> levelFilter,
        String customScenariosSpec
    ) {}

    public static void main(String[] args) throws IOException {
        CliOptions opts = parseArgs(args);
        if (opts == null) {
            return;
        }

        FileHandle dataDir = resolveDataDir();
        GameConfig config = GameConfig.load(dataDir.child("config.json"));
        BlueprintRegistry blueprints = new BlueprintRegistry();
        blueprints.load(dataDir.child("blueprints"));
        PerkRegistry perkRegistry = new PerkRegistry(dataDir.child("perks2.json"));
        PerkDirector validationDirector = new PerkDirector(perkRegistry, blueprints, config);
        PerkDataValidator.validateAndReport(perkRegistry, validationDirector, blueprints, config);

        List<ScenarioSpec> scenarios = switch (opts.mode()) {
            case STRATEGIES -> buildStrategyScenarios(opts.strategies());
            case SOLO_PERK_SWEEP -> buildSoloPerkSweepScenarios(
                perkRegistry, validationDirector, opts.perkFilter(), opts.levelFilter());
            case SCENARIO_MATRIX -> parseMatrixScenarios(
                opts.customScenariosSpec() != null && !opts.customScenariosSpec().isBlank()
                    ? opts.customScenariosSpec()
                    : DEFAULT_MATRIX_SPEC,
                perkRegistry);
            case ARCHETYPE_CHASE -> buildArchetypeChaseScenarios(
                perkRegistry, validationDirector, opts.perkFilter(), config.maxPerkSlots);
        };

        int runsPerScenario = opts.runs();
        int totalRuns = runsPerScenario * scenarios.size();
        List<RunMetrics> results = new ArrayList<>(totalRuns);

        long startMs = System.currentTimeMillis();
        System.out.printf(Locale.US,
            "Starting balance simulation: mode=%s | %d scenarios x %d runs = %d total (limit %.0fs, seedStart=%d)%n",
            opts.mode(), scenarios.size(), runsPerScenario, totalRuns, opts.maxSeconds(), opts.seedStart());

        Map<String, Float> avgTimeByScenario = new HashMap<>();
        List<String> chaseSummaryLines = new ArrayList<>();
        for (ScenarioSpec scenario : scenarios) {
            long scenStartMs = System.currentTimeMillis();
            float[] times = new float[runsPerScenario];
            float sumTime = 0f;
            int sumKills = 0;
            int sumLevel = 0;
            int sumSurvivedLimit = 0;
            float sumAcc = 0f;
            float sumCrit = 0f;
            float sumCapSec = 0f;
            int maxEntitiesSeen = 0;

            int prereqMetCount = 0;
            int achievedCount = 0;
            int sumPrereqLvl = 0;
            float sumPrereqTime = 0f;
            int sumAchievedLvl = 0;
            float sumAchievedTime = 0f;
            int sumOffersSeen = 0;
            int sumOffersWithPrereq = 0;
            int sumOffersWithTarget = 0;

            for (int i = 0; i < runsPerScenario; i++) {
                long seed = opts.seedStart() + i;
                ArchetypeChaseResult chaseResult = scenario.chaseTarget() != null ? new ArchetypeChaseResult() : null;
                RunMetrics metrics = runSingleSimulation(
                    opts.mode(), scenario, i, seed, opts.maxSeconds(), config, blueprints, perkRegistry, chaseResult);
                results.add(metrics);
                times[i] = metrics.survivalTime;
                sumTime += metrics.survivalTime;
                sumKills += metrics.killCount;
                sumLevel += metrics.finalLevel;
                if (metrics.survivedLimit) sumSurvivedLimit++;
                sumAcc += metrics.stats.accuracy();
                sumCrit += metrics.stats.critRate();
                sumCapSec += metrics.secondsAtEnemyCap;
                if (metrics.maxTotalEntities > maxEntitiesSeen) {
                    maxEntitiesSeen = metrics.maxTotalEntities;
                }
                if (chaseResult != null) {
                    sumOffersSeen += chaseResult.offersSeen;
                    sumOffersWithPrereq += chaseResult.offersWithPrereq;
                    sumOffersWithTarget += chaseResult.offersWithTarget;
                    if (chaseResult.prereqMet) {
                        prereqMetCount++;
                        sumPrereqLvl += chaseResult.prereqMetLevel;
                        sumPrereqTime += chaseResult.prereqMetTime;
                    }
                    if (chaseResult.achieved) {
                        achievedCount++;
                        sumAchievedLvl += chaseResult.achievedLevel;
                        sumAchievedTime += chaseResult.achievedTime;
                    }
                }
            }

            Arrays.sort(times);
            float avgTime = sumTime / runsPerScenario;
            float medianTime = times[runsPerScenario / 2];
            float p90Time = times[Math.min(runsPerScenario - 1, (int) (runsPerScenario * 0.9f))];
            avgTimeByScenario.put(scenario.name(), avgTime);

            String deltaStr = "";
            if (scenario.compareBaseline() != null && !scenario.compareBaseline().equals(scenario.name())) {
                Float baseTime = avgTimeByScenario.get(scenario.compareBaseline());
                String baseLabel = scenario.compareBaseline();
                if (baseTime == null && !"BASELINE".equals(baseLabel)) {
                    baseTime = avgTimeByScenario.get("BASELINE");
                    baseLabel = "BASELINE";
                }
                if (baseTime != null) {
                    float dt = avgTime - baseTime;
                    float pct = baseTime > 0f ? (dt / baseTime) * 100f : 0f;
                    deltaStr = "BASELINE".equals(baseLabel)
                        ? String.format(Locale.US, " | dt=%+5.1fs (%+5.1f%%)", dt, pct)
                        : String.format(Locale.US, " | dt=%+5.1fs (%+5.1f%% vs %s)", dt, pct, baseLabel);
                }
            }

            long scenElapsedMs = System.currentTimeMillis() - scenStartMs;
            System.out.printf(Locale.US,
                "  %-32s | avg=%5.1fs med=%5.1fs p90=%5.1fs surv=%4.1f%% | lvl=%4.1f | kills=%6.1f | acc=%4.1f%% crit=%4.1f%% | cap=%4.1fs maxEnt=%4d%s | wall=%.2fs%n",
                scenario.name(), avgTime, medianTime, p90Time,
                100f * sumSurvivedLimit / runsPerScenario,
                (float) sumLevel / runsPerScenario, (float) sumKills / runsPerScenario,
                100f * sumAcc / runsPerScenario, 100f * sumCrit / runsPerScenario,
                sumCapSec / runsPerScenario, maxEntitiesSeen, deltaStr, scenElapsedMs / 1000.0);

            if (scenario.chaseTarget() != null) {
                String avgPrereqLvl = prereqMetCount > 0
                    ? String.format(Locale.US, "L%.1f@%.0fs", (float) sumPrereqLvl / prereqMetCount, sumPrereqTime / prereqMetCount)
                    : "-";
                String avgAchLvl = achievedCount > 0
                    ? String.format(Locale.US, "L%.1f@%.0fs", (float) sumAchievedLvl / achievedCount, sumAchievedTime / achievedCount)
                    : "-";
                String achGivenPrereq = prereqMetCount > 0
                    ? String.format(Locale.US, "%5.1f%%", 100f * achievedCount / prereqMetCount)
                    : "   -  ";
                chaseSummaryLines.add(String.format(Locale.US,
                    "  %-22s | achieved=%3d/%3d (%5.1f%%) | prereq=%3d/%3d (%5.1f%%) | ach|prereq=%s | avgPrereq=%-11s | avgAch=%-11s | avgLvl=%4.1f | offers=%4.1f (pre=%4.1f, tgt=%3.2f)",
                    scenario.chaseTarget().id,
                    achievedCount, runsPerScenario, 100f * achievedCount / runsPerScenario,
                    prereqMetCount, runsPerScenario, 100f * prereqMetCount / runsPerScenario,
                    achGivenPrereq, avgPrereqLvl, avgAchLvl,
                    (float) sumLevel / runsPerScenario,
                    (float) sumOffersSeen / runsPerScenario,
                    (float) sumOffersWithPrereq / runsPerScenario,
                    (float) sumOffersWithTarget / runsPerScenario));
            }
        }

        if (!chaseSummaryLines.isEmpty()) {
            System.out.println("\n=== ARCHETYPE CHASE SUMMARY ===");
            for (String line : chaseSummaryLines) {
                System.out.println(line);
            }
            System.out.println();
        }

        File outputFile = resolveOutputFile(opts.outCsv());
        writeCsv(results, outputFile);

        long totalElapsedMs = System.currentTimeMillis() - startMs;
        System.out.printf(Locale.US, "Done in %.2fs. Report written to %s (%d rows)%n",
            totalElapsedMs / 1000.0, outputFile.getAbsolutePath(), results.size());
    }

    private static CliOptions parseArgs(String[] args) {
        boolean hasFlags = false;
        for (String arg : args) {
            if (arg.startsWith("-")) {
                hasFlags = true;
                break;
            }
        }

        if (!hasFlags) {
            int runs = args.length > 0 ? Integer.parseInt(args[0]) : 250;
            String outCsv = args.length > 1 ? args[1] : "balance_report.csv";
            float maxSeconds = args.length > 2 ? Float.parseFloat(args[2]) : 900f;
            validatePositive(runs, maxSeconds);
            return new CliOptions(RunMode.STRATEGIES, runs, outCsv, maxSeconds, DEFAULT_SEED_START,
                List.of(), Set.of(), Set.of(), null);
        }

        RunMode mode = RunMode.STRATEGIES;
        Integer runs = null;
        String outCsv = null;
        Float maxSeconds = null;
        long seedStart = DEFAULT_SEED_START;
        List<String> strategies = new ArrayList<>();
        Set<String> perkFilter = new LinkedHashSet<>();
        Set<Integer> levelFilter = new LinkedHashSet<>();
        String customScenarios = null;

        for (int i = 0; i < args.length; i++) {
            String flag = args[i];
            switch (flag) {
                case "--help", "-h" -> {
                    printUsage();
                    return null;
                }
                case "--mode" -> mode = RunMode.valueOf(nextArg(args, ++i, flag).trim().toUpperCase(Locale.ROOT));
                case "--runs" -> runs = Integer.parseInt(nextArg(args, ++i, flag).trim());
                case "--out" -> outCsv = nextArg(args, ++i, flag).trim();
                case "--max-seconds" -> maxSeconds = Float.parseFloat(nextArg(args, ++i, flag).trim());
                case "--seed-start" -> seedStart = Long.parseLong(nextArg(args, ++i, flag).trim());
                case "--strategies" -> {
                    String raw = nextArg(args, ++i, flag);
                    strategies.addAll(splitList(raw, raw.contains(";") ? ";" : ","));
                }
                case "--perks" -> perkFilter.addAll(splitList(nextArg(args, ++i, flag), ","));
                case "--levels" -> {
                    for (String tok : splitList(nextArg(args, ++i, flag), ",")) {
                        int lvl = Integer.parseInt(tok);
                        if (lvl < 1) {
                            throw new IllegalArgumentException("--levels values must be >= 1, got: " + lvl);
                        }
                        levelFilter.add(lvl);
                    }
                }
                case "--scenarios" -> customScenarios = nextArg(args, ++i, flag).trim();
                default -> throw new IllegalArgumentException("Unknown flag: " + flag + " (use --help for usage)");
            }
        }

        int effectiveRuns = runs != null ? runs : switch (mode) {
            case STRATEGIES -> 250;
            case SOLO_PERK_SWEEP -> 50;
            case SCENARIO_MATRIX, ARCHETYPE_CHASE -> 100;
        };
        String effectiveOut = outCsv != null ? outCsv : switch (mode) {
            case STRATEGIES -> "balance_report.csv";
            case SOLO_PERK_SWEEP -> "solo_perk_sweep.csv";
            case SCENARIO_MATRIX -> "scenario_matrix.csv";
            case ARCHETYPE_CHASE -> "archetype_chase.csv";
        };
        float effectiveMaxSeconds = maxSeconds != null ? maxSeconds : switch (mode) {
            case SOLO_PERK_SWEEP -> 300f;
            case STRATEGIES, SCENARIO_MATRIX, ARCHETYPE_CHASE -> 900f;
        };
        validatePositive(effectiveRuns, effectiveMaxSeconds);

        return new CliOptions(mode, effectiveRuns, effectiveOut, effectiveMaxSeconds, seedStart,
            strategies, perkFilter, levelFilter, customScenarios);
    }

    private static void validatePositive(int runs, float maxSeconds) {
        if (runs < 1) {
            throw new IllegalArgumentException("runs must be >= 1, got: " + runs);
        }
        if (maxSeconds <= 0f) {
            throw new IllegalArgumentException("maxSeconds must be > 0, got: " + maxSeconds);
        }
    }

    private static List<String> splitList(String raw, String sepRegex) {
        List<String> out = new ArrayList<>();
        for (String token : raw.split(sepRegex)) {
            String clean = token.trim();
            if (!clean.isEmpty()) {
                out.add(clean);
            }
        }
        return out;
    }

    private static String nextArg(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException("Missing value for " + flag);
        }
        return args[index];
    }

    private static void printUsage() {
        System.out.println("Usage:");
        System.out.println("  BalanceRunner [runsPerStrategy=250] [outputCsv=balance_report.csv] [maxSeconds=900]");
        System.out.println("  BalanceRunner --mode <STRATEGIES|SOLO_PERK_SWEEP|SCENARIO_MATRIX|ARCHETYPE_CHASE> [options]");
        System.out.println("Options:");
        System.out.println("  --mode <MODE>           STRATEGIES (default), SOLO_PERK_SWEEP, SCENARIO_MATRIX, ARCHETYPE_CHASE");
        System.out.println("  --runs <N>              Runs per scenario (defaults: 250 / 50 / 100 / 100)");
        System.out.println("  --out <path>            Output CSV path (saved under balance_logs/ if relative; auto-incremented if exists)");
        System.out.println("  --max-seconds <sec>     Simulation time limit (defaults: 900 / 300 / 900 / 900)");
        System.out.println("  --seed-start <seed>     First RNG seed (default: 1000)");
        System.out.println("  --strategies <list>     Comma/semicolon list for STRATEGIES (use ';' or '+' with TARGETED:a+b)");
        System.out.println("  --perks <list>          Comma-separated perk IDs to include in SOLO_PERK_SWEEP or ARCHETYPE_CHASE");
        System.out.println("  --levels <list>         Comma-separated levels (e.g. 1,3) for SOLO_PERK_SWEEP");
        System.out.println("  --scenarios <spec>      Semicolon-separated NAME=id:lvl,id2:lvl for SCENARIO_MATRIX");
    }

    private static List<ScenarioSpec> buildStrategyScenarios(List<String> requested) {
        List<String> specs = requested.isEmpty()
            ? List.of("NO_PERKS", "SKIP_ALL", "RANDOM", "GREEDY_DPS", "CRIT",
                "BEHAVIOR_ON_HIT", "TANK_SUSTAIN", "ECONOMY", "TARGETED")
            : requested;
        List<ScenarioSpec> out = new ArrayList<>(specs.size());
        for (String spec : specs) {
            PerkPickers.StrategyPreset preset = PerkPickers.resolve(spec);
            out.add(new ScenarioSpec(preset.name(), preset, List.of(), null));
        }
        return out;
    }

    private static List<ScenarioSpec> buildSoloPerkSweepScenarios(PerkRegistry registry,
                                                                    PerkDirector director,
                                                                    Set<String> perkFilter,
                                                                    Set<Integer> levelFilter) {
        for (String perkId : perkFilter) {
            registry.get(perkId); // Fail fast on unknown perk IDs
        }

        PerkPickers.StrategyPreset noPerks = PerkPickers.resolve("NO_PERKS");
        List<ScenarioSpec> scenarios = new ArrayList<>();
        scenarios.add(new ScenarioSpec("BASELINE", noPerks, List.of(), null));

        var activePerks = director.getActivePerks();
        for (int i = 0; i < activePerks.size; i++) {
            PerkDefinition def = activePerks.get(i);
            if (!perkFilter.isEmpty() && !perkFilter.contains(def.id)) {
                continue;
            }
            String prereqId = def.requiresAny.size > 0 ? def.requiresAny.first() : null;
            String compareBase = prereqId != null ? prereqId + ":L1" : "BASELINE";
            for (int lvl = 1; lvl <= def.maxLevel; lvl++) {
                if (!levelFilter.isEmpty() && !levelFilter.contains(lvl)) {
                    continue;
                }
                List<PerkGrant> grants = new ArrayList<>(2);
                if (prereqId != null) {
                    grants.add(new PerkGrant(prereqId, 1));
                }
                grants.add(new PerkGrant(def.id, lvl));
                String name = prereqId != null
                    ? def.id + ":L" + lvl + "(+" + prereqId + ":1)"
                    : def.id + ":L" + lvl;
                scenarios.add(new ScenarioSpec(name, noPerks, grants, compareBase));
            }
        }
        return scenarios;
    }

    private static List<ScenarioSpec> parseMatrixScenarios(String spec, PerkRegistry registry) {
        PerkPickers.StrategyPreset noPerks = PerkPickers.resolve("NO_PERKS");
        List<ScenarioSpec> parsed = new ArrayList<>();
        boolean hasBaseline = false;

        for (String entry : splitList(spec, ";")) {
            int eq = entry.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException(
                    "Invalid scenario entry '" + entry + "'. Expected NAME=perkId:lvl,...");
            }
            String name = entry.substring(0, eq).trim();
            String rhs = entry.substring(eq + 1).trim();
            if ("BASELINE".equals(name)) {
                hasBaseline = true;
            }

            List<PerkGrant> grants = new ArrayList<>();
            List<PerkDefinition> defs = new ArrayList<>();
            for (String token : splitList(rhs, ",")) {
                String[] parts = token.split(":");
                String perkId = parts[0].trim();
                PerkDefinition def = registry.get(perkId);
                int lvl = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : def.maxLevel;
                if (lvl < 1 || lvl > def.maxLevel) {
                    throw new IllegalArgumentException(
                        "Invalid level " + lvl + " for perk '" + perkId + "' in scenario '" + name + "'");
                }
                grants.add(new PerkGrant(perkId, lvl));
                defs.add(def);
            }

            warnIncompatibleScenarioGrants(name, defs);
            parsed.add(new ScenarioSpec(name, noPerks, grants, "BASELINE"));
        }

        List<ScenarioSpec> scenarios = new ArrayList<>(parsed.size() + 1);
        if (!hasBaseline) {
            scenarios.add(new ScenarioSpec("BASELINE", noPerks, List.of(), null));
        }
        scenarios.addAll(parsed);
        return scenarios;
    }

    private static void warnIncompatibleScenarioGrants(String scenarioName, List<PerkDefinition> defs) {
        for (int i = 0; i < defs.size(); i++) {
            PerkDefinition a = defs.get(i);
            for (int j = i + 1; j < defs.size(); j++) {
                PerkDefinition b = defs.get(j);
                if (PerkDirector.areIncompatible(a, b)) {
                    System.out.printf(Locale.US,
                        "  [WARN] Scenario '%s' combines incompatible perks: %s <-> %s%n",
                        scenarioName, a.id, b.id);
                }
            }
        }
    }

    private static List<ScenarioSpec> buildArchetypeChaseScenarios(PerkRegistry registry,
                                                                   PerkDirector director,
                                                                   Set<String> perkFilter,
                                                                   int maxPerkSlots) {
        for (String perkId : perkFilter) {
            registry.get(perkId); // Fail fast on unknown perk IDs
        }

        List<ScenarioSpec> scenarios = new ArrayList<>();
        var activePerks = director.getActivePerks();
        for (int i = 0; i < activePerks.size; i++) {
            PerkDefinition def = activePerks.get(i);
            if (!def.tags.contains(PerkDirector.WEAPON_ARCHETYPE_TAG, false)) {
                continue;
            }
            if (!perkFilter.isEmpty() && !perkFilter.contains(def.id)) {
                continue;
            }
            PerkPicker picker = PerkPickers.chaseArchetype(def, maxPerkSlots, PerkPickers.GREEDY_DPS);
            PerkPickers.StrategyPreset preset = new PerkPickers.StrategyPreset("CHASE:" + def.id, picker, false);
            scenarios.add(new ScenarioSpec(preset.name(), preset, List.of(), null, def));
        }
        return scenarios;
    }

    private static RunMetrics runSingleSimulation(RunMode mode, ScenarioSpec scenario, int runIndex, long seed,
                                                  float maxSeconds, GameConfig config, BlueprintRegistry blueprints,
                                                  PerkRegistry perkRegistry, ArchetypeChaseResult chaseResult) {
        MathUtils.random.setSeed(seed);

        RunMetrics metrics = new RunMetrics();
        metrics.mode = mode.name();
        metrics.strategy = scenario.name();
        metrics.startingPerks = formatStartingPerks(scenario.startingPerks());
        metrics.runIndex = runIndex;
        metrics.seed = seed;

        PooledEngine engine = new PooledEngine(128, 2048, 128, 2048);
        GameContext context = new GameContext();
        context.registerListeners(engine);

        PerkPicker basePicker = scenario.strategy().picker();
        boolean suppressSkipHeal = scenario.strategy().suppressSkipHeal();
        PerkDefinition chaseTarget = scenario.chaseTarget();
        PerkPicker recordingPicker = (offers, player) -> {
            if (chaseResult != null && chaseTarget != null) {
                chaseResult.offersSeen++;
                boolean hasPrereq = false;
                boolean hasTarget = false;
                for (int i = 0; i < offers.size; i++) {
                    String offerId = offers.get(i).definition.id;
                    if (offerId.equals(chaseTarget.id)) hasTarget = true;
                    if (chaseTarget.requiresAny.contains(offerId, false)) hasPrereq = true;
                }
                if (hasPrereq) chaseResult.offersWithPrereq++;
                if (hasTarget) chaseResult.offersWithTarget++;
            }

            PerkOffer picked = basePicker.pick(offers, player);
            if (picked == null) {
                metrics.perkHistory.add(suppressSkipHeal ? "NO_PERK" : "SKIP");
            } else {
                metrics.perkHistory.add(picked.definition.id + ":" + picked.nextLevel);
                if (chaseResult != null && chaseTarget != null) {
                    Entity sessEnt = context.getSession();
                    SessionComponent sess = sessEnt != null ? Mappers.session.get(sessEnt) : null;
                    LevelDataComponent lvlComp = Mappers.level.get(player);
                    int curLevel = lvlComp != null ? lvlComp.currentLevel : 1;
                    float curTime = sess != null ? sess.timeSurvived : 0f;

                    if (!chaseResult.prereqMet && chaseTarget.requiresAny.size > 0) {
                        PerkInventoryComponent curInv = Mappers.perks.get(player);
                        int reqLevels = 0;
                        int reqDistinct = 0;
                        if (curInv != null) {
                            for (int i = 0; i < chaseTarget.requiresAny.size; i++) {
                                int lvl = curInv.getLevel(chaseTarget.requiresAny.get(i));
                                reqLevels += lvl;
                                if (lvl > 0) reqDistinct++;
                            }
                        }
                        if (chaseTarget.requiresAny.contains(picked.definition.id, false)) {
                            reqLevels++; // Account for the perk being picked right now
                            if (curInv == null || curInv.getLevel(picked.definition.id) == 0) {
                                reqDistinct++;
                            }
                        }
                        if (reqLevels >= chaseTarget.requiresMinLevels
                            && reqDistinct >= chaseTarget.requiresMinDistinct) {
                            chaseResult.prereqMet = true;
                            chaseResult.prereqMetLevel = curLevel;
                            chaseResult.prereqMetTime = curTime;
                        }
                    }

                    if (!chaseResult.achieved && picked.definition.id.equals(chaseTarget.id)) {
                        chaseResult.achieved = true;
                        chaseResult.achievedLevel = curLevel;
                        chaseResult.achievedTime = curTime;
                    }
                }
            }
            return picked;
        };

        PerkDirector perkDirector = new PerkDirector(perkRegistry, blueprints, config);
        EntityFactory entityFactory = new EntityFactory(engine, config, blueprints, context);

        Entity player = entityFactory.createPlayer(config.viewportWidth / 2f, config.viewportHeight / 2f);
        entityFactory.createSession();
        Entity sessionEntity = context.getSession();

        EnemySpatialGrid enemyGrid = new EnemySpatialGrid();

        engine.addSystem(new BotInputSystem(context));
        engine.addSystem(new HpRegenSystem(context));
        engine.addSystem(new WeaponSystem(entityFactory, context));
        engine.addSystem(new DeathBlossomSystem(entityFactory, context));
        engine.addSystem(new InvincibilitySystem());

        engine.addSystem(new EnemySystem(context, entityFactory));
        engine.addSystem(new EnemySeparationSystem(config, enemyGrid));
        engine.addSystem(new HomingSystem(enemyGrid));
        engine.addSystem(new MovementSystem());
        engine.addSystem(new WaveSpawnerSystem(entityFactory, context, config));

        engine.addSystem(new BoilerDetonationSystem(context, entityFactory, enemyGrid, null, null));
        engine.addSystem(new CollisionSystem(context, entityFactory, enemyGrid));
        engine.addSystem(new TrailZoneSystem(entityFactory, enemyGrid, context));
        engine.addSystem(new SiegeProtocolSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new AnomalyZoneSystem(enemyGrid));
        engine.addSystem(new OmegaProtocolSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new ProjectileImpactSystem(config, enemyGrid));
        engine.addSystem(new CombatResolutionSystem(config));
        engine.addSystem(new RunStatsSystem(context));
        engine.addSystem(new CheatDeathSystem(context));
        engine.addSystem(new RetaliationSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new ProjectileAfterHitSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new BulletRangeSystem());
        engine.addSystem(new OnKillSystem(entityFactory, context, enemyGrid));
        engine.addSystem(new OnDeathSystem(entityFactory, context));
        engine.addSystem(new CombatEventFinalizationSystem());

        engine.addSystem(new LastStandPerkSystem(context));
        engine.addSystem(new RampageSystem(context));
        engine.addSystem(new AssassinsMarkSystem(context, enemyGrid));
        engine.addSystem(new MagnetSystem(context, config));
        engine.addSystem(new PickupSystem(context));
        engine.addSystem(new XpProcessingSystem(context));
        engine.addSystem(new XpConsolidationSystem(context, config));
        engine.addSystem(new LevelUpSystem(context, config, perkDirector));
        engine.addSystem(new BotPerkSelectionSystem(context, config, perkDirector, recordingPicker, suppressSkipHeal));
        engine.addSystem(new PerkApplicationSystem(perkDirector, context, config));
        engine.addSystem(new GameStateSystem(context, config));
        StatRecalculationSystem statRecalc = new StatRecalculationSystem(context, config, blueprints, perkRegistry);
        engine.addSystem(statRecalc);
        engine.addSystem(new SessionTimerSystem(config, context));
        engine.addSystem(new LifeTimeSystem());
        engine.addSystem(new CleanupSystem());

        if (!scenario.startingPerks().isEmpty()) {
            applyStartingPerks(player, scenario.startingPerks(), perkRegistry, perkDirector, statRecalc, engine, metrics);
        }

        ImmutableArray<Entity> enemies = engine.getEntitiesFor(
            Family.all(EnemyComponent.class).exclude(PendingRemovalComponent.class).get());
        ImmutableArray<Entity> bullets = engine.getEntitiesFor(
            Family.all(BulletComponent.class).exclude(PendingRemovalComponent.class).get());
        ImmutableArray<Entity> explosions = engine.getEntitiesFor(
            Family.all(ExplosionComponent.class).exclude(PendingRemovalComponent.class).get());
        ImmutableArray<Entity> xpOrbs = engine.getEntitiesFor(
            Family.all(XpComponent.class).exclude(PendingRemovalComponent.class).get());

        WeaponComponent wpn = Mappers.weapon.get(player);
        OffensiveStatsComponent off = Mappers.offense.get(player);
        PerkInventoryComponent inv = Mappers.perks.get(player);
        LevelDataComponent levelData = Mappers.level.get(player);
        SessionComponent session = Mappers.session.get(sessionEntity);

        int nextCp = 0;
        int maxTicks = Math.round(maxSeconds / DT);
        for (int tick = 0; tick < maxTicks; tick++) {
            engine.update(DT);

            int enemyCount = enemies.size();
            int bulletCount = bullets.size();
            int explosionCount = explosions.size();
            int xpCount = xpOrbs.size();
            int totalEntities = engine.getEntities().size();

            if (enemyCount > metrics.maxEnemiesAlive) metrics.maxEnemiesAlive = enemyCount;
            if (bulletCount > metrics.maxBulletsAlive) metrics.maxBulletsAlive = bulletCount;
            if (explosionCount > metrics.maxExplosionsAlive) metrics.maxExplosionsAlive = explosionCount;
            if (xpCount > metrics.maxXpOrbsAlive) metrics.maxXpOrbsAlive = xpCount;
            if (totalEntities > metrics.maxTotalEntities) metrics.maxTotalEntities = totalEntities;

            if (enemyCount >= config.maxEnemiesOnScreen) {
                metrics.secondsAtEnemyCap += DT;
            }

            if (tick % 15 == 0) {
                if (wpn != null && wpn.fireCooldown <= config.minFireCooldown + 1e-4f) {
                    metrics.hitMinFireCooldownCap = true;
                }
                if (off != null && off.critChance >= config.critChanceCeiling - 1e-4f) {
                    metrics.hitCritChanceCap = true;
                }
                if (metrics.timeSlotsFull < 0f && inv != null && inv.acquiredPerks.size >= config.maxPerkSlots) {
                    metrics.timeSlotsFull = session.timeSurvived;
                }
                if (metrics.timeAllMaxed < 0f && inv != null && !perkDirector.hasAvailablePerks(inv)) {
                    metrics.timeAllMaxed = session.timeSurvived;
                }
            }

            while (nextCp < RunMetrics.CHECKPOINT_SECONDS.length
                && tick + 1 >= RunMetrics.CHECKPOINT_SECONDS[nextCp] * 60) {
                metrics.cpLevel[nextCp] = levelData != null ? levelData.currentLevel : 1;
                metrics.cpKills[nextCp] = session.killCount;
                metrics.cpEnemies[nextCp] = enemyCount;
                nextCp++;
            }

            if (session.currentState == State.GAME_OVER || session.timeSurvived >= maxSeconds) {
                break;
            }
        }

        RunStatsComponent runStats = context.getRunStats();
        if (runStats != null) {
            metrics.stats = runStats;
        }
        metrics.survivalTime = session.timeSurvived;
        metrics.finalLevel = levelData != null ? levelData.currentLevel : 1;
        metrics.killCount = session.killCount;
        metrics.finalWave = session.currentWave;
        metrics.survivedLimit = session.currentState != State.GAME_OVER;
        if (metrics.survivedLimit) {
            metrics.stats.killerType = "NONE";
        }
        metrics.enemiesAliveAtDeath = enemies.size();

        int xpOnMap = 0;
        for (int i = 0, n = xpOrbs.size(); i < n; i++) {
            xpOnMap += Mappers.xp.get(xpOrbs.get(i)).value;
        }
        metrics.xpOnMapAtDeath = xpOnMap;

        engine.removeAllSystems();
        engine.removeAllEntities();
        return metrics;
    }

    private static void applyStartingPerks(Entity player, List<PerkGrant> grants, PerkRegistry registry,
                                           PerkDirector director, StatRecalculationSystem statRecalc,
                                           PooledEngine engine, RunMetrics metrics) {
        PerkInventoryComponent inventory = Mappers.perks.get(player);
        for (PerkGrant grant : grants) {
            PerkDefinition def = registry.get(grant.perkId());
            int targetLevel = Math.max(1, Math.min(grant.level(), def.maxLevel));
            for (int lvl = 1; lvl <= targetLevel; lvl++) {
                director.grantLevel(player, inventory, def, lvl, engine);
            }
            metrics.perkHistory.add("START:" + def.id + ":" + targetLevel);
        }

        if (!Mappers.recalcFlag.has(player)) {
            player.add(engine.createComponent(StatsRecalculationFlag.class));
        }
        statRecalc.recalculateIfFlagged(player);
    }

    private static String formatStartingPerks(List<PerkGrant> grants) {
        if (grants.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < grants.size(); i++) {
            if (i > 0) sb.append(';');
            sb.append(grants.get(i).perkId()).append(':').append(grants.get(i).level());
        }
        return sb.toString();
    }

    private static FileHandle resolveDataDir() {
        File fromRoot = new File("assets/data");
        if (fromRoot.isDirectory()) {
            return new FileHandle(fromRoot);
        }
        File fromAssets = new File("data");
        if (fromAssets.isDirectory()) {
            return new FileHandle(fromAssets);
        }
        throw new IllegalStateException("Cannot find assets/data directory from working dir: " + new File(".").getAbsolutePath());
    }

    private record CsvCol(String header, Function<RunMetrics, String> value) {}

    private static final List<CsvCol> CSV_COLUMNS = buildCsvColumns();

    private static List<CsvCol> buildCsvColumns() {
        List<CsvCol> cols = new ArrayList<>(List.of(
            new CsvCol("mode", m -> m.mode),
            new CsvCol("strategy", m -> m.strategy),
            new CsvCol("starting_perks", m -> "\"" + m.startingPerks + "\""),
            new CsvCol("run_index", m -> Integer.toString(m.runIndex)),
            new CsvCol("seed", m -> Long.toString(m.seed)),
            new CsvCol("survival_time", m -> fmt2(m.survivalTime)),
            new CsvCol("final_level", m -> Integer.toString(m.finalLevel)),
            new CsvCol("kill_count", m -> Integer.toString(m.killCount)),
            new CsvCol("final_wave", m -> Integer.toString(m.finalWave)),
            new CsvCol("survived_limit", m -> Boolean.toString(m.survivedLimit)),

            new CsvCol("total_damage", m -> fmt1(m.stats.totalDamage)),
            new CsvCol("base_projectile_damage", m -> fmt1(m.stats.baseProjectileDamage)),
            new CsvCol("overcharge_damage", m -> fmt1(m.stats.overchargeDamage)),
            new CsvCol("pierce_damage", m -> fmt1(m.stats.pierceDamage)),
            new CsvCol("ricochet_damage", m -> fmt1(m.stats.ricochetDamage)),
            new CsvCol("death_blossom_damage", m -> fmt1(m.stats.deathBlossomDamage)),
            new CsvCol("soul_harvest_damage", m -> fmt1(m.stats.soulHarvestDamage)),
            new CsvCol("shrapnel_damage", m -> fmt1(m.stats.shrapnelDamage)),
            new CsvCol("explosion_damage", m -> fmt1(m.stats.explosionDamage)),
            new CsvCol("chain_explosion_damage", m -> fmt1(m.stats.chainExplosionDamage)),
            new CsvCol("trail_damage", m -> fmt1(m.stats.trailDamage)),
            new CsvCol("bonus_shot_damage", m -> fmt1(m.stats.bonusShotDamage)),
            new CsvCol("vital_burst_damage", m -> fmt1(m.stats.vitalBurstDamage)),
            new CsvCol("shockwave_damage", m -> fmt1(m.stats.shockwaveDamage)),
            new CsvCol("cryo_shatter_damage", m -> fmt1(m.stats.cryoShatterDamage)),
            new CsvCol("chain_lightning_damage", m -> fmt1(m.stats.chainLightningDamage)),
            new CsvCol("chaos_anomaly_damage", m -> fmt1(m.stats.chaosAnomalyDamage)),
            new CsvCol("omega_protocol_damage", m -> fmt1(m.stats.omegaProtocolDamage)),
            new CsvCol("siege_damage", m -> fmt1(m.stats.siegeDamage)),
            new CsvCol("bulldoze_damage", m -> fmt1(m.stats.bulldozeDamage)),
            new CsvCol("other_damage", m -> fmt1(m.stats.otherDamage)),

            new CsvCol("shots_fired", m -> Integer.toString(m.stats.shotsFired)),
            new CsvCol("primary_bullets_spawned", m -> Integer.toString(m.stats.primaryBulletsSpawned)),
            new CsvCol("primary_bullets_hit", m -> Integer.toString(m.stats.primaryBulletsHit)),
            new CsvCol("accuracy", m -> fmt4(m.stats.accuracy())),
            new CsvCol("total_hits_dealt", m -> Integer.toString(m.stats.totalHitsDealt)),
            new CsvCol("crit_hits", m -> Integer.toString(m.stats.critHits)),
            new CsvCol("crit_rate", m -> fmt4(m.stats.critRate())),
            new CsvCol("crit_bonus_damage", m -> fmt1(m.stats.critBonusDamage)),
            new CsvCol("overkill_damage", m -> fmt1(m.stats.overkillDamage)),
            new CsvCol("biggest_hit", m -> fmt1(m.stats.biggestHit)),
            new CsvCol("biggest_hit_was_crit", m -> Boolean.toString(m.stats.biggestHitWasCrit)),
            new CsvCol("peak_dps", m -> fmt1(m.stats.peakDps)),

            new CsvCol("kills_standard", m -> Integer.toString(m.stats.killsStandard)),
            new CsvCol("kills_swarmer", m -> Integer.toString(m.stats.killsSwarmer)),
            new CsvCol("kills_tank", m -> Integer.toString(m.stats.killsTank)),
            new CsvCol("kills_boiler", m -> Integer.toString(m.stats.killsBoiler)),
            new CsvCol("kills_gunner", m -> Integer.toString(m.stats.killsGunner)),
            new CsvCol("kills_charger", m -> Integer.toString(m.stats.killsCharger)),
            new CsvCol("kills_stampede", m -> Integer.toString(m.stats.killsStampede)),

            new CsvCol("overcharge_procs", m -> Integer.toString(m.stats.overchargeProcs)),
            new CsvCol("chain_explosion_procs", m -> Integer.toString(m.stats.chainExplosionProcs)),
            new CsvCol("soul_harvest_procs", m -> Integer.toString(m.stats.soulHarvestProcs)),
            new CsvCol("shrapnel_procs", m -> Integer.toString(m.stats.shrapnelProcs)),
            new CsvCol("max_proc_depth", m -> Integer.toString(m.stats.maxProcDepth)),
            new CsvCol("trail_cap_hits", m -> Integer.toString(m.stats.trailCapHits)),

            new CsvCol("hits_taken", m -> Integer.toString(m.stats.hitsTaken)),
            new CsvCol("damage_taken", m -> fmt1(m.stats.damageTaken)),
            new CsvCol("hits_dodged", m -> Integer.toString(m.stats.hitsDodged)),
            new CsvCol("damage_dodged", m -> fmt1(m.stats.damageDodged)),
            new CsvCol("hits_blocked", m -> Integer.toString(m.stats.hitsBlocked)),
            new CsvCol("damage_blocked", m -> fmt1(m.stats.damageBlocked)),
            new CsvCol("damage_mitigated_by_armor", m -> fmt1(m.stats.damageMitigatedByArmor)),
            new CsvCol("hp_healed_regen", m -> fmt1(m.stats.hpHealedRegen)),
            new CsvCol("hp_healed_lifesteal", m -> fmt1(m.stats.hpHealedLifesteal)),
            new CsvCol("hp_healed_skip", m -> fmt1(m.stats.hpHealedSkip)),
            new CsvCol("hp_healed_cheat_death", m -> fmt1(m.stats.hpHealedCheatDeath)),
            new CsvCol("hp_healed_max_hp_gain", m -> fmt1(m.stats.hpHealedMaxHpGain)),
            new CsvCol("hp_overheal_wasted", m -> fmt1(m.stats.hpOverhealWasted)),
            new CsvCol("cheat_death_triggers", m -> Integer.toString(m.stats.cheatDeathTriggers)),
            new CsvCol("killer_type", m -> m.stats.killerType),

            new CsvCol("enemies_alive_at_death", m -> Integer.toString(m.enemiesAliveAtDeath)),
            new CsvCol("raw_xp_dropped", m -> Integer.toString(m.stats.rawXpDropped)),
            new CsvCol("raw_xp_collected", m -> Integer.toString(m.stats.rawXpCollected)),
            new CsvCol("xp_collected", m -> fmt1(m.stats.effectiveXpCollected)),
            new CsvCol("xp_collection_ratio", m -> fmt4(m.stats.xpCollectionRatio())),
            new CsvCol("xp_on_map_at_death", m -> Integer.toString(m.xpOnMapAtDeath)),

            new CsvCol("avg_hp_ratio", m -> fmt4(m.stats.avgHpRatio())),
            new CsvCol("min_hp_ratio", m -> fmt4(m.stats.minHpRatio)),
            new CsvCol("time_below_30pct_hp", m -> fmt2(m.stats.timeBelow30PctHp)),
            new CsvCol("last_stand_uptime", m -> fmt4(m.stats.lastStandUptime())),
            new CsvCol("rampage_avg_stacks", m -> fmt2(m.stats.rampageAvgStacks())),
            new CsvCol("rampage_max_stack_uptime", m -> fmt4(m.stats.rampageMaxStackUptime())),
            new CsvCol("pain_engine_avg_charge", m -> fmt2(m.stats.painEngineAvgStacks())),
            new CsvCol("siege_uptime", m -> fmt4(m.stats.siegeUptime())),
            new CsvCol("chain_lightning_procs", m -> Integer.toString(m.stats.chainLightningProcs)),
            new CsvCol("cryo_freeze_procs", m -> Integer.toString(m.stats.cryoFreezeProcs)),
            new CsvCol("chaos_anomaly_procs", m -> Integer.toString(m.stats.chaosAnomalyProcs)),
            new CsvCol("bonus_shot_procs", m -> Integer.toString(m.stats.bonusShotProcs)),
            new CsvCol("mark_kills", m -> Integer.toString(m.stats.markKills)),

            new CsvCol("max_enemies_alive", m -> Integer.toString(m.maxEnemiesAlive)),
            new CsvCol("seconds_at_enemy_cap", m -> fmt2(m.secondsAtEnemyCap)),
            new CsvCol("max_bullets_alive", m -> Integer.toString(m.maxBulletsAlive)),
            new CsvCol("max_explosions_alive", m -> Integer.toString(m.maxExplosionsAlive)),
            new CsvCol("max_xp_orbs_alive", m -> Integer.toString(m.maxXpOrbsAlive)),
            new CsvCol("max_total_entities", m -> Integer.toString(m.maxTotalEntities)),
            new CsvCol("hit_min_fire_cooldown_cap", m -> Boolean.toString(m.hitMinFireCooldownCap)),
            new CsvCol("hit_crit_chance_cap", m -> Boolean.toString(m.hitCritChanceCap)),
            new CsvCol("time_slots_full", m -> fmt2(m.timeSlotsFull)),
            new CsvCol("time_all_maxed", m -> fmt2(m.timeAllMaxed))
        ));

        for (int i = 0; i < RunMetrics.CHECKPOINT_SECONDS.length; i++) {
            final int idx = i;
            int sec = RunMetrics.CHECKPOINT_SECONDS[i];
            cols.add(new CsvCol("level_at_" + sec, m -> Integer.toString(m.cpLevel[idx])));
            cols.add(new CsvCol("kills_at_" + sec, m -> Integer.toString(m.cpKills[idx])));
            cols.add(new CsvCol("enemies_at_" + sec, m -> Integer.toString(m.cpEnemies[idx])));
        }
        cols.add(new CsvCol("perk_history", m -> "\"" + m.perkHistoryJoined() + "\""));
        return List.copyOf(cols);
    }

    private static String fmt1(float v) { return String.format(Locale.US, "%.1f", v); }
    private static String fmt2(float v) { return String.format(Locale.US, "%.2f", v); }
    private static String fmt4(float v) { return String.format(Locale.US, "%.4f", v); }

    private static Path resolveBalanceLogsDir() {
        if (new File("assets/data").isDirectory()) {
            return Path.of(DEFAULT_LOG_DIR);
        }
        if (new File("data").isDirectory()) {
            return Path.of("..", DEFAULT_LOG_DIR);
        }
        return Path.of(DEFAULT_LOG_DIR);
    }

    private static File resolveOutputFile(String requestedPath) {
        Path requested = Path.of(requestedPath).normalize();
        Path logDir = resolveBalanceLogsDir();
        Path target;
        if (requested.isAbsolute()) {
            target = requested;
        } else if (requested.getNameCount() > 0 && DEFAULT_LOG_DIR.equals(requested.getName(0).toString())) {
            target = logDir.getParent() != null
                ? logDir.getParent().resolve(requested).normalize()
                : requested;
        } else {
            target = logDir.resolve(requested).normalize();
        }
        return ensureUniqueFile(target.toFile());
    }

    private static File ensureUniqueFile(File file) {
        if (!file.exists()) {
            return file;
        }
        File parent = file.getParentFile();
        String name = file.getName();
        int dotIndex = name.lastIndexOf('.');
        String stem = dotIndex > 0 ? name.substring(0, dotIndex) : name;
        String ext = dotIndex > 0 ? name.substring(dotIndex) : "";

        int index = 1;
        while (true) {
            File candidate = new File(parent, stem + "_" + index + ext);
            if (!candidate.exists()) {
                return candidate;
            }
            index++;
        }
    }

    private static void writeCsv(List<RunMetrics> rows, File outputFile) throws IOException {
        File parent = outputFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Failed to create output directory: " + parent.getAbsolutePath());
        }
        try (BufferedWriter w = new BufferedWriter(new FileWriter(outputFile))) {
            for (int i = 0; i < CSV_COLUMNS.size(); i++) {
                if (i > 0) w.write(',');
                w.write(CSV_COLUMNS.get(i).header());
            }
            w.write('\n');
            for (RunMetrics m : rows) {
                for (int i = 0; i < CSV_COLUMNS.size(); i++) {
                    if (i > 0) w.write(',');
                    w.write(CSV_COLUMNS.get(i).value().apply(m));
                }
                w.write('\n');
            }
        }
    }
}
