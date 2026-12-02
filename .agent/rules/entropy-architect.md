# Entropy Architect — Workspace Rule & Design Manifesto

## 1. Context & Token Efficiency
- **Focus on:** `core/src/` (Java 17 game logic) and `assets/data/` (JSON configs, perks, and blueprints).
- **Skip unless explicitly asked:** `android/`, `lwjgl3/`, `assets/ui/`, `assets/com/`, `build/`, `.gradle/`, `.idea/`.
- Root `build.gradle`, `core/build.gradle`, and `README.md` may be read when checking dependencies or build setup.

---

## 2. Project Identity & Technical DNA
- **Name:** Entropy Architect
- **Genre:** Top-Down Wave Shooter / Rogue-lite
- **Engine & Language:** LibGDX (Java 17), targeting Desktop (LWJGL3) and Android (GLES)
- **Architecture:**
  - **Ashley ECS** (`com.badlogicgames.ashley`) using `PooledEngine` for zero-GC-stutter entity/component management and Object Pooling.
  - **Data-Driven Design:** Blueprints (`assets/data/blueprints/`), perks (`assets/data/perks*.json`), and config (`assets/data/config.json`) loaded via registries (`BlueprintRegistry`, `PerkRegistry`).
  - **Rendering:** `ExtendViewport` for resolution independence + `ShapeDrawer` (`space.earlygrey:shapedrawer`) using a 1x1 white pixel for fast geometric rendering without texture swapping.
  - **Input:** `InputMultiplexer` unifying Desktop (WASD/mouse) and Android (touch joysticks).

---

## 3. Psychological & Design Manifesto

### Core Pillar: "The Jackpot Effect"
- **Variable Ratio Reinforcement:** Prioritize high variance over fixed rewards. The anticipation of a trigger matters more than the trigger itself.
- **Peak-End Theory:** Players judge a run by its most intense climax (e.g., a screen-clearing "Map Wipe") rather than average moment-to-moment play.
- **Input vs. Output Randomness:** Players choose their perks (**Input** — preserving agency), while perk triggers and chains are unpredictable (**Output** — delivering the "Miracle" feeling).

### Theoretical Frameworks
- **Self-Determination Theory (SDT):**
  - *Autonomy:* Build choices feel distinct and self-directed.
  - *Competence:* Mastery comes from managing and exploiting chaotic perk synergies.
- **Quantic Foundry Model:** Designed for **Excitement** and **Power** player profiles.
- **Emergent Complexity:** Fun emerges from simple, composable rules (e.g., 20% Ricochet + 10% Split) interacting in unscripted ways.

### Signature Mechanic: The Infinite Ricochet
- A geometric distribution model where a projectile has a probability $P$ to chain to a new target with **no hard cap**.

### Ethical Guardrails (Explicitly Rejected)
- **No Pseudo-Random Distribution (PRD):** No pity timers or hidden weighting. 20% means 20.00%.
- **No Dynamic Difficulty Adjustment (DDA):** Never secretly help a struggling player or punish a skilled one.
- **No Dark Patterns:** No near-miss animations, daily streaks, or engineered envy.
