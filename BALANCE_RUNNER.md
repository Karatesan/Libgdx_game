# BalanceRunner Console Guide

`BalanceRunner` (`com.karatesan.game.balance.BalanceRunner`) is a standalone headless simulation runner that executes fixed-timestep (`1/60s`) bot runs as fast as the CPU allows and writes per-run metrics to a CSV file.

---

## 1. Running via Gradle (Console)

Run from the project root directory using the `:core:balance` Gradle `JavaExec` task (defined in `core/build.gradle`):

```bash
# Recommended: pass arguments via Gradle's --args
./gradlew :core:balance --args="--mode STRATEGIES --runs 100"

# Alternative: pass arguments via the -PbalanceArgs project property
./gradlew :core:balance -PbalanceArgs="--mode STRATEGIES --runs 100"

# Optional: add -q to suppress Gradle build/task log noise
./gradlew -q :core:balance --args="--help"
```

> **Note on `-PbalanceArgs` vs `--args`:**  
> `-PbalanceArgs` splits on whitespace (`rawArgs.split(/\s+/)`). Avoid spaces inside flag values when using `-PbalanceArgs`, or use `--args="..."` instead.  
> Running with no arguments executes the default `STRATEGIES` mode (`250` runs per strategy, `900s` limit, output to `balance_report.csv`).

### Working Directory & Data Loading
- The Gradle task sets `workingDir = rootProject.projectDir`.
- `BalanceRunner` resolves data from `assets/data/` (or `data/`), loading `config.json`, `blueprints/`, and `perks2.json`.
- Before simulating, `PerkDataValidator.validateAndReport(...)` validates all perk definitions and prints error/warning/info counts. Any validation error aborts the run.

---

## 2. Two Ways to Pass Arguments

`BalanceRunner` checks whether **any** argument starts with `-`:

### A. Flag Mode (Recommended)
Triggered when at least one argument starts with `-`:

```bash
./gradlew :core:balance --args="--mode <MODE> [options]"
```

### B. Legacy Positional Mode
Triggered when **no** argument starts with `-`:

```bash
./gradlew :core:balance --args="[runsPerStrategy=250] [outputCsv=balance_report.csv] [maxSeconds=900]"
```

- Always runs `STRATEGIES` mode with all 9 default strategies and `seedStart = 1000`.
- Example:
  ```bash
  ./gradlew :core:balance --args="50 quick_test.csv 300"
  ```

> Do not mix positional arguments with `--flags` (unrecognized non-flag tokens throw `IllegalArgumentException`).

---

## 3. All CLI Options

