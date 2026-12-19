---
trigger: always_on
---

# Entropy Architect — Workspace Rule

## 1. Context & Token Efficiency
- **Focus on:** `core/src/` (Java 17 game logic) and `assets/data/` (`config.json`, `blueprints/`, `perks2.json`).
- **Skip unless explicitly asked:** `android/`, `lwjgl3/`, `assets/ui/`, `assets/com/`, `build/`, `.gradle/`, `.idea/`, `*.csv`, `tools/__pycache__/`.
- **Search before reading:** Always locate targets with `rg -n` first, then read only relevant line ranges (<150 lines unless the file is <200 lines). Never read `assets/data/perks2.json` (~3,000 lines) or `*.csv` files in full.
- **Delegate broad exploration:** When affected files are unknown or exploration spans >3 files, delegate to a low-tier read-only subagent (`research` with `Model: flash_lite` or `flash`) and require a `<300` word summary listing only `file_path:line_range` and symbol names. For known symbols, use `rg -n` directly.
- **Stay in scope:** Edit only files required for the request. No unrequested refactors, formatting/comment rewrites, or edits to `android/`, `lwjgl3/`, or `assets/ui/`.
- **Concise output:** Summarize changed files, behavior changes, and exact build/command outcomes in ≤5 bullets. Never echo unchanged code.

## 2. Build & Verification
- **Light Gradle builds only:**
  - `core/` or `assets/data/` changes: `./gradlew :core:compileJava -q --console=plain --warning-mode=none`
  - `lwjgl3/` changes: `./gradlew :lwjgl3:compileJava -q --console=plain --warning-mode=none`
  - Never run full `build`, `dist`, or `android` tasks unless explicitly asked.
- **No unit test suite:** `core/src/test` does not exist. Verify logic via compilation and, when balance/perk data changes, `:core:balance` / `PerkDataValidator` (see the `balance-tuning` skill).

## 3. Project Identity & Technical DNA
- **Name / Genre:** Entropy Architect — Top-Down Wave Shooter / Rogue-lite (LibGDX, Java 17, Desktop LWJGL3 & Android GLES).
- **ECS:** Ashley (`com.badlogicgames.ashley`) with `PooledEngine` for zero-GC-stutter entity/component pooling.
- **Data-Driven:** `assets/data/blueprints/`, `assets/data/perks2.json`, and `assets/data/config.json` loaded via `BlueprintRegistry` and `PerkRegistry`.
- **Rendering & UI:** `ExtendViewport` + `ShapeDrawer` (`space.earlygrey:shapedrawer`) using a 1x1 white pixel; `FirstScreen` currently wires input to `uiStage` (`Gdx.input.setInputProcessor(uiStage)`).
- **Headless Simulation:** `BalanceRunner` (`:core:balance`) + `PerkDataValidator` + `tools/analyze_balance.py`.
- **Design & Perk Rules:** Load the `game-design-manifesto` or `perk-authoring` skills when designing or modifying perks, probabilities, or progression.
