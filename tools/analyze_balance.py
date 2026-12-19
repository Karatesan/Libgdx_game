#!/usr/bin/env python3
"""
Analyzer and before/after diff tool for BalanceRunner CSV reports.

Usage:
  python3 tools/analyze_balance.py report <csv> [--perks assets/data/perks2.json]
  python3 tools/analyze_balance.py diff <before.csv> <after.csv>
"""

import argparse
import collections
import csv
import json
import os
import re
import statistics
import sys

RARITY_ORDER = ["COMMON", "UNCOMMON", "RARE", "LEGENDARY"]
SOLO_NAME_RE = re.compile(r"^([a-z0-9_]+):L(\d+)(?:\(\+([a-z0-9_]+):(\d+)\))?$")

DEDICATED_PERK_METRIC = {
    "bullet_trail": "trail_damage",
    "death_blossom": "death_blossom_damage",
    "soul_harvest": "soul_harvest_damage",
    "shrapnel_burst": "shrapnel_damage",
    "chain_reaction": "chain_explosion_damage",
    "overcharge": "overcharge_damage",
    "phase_shift": "hits_dodged",
    "iron_plates": "hits_blocked",
    "juggernaut": "damage_mitigated_by_armor",
    "bloodthirst": "hp_healed_lifesteal",
    "second_wind": "hp_healed_regen",
    "cheat_death": "cheat_death_triggers",
    "last_stand": "last_stand_uptime",
    "rampage": "rampage_avg_stacks",
    "explosive_rounds": "explosion_damage",
    "bouncing_chaos": "ricochet_damage",
    "pinball_wizard": "ricochet_damage",
    "depleted_uranium": "pierce_damage",
    "railgun_tech": "pierce_damage",
    "lucky_strikes": "bonus_shot_damage",
    "assassins_mark": "mark_kills",
    "pain_engine": "pain_engine_avg_stacks",
    "cryo_shatter": "cryo_shatter_damage",
    "static_overload": "chain_lightning_damage",
    "chaos_theory": "chaos_anomaly_damage",
    "omega_protocol": "omega_protocol_damage",
    "siege_protocol": "siege_uptime",
}

DRAFT_ONLY_ECONOMY_PERKS = {"jackpot"}


def fnum(row, key, default=0.0):
    val = row.get(key)
    if val is None or val == "":
        return default
    try:
        return float(val)
    except ValueError:
        return default


def fbool(row, key):
    return str(row.get(key, "")).strip().lower() == "true"


def pct_delta(cur, base):
    return (100.0 * (cur - base) / base) if base > 0 else 0.0