| Flag | Values / Format | Default | Description |
| :--- | :--- | :--- | :--- |
| `--help`, `-h` | — | — | Prints CLI usage and exits without running simulations. |
| `--mode <MODE>` | `STRATEGIES`, `SOLO_PERK_SWEEP`, `SCENARIO_MATRIX` | `STRATEGIES` | Selects simulation mode (case-insensitive). |
| `--runs <N>` | Integer `>= 1` | `250` (`STRATEGIES`)<br>`50` (`SOLO_PERK_SWEEP`)<br>`100` (`SCENARIO_MATRIX`) | Number of runs per scenario. Run `i` uses RNG seed `seedStart + i`. |
| `--out <path>` | File path | `balance_report.csv` (`STRATEGIES`)<br>`solo_perk_sweep.csv` (`SOLO_PERK_SWEEP`)<br>`scenario_matrix.csv` (`SCENARIO_MATRIX`) | Output CSV report path (relative to project root or absolute). |
| `--max-seconds <sec>` | Float `> 0` | `900` (`STRATEGIES`)<br>`300` (`SOLO_PERK_SWEEP`)<br>`900` (`SCENARIO_MATRIX`) | Simulated in-game time limit per run in seconds. |
| `--seed-start <seed>` | Long integer | `1000` | First RNG seed (`MathUtils.random.setSeed(seedStart + i)`). Keep constant across runs for paired comparisons. |
| `--strategies <list>` | List of strategy specs (`;` or `,` separated) | All 9 default presets | **(`STRATEGIES` mode only)** Overrides which perk-picking strategies to run. Can be repeated. |
| `--perks <list>` | Comma-separated perk IDs | All active perks | **(`SOLO_PERK_SWEEP` mode only)** Filters which perks to sweep. Unknown IDs fail fast. Can be repeated. |
| `--levels <list>` | Comma-separated integers `>= 1` | All levels `1..maxLevel` | **(`SOLO_PERK_SWEEP` mode only)** Filters which perk levels to test (levels above a perk's `maxLevel` are skipped). Can be repeated. |
| `--scenarios <spec>` | Semicolon-separated `NAME=id[:lvl],...` | Built-in 11-combo matrix | **(`SCENARIO_MATRIX` mode only)** Custom starting-perk combo scenarios. |

---

## 4. Modes & Mode-Specific Options in Detail

### Mode 1: `STRATEGIES` (Default)
Simulates full runs from level 1 where the bot drafts perks on level-up according to each strategy preset.

#### Available `--strategies` Presets (case-insensitive)
When `--strategies` is omitted, all 9 presets run in this order:
1. `NO_PERKS` — Never picks perks and suppresses skip-healing (`suppressSkipHeal = true`). Pure unperked baseline.
2. `SKIP_ALL` — Always skips perk offers, taking the normal skip-heal (`skipHealPercent`).
3. `RANDOM` — Picks uniformly at random from offered perks.
4. `GREEDY_DPS` — Scores offers for raw DPS (`damageMultiplier`, `fireRateBonus`, `projectileCount`, `minDamage`/`maxDamage`, crit stats, and offensive procs).
5. `CRIT` — Prioritizes `critChance`, `critMultiplier`, `RAILGUN_VISUAL`, and `PIERCE` (penalizes perks incompatible with `railgun_tech`).
6. `BEHAVIOR_ON_HIT` — Prioritizes projectile traits (`RICOCHET_CHANCE`, `RICOCHET_COUNT`, `EXPLOSION_CHANCE`, `PIERCE`, `RAILGUN_VISUAL`, `HOMING`) and offensive behavioral effects.
7. `TANK_SUSTAIN` — Prioritizes `maxHp`, `armor`, `hpRegen`, `dodgeChance`, defensive passive/conditional triggers, and heal-on-kill.
8. `ECONOMY` — Prioritizes `xpMultiplier`, `pickupRadius`, `luck`, `EXTRA_PERK_CHOICE`, and `moveSpeedMultiplier`.
9. `TARGETED` — Prioritizes the default build (`bouncing_chaos`, `pinball_wizard`, `explosive_rounds`) in priority order, falling back to `RANDOM` if none is offered.

#### Custom Targeted Builds: `TARGETED:<ids>`
You can specify your own priority list of perk IDs with `TARGETED:id1,id2,...` or `TARGETED:id1+id2+...` (fallback is `RANDOM`).
- **Delimiter rule for `--strategies`:** If the `--strategies` string contains `;`, `BalanceRunner` splits strategies on `;`; otherwise it splits on `,`.
  - Using `+` inside `TARGETED` (comma-separated strategies):
    ```bash
    ./gradlew :core:balance --args="--mode STRATEGIES --strategies NO_PERKS,RANDOM,TARGETED:railgun_tech+lucky_strikes+assassins_mark"
    ```
  - Using `;` between strategies (allows commas inside `TARGETED`):
    ```bash
    ./gradlew :core:balance --args="--mode STRATEGIES --strategies NO_PERKS;TARGETED:railgun_tech,lucky_strikes,assassins_mark"
    ```
- If `TARGETED:` has no IDs after `:`, it behaves like `TARGETED`.

---

### Mode 2: `SOLO_PERK_SWEEP`
Tests each active perk individually across its levels to measure isolated power and detect dead or non-monotonic perks.
- Always starts with a `BASELINE` scenario (`NO_PERKS`, no starting perks).
- Every scenario uses `NO_PERKS` during the run (no additional level-up perks are drafted).
- For perks with `requiresAny`, level 1 of the first prerequisite (`requiresAny.first()`) is also granted so the perk can function. Its scenario is named `<perkId>:L<lvl>(+<prereqId>:1)` and console `dt` compares against `<prereqId>:L1` instead of `BASELINE`.

**Examples:**
```bash
# Full solo sweep of all active perks (defaults: 50 runs, 300s, solo_perk_sweep.csv)
./gradlew :core:balance --args="--mode SOLO_PERK_SWEEP"

# Sweep specific perks at levels 1 and 3 only
./gradlew :core:balance --args="--mode SOLO_PERK_SWEEP --perks bouncing_chaos,explosive_rounds,bloodthirst --levels 1,3 --runs 100"
```

---

### Mode 3: `SCENARIO_MATRIX`
Tests curated multi-perk starting synergies (using `NO_PERKS` during the run so the combo is evaluated cleanly).
- Automatically prepends `BASELINE` (`NO_PERKS`, no starting perks) unless a scenario named `BASELINE` is already in `--scenarios`.
- Warns (`[WARN]`) if a scenario combines mutually incompatible perks (it still runs the scenario).

#### `--scenarios` Syntax
Semicolon-separated entries of `NAME=perkId[:lvl],perkId2[:lvl],...`:
- `NAME`: Label written to the `strategy` column in the CSV.
- `perkId`: ID from `assets/data/perks2.json` (unknown IDs fail fast).
- `:lvl` (optional): Integer from `1` to `maxLevel`. If omitted, defaults to the perk's `maxLevel`.

#### Default Built-in Matrix (when `--scenarios` is omitted)
Runs `BASELINE` plus 11 preset combos (all at `maxLevel`):
- `RICOCHET_EXPLODE=bouncing_chaos,pinball_wizard,explosive_rounds`
- `EXPLOSION_CHAIN=explosive_rounds,chain_reaction,shrapnel_burst`
- `RAILGUN_CRIT=railgun_tech,lucky_strikes,assassins_mark`
- `RAILGUN_RICOCHET=railgun_tech,bouncing_chaos,pinball_wizard`
- `SHOTGUN_OVERCHARGE=wall_of_lead,overcharge,bullet_hose`
- `SHOTGUN_TRAIL=wall_of_lead,bullet_trail,bullet_hose`
- `SHOTGUN_CHOKE=wall_of_lead,choke_tube,heavy_ordnance`
- `TANK_BLOODTHIRST=juggernaut,iron_plates,bloodthirst,phase_shift`
- `BLOODTHIRST_REGEN_ANTI=bloodthirst,second_wind`
- `SOUL_DEATH_PROCS=soul_harvest,death_blossom,rampage`
- `CHAOS_OMEGA=chaos_theory,omega_protocol`

**Examples:**
```bash
# Run default 11-scenario matrix + BASELINE (defaults: 100 runs, 900s, scenario_matrix.csv)
./gradlew :core:balance --args="--mode SCENARIO_MATRIX"

# Run custom scenarios with explicit levels
./gradlew :core:balance --args="--mode SCENARIO_MATRIX --runs 80 --max-seconds 600 --out custom_matrix.csv --scenarios RAIL_CRIT=railgun_tech:1,lucky_strikes:3;WALL_TRAIL=wall_of_lead,bullet_trail:2"
```

---

## 5. Analyzing & Comparing CSV Results (`tools/analyze_balance.py`)

Use `tools/analyze_balance.py` to summarize CSV reports, check anomaly flags, and diff before/after runs:

```bash
# Summarize a report and detect anomaly flags
python3 tools/analyze_balance.py report balance_report.csv

# Use a custom perks metadata file if needed (defaults to assets/data/perks2.json)
python3 tools/analyze_balance.py report solo_perk_sweep.csv --perks assets/data/perks2.json

# Compare two runs (ideally generated with the same --seed-start and --runs)
python3 tools/analyze_balance.py diff before.csv after.csv
```

### Anomaly Flags Checked by `report`
- `[DEAD_PERK]` — Dedicated perk metric averaged `0`, or negligible survival/kill/economy impact.
- `[NON_MONOTONIC_LEVEL]` — Higher perk level survived `>5%` shorter than the previous level.
- `[OUTLIER_POWER]` — Max-level survival gain is `>1.8x` or `<0.3x` the rarity median (for non-economy perks when median delta `>5s`).
- `[CAP_REACHED]` — `>25%` of runs hit `minFireCooldown` or `critChanceCeiling`.
- `[CAP_WASTED]` — Average `trail_cap_hits > 100`.
- `[ENEMY_CAP_STALL]` — Average `seconds_at_enemy_cap > 30s` or max `> 60s`.
- `[ENTITY_BOMB]` — Peak entity counts exceeded thresholds (`max_total_entities > 1500`, `max_xp_orbs_alive > 800`, or `max_bullets_alive > 400`).

---

## 6. CSV Output Columns

Each row corresponds to one simulation run:
- **Run Metadata:** `mode`, `strategy`, `starting_perks`, `run_index`, `seed`
- **Outcome:** `survival_time`, `final_level`, `kill_count`, `final_wave`, `survived_limit`
- **Damage Breakdown:** `total_damage`, `base_projectile_damage`, `overcharge_damage`, `pierce_damage`, `ricochet_damage`, `death_blossom_damage`, `soul_harvest_damage`, `shrapnel_damage`, `explosion_damage`, `chain_explosion_damage`, `trail_damage`, `other_damage`
- **Combat & Crits:** `shots_fired`, `primary_bullets_spawned`, `primary_bullets_hit`, `accuracy`, `total_hits_dealt`, `crit_hits`, `crit_rate`, `crit_bonus_damage`, `overkill_damage`, `biggest_hit`, `biggest_hit_was_crit`, `peak_dps`
- **Kills by Type:** `kills_standard`, `kills_swarmer`, `kills_tank`, `kills_stampede`
- **Procs & Caps:** `overcharge_procs`, `chain_explosion_procs`, `soul_harvest_procs`, `shrapnel_procs`, `max_proc_depth`, `trail_cap_hits`
- **Defense & Healing:** `hits_taken`, `damage_taken`, `hits_dodged`, `damage_dodged`, `hits_blocked`, `damage_blocked`, `damage_mitigated_by_armor`, `hp_healed_regen`, `hp_healed_lifesteal`, `hp_healed_skip`, `hp_healed_cheat_death`, `hp_healed_max_hp_gain`, `hp_overheal_wasted`, `cheat_death_triggers`, `killer_type`
- **XP & Map State:** `enemies_alive_at_death`, `raw_xp_dropped`, `raw_xp_collected`, `xp_collected`, `xp_collection_ratio`, `xp_on_map_at_death`
- **HP & Perk Uptime:** `avg_hp_ratio`, `min_hp_ratio`, `time_below_30pct_hp`, `last_stand_uptime`, `rampage_avg_stacks`, `rampage_max_stack_uptime`
- **Engine Peaks & Progression:** `max_enemies_alive`, `seconds_at_enemy_cap`, `max_bullets_alive`, `max_explosions_alive`, `max_xp_orbs_alive`, `max_total_entities`, `hit_min_fire_cooldown_cap`, `hit_crit_chance_cap`, `time_slots_full`, `time_all_maxed`
- **Checkpoints (`60`, `120`, `180`, `300`s):** `level_at_<sec>`, `kills_at_<sec>`, `enemies_at_<sec>`
- **Draft / Grant Log:** `perk_history` (`;` separated, e.g., `START:id:lvl`, `id:lvl`, `SKIP`, `NO_PERK`)
