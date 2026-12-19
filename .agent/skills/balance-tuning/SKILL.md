---
name: balance-tuning
description: >-
  Run headless BalanceRunner simulations and analyze CSV reports in Entropy
  Architect. Use when tuning perk/enemy balance, validating perks2.json, or
  comparing before/after simulation runs.
---

# Balance Tuning & Simulation Workflow

Never read raw `*.csv` simulation reports (`solo_after.csv`, `balance_report.csv`, etc.) directly — they are multi-megabyte files. Use `tools/analyze_balance.py` instead.

## 1. Run Headless Simulations
Use `-q --console=plain --warning-mode=none` to suppress Gradle noise:

```bash
# Quick help / available modes
./gradlew -q --console=plain --warning-mode=none :core:balance --args="--help"

# Default STRATEGIES mode
./gradlew -q --console=plain --warning-mode=none :core:balance --args="--mode STRATEGIES --runs 100"
```

* `BalanceRunner` runs `PerkDataValidator.validateAndReport(...)` before simulating; any validation error aborts the run.
* Full flag reference is in [BALANCE_RUNNER.md](../../../BALANCE_RUNNER.md) — search it with `rg -n` rather than reading the whole file.

## 2. Analyze or Diff CSV Reports
```bash
# Summarize a single CSV report
python3 tools/analyze_balance.py report balance_report.csv --perks assets/data/perks2.json

# Compare before/after runs
python3 tools/analyze_balance.py diff balance_report.csv balance_after.csv
```

## 3. Verify Java Changes
After any edit to `core/src/`, compile with:
```bash
./gradlew :core:compileJava -q --console=plain --warning-mode=none
```