def load_csv(path):
    with open(path, newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def load_perks_meta(path):
    if not path or not os.path.isfile(path):
        return {}
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    return {
        p["id"]: {
            "name": p.get("name", p["id"]),
            "rarity": p.get("rarity", "UNKNOWN"),
            "maxLevel": int(p.get("maxLevel", 1)),
            "tags": set(p.get("tags", [])),
        }
        for p in data
    }


def percentile(sorted_vals, q):
    if not sorted_vals:
        return 0.0
    idx = min(len(sorted_vals) - 1, int(len(sorted_vals) * q))
    return sorted_vals[idx]


def summarize_group(rows):
    n = len(rows)
    times = sorted(fnum(r, "survival_time") for r in rows)
    return {
        "n": n,
        "avg_t": sum(times) / n,
        "med_t": statistics.median(times),
        "p90_t": percentile(times, 0.90),
        "surv_pct": 100.0 * sum(1 for r in rows if fbool(r, "survived_limit")) / n,
        "avg_lvl": sum(fnum(r, "final_level", 1.0) for r in rows) / n,
        "avg_kills": sum(fnum(r, "kill_count") for r in rows) / n,
        "avg_dps": sum(fnum(r, "total_damage") / max(1.0, fnum(r, "survival_time", 1.0)) for r in rows) / n,
        "avg_peak_dps": sum(fnum(r, "peak_dps") for r in rows) / n,
        "avg_acc": 100.0 * sum(fnum(r, "accuracy") for r in rows) / n,
        "avg_crit": 100.0 * sum(fnum(r, "crit_rate") for r in rows) / n,
        "avg_xp_coll": sum(fnum(r, "xp_collection_ratio") for r in rows) / n,
        "avg_cap_s": sum(fnum(r, "seconds_at_enemy_cap") for r in rows) / n,
        "max_cap_s": max(fnum(r, "seconds_at_enemy_cap") for r in rows),
        "max_ent": int(max(fnum(r, "max_total_entities") for r in rows)),
        "max_xp_orbs": int(max(fnum(r, "max_xp_orbs_alive") for r in rows)),
        "max_bullets": int(max(fnum(r, "max_bullets_alive") for r in rows)),
        "cd_cap_rate": sum(1 for r in rows if fbool(r, "hit_min_fire_cooldown_cap")) / n,
        "crit_cap_rate": sum(1 for r in rows if fbool(r, "hit_crit_chance_cap")) / n,
        "avg_trail_cap": sum(fnum(r, "trail_cap_hits") for r in rows) / n,
    }


def group_by_strategy(rows):
    grouped = collections.OrderedDict()
    for r in rows:
        grouped.setdefault(r.get("strategy", "UNKNOWN"), []).append(r)
    return grouped


def print_summary_table(grouped):
    print("\n=== Scenario / Strategy Summary ===")
    header = (
        f"{'Name':32s} | {'n':>4s} | {'avg_t':>6s} | {'med_t':>6s} | {'p90_t':>6s} | "
        f"{'surv%':>5s} | {'lvl':>4s} | {'kills':>7s} | {'avgDPS':>6s} | {'pkDPS':>6s} | "
        f"{'acc%':>5s} | {'crit%':>5s} | {'cap_s':>5s} | {'maxEnt':>6s}"
    )
    print(header)
    print("-" * len(header))
    summaries = {}
    for name, rs in grouped.items():
        s = summarize_group(rs)
        summaries[name] = s
        print(
            f"{name:32s} | {s['n']:4d} | {s['avg_t']:5.1f}s | {s['med_t']:5.1f}s | {s['p90_t']:5.1f}s | "
            f"{s['surv_pct']:5.1f} | {s['avg_lvl']:4.1f} | {s['avg_kills']:7.1f} | {s['avg_dps']:6.1f} | "
            f"{s['avg_peak_dps']:6.1f} | {s['avg_acc']:5.1f} | {s['avg_crit']:5.1f} | "
            f"{s['avg_cap_s']:5.1f} | {s['max_ent']:6d}"
        )
    return summaries


def detect_solo_sweep(rows, grouped):
    if any(r.get("mode") == "SOLO_PERK_SWEEP" for r in rows):
        return True
    return "BASELINE" in grouped and any(SOLO_NAME_RE.match(k) for k in grouped)


def analyze_solo_sweep(grouped, summaries, perks_meta, cols):
    base = summaries.get("BASELINE")
    if base is None:
        print("\n[WARN] SOLO_PERK_SWEEP detected without BASELINE; skipping delta rankings.")
        return []

    per_perk = collections.defaultdict(dict)
    for name, rs in grouped.items():
        m = SOLO_NAME_RE.match(name)
        if not m:
            continue
        perk_id = m.group(1)
        lvl = int(m.group(2))
        prereq_id, prereq_lvl = m.group(3), m.group(4)

        ref_name = "BASELINE"
        ref = base
        if prereq_id and prereq_lvl:
            candidate_ref = f"{prereq_id}:L{prereq_lvl}"
            if candidate_ref in summaries:
                ref_name = candidate_ref
                ref = summaries[candidate_ref]

        s = summaries[name]
        per_perk[perk_id][lvl] = {
            "name": name,
            "summary": s,
            "rows": rs,
            "ref_name": ref_name,
            "dt": s["avg_t"] - ref["avg_t"],
            "dt_pct": pct_delta(s["avg_t"], ref["avg_t"]),
            "dk_pct": pct_delta(s["avg_kills"], ref["avg_kills"]),
            "d_lvl": s["avg_lvl"] - ref["avg_lvl"],
            "d_xp_coll": s["avg_xp_coll"] - ref["avg_xp_coll"],
        }

    flags = []
    by_rarity = collections.defaultdict(list)

    for perk_id, levels in per_perk.items():
        meta = perks_meta.get(perk_id, {"rarity": "UNKNOWN", "maxLevel": max(levels), "tags": set()})
        rarity = meta["rarity"]
        is_economy = "ECONOMY" in meta.get("tags", set())
        sorted_lvls = sorted(levels)
        max_lvl = sorted_lvls[-1]
        max_entry = levels[max_lvl]

        ded_str = ""
        metric_col = DEDICATED_PERK_METRIC.get(perk_id)
        if metric_col and metric_col in cols:
            avg_val = sum(fnum(r, metric_col) for r in max_entry["rows"]) / len(max_entry["rows"])
            ded_str = f" | {metric_col}={avg_val:.1f}"
            if avg_val <= 0.0:
                flags.append(
                    f"[DEAD_PERK] {perk_id} L{max_lvl}: dedicated metric '{metric_col}' averaged 0 across {len(max_entry['rows'])} runs"
                )

        if is_economy:
            if (
                perk_id not in DRAFT_ONLY_ECONOMY_PERKS
                and abs(max_entry["dt_pct"]) < 3.0
                and abs(max_entry["dk_pct"]) < 3.0
                and max_entry["d_lvl"] < 0.25
                and max_entry["d_xp_coll"] < 0.02
            ):
                flags.append(
                    f"[DEAD_PERK] {perk_id} L{max_lvl}: negligible economy & survival impact "
                    f"(dLvl={max_entry['d_lvl']:+.2f}, dXpColl={100*max_entry['d_xp_coll']:+.1f}%, dt={max_entry['dt_pct']:+.1f}%)"
                )
        else:
            for prev_l, cur_l in zip(sorted_lvls, sorted_lvls[1:]):
                prev_t = levels[prev_l]["summary"]["avg_t"]
                cur_t = levels[cur_l]["summary"]["avg_t"]
                if prev_t > 0 and (cur_t - prev_t) / prev_t < -0.05:
                    flags.append(
                        f"[NON_MONOTONIC_LEVEL] {perk_id}: L{cur_l} ({cur_t:.1f}s) < L{prev_l} ({prev_t:.1f}s) by >5%"
                    )

            if abs(max_entry["dt_pct"]) < 3.0 and abs(max_entry["dk_pct"]) < 3.0:
                flags.append(
                    f"[DEAD_PERK] {perk_id} L{max_lvl}: negligible impact (dt={max_entry['dt_pct']:+.1f}%, dkills={max_entry['dk_pct']:+.1f}%)"
                )

        by_rarity[rarity].append((perk_id, levels, max_lvl, max_entry, is_economy, ded_str))

    print(
        f"\n=== Solo Perk Sweep Rankings by Rarity (vs BASELINE avg_t={base['avg_t']:.1f}s, kills={base['avg_kills']:.1f}) ==="
    )
    ordered_rarities = [r for r in RARITY_ORDER if r in by_rarity] + [
        r for r in sorted(by_rarity) if r not in RARITY_ORDER
    ]
    for rarity in ordered_rarities:
        entries = sorted(by_rarity[rarity], key=lambda e: e[3]["dt_pct"], reverse=True)
        non_econ_dts = [e[3]["dt"] for e in entries if not e[4]]
        med_dt = statistics.median(non_econ_dts) if non_econ_dts else 0.0
        print(f"\n-- {rarity} (n={len(entries)}, median non-econ max-level dt={med_dt:+.1f}s) --")
        for perk_id, levels, max_lvl, max_entry, is_economy, ded_str in entries:
            lvl_parts = [
                f"L{lvl}:{levels[lvl]['dt']:+5.1f}s({levels[lvl]['dt_pct']:+5.1f}%)"
                for lvl in sorted(levels)
            ]
            ref_note = f" [vs {max_entry['ref_name']}]" if max_entry["ref_name"] != "BASELINE" else ""
            econ_note = (
                f" | dLvl={max_entry['d_lvl']:+.2f} xpColl={100*max_entry['summary']['avg_xp_coll']:.1f}%"
                if is_economy
                else ""
            )
            print(
                f"  {perk_id:20s} | maxL{max_lvl} dkills={max_entry['dk_pct']:+5.1f}% | "
                + "  ".join(lvl_parts)
                + econ_note
                + ded_str
                + ref_note
            )
            if not is_economy and med_dt > 5.0:
                if max_entry["dt"] > 1.8 * med_dt:
                    flags.append(
                        f"[OUTLIER_POWER] {perk_id} ({rarity} L{max_lvl}): dt={max_entry['dt']:+.1f}s > 1.8x rarity median ({med_dt:+.1f}s)"
                    )
                elif max_entry["dt"] < 0.3 * med_dt:
                    flags.append(
                        f"[OUTLIER_POWER] {perk_id} ({rarity} L{max_lvl}): dt={max_entry['dt']:+.1f}s < 0.3x rarity median ({med_dt:+.1f}s)"
                    )

    return flags


def print_matrix_deltas(summaries):
    base = summaries.get("BASELINE")
    if base is None or len(summaries) <= 1:
        return
    print(f"\n=== Scenario Matrix vs BASELINE (avg_t={base['avg_t']:.1f}s, kills={base['avg_kills']:.1f}) ===")
    header = (
        f"{'Scenario':32s} | {'avg_t':>6s} | {'dt':>7s} | {'dt%':>7s} | {'dkills%':>7s} | "
        f"{'dPkDPS%':>7s} | {'cap_s':>5s} | {'maxEnt':>6s}"
    )
    print(header)
    print("-" * len(header))
    items = [
        (name, s, s["avg_t"] - base["avg_t"], pct_delta(s["avg_t"], base["avg_t"]))
        for name, s in summaries.items()
        if name != "BASELINE"
    ]
    items.sort(key=lambda x: x[3], reverse=True)
    for name, s, dt, dt_pct in items:
        dk_pct = pct_delta(s["avg_kills"], base["avg_kills"])
        dpk_pct = pct_delta(s["avg_peak_dps"], base["avg_peak_dps"])
        print(
            f"{name:32s} | {s['avg_t']:5.1f}s | {dt:+6.1f}s | {dt_pct:+6.1f}% | {dk_pct:+6.1f}% | "
            f"{dpk_pct:+6.1f}% | {s['avg_cap_s']:5.1f} | {s['max_ent']:6d}"
        )


def analyze_draft_perks(rows, perks_meta, cols):
    draft_rows = [
        r for r in rows
        if r.get("strategy") not in ("NO_PERKS", "SKIP_ALL", "BASELINE")
        and r.get("mode", "STRATEGIES") == "STRATEGIES"
    ]
    if not draft_rows:
        return []

    perk_runs = collections.defaultdict(list)
    for r in draft_rows:
        hist = r.get("perk_history", "")
        if not hist:
            continue
        seen_in_run = set()
        for token in hist.split(";"):
            token = token.strip()
            if not token or token in ("SKIP", "NO_PERK"):
                continue
            if token.startswith("START:"):
                token = token[len("START:"):]
            perk_id = token.split(":")[0]
            if perk_id not in seen_in_run:
                seen_in_run.add(perk_id)
                perk_runs[perk_id].append(r)

    if not perk_runs:
        return []

    flags = []
    print("\n=== Per-Perk Observational Summary (across draft runs; subject to pick/survivorship bias) ===")
    print(f"{'Perk':20s} | {'Rarity':10s} | {'Picks':>5s} | {'avg_t':>6s} | {'kills':>7s} | {'Dedicated Metric'}")
    print("-" * 82)
    ordered = sorted(
        perk_runs.items(),
        key=lambda kv: sum(fnum(r, "survival_time") for r in kv[1]) / len(kv[1]),
        reverse=True,
    )
    for perk_id, rs in ordered:
        n = len(rs)
        rarity = perks_meta.get(perk_id, {}).get("rarity", "?")
        avg_t = sum(fnum(r, "survival_time") for r in rs) / n
        avg_k = sum(fnum(r, "kill_count") for r in rs) / n
        ded = "-"
        metric_col = DEDICATED_PERK_METRIC.get(perk_id)
        if metric_col and metric_col in cols:
            avg_v = sum(fnum(r, metric_col) for r in rs) / n
            ded = f"{metric_col}={avg_v:.2f}"
            if n >= 20 and avg_v <= 0.0:
                flags.append(f"[DEAD_PERK] {perk_id}: picked {n} times but {metric_col} averaged 0")
        print(f"{perk_id:20s} | {rarity:10s} | {n:5d} | {avg_t:5.1f}s | {avg_k:7.1f} | {ded}")

    return flags


def collect_global_flags(cols, summaries):
    flags = []
    has_cap_cols = "seconds_at_enemy_cap" in cols
    has_ent_cols = "max_total_entities" in cols

    for name, s in summaries.items():
        if "hit_min_fire_cooldown_cap" in cols and s["cd_cap_rate"] > 0.25:
            flags.append(
                f"[CAP_REACHED] {name}: {100.0 * s['cd_cap_rate']:.0f}% runs reached minFireCooldown cap"
            )
        if "hit_crit_chance_cap" in cols and s["crit_cap_rate"] > 0.25:
            flags.append(
                f"[CAP_REACHED] {name}: {100.0 * s['crit_cap_rate']:.0f}% runs reached critChanceCeiling cap"
            )
        if "trail_cap_hits" in cols and s["avg_trail_cap"] > 100.0:
            flags.append(
                f"[CAP_WASTED] {name}: avg trail_cap_hits={s['avg_trail_cap']:.1f} (>100)"
            )
        if has_cap_cols and (s["avg_cap_s"] > 30.0 or s["max_cap_s"] > 60.0):
            flags.append(
                f"[ENEMY_CAP_STALL] {name}: avg_cap={s['avg_cap_s']:.1f}s, max_cap={s['max_cap_s']:.1f}s"
            )
        if has_ent_cols and (s["max_ent"] > 1500 or s["max_xp_orbs"] > 800 or s["max_bullets"] > 400):
            flags.append(
                f"[ENTITY_BOMB] {name}: maxEnt={s['max_ent']}, maxXpOrbs={s['max_xp_orbs']}, maxBullets={s['max_bullets']}"
            )
    return flags


def cmd_report(args):
    rows = load_csv(args.csv)
    if not rows:
        print("CSV is empty:", args.csv)
        return 1
    cols = set(rows[0].keys())
    perks_meta = load_perks_meta(args.perks)
    grouped = group_by_strategy(rows)
    summaries = print_summary_table(grouped)

    flags = []
    if detect_solo_sweep(rows, grouped):
        flags.extend(analyze_solo_sweep(grouped, summaries, perks_meta, cols))
    else:
        if "BASELINE" in summaries and len(summaries) > 1:
            print_matrix_deltas(summaries)
        flags.extend(analyze_draft_perks(rows, perks_meta, cols))

    flags.extend(collect_global_flags(cols, summaries))

    print("\n=== Anomaly Flags ===")
    if not flags:
        print("  None detected.")
    else:
        for f in flags:
            print("  " + f)
    return 0


def cmd_diff(args):
    before_rows = load_csv(args.before)
    after_rows = load_csv(args.after)
    if not before_rows or not after_rows:
        print("Both CSV files must be non-empty.")
        return 1

    before_g = group_by_strategy(before_rows)
    after_g = group_by_strategy(after_rows)
    common = [k for k in before_g if k in after_g]
    if not common:
        print("No matching strategy/scenario names between the two CSV files.")
        return 1

    before_seeds = {r.get("seed") for r in before_rows if r.get("seed")}
    after_seeds = {r.get("seed") for r in after_rows if r.get("seed")}
    shared_seeds = len(before_seeds & after_seeds)
    print(
        f"\n=== Diff: {args.before} -> {args.after} | matched={len(common)} scenarios | shared_seeds={shared_seeds} ==="
    )

    diffs = []
    for name in common:
        b = summarize_group(before_g[name])
        a = summarize_group(after_g[name])
        dt = a["avg_t"] - b["avg_t"]
        diffs.append((
            name, b, a, dt,
            pct_delta(a["avg_t"], b["avg_t"]),
            pct_delta(a["avg_kills"], b["avg_kills"]),
            pct_delta(a["avg_peak_dps"], b["avg_peak_dps"]),
        ))

    diffs.sort(key=lambda item: abs(item[4]), reverse=True)
    header = (
        f"{'Name':32s} | {'before':>6s} | {'after':>6s} | {'dt':>7s} | {'dt%':>7s} | "
        f"{'dSurv%':>6s} | {'dkills%':>7s} | {'dAcc%':>6s} | {'dPkDPS%':>7s} | {'dMaxEnt':>7s}"
    )
    print(header)
    print("-" * len(header))
    for name, b, a, dt, dt_pct, dk_pct, dpk_pct in diffs:
        d_surv = a["surv_pct"] - b["surv_pct"]
        d_acc = a["avg_acc"] - b["avg_acc"]
        d_ent = a["max_ent"] - b["max_ent"]
        print(
            f"{name:32s} | {b['avg_t']:5.1f}s | {a['avg_t']:5.1f}s | {dt:+6.1f}s | {dt_pct:+6.1f}% | "
            f"{d_surv:+6.1f} | {dk_pct:+6.1f}% | {d_acc:+6.1f} | {dpk_pct:+6.1f}% | {d_ent:+7d}"
        )
    return 0


def main():
    parser = argparse.ArgumentParser(description="Analyze and diff BalanceRunner CSV reports.")
    sub = parser.add_subparsers(dest="cmd", required=True)

    p_rep = sub.add_parser("report", help="Summarize and flag anomalies in a CSV report")
    p_rep.add_argument("csv", help="Path to CSV report")
    p_rep.add_argument("--perks", default="assets/data/perks2.json", help="Path to perks2.json")

    p_diff = sub.add_parser("diff", help="Compare before/after CSV reports")
    p_diff.add_argument("before", help="Baseline (before) CSV")
    p_diff.add_argument("after", help="Updated (after) CSV")

    args = parser.parse_args()
    if args.cmd == "report":
        return cmd_report(args)
    if args.cmd == "diff":
        return cmd_diff(args)
    return 1


if __name__ == "__main__":
    sys.exit(main())
