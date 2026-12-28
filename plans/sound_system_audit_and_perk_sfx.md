# Entropy Architect — Sound System Audit, Reorganization Proposal & 43-Perk SFX Design

> **Scope:** Live implementation plan & progress tracker (Phase 1–3 + Phase 4 Code Wiring & Hybrid Sweeteners **complete**; awaiting optional sampled audio asset drop-in).  
> **Target Platform:** **Desktop (LWJGL3) only** — no Android or mobile targets. `ProceduralSoundSynth` (`InMemoryWavHandle`) is natively supported at startup with zero disk overhead and zero runtime GC.  
> **Aesthetic Direction:** Realistic, juicy **Victorian / Steampunk** (pressurized steam, brass valves, heavy iron, clockwork ratchets, black powder/cordite, Tesla coils, crystalline glass/ice — no chiptune/pixel-art bleeps).  
> **Sampled vs. Procedural Policy:** **Procedural-Skewed (Acoustic-First)** — use **Procedural** (44.1 kHz in-memory Java DSP: modal resonators, swept bandpass noise, FM/impulse trains, pitch-enveloped sub-bass) for steam/air/hiss/whooshes, Tesla/electricity/dynamos/energy beams, metallic pings/bells/clockwork ticks/ricochets, sub-bass punches/heartbeats, variable-flight projectiles (`seeker_barrage`), and per-shot micro-sweeteners; reserve **Sampled** for hero firearms/black-powder blasts, chaotic shatter/shrapnel/crunch, and characterful physical Foley.

---

## 0. Implementation Progress Tracker

### Phase 1 — Folder Cleanup & Catalog Refactor (Section 3.1–3.5)
- [x] Reorganize `assets/sounds/` into `sampled/{weapons,enemies,combat,perks,ui}/` (15 files renamed to canonical clip IDs) and `ai/{weapons,enemies,combat,perks,ui}/` (48 files), deleting `.DS_Store` and empty legacy subfolders.
- [x] Archive 5 rejected/unused files outside `assets/` (`audio_archive/rejected/`: 2, `audio_archive/unused/`: 3 including retired `gun_missile_barrage_shot_01.wav`).
- [x] Refactor `SoundCatalog.java`: explicit `sounds/sampled/` > `sounds/ai/` > procedural fallback priority (with flat-root fallback), `IGNORE_TOKENS` covering both `"DONT USE"` and `"DO NOT USE"`, anti-repeat `pickVariant()`, and updated startup log wording.
- [x] Clean up `assets/data/sounds.json`: cleared `stockAliases` to `{}` and repointed `seeker_launch` / `seeker_impact` to `proc_seeker_launch` / `proc_seeker_hit`.
- [x] Update `build.gradle` `generateAssetList` to exclude dotfiles (`**/.*`) and regenerate `assets/assets.txt` (`63` sound entries, `0` bad entries; `:core:compileJava` green).
- [ ] *(Optional)* Filter shadowed `sounds/ai/` files out of `assets/assets.txt` during release builds.

### Phase 2 — Per-Shot Audio Variation System (Section 3.6)
- [x] Anti-repeat variant selection (`ClipBank.lastIdx` in `SoundCatalog.java`).
- [x] Pitch anti-cluster (`cueLastPitch` + `minPitchDelta`), `defaultVolumeJitter` / per-layer `volumeJitter`, and `delayJitterMs` in `SoundConfig.java` & `LibGdxAudioService.java`.
- [x] Procedural micro-sweetener layers (`proc_shotgun_sweetener`, `proc_minigun_sweetener`, `proc_hit_sweetener`, 4 seeded variants each) in `ProceduralSoundSynth.java` + `sounds.json` tuning (`wall_of_lead_shotgun`, `minigun_shot`, `enemy_hit_light`/`heavy`, `basic_rifle`, `railgun_shot`, `siege_shot`, `perk_overcharge`).

### Phase 3 — Procedural Synthesis Waves (Section 4.4C)
- [x] Add reusable DSP primitives (Chamberlin SVF, seeded RNG, peak normalizer) & multi-variant seeded banks (`synthesizeVariants`) in `ProceduralSoundSynth.java` + `SoundCatalog.java`.
- [x] **Wave 3A — Procedural Seeker Barrage (3-stage per projectile):** `proc_seeker_launch` (4 vars, one-shot in `WeaponSystem`), `proc_seeker_midflight` (4 vars, `seeker_midflight` cue + `BulletRangeSystem` hook at arming distance), `proc_seeker_hit` (4 vars), `proc_seeker_dud` (3 vars, `seeker_dud_impact` cue + `ProjectileImpactSystem` unarmed branch).
- [x] **Wave 3B — Procedural silent placeholders:** `combat_ricochet` (`proc_combat_ricochet`, 4 vars) and `player_dodge` (`proc_player_dodge`, 3 vars).
- [x] **Wave 3C — Remaining procedural perks, loops & ticks:** 33 clips in `ProceduralPerkSynths.java` (10 modal metal/clockwork/glass/chimes, 8 swept steam/air/frost/fire bursts, 5 seamless crossfaded loops, 10 electrical/FM/sub-bass punches) with all 30 new `SoundCue` entries, `sounds.json` configs, and ECS hooks wired (`overcharge`, `rampage`, `pain_engine`, `last_stand`, `bloodthirst`, `soul_harvest`, `bullet_trail`, `railgun_charge_loop`/`lock`, `minigun_overheat_loop`, `siege_undeploy`, `iron_plates` recharge/CDR, `cheat_death` expire/ready, `assassins_mark` acquire/focus/expire, `pinball_wizard`, `cryo_chill`, `omega_protocol` prism/lance/reactor).

### Phase 4 — Sampled SFX Wiring & Asset Drop-In (Section 4.4A–B)
- [x] **Code wiring & remaining hybrid sweeteners (DONE):** Added 4 hybrid procedural clips (`proc_railgun_sub` full-charge only, `proc_iron_plates_sub`, `proc_cheat_death_sub`, `proc_lightning_stun`), 27 new `SoundCue` entries (`72 → 99`), `sounds.json` definitions, and all ECS/UI hooks (`WeaponSystem`, `SiegeProtocolSystem`, `CannonImpactHitEffect` with `hasCue` fallback to `PERK_EXPLOSION`, `CryoHitEffect`, `ChainLightningHitEffect`, `CollisionSystem`, `RetaliationSystem`, `PerkCooldownSystem`, `DeathBlossomSystem`, `OmegaProtocolSystem`, `LuckyStrikesHitEffect`, `OnKillSystem`, `LevelUpUIBuilder`, `PierceContinuationRule`).
- [x] **Phase 4 review & dead-code cleanup (DONE):** Removed dormant `playTracked`/`stopTracked`/`flightSoundHandle` scaffolding (−138 net lines across 10 files), gated `PERK_LIGHTNING_STUN` / `PERK_CRYO_FREEZE` (and `cryoFreezeProcs`) on actual `applyStun`/`applyFreeze` success, fixed `proc_iron_plates_sub` DC offset, and hoisted `SHOTGUN_SHELL_LOAD` out of the reload loop.
- [ ] **Sampled asset drop-in — Wave 4A (non-perk silent cues):** `enemy_death_light`, `level_up`, `perk_select`, `enemy_gunner_fire`.
- [ ] **Sampled asset drop-in — Wave 4B (perk silent placeholders):** `perk_cryo_shatter`, `perk_cheat_death`, `siege_deploy_anchor`, `siege_repulse_blast`.
- [ ] **Sampled asset drop-in — Wave 4C (remaining hero weapons, perks & UI Foley):** see Ready-to-Drop Checklist in Section 4.4B below.

---

## 1. Sound System Architecture Overview

Entropy Architect's runtime audio engine lives under `core/src/main/java/com/karatesan/game/audio/` and is configured by [`assets/data/sounds.json`](file:///Users/maciej_gomulec/Documents/Project_Game_libgdx/assets/data/sounds.json).

### 1.1 Clip Resolution Priority (`SoundCatalog.java`)

At startup, `SoundCatalog` loads every `clip` referenced across all cues in `sounds.json` using a strict **4-tier priority chain**:

1. **Root `assets/sounds/` matching `stockAliases`** (`sounds.json:18-23`) — lets downloaded stock samples override canonical clip IDs without renaming.
2. **Root `assets/sounds/` matching canonical `clipId`** — exact stem match or `<prefix>_<digits>` (case-insensitive).
3. **Subfolders (`combat/`, `enemies/`, `perks/`, `ui/`, `weapons/`)** — searched **only if tiers 1 & 2 found zero root matches** (AI-generated fallback bank).
4. **Procedural Synthesis (`ProceduralSoundSynth.java`)** — if no file matched on disk, bakes a 44.1 kHz 16-bit mono WAV in memory via `InMemoryWavHandle` (natively supported on Desktop LWJGL3 with zero runtime GC).

Files whose names start with `.` or contain `"DONT USE"` (case-insensitive) are skipped (`SoundCatalog.java:19,231-237`).

### 1.2 Mixing & Runtime Controls (`LibGdxAudioService.java` / `SoundConfig.java`)

| Setting | Value (`sounds.json`) | Purpose |
| :--- | :---: | :--- |
| `spatialEnabled` | `true` | Stereo pan + distance attenuation on world-space cues |
| `maxPan` / `minAttenuation` / `falloffRadiusMultiplier` | `0.65` / `0.25` / `1.55` | Spatial falloff shaping |
| `globalMaxPlaysPerWindow` / `globalWindowMs` | `12` / `100 ms` | Global voice throttle preventing horde distortion |
| `footstepDistance` | `72.0` | World units between `player_step` triggers (`AudioSystem.java`) |
| `xpStreakPitchBase` / `Step` / `Max` (`ResetSeconds`) | `0.95` / `+0.04` / `1.35` (`0.5s`) | Escalating XP pickup chime pitch |
| `ricochetPitchBase` / `Step` / `Max` | `0.98` / `+0.06` / `1.35` | Escalating bounce pitch for `combat_ricochet` |
| `minPitchJitter` | `0.05` | Minimum pitch spread on narrow ranges (skipped on `UI` channel cues so fanfares stay on-pitch) |
| `defaultVolumeJitter` / `minPitchDelta` | `0.06` / `0.03` | Per-shot volume variation (skipped on `UI`) and anti-cluster minimum pitch gap |

Per-cue controls include `channel` (`SFX` default, or `UI`), `priority` (`LOW`, `NORMAL`, `HIGH`, `CRITICAL`), `spatial`, `minIntervalMs`, `maxVoices`, and multi-layer `layers[]` with `delayMs`, `volume`, `pitchMin`, and `pitchMax`. Dynamic loops (`railgun_charge_loop`, `minigun_overheat_loop`) are driven by `AudioService.syncLoop(...)` (`AudioSystem.java:99-100`).

### 1.3 Audit Metrics Snapshot

| Metric | Count | Size / Notes |
| :--- | :---: | :--- |
| Defined cues (`SoundCue.java` / `sounds.json`) | **40** | 4 two-layer weapon cues (`basic_rifle`, `wall_of_lead_shotgun`, `railgun_shot`, `siege_shot`) |
| Total layer entries / unique `clipId`s | **44 / 44** | Every layer currently uses a unique `clipId` |
| Active **Sampled** (root) clips | **9** | **15** files on disk (4 via `stockAliases`, 5 direct) |
| Active **AI-Generated** (subfolder) clips | **21** | **39** unique files on disk (`gun_siege_boom_01.wav` is shared by `seeker_impact` and `siege_shot`) |
| Active **Procedural** clips | **5** | All 5 `perk_chaos_*` clips via `ProceduralSoundSynth.java` (native in-memory PCM) |
| **Missing** (silent placeholder) clips | **9** | Wired in `sounds.json` & code, zero files and no synth case |
| **Shadowed AI-Generated** files | **10** | **1.22 MB** — overridden by root sampled files but still packaged |
| **Unused / Rejected** audio files | **4** | **0.33 MB** — 1 `DONT USE`, 1 `DO NOT USE` (typo bypasses filter), 2 unreferenced `gore_*.mp3` |
| OS metadata files (`.DS_Store`) | **2** | **0.02 MB** (`assets/sounds/.DS_Store`, `assets/sounds/weapons/.DS_Store`) |
| **Total `assets/sounds/` footprint** | **70 files** | **8.92 MB** (54 `.wav` = 7.76 MB, 14 `.mp3` = 1.14 MB, 2 `.DS_Store`); **68** entries in `assets/assets.txt` |

---

## 2. Current Sound Inventory (Complete Audit)

### 2.1 Active Sampled Sounds (Root `assets/sounds/` — 9 Clip IDs, 15 Files)

| Cue Key (`SoundCue`) | Clip ID | Match Mode | Active File(s) | Callsite(s) & Gameplay Event |
| :--- | :--- | :--- | :--- | :--- |
| `basic_rifle` (`BASIC_RIFLE`) — *Layer 2* | `gun_basic_steam` | Alias: `gun_basic_shot` | `sounds/gun_basic_shot_01.wav`, `sounds/gun_basic_shot_03.wav` | `WeaponSystem.java:390` — default rifle steam-shot release (15 ms after mech layer) |
| `wall_of_lead_shotgun` (`SHOTGUN`) — *Layer 1* | `gun_shotgun_blast` | Alias: `gun_shotgun_shot` | `sounds/gun_shotgun_shot_01.wav` | `WeaponSystem.java:383` — Wall of Lead shotgun blast (pitch `-0.03 * (lvl - 1)`) |
| `railgun_shot` (`RAILGUN_SHOT`) — *Layer 1* | `gun_railgun_crack` | Alias: `gun_railgun_shot` | `sounds/gun_railgun_shot_01.mp3`, `sounds/gun_railgun_shot_02.mp3` | `WeaponSystem.java:386` → `LibGdxAudioService.java:221` — railgun release crack (vol scaled by charge) |
| `player_step` (`PLAYER_STEP`) | `player_step` | Alias: `step` | `sounds/step_01.wav`, `sounds/step_02.mp3` | `AudioSystem.java:116` — distance-triggered footsteps every `72.0` units |
| `enemy_hit_light` (`ENEMY_HIT_LIGHT`) | `enemy_hit_light` | Direct | `sounds/enemy_hit_light_01.mp3` | `CombatFeedbackSystem.java:100` — spatial light hit on non-heavy enemy |
| `enemy_hit_heavy` (`ENEMY_HIT_HEAVY`) | `enemy_hit_heavy` | Direct | `sounds/enemy_hit_heavy_01.mp3` | `CombatFeedbackSystem.java:99` — spatial heavy hit on armored/heavy enemy |
| `perk_explosion` (`PERK_EXPLOSION`) | `perk_explosion` | Direct | `sounds/perk_explosion_01.mp3`, `_02.mp3`, `_03.mp3` | `ExplosionHitEffect.java:43` (`explosive_rounds`), `CannonImpactHitEffect.java:70` (`siege_protocol` shell AoE), `OnKillSystem.java:109` (`chain_reaction`) |
| `perk_lightning` (`PERK_LIGHTNING`) | `perk_lightning` | Direct | `sounds/perk_lightning_01.mp3`, `_02.mp3` | `ChainLightningHitEffect.java:137` — `static_overload` chain lightning arc |
| `wave_start` (`WAVE_START`) | `wave_start` | Direct | `sounds/wave_start.mp3` | `SessionTimerSystem.java:36` — UI horn/announcement on new wave start |

### 2.2 Active AI-Generated Sounds (Subfolders — 21 Clip IDs, 39 Unique Files)

| Cue Key (`SoundCue`) | Clip ID | Folder | Active File(s) | Callsite(s) & Gameplay Event |
| :--- | :--- | :--- | :--- | :--- |
| `basic_rifle` (`BASIC_RIFLE`) — *Layer 1* | `gun_basic_mech` | `weapons/` | `gun_basic_mech_01.wav`, `_02.wav`, `_04.wav` | `WeaponSystem.java:390` — mechanical bolt/trigger snap before steam shot |
| `wall_of_lead_shotgun` (`SHOTGUN`) — *Layer 2* | `gun_shotgun_mech` | `weapons/` | `gun_shotgun_mech_01.wav`, `_04.wav` | `WeaponSystem.java:383` — shotgun pump/rack (95 ms delay) |
| `minigun_shot` (`MINIGUN_SHOT`) | `gun_minigun_shot` | `weapons/` | `gun_minigun_shot_01.wav` *(single)* | `WeaponSystem.java:385` — Gatling Core shot (`+0.08` pitch in redline) |
| `minigun_overheat_loop` (`MINIGUN_OVERHEAT_LOOP`) | `gun_minigun_overheat_loop` | `weapons/` | `gun_minigun_overheat_loop_02.wav`, `_04.wav` | `AudioSystem.java:100` — continuous loop while `ws.overheated` |
| `railgun_charge_loop` (`RAILGUN_CHARGE_LOOP`) | `gun_railgun_charge_loop` | `weapons/` | `gun_railgun_charge_loop_04.wav` *(single)* | `AudioSystem.java:99` — continuous pitch-swept loop while `ws.isCharging` |
| `railgun_shot` (`RAILGUN_SHOT`) — *Layer 2* | `gun_railgun_ring` | `weapons/` | `gun_railgun_ring_02.wav`, `_04.wav` | `WeaponSystem.java:386` → `LibGdxAudioService.java:221` — resonant ring tail (20 ms delay) |
| `seeker_launch` (`SEEKER_LAUNCH`) | `gun_missle_barrage_shot` *(typo)* | `weapons/` | `gun_missle_barrage_shot_01.wav` *(single)* | `WeaponSystem.java:488` — tracked per-missile salvo launch |
| `seeker_impact` (`SEEKER_IMPACT`) | `gun_siege_boom_01` *(pinned)* | `weapons/` | `gun_siege_boom_01.wav` *(shared)* | `ProjectileImpactSystem.java:129` — spatial armed seeker detonation |
| `siege_shot` (`SIEGE_SHOT`) — *Layer 1* | `gun_siege_boom` | `weapons/` | `gun_siege_boom_01..04.wav` | `WeaponSystem.java:387` — Siege Protocol artillery cannon boom |
| `siege_shot` (`SIEGE_SHOT`) — *Layer 2* | `gun_siege_recoil` | `weapons/` | `gun_siege_recoil_04.wav` *(single)* | `WeaponSystem.java:387` — heavy breech recoil slide (55 ms delay) |
| `siege_mine_explode` (`SIEGE_MINE_EXPLODE`) | `siege_mine_explode` | `weapons/` | `siege_mine_explode_01.wav`, `_02.wav` | `SiegeProtocolSystem.java:161` — spatial proximity mine detonation |
| `enemy_death_heavy` (`ENEMY_DEATH_HEAVY`) | `enemy_death_heavy` | `enemies/` | `enemy_death_heavy_01.wav`, `_04.wav` | `OnDeathSystem.java:70` — spatial heavy enemy death |
| `enemy_boiler_fuse` (`ENEMY_BOILER_FUSE`) | `enemy_boiler_fuse` | `enemies/` | `enemy_boiler_fuse_02.wav`, `_04.wav` | `EnemySystem.java:220` — spatial Boiler enemy fuse telegraph |
| `enemy_boiler_explode` (`ENEMY_BOILER_EXPLODE`) | `enemy_boiler_explode` | `enemies/` | `enemy_boiler_explode_01.wav`, `_04.wav` | `BoilerDetonationSystem.java:66` — spatial Boiler detonation |
| `enemy_charger_windup` (`ENEMY_CHARGER_WINDUP`) | `enemy_charger_windup` | `enemies/` | `enemy_charger_windup_01.wav`, `_04.wav` | `EnemySystem.java:364` — spatial Charger rush telegraph |
| `combat_crit` (`COMBAT_CRIT`) | `combat_crit` | `combat/` | `combat_crit_01..04.wav` | `CombatFeedbackSystem.java:86,103` — spatial critical hit sting |
| `player_hurt` (`PLAYER_HURT`) | `player_hurt` | `combat/` | `player_hurt_01..03.wav` | `CombatFeedbackSystem.java:96` — player damage impact |
| `player_gameover` (`PLAYER_GAMEOVER`) | `player_gameover` | `combat/` | `player_gameover_04.wav` *(single)* | `GameStateSystem.java:104` — UI game-over stinger |
| `perk_overcharge` (`PERK_OVERCHARGE`) | `perk_overcharge` | `perks/` | `perk_overcharge_03.wav` *(single)* | `WeaponSystem.java:395` — Overcharge mega-shot trigger |
| `perk_iron_plates` (`PERK_IRON_PLATES`) | `perk_iron_plates` | `perks/` | `perk_iron_plates_03.wav`, `_04.wav` | `RetaliationSystem.java:78` — Iron Plates block + knockback pulse |
| `xp_pickup` (`XP_PICKUP`) | `xp_pickup` | `ui/` | `xp_pickup_04.wav` *(single)* | `PickupSystem.java:60` → `LibGdxAudioService.java:246` — streak-pitched XP pickup chime |

### 2.3 Active Procedurally Generated Sounds (`ProceduralSoundSynth.java` — 5 Clip IDs)

All 5 belong to **Chaos Theory** (`chaos_theory`). They are synthesized once at startup into 44.1 kHz 16-bit mono PCM inside an `InMemoryWavHandle` with zero disk I/O and zero runtime GC — natively supported on Desktop LWJGL3.

| Cue Key (`SoundCue`) | Clip ID | Synth Method (Duration) | Callsite & Gameplay Event |
| :--- | :--- | :--- | :--- |
| `perk_chaos_singularity` (`PERK_CHAOS_SINGULARITY`) | `proc_chaos_singularity` | `synthSingularityOpen()` (340 ms) | `ChaosAnomalyHitEffect.java:77` — gravity singularity vortex spawns |
| `perk_chaos_collapse` (`PERK_CHAOS_COLLAPSE`) | `proc_chaos_collapse` | `synthSingularityCollapse()` (340 ms) | `AnomalyZoneSystem.java:216` — singularity implodes |
| `perk_chaos_rift` (`PERK_CHAOS_RIFT`) | `proc_chaos_rift` | `synthChronoRiftOpen()` (360 ms) | `ChaosAnomalyHitEffect.java:77` — chrono rift anomaly spawns |
| `perk_chaos_warp` (`PERK_CHAOS_WARP`) | `proc_chaos_warp` | `synthWarpChargePing()` (130 ms) | `AnomalyZoneSystem.java:194` — bullet passes through chrono rift |
| `perk_chaos_paradox` (`PERK_CHAOS_PARADOX`) | `proc_chaos_paradox` | `synthParadoxDetonation()` (620 ms) | `ChaosAnomalyHitEffect.java:74` — Paradox double-wave detonation |

### 2.4 Missing / Silent Cues (9 Clip IDs Wired in `sounds.json` & Code, 0 Assets)

| Cue Key (`SoundCue`) | Clip ID | Callsite & Event | Impact |
| :--- | :--- | :--- | :--- |
| `siege_deploy` (`SIEGE_DEPLOY`) | `siege_deploy_repulse` | `SiegeProtocolSystem.java:105` — Siege anchor deploy + repulse shockwave | High (silent mode switch) |
| `enemy_death_light` (`ENEMY_DEATH_LIGHT`) | `enemy_death_light` | `OnDeathSystem.java:72,74` — standard enemy death (`+0.08` pitch variant) | **Critical** (most frequent death) |
| `enemy_gunner_fire` (`ENEMY_GUNNER_FIRE`) | `enemy_gunner_fire` | `EnemySystem.java:252` — ranged enemy shot telegraph | High (combat readability) |
| `combat_ricochet` (`COMBAT_RICOCHET`) | `combat_ricochet` | `RicochetContinuationRule.java:52` → `LibGdxAudioService.java:255` — bounce ping | High (`bouncing_chaos`, `pinball_wizard`) |
| `player_dodge` (`PLAYER_DODGE`) | `player_dodge` | `CombatFeedbackSystem.java:73` — `phase_shift` dodge evade | High (defensive feedback) |
| `perk_cryo_shatter` (`PERK_CRYO_SHATTER`) | `perk_cryo_shatter` | `OnKillSystem.java:177` — `cryo_shatter` ice-shard death burst | High (perk payoff) |
| `perk_cheat_death` (`PERK_CHEAT_DEATH`) | `perk_cheat_death` | `CheatDeathSystem.java:45` — lethal-hit failsafe save | **Critical** (rare clutch moment) |
| `level_up` (`LEVEL_UP`) | `level_up` | `GameStateSystem.java:100` — UI level-up fanfare | **Critical** (core loop milestone) |
| `perk_select` (`PERK_SELECT`) | `perk_select` | `LevelUpUIBuilder.java:256` — UI perk card confirmation | High (core loop click) |

### 2.5 Unused, Shadowed & Ignored Files in `assets/sounds/` (14 Audio Files + 2 `.DS_Store`)

#### A. Shadowed AI-Generated Files (10 files — 1.22 MB, overridden by root sampled files)
- `assets/sounds/enemies/enemy_hit_heavy_02.wav`, `_03.wav`, `_04.wav` (shadowed by root `enemy_hit_heavy_01.mp3`)
- `assets/sounds/perks/perk_explosion_01.wav`, `_03.wav` (shadowed by root `perk_explosion_01..03.mp3`)
- `assets/sounds/ui/wave_start_01.wav` (shadowed by root `wave_start.mp3`)
- `assets/sounds/weapons/gun_basic_steam_02.wav`, `_04.wav` (shadowed by root `gun_basic_shot_01.wav`, `_03.wav`)
- `assets/sounds/weapons/gun_railgun_crack_02.wav`, `_04.wav` (shadowed by root `gun_railgun_shot_01.mp3`, `_02.mp3`)

#### B. Ignored / Unreferenced Root Files (4 files — 0.33 MB)
- `assets/sounds/hit_flesh_01 - DONT USE.mp3` — skipped by `SoundCatalog` (`IGNORE_TOKEN = "DONT USE"`), **but still listed in `assets/assets.txt` and bundled**.
- `assets/sounds/gun_shotgun_shot_01.- DO NOT USEwav.wav` — **bypasses `IGNORE_TOKEN`** because it says `"DO NOT USE"` instead of `"DONT USE"`; only ignored accidentally by strict `<prefix>_<digits>` matching, **and still listed in `assets/assets.txt`**.
- `assets/sounds/gore_01.mp3`, `assets/sounds/gore_02.mp3` — unreferenced by any cue or alias in `sounds.json`, **still listed in `assets/assets.txt`**.

#### C. OS Metadata (2 files — 0.02 MB)
- `assets/sounds/.DS_Store`, `assets/sounds/weapons/.DS_Store` (skipped by `SoundCatalog` and `assets.txt`, should be deleted/gitignored).

### 2.6 System & Configuration Issues Found

1. **Broken ignore filter:** `SoundCatalog.IGNORE_TOKEN = "DONT USE"` misses `"DO NOT USE"` (`gun_shotgun_shot_01.- DO NOT USEwav.wav`).
2. **Release bloat in `assets/assets.txt`:** `build.gradle:34-49` (`generateAssetList`) blindly writes every file under `assets/`, packaging all 10 shadowed AI WAVs (1.22 MB) and all 4 rejected/unused files (0.33 MB) into builds — verified directly in `assets/assets.txt` (68 sound entries).
3. **Hardcoded single variant:** `seeker_impact` uses `"clip": "gun_siege_boom_01"` instead of its own canonical bank (`seeker_impact`), preventing variation and reusing a heavy artillery boom.
4. **Clip ID typo:** `gun_missle_barrage_shot` (`sounds.json:77` and `gun_missle_barrage_shot_01.wav`) misspells `missile`.
5. **`stockAliases` indirection debt:** 4 root stock samples use mismatched filenames (`gun_basic_shot`, `gun_shotgun_shot`, `gun_railgun_shot`, `step`), making overrides opaque.
6. **Mixed uncompressed WAV vs. MP3:** 54 `.wav` files account for **7.76 MB** (87% of total audio size). Converting finalized non-loop SFX to `.ogg` (or keeping short mono 44.1 kHz `.wav` for low-latency hits) keeps desktop JAR builds lean and consistent.
7. **Seeker Barrage flight-time mismatch:** Current sampled/AI clips (`gun_missle_barrage_shot_01.wav` + reused `gun_siege_boom_01.wav`) fight variable projectile flight durations and cut off abruptly on point-blank hits or timeouts — planned for replacement by a 3-stage procedural design (Section 4.1B).
8. **Single-variant & repetitive clips:** 7 active cues (`minigun_shot`, `railgun_charge_loop`, `seeker_launch`, `gun_siege_recoil`, `player_gameover`, `perk_overcharge`, `xp_pickup`) plus `wall_of_lead_shotgun`'s blast layer (`gun_shotgun_shot_01.wav`) have only 1 file, narrow pitch jitter (`0.93–1.03`), zero volume/delay jitter, and pure random picking — addressed by the Per-Shot Variation System (Section 3.6).

---

## 3. Proposed `assets/sounds/` Reorganization & Config Plan

### 3.1 Target Tiered Directory Layout — ✅ Done

Keep strict **Sampled > AI > Procedural** runtime priority while replacing flat root dumping with explicit tiers inside `assets/sounds/` and moving rejected/unused files **outside `assets/`** so they never ship in builds:

```text
assets/sounds/
  sampled/                    # Priority 1 — downloaded / recorded stock Foley (canonical clipId names)
    weapons/
    enemies/
    combat/
    perks/
    ui/
  ai/                         # Priority 2 — AI-generated fallback clips (shadowed safely by sampled/)
    weapons/
    enemies/
    combat/
    perks/
    ui/

audio_archive/                # OUTSIDE assets/ — never indexed in assets.txt or bundled in JAR
  rejected/                   # DONT USE / DO NOT USE takes kept only for reference
  unused/                     # Unreferenced experiments (e.g. gore_01/02.mp3, retired seeker clips)
```

*(Procedural cues stay baked in memory at startup via `ProceduralSoundSynth.java` — no on-disk `procedural/` folder needed on Desktop.)*

### 3.2 File-by-File Migration & Rename Table — ✅ Done

Renaming the 4 aliased sampled groups eliminates `stockAliases` completely.

| Current Path | Proposed Target Path | Action / Note |
| :--- | :--- | :--- |
| `assets/sounds/gun_basic_shot_01.wav`, `_03.wav` | `assets/sounds/sampled/weapons/gun_basic_steam_01.wav`, `_02.wav` | Rename to canonical clip ID (drops alias) |
| `assets/sounds/gun_shotgun_shot_01.wav` | `assets/sounds/sampled/weapons/gun_shotgun_blast_01.wav` | Rename to canonical clip ID (drops alias) |
| `assets/sounds/gun_railgun_shot_01.mp3`, `_02.mp3` | `assets/sounds/sampled/weapons/gun_railgun_crack_01.mp3`, `_02.mp3` | Rename to canonical clip ID (drops alias) |
| `assets/sounds/step_01.wav`, `step_02.mp3` | `assets/sounds/sampled/combat/player_step_01.wav`, `_02.mp3` | Rename to canonical clip ID (drops alias) |
| `assets/sounds/enemy_hit_light_01.mp3` | `assets/sounds/sampled/enemies/enemy_hit_light_01.mp3` | Move to tier |
| `assets/sounds/enemy_hit_heavy_01.mp3` | `assets/sounds/sampled/enemies/enemy_hit_heavy_01.mp3` | Move to tier |
| `assets/sounds/perk_explosion_01..03.mp3` | `assets/sounds/sampled/perks/perk_explosion_01..03.mp3` | Move to tier |
| `assets/sounds/perk_lightning_01..02.mp3` | `assets/sounds/sampled/perks/perk_lightning_01..02.mp3` | Move to tier |
| `assets/sounds/wave_start.mp3` | `assets/sounds/sampled/ui/wave_start_01.mp3` | Move & normalize index suffix |
| `assets/sounds/weapons/gun_missle_barrage_shot_01.wav` | `audio_archive/unused/gun_missile_barrage_shot_01.wav` | Retire from `assets/` — replaced by procedural `proc_seeker_launch` |
| `assets/sounds/weapons/*` (remaining active + shadowed) | `assets/sounds/ai/weapons/*` | Move to AI tier |
| `assets/sounds/enemies/*` (active + shadowed) | `assets/sounds/ai/enemies/*` | Move to AI tier |
| `assets/sounds/combat/*` | `assets/sounds/ai/combat/*` | Move to AI tier |
| `assets/sounds/perks/*` (active + shadowed) | `assets/sounds/ai/perks/*` | Move to AI tier |
| `assets/sounds/ui/*` (active + shadowed) | `assets/sounds/ai/ui/*` | Move to AI tier |
| `assets/sounds/hit_flesh_01 - DONT USE.mp3` | `audio_archive/rejected/hit_flesh_01.mp3` | Remove from `assets/` |
| `assets/sounds/gun_shotgun_shot_01.- DO NOT USEwav.wav` | `audio_archive/rejected/gun_shotgun_shot_01_bad.wav` | Remove from `assets/` |
| `assets/sounds/gore_01.mp3`, `gore_02.mp3` | `audio_archive/unused/gore_01.mp3`, `gore_02.mp3` | Archive (or repurpose for `enemy_death_light` / `assassins_mark`!) |
| `assets/sounds/.DS_Store`, `assets/sounds/weapons/.DS_Store` | *(delete)* | OS clutter |

### 3.3 Proposed `SoundCatalog.java` Discovery Logic — ✅ Done

Replace the root-vs-subfolder check (`afterPrefix.indexOf('/') < 0`) with explicit tier prefixes:

```java
private static final String SAMPLED_PREFIX = "sounds/sampled/";
private static final String AI_PREFIX = "sounds/ai/";
private static final String[] IGNORE_TOKENS = { "DONT USE", "DO NOT USE" };

// Partition discovered files by explicit tier instead of root depth:
if (path.startsWith(SAMPLED_PREFIX)) {
    sampledFiles.add(path);   // Priority 1 (all categories inside sampled/)
} else if (path.startsWith(AI_PREFIX)) {
    aiFiles.add(path);        // Priority 2 (used only when sampledFiles has 0 matches)
}
```

### 3.4 Proposed `sounds.json` Cleanup Snippet — ✅ Done

> **Status:** `stockAliases: {}`, repointing `seeker_launch` / `seeker_impact` to `proc_seeker_launch` / `proc_seeker_hit`, adding `seeker_midflight` / `seeker_dud_impact` (plus `SoundCue.java` entries), and adding variation jitter/sweetener settings are all **done**.

```diff
-  "stockAliases": {
-    "gun_basic_steam": ["gun_basic_shot"],
-    "gun_shotgun_blast": ["gun_shotgun_shot"],
-    "gun_railgun_crack": ["gun_railgun_shot"],
-    "player_step": ["step"]
-  },
+  "stockAliases": {},
```

And switch `seeker_*` to the new procedural 3-stage bank (adding `seeker_midflight` and `seeker_dud_impact` in `SoundCue.java`):

```diff
   "seeker_launch": {
     "layers": [
-      { "clip": "gun_missle_barrage_shot", "volume": 1.0, "pitchMin": 0.94, "pitchMax": 1.06 }
+      { "clip": "proc_seeker_launch", "volume": 0.90, "pitchMin": 0.90, "pitchMax": 1.12 }
     ]
   },
+  "seeker_midflight": {
+    "spatial": true,
+    "priority": "LOW",
+    "minIntervalMs": 60,
+    "maxVoices": 3,
+    "layers": [
+      { "clip": "proc_seeker_midflight", "volume": 0.45, "pitchMin": 0.92, "pitchMax": 1.10 }
+    ]
+  },
   "seeker_impact": {
     "layers": [
-      { "clip": "gun_siege_boom_01", "volume": 0.62, "pitchMin": 0.88, "pitchMax": 1.14 }
+      { "clip": "proc_seeker_hit", "volume": 0.72, "pitchMin": 0.88, "pitchMax": 1.14 }
     ]
   },
+  "seeker_dud_impact": {
+    "spatial": true,
+    "priority": "LOW",
+    "minIntervalMs": 50,
+    "maxVoices": 2,
+    "layers": [
+      { "clip": "proc_seeker_dud", "volume": 0.55, "pitchMin": 0.90, "pitchMax": 1.12 }
+    ]
+  },
```

### 3.5 Packaging Optimization (`build.gradle`) — 🟨 Partial

> **Status:** Dotfile exclusion (`**/.*`) and `assets/assets.txt` regeneration are **done**. Optional release-time filtering of shadowed `sounds/ai/` files is **pending**.

In `build.gradle:34-49` (`generateAssetList`), skip `.DS_Store` explicitly and, for release builds (Desktop JAR/dist), optionally filter out any `sounds/ai/` file whose canonical `<clipId>` already exists under `sounds/sampled/`. This keeps shadowed AI backups in version control while shaving **1.22+ MB** (and growing) off shipped binaries.

### 3.6 Per-Shot Audio Variation System (Fixing Repetitive Single-Clip Sounds)

Currently, `wall_of_lead_shotgun` uses a single blast file (`gun_shotgun_shot_01.wav`) with a tight pitch window (`0.93–1.03`), zero volume jitter, a fixed `95 ms` pump delay, and pure `MathUtils.random(...)` variant selection — so consecutive shots sound nearly identical. Apply this 3-part upgrade across **every** frequently triggered cue:

- [x] **Anti-repeat variant picker (`SoundCatalog.java`):** Track `lastVariantIdx` per `clipId` (and optionally a 2-slot ring when `variants.length >= 3`) so `pickVariant()` never plays the exact same take twice in a row.
- [x] **Pitch anti-cluster + volume & micro-delay jitter (`LibGdxAudioService.java` / `SoundConfig.java`):**
  - Widen pitch ranges on single-file clips (e.g., `±0.08–0.12` instead of `±0.04`).
  - Track `lastPitchByCue[cueOrdinal]` and enforce a minimum pitch delta (`minPitchDelta`, e.g., `0.03–0.04`) from the immediately preceding play so two consecutive shots never land on the same frequency.
  - Add per-play `volumeJitter` (`±8–10%`) to `LayerDef` / `MixSettings`.
  - Add `delayJitterMs` (`±10–15 ms`) on delayed secondary layers (`basic_rifle` steam layer, `wall_of_lead_shotgun` pump rack, `railgun_shot` ring, `siege_shot` recoil slide) so mechanical follow-ups feel organically operated rather than robotic.
- [x] **Procedural micro-sweetener layers (`ProceduralSoundSynth.java`):** Because Desktop LWJGL3 natively supports in-memory PCM, bake **3–4 seeded transient/air-crack/sub-punch variants** at startup for single-file sampled cues (starting with `wall_of_lead_shotgun`, `minigun_shot`, and `enemy_hit_light`/`heavy`) and blend one softly (`0.20–0.32` volume) underneath the sampled blast. Every shot gets a fresh acoustic bite even before sourcing additional `.wav` takes.

```json
// Example enhanced cue entry for wall_of_lead_shotgun (sounds.json)
"wall_of_lead_shotgun": {
  "priority": "HIGH",
  "minIntervalMs": 50,
  "maxVoices": 3,
  "layers": [
    { "clip": "gun_shotgun_blast", "volume": 1.00, "volumeJitter": 0.08, "pitchMin": 0.89, "pitchMax": 1.08 },
    { "clip": "proc_shotgun_sweetener", "volume": 0.28, "volumeJitter": 0.12, "pitchMin": 0.88, "pitchMax": 1.14 },
    { "clip": "gun_shotgun_mech", "delayMs": 95, "delayJitterMs": 14, "volume": 0.65, "volumeJitter": 0.10, "pitchMin": 0.92, "pitchMax": 1.07 }
  ]
}
```

---

## 4. Complete 43-Perk SFX Design Catalog (Victorian / Steampunk)

> [!NOTE]
> **Desktop-Only Audio Advantage:** Entropy Architect targets **Desktop (LWJGL3) only**. `ProceduralSoundSynth` (`core/src/main/java/com/karatesan/game/audio/ProceduralSoundSynth.java`) bakes 44.1 kHz 16-bit mono PCM into memory at startup with zero runtime GC, so **Procedural** and **Hybrid** cues (plus procedural per-shot sweetener variants) run natively with no WAV-baking or mobile cache workaround required.

### 4.0 Summary Dashboard (All 43 Perks)

Analyzed in parallel by 4 `Gemini Helium (High)` agents against `assets/data/perks2.json` and live ECS hooks in `core/src/`.

| Current Status | Count | Perks |
| :--- | :---: | :--- |
| **Implemented** | **4** | `explosive_rounds`, `chain_reaction`, `static_overload`, `chaos_theory` *(in-memory procedural)* |
| **Partially Implemented** *(missing asset or secondary triggers)* | **12** | `wall_of_lead`, `overcharge`, `railgun_tech`, `seeker_barrage`, `gatling_core`, `siege_protocol`, `bouncing_chaos`, `pinball_wizard`, `cryo_shatter`, `iron_plates`, `phase_shift`, `cheat_death` |
| **Not Implemented** | **14** | `lucky_strikes`, `assassins_mark`, `shrapnel_burst`, `bloodthirst`, `last_stand`, `juggernaut`, `pain_engine`, `shrapnel_carapace`, `jackpot`, `soul_harvest`, `rampage`, `bullet_trail`, `death_blossom`, `omega_protocol` |
| **No Dedicated SFX Needed** *(pure passive)* | **13** | `heavy_ordnance`, `bullet_hose`, `choke_tube`, `extended_barrel`, `depleted_uranium`, `surgical_precision`, `homing_instinct`, `thick_skin`, `second_wind`, `adrenaline_rush`, `supply_runner`, `scavenger`, `loaded_dice` |
| **Total** | **43** | 100% of `assets/data/perks2.json` covered |

#### Production Method Breakdown (Procedural-Skewed Split — All 43 Perks)

| Recommended Approach | Count | Perks |
| :--- | :---: | :--- |
| **Procedural** *(in-memory Java DSP)* | **12** | `seeker_barrage`, `chaos_theory`, `bouncing_chaos`, `pinball_wizard`, `phase_shift`, `bloodthirst`, `soul_harvest`, `overcharge`, `rampage`, `pain_engine`, `last_stand`, `bullet_trail` |
| **Hybrid** *(Sampled core + Procedural support)* | **6** | `railgun_tech`, `static_overload`, `iron_plates`, `cheat_death`, `omega_protocol`, `assassins_mark` |
| **Sampled** *(heavy physical stars)* | **12** | `wall_of_lead` *(+ `proc_shotgun_sweetener`)*, `gatling_core`, `siege_protocol`, `explosive_rounds`, `chain_reaction`, `shrapnel_burst`, `shrapnel_carapace`, `cryo_shatter`, `juggernaut`, `death_blossom`, `lucky_strikes`, `jackpot` |
| **No Dedicated SFX Needed** *(pure passive)* | **13** | `heavy_ordnance`, `bullet_hose`, `choke_tube`, `extended_barrel`, `depleted_uranium`, `surgical_precision`, `homing_instinct`, `thick_skin`, `second_wind`, `adrenaline_rush`, `supply_runner`, `scavenger`, `loaded_dice` |
| **Total** | **43** | Cuts sampled shopping list roughly in half while keeping heavy Foley realistic |

---

### 4.1 Implemented & Partially Implemented Perk Sounds (16 Perks)

#### A. Implemented Perks (4)

| Perk (`id`, Rarity) | ECS Hook(s) | Current Cue & Asset Source | Enhancement / Caveat & Recipe |
| :--- | :--- | :--- | :--- |
| **Explosive Rounds** (`explosive_rounds`, RARE) | `ProjectileFactory.java:185-191`, `ExplosionHitEffect.java:43` | `perk_explosion` → **Sampled** (`perk_explosion_01..03.mp3`, shadows AI WAVs) | **Sampled** — black-powder/mini-mortar crack with tight mid-low thump and brass debris tail. Audit root MP3s vs. shadowed `perks/*.wav` to pick the punchiest Victorian takes. |
| **Chain Reaction** (`chain_reaction`, RARE) | `ChainReactionPerkHandler.java:21-22`, `OnKillSystem.java:102-113` | `perk_explosion` → **Sampled** (shared) | **Sampled** — pass `hitEvent.procDepth` pitch escalation (`+0.04`/depth, capped) so domino chains crescendo; optional `perk_chain_blast` ammo cook-off layer (`ammo cook off secondary explosion`, `boiler pop metallic boom`). |
| **Static Overload** (`static_overload`, UNCOMMON) | `StaticOverloadPerkHandler.java:23`, `ChainLightningHitEffect.java:58-142` | `perk_lightning` → **Sampled** (`perk_lightning_01..02.mp3`) | **Hybrid** — add 1–2 real Tesla-coil crack variants (`tesla coil arc crack`, `jacobs ladder electric zap`), scale pitch/vol by `hops`, optional procedural 100/120 Hz arc-hum tail; optional `perk_lightning_stun` breaker-pop cue when stun lands (`L127`). |
| **Chaos Theory** (`chaos_theory`, COMMON) | `ChaosAnomalyHitEffect.java:74,77`, `AnomalyZoneSystem.java:194,216,259-269` | All 5 `perk_chaos_*` → **Procedural** (native in-memory synth) | Keep **100% Procedural** — already sounds strong with existing FM/sub/noise synths; optionally add 2–3 seeded variants per clip for variety and decouple optional `perk_chaos_paradox_echo` at `AnomalyZoneSystem.java:259-269` (+0.18s echo synced to simulation timer). |

#### B. Partially Implemented Perks — Silent Placeholders & Missing Secondary Triggers (12)

##### 1. `wall_of_lead` — Wall of Lead (RARE, `WEAPON_ARCHETYPE`)
- **Hooks:** `StatRecalculationSystem.java:210-217,298-299`, `WeaponSystem.java:196-235,263-270,381-384`.
- **Current:** `wall_of_lead_shotgun` — `gun_shotgun_blast` (**Sampled**, 1 variant) + `proc_shotgun_sweetener` (**Procedural**, 4 seeded variants, vol `0.26`) + `gun_shotgun_mech` (**AI**, 2 variants, `delayJitterMs: 14`). Variation system (anti-repeat, anti-cluster pitch `0.89–1.08`, `volumeJitter: 0.08`) **wired**.

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `wall_of_lead_shotgun` / `gun_shotgun_blast` + `gun_shotgun_mech` | `WeaponSystem.java:383` on fire (non-spatial, HIGH, 50 ms, 3v) | Implemented *(1 blast var)* | **Sampled** | Booming blunderbuss black-powder blast + oiled heavy brass-lever pump clack (add 2–3 blast variants) | `blunderbuss black powder blast`, `trench shotgun close`, `heavy brass shotgun pump rack` |
| `shotgun_shell_load` / `gun_shotgun_shell_load` | `WeaponSystem.java:220-223` per shell loaded (non-spatial, NORMAL, 90 ms, 2v) | Missing | **Sampled** | Crisp brass cartridge thunk + spring-detent catch in heavy steel breech | `brass shotgun shell insert`, `breech loader shell click`, `metallic cartridge load` |
| `shotgun_reload_complete` / `gun_shotgun_rack_lock` | `WeaponSystem.java:225-228` when mag full (non-spatial, HIGH, 120 ms) | Missing | **Sampled** | Firm lever-action bolt snap sealing breech with brief brass ring | `lever action rifle rack close`, `heavy breech lock slam`, `brass latch snap` |
| `shotgun_dry_fire` / `gun_shotgun_dry` | `WeaponSystem.java:242-246` trigger pressed empty (non-spatial, NORMAL, 220 ms) | Missing | **Sampled** | Sharp steel hammer click on empty brass chamber | `shotgun dry fire click`, `revolver empty hammer snap`, `brass trigger click` |

##### 2. `overcharge` — Overcharge (UNCOMMON)
- **Hooks:** `OverchargePerkHandler.java:1-35`, `WeaponSystem.java:295-309,342-345,353,394-396`, `ProjectileFactory.java:137-149`.
- **Current:** `perk_overcharge` → **AI** (`perks/perk_overcharge_03.wav`, 1 variant). *Bug note:* With `seeker_barrage`, cue fires on trigger (`L395`) rather than delayed center missile launch.

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `perk_overcharge` / `proc_overcharge` | `WeaponSystem.java:395` mega-shot (non-spatial, HIGH, 40 ms) | Implemented *(1 AI var → replace)* | **Procedural** (3–4 seeded variants) | Pressurized Leyden-jar discharge + heavy sub-thump + brass bell ping (brighter at Lv3 crit) | DSP (~190 ms): impulse-train Tesla crack + 180→48 Hz soft-clipped sub-drop + modal brass ping (840+1290 Hz) |
| `perk_overcharge_ready` / `proc_overcharge_ready` | `WeaponSystem.java:298-302` at `shotCounter == interval - 1` (non-spatial, NORMAL, 120 ms) | Missing | **Procedural** | High-voltage relay click + crystalline brass capacitor hum telegraphing next mega-shot | DSP (~110 ms): 12 ms HP relay click + rising harmonic ping (520→780 Hz, fast bell decay) |

##### 3. `railgun_tech` — Railgun Tech (RARE, `WEAPON_ARCHETYPE`)
- **Hooks:** `StatRecalculationSystem.java:218-224,292-293`, `WeaponSystem.java:145-185,386`, `AudioSystem.java:99`, `LibGdxAudioService.java:221-243`.
- **Current:** `railgun_charge_loop` (**AI**, 1 var); `railgun_shot` = `gun_railgun_crack` (**Sampled**, 2 vars) + `gun_railgun_ring` (**AI**, 2 vars).

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `railgun_charge_loop` / `proc_railgun_charge_loop` | `AudioSystem.java:99` while charging (non-spatial, loop, HIGH, pitch 0.90–1.15) | Implemented *(1 AI var → replace)* | **Procedural** (seamless loop) | Brass electrostatic dynamo spooling up under glass tubes with electric corona crackle | DSP (seamless loop): dual detuned saw/sine (110→220 Hz) low-passed + sparse crackle impulses + 120 Hz hum |
| `railgun_charge_engage` / `gun_railgun_engage` | `WeaponSystem.java:152` charge start (non-spatial, NORMAL, 120 ms) | Missing | **Sampled** | Heavy copper knife-switch closing + faint Leyden-jar hum onset | `heavy knife switch throw`, `brass circuit breaker clunk` |
| `railgun_charge_full` / `proc_railgun_lock` | `WeaponSystem.java:155` crossing `chargeProgress >= 0.999f` (non-spatial, HIGH, 150 ms) | Missing | **Procedural** | Brass detent snap + tuning-fork shimmer signaling 1.75–2.3× + crit window | DSP (~150 ms): 10 ms metallic click + modal fifth chime (880+1320+1760 Hz, crisp exp decay) |
| `railgun_shot` / `gun_railgun_crack` + `gun_railgun_ring` | `WeaponSystem.java:386` release (non-spatial, HIGH, 50 ms, 2v) | Implemented | **Hybrid** | Supersonic iron-bolt whip crack into brass-coil ring; add procedural sub-drop when `fullCharge` | Sampled: `supersonic rifle crack`, `large coil metallic ring`. DSP: 220 ms 170→42 Hz drop |

##### 4. `seeker_barrage` — Seeker Barrage (RARE, `WEAPON_ARCHETYPE`) — *100% Procedural (Implemented)*
- **Hooks:** `StatRecalculationSystem.java:282-286`, `WeaponSystem.java:336-361,399-448,480-493`, `BulletRangeSystem.java:28-44`, `ProjectileImpactSystem.java:124-134`, `AudioSystem.java:42-48`.
- **Current:** All 4 procedural cues **implemented** via multi-variant seeded banks in `ProceduralSoundSynth.java` (`proc_seeker_launch` 4 vars, `proc_seeker_midflight` 4 vars, `proc_seeker_hit` 4 vars, `proc_seeker_dud` 3 vars). Retired `gun_missle_barrage_shot_01.wav` archived; `gun_siege_boom_01.wav` decoupled.
- **Design Rationale:** Because seeker projectiles have **variable flight durations** (point-blank hit vs. long curving chase), fixed-length sampled rocket clips clip or finish out of sync. Replaced all seeker audio with **3 flight-time-independent procedural stages (per projectile)** baked as 3–4 seeded variants at startup in `ProceduralSoundSynth.java` (zero runtime GC).

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `seeker_launch` / `proc_seeker_launch` | `WeaponSystem.java:488` per missile (non-spatial one-shot, HIGH, 0 ms, 5v; salvo pitch-stepped `-0.08..+0.10`) | **Implemented *(Procedural, 4 vars)*** | **Procedural** (4 seeded variants; finishes cleanly even point-blank) | Tight **launch bump**: short pressurized brass-tube *thoomp* + crisp mechanical pop | DSP (~95–112 ms): rapid pitch-drop sine (215–245→68–82 Hz) + 16–22 ms HP pop + short SVF BP air-puff |
| `seeker_midflight` / `proc_seeker_midflight` | `BulletRangeSystem.java:36-42` per missile at `80px` arming (spatial one-shot, LOW, 55 ms, 3v) | **Implemented *(Procedural, 4 vars)*** | **Procedural** (4 seeded variants; immune to flight duration) | Crisp **mid-flight bump**: secondary cordite booster ignition whoosh-chirp as seeker vanes lock onto target | DSP (~135–155 ms): SVF bandpass noise sweep (520–640→1700–2050→880–1080 Hz) + faint FM whistle (480–560→790–910 Hz) |
| `seeker_impact` / `proc_seeker_hit` | `ProjectileImpactSystem.java:129` armed hit per missile (spatial, NORMAL, 45 ms, 3v) | **Implemented *(Procedural, 4 vars)*** | **Procedural** (4 seeded variants; replaces `gun_siege_boom_01`) | Punchy **hit bump**: compact black-powder crack + tight sub-bass thud (distinctly smaller than Siege cannon) | DSP (~170–205 ms): exp-decay sub-drop (185–212→42–52 Hz) + sharp snap + cordite noise crunch + faint 440–525 Hz shell ring |
| `seeker_dud_impact` / `proc_seeker_dud` | `ProjectileImpactSystem.java:129` unarmed 60% dud hit (spatial, LOW, 50 ms, 2v) | **Implemented *(Procedural, 3 vars)*** | **Procedural** (3 seeded variants) | Hollow brass canister *clonk* + weak steam puff so close-range duds read clearly | DSP (~85–105 ms): damped inharmonic modal sines (282–312 / 550–608 / 885–965 Hz) + brief quiet bandpass hiss |

##### 5. `gatling_core` — Gatling Core (RARE, `WEAPON_ARCHETYPE`)
- **Hooks:** `StatRecalculationSystem.java:225-231,296-297`, `WeaponSystem.java:100-142,189-191,272-279,385`, `AudioSystem.java:100`.
- **Current:** `minigun_shot` (**AI**, 1 var); `minigun_overheat_loop` (**AI**, 2 vars).

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `minigun_shot` / `gun_minigun_shot` | `WeaponSystem.java:385` fire (non-spatial, HIGH, 60 ms, 3v, `+0.08` redline pitch) | Implemented *(1 AI var)* | **Sampled** | Hand-cranked Gatling brass bark blended with rotary gear ratchet click (add 3–4 vars) | `vintage gatling gun burst`, `heavy machine gun single shot`, `brass rotary ratchet click` |
| `gatling_redline_warn` / `gun_minigun_redline` | `WeaponSystem.java:140-142` entering redline (non-spatial, HIGH, 400 ms) | Missing | **Sampled** | Short escalating brass kettle/boiler relief whistle warning of 65–99% zone | `brass steam whistle short`, `pressure relief valve chirp`, `boiler warning hiss` |
| `gatling_overheat_trip` / `gun_minigun_overheat_trip` | `WeaponSystem.java:274-278` at `barrelHeat >= 1f` (non-spatial, CRITICAL, 250 ms) | Missing | **Sampled** | Explosive boiler purge shriek slamming into heavy iron clutch lockup clank | `boiler steam blowout burst`, `heavy iron gear jam clank`, `pressure valve pop loud` |
| `minigun_overheat_loop` / `proc_minigun_overheat_loop` | `AudioSystem.java:100` while overheated (non-spatial, loop, HIGH) | Implemented *(AI → replace)* | **Procedural** (seamless loop) | Searing steady steam venting through hot brass louvers + thermal expansion ticks | DSP (seamless loop): swept bandpass pink noise (900–2400 Hz) + sparse high modal pings (3.2–4.8 kHz) |
| `gatling_cooldown_ready` / `gun_minigun_ready` | `WeaponSystem.java:106-108` overheat clears at `<= 0.25f` (non-spatial, HIGH, 250 ms) | Missing | **Sampled** | Brass relief valve snap-shut + spring-clutch re-engage click | `brass valve shut snap`, `mechanical clutch reengage`, `iron latch unlock click` |
| `gatling_dry_fire` / `gun_minigun_dry` *(opt)* | `WeaponSystem.java:242-246` trigger held while overheated (non-spatial, LOW, 220 ms) | Missing | **Sampled** | Dull muffled iron pawl clicking against a locked drum | `locked gear pawl click`, `heavy metal trigger jam` |

##### 6. `siege_protocol` — Siege Protocol (RARE, `WEAPON_ARCHETYPE`)
- **Hooks:** `SiegeProtocolPerkHandler.java:1-70`, `SiegeProtocolSystem.java:83-90,97-140,159-173`, `WeaponSystem.java:387`, `CannonImpactHitEffect.java:69-73`.
- **Current:** `siege_deploy` → **Missing (Silent Placeholder)**; `siege_shot` (**AI**, 4 boom + 1 recoil var); `siege_mine_explode` (**AI**, 2 vars); cannon AoE reuses `perk_explosion` (**Sampled**).

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `siege_deploy` / `siege_deploy_anchor` *(split)* | `SiegeProtocolSystem.java:105` entering `deployed = true` (non-spatial, HIGH, 100 ms) | **Silent Placeholder** | **Sampled** | Wrought-iron outrigger stakes slamming cobblestone + steam-brake lock hiss | `heavy hydraulic piston lock`, `iron anchor slam stone`, `steam brake engage hiss` |
| `siege_repulse` / `siege_repulse_blast` | `SiegeProtocolSystem.java:110-118` when repulse off CD (spatial at player, HIGH, 200 ms) | Missing | **Sampled** | Violent 360° boiler-pressure blast sweeping outward with low iron ring | `steam pressure blast radial`, `concussion wave boom`, `heavy air cannon thump` |
| `siege_undeploy` / `proc_siege_undeploy` | `SiegeProtocolSystem.java:83-90` moving breaks deploy (non-spatial, NORMAL, 150 ms) | Missing | **Procedural** | Short pneumatic bleed hiss + iron latch unclick | DSP (~170 ms): falling bandpass air-bleed noise (2.2→0.5 kHz) + 25 ms damped low clank (140+285 Hz) |
| `siege_shot` / `gun_siege_boom` + `gun_siege_recoil` | `WeaponSystem.java:387` cannon fire (non-spatial, HIGH, 50 ms, 2v) | Implemented *(AI, 1 recoil var)* | **Sampled** | Deep Victorian howitzer boom + heavy iron barrel slide & breech steam puff | `howitzer cannon close boom`, `heavy artillery recoil slide`, `black powder mortar fire` |
| `siege_cannon_shockwave` / `siege_cannon_shockwave` | `CannonImpactHitEffect.java:70` shell AoE (spatial, NORMAL/HIGH, 60 ms, 2v) | Implemented *(shared)* | **Sampled** | Heavy iron shell thud rupturing stone + gritty debris rumble (split from `perk_explosion`) | `artillery shell impact dirt`, `heavy kinetic shockwave`, `iron cannonball crash stone` |
| `siege_mine_deploy` / `siege_mine_plant` | `SiegeProtocolSystem.java:135-137` mine drop (spatial, LOW, 150 ms, 2v) | Missing | **Sampled** | Cast-iron disc *clunk* onto stone + tiny brass spring-pin arm tick 0.25s later | `metal landmine drop stone`, `heavy iron disc clunk`, `brass timer pin click` |
| `siege_mine_explode` / `siege_mine_explode` | `SiegeProtocolSystem.java:161` proximity blast (spatial, NORMAL/HIGH, 60 ms, 3v) | Implemented *(AI)* | **Sampled** | Snappy iron-casing mine detonation; Lv2–3 adds cold pressurized cryo-hiss & frost crack | `proximity mine blast metal`, `iron shrapnel detonation`, `liquid nitrogen hiss frost crack` |

##### 7 & 8. `bouncing_chaos` (RARE) & `pinball_wizard` (RARE)
- **Hooks:** `StatRecalculationSystem.java:270-272`, `ProjectileFactory.java:170-176`, `RicochetContinuationRule.java:28-76` (`audio.playRicochet(...)` at L52).
- **Current:** `combat_ricochet` → **Missing (Silent Placeholder)** (escalating pitch `0.98→1.35`, step `0.06` already wired in `LibGdxAudioService.java:255-258`).

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `combat_ricochet` / `proc_combat_ricochet` | `RicochetContinuationRule.java:52` bounce (spatial, LOW, 45 ms, 3v, pitch streak) | **Silent Placeholder** | **Procedural** (4 seeded variants) | Dry, snappy steel-plate ping + short lead-slug Doppler whine (heavy iron, NOT laser zap) | DSP (~120–160 ms): 2 ms noise strike + modal iron-plate bank (1120/1860/2790 Hz) + slight downward Doppler bend on top partial |
| `perk_pinball_super_bounce` / `proc_pinball_bell` *(opt)* | Bounce with `damageRetention >= 0.999f` or `bouncesUsed >= 2` (3rd+ bounce even without `pinball_wizard`; spatial, LOW, 55 ms, 2v) | **Implemented *(Procedural, 3 vars)*** | **Procedural** (modal brass bell) | Quick mechanical parlor-bell "ding" layered subtly over `combat_ricochet` | DSP (~140 ms): modal antique brass bell (1560/3120/4680 Hz, long gentle decay, soft strike) |

##### 9. `cryo_shatter` — Cryo Shatter (RARE)
- **Hooks:** `CryoShatterPerkHandler.java:22-32`, `CryoHitEffect.java:36-52`, `OnKillSystem.java:167-191` (`PERK_CRYO_SHATTER` at L177).
- **Current:** `perk_cryo_shatter` → **Missing (Silent Placeholder)**; Chill/Freeze hits have no audio calls.

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `perk_cryo_shatter` / `perk_cryo_shatter` | `OnKillSystem.java:177` chilled/frozen kill burst (spatial, MED/HIGH, 65 ms, 3v) | **Silent Placeholder** | **Sampled** | Explosive thick-ice fracturing burst + crystal tinkles + cold-steam hiss | `thick ice shatter burst`, `heavy crystal glass smash debris`, `dry ice burst hiss`, `frozen shatter crunch` |
| `perk_cryo_chill` / `proc_cryo_chill` | `CryoHitEffect.java:42` chill applied on non-lethal (`DAMAGED`) hits (spatial, LOW, 120 ms, 2v) | **Implemented *(Procedural, 4 vars)*** | **Procedural** | Light airy frost-bite hiss on impact (suppressed on lethal `KILLED` shatter hits) | DSP (~85 ms): high-passed white noise burst (3.2–7.5 kHz) + 2–3 tiny crystalline impulse ticks |
| `perk_cryo_freeze` / `perk_cryo_freeze` | `CryoHitEffect.java:44-51` Lv3 12% Freeze proc (spatial, MED, 120 ms, 2v) | Missing | **Sampled** | Sharp flash-freeze crackle sealing into glass-solid "clink" (+35% crit window) | `flash freeze ice creak`, `ice forming crack fast`, `glass crystal lock snap` |

##### 10. `iron_plates` — Iron Plates (UNCOMMON)
- **Hooks:** `IronPlatesPerkHandler.java:18-43`, `CombatResolutionSystem.java:83-96`, `RetaliationSystem.java:75-81`, `ReactiveArmorComponent.java:18-33`, `OnKillSystem.java:126-130`.
- **Current:** `perk_iron_plates` → **AI** (`perks/perk_iron_plates_03.wav`, `_04.wav`).

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `perk_iron_plates` / `perk_iron_plates` | `RetaliationSystem.java:78` block + 110r pulse (non-spatial, CRITICAL, 50 ms) | Implemented *(AI)* | **Hybrid** | Cast-iron gong deflection venting sharp pneumatic brass air-ram burst | Sampled: `anvil impact heavy iron clang`, `pneumatic steam release burst`. DSP: 95→42 Hz drop (140 ms) |
| `perk_iron_plates_recharge` / `proc_iron_plates_recharge` | `ReactiveArmorComponent.tickCooldowns` plate restored (non-spatial, MED, 120 ms) | Missing | **Procedural** | Clockwork bolt sliding home + locking heavy brass plate (`+0.06` pitch when full) | DSP (~110 ms): short sliding bandpass scrape + modal brass detent latch (480/960/1820 Hz) + tiny air-seal puff |
| `perk_iron_plates_cdr` / `perk_iron_plates_cdr` | `OnKillSystem.java:126-130` kill shaves 0.25s off CD (non-spatial, LOW, 180 ms) | Missing | **Procedural** | Faint watch-escapement ratchet tick (low vol `0.18`) | DSP: 18 ms HP impulse click + 1.8 kHz damped metallic ping (35 ms decay) |

##### 11. `phase_shift` — Phase Shift (RARE)
- **Hooks:** `StatRecalculationSystem.java:244`, `CombatResolutionSystem.java:70-81`, `CombatFeedbackSystem.java:70-75` (`PLAYER_DODGE`).
- **Current:** `player_dodge` → **Missing (Silent Placeholder)**.

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `player_dodge` / `proc_player_dodge` | `CombatFeedbackSystem.java:73` `HitOutcome.DODGED` (non-spatial, HIGH, 80 ms) | **Silent Placeholder** | **Procedural** (3 seeded variants) | Quick steam-vented cloak snap / air slice + whisper-short chrono-phase shimmer | DSP (~150 ms): fast swept bandpass pink noise (2.8→0.55 kHz) + subtle detuned modal shimmer (880/912 Hz, low mix) |

##### 12. `cheat_death` — Cheat Death (RARE)
- **Hooks:** `CheatDeathHandler.java:21`, `CheatDeathComponent.java:12-14`, `CheatDeathSystem.java:28-52` (`PERK_CHEAT_DEATH`).
- **Current:** `perk_cheat_death` → **Missing (Silent Placeholder)**.

| Cue ID & Clip ID | Trigger Event (spatial/loop/priority) | Status | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `perk_cheat_death` / `perk_cheat_death` | `CheatDeathSystem.java:45` lethal hit saved + 2.5–3.5s invinc. (non-spatial, CRITICAL) | **Silent Placeholder** | **Hybrid** | Clockwork mainspring snapping free + Tesla defibrillator crack + steam dump + deep bell boom | Sampled: `clockwork spring snap`, `electric arc defibrillator boom`, `steam explosion vent`, `deep brass bell hit`. DSP: 110→28 Hz (450 ms) |
| `perk_cheat_death_expire` / `perk_cheat_death_expire` | Invincibility ends after 2.5/3.0/3.5s (non-spatial, HIGH) | Missing | **Procedural** | Falling crystalline brass hum signaling vulnerability returned | DSP: 660→180 Hz dual-sine + soft ring-mod power-down (260 ms) |
| `perk_cheat_death_ready` / `proc_cheat_death_ready` | Cooldown reaches 0 after 100/75/55s (non-spatial, UI, HIGH) | Missing | **Procedural** (modal chime) | Single antique pocket-watch chime + spring-rewind click | DSP (~280 ms): 14 ms escapement tick + modal pocket-watch bell (1040/2080/3110 Hz, clean slow decay) |

---

### 4.2 Not-Yet-Implemented Perk Sounds (14 Perks — Prioritized P0 / P1 / P2)

#### Priority P0 — High-Impact Capstones, Combat Loops & Life-Critical States

| Perk (`id`, Rarity) & Hooks | Cue ID & Clip ID | Trigger Event | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Omega Protocol** (`omega_protocol`, LEGENDARY)<br>`OmegaProtocolSystem.java:68-197`, `WeaponSystem.java:571-600` | `perk_omega_mode_on` | Enter active mode (`L99-103`, non-spatial, HIGH, 250 ms) | **Sampled** | Heavy brass breaker throw + pressurized turbine engagement | `heavy electrical breaker throw`, `steam turbine engage`, `brass switch lock clunk` |
| | `perk_omega_mode_off` | Enter recharge (`L93-96`, non-spatial, NORMAL, 250 ms) | **Sampled** | Descending flywheel whirr + muted valve bleed | `turbine power down wind`, `steam pressure bleed`, `brass relay unlatch` |
| | `perk_omega_prism_fire` | Prism volley (`WeaponSystem.java:584-600`, once/volley, LOW/NORM, 70 ms, 2v) | **Procedural** | Twin-piston clockwork chirps over optical-lens snap | DSP (~90 ms): 10 ms mechanical snap + crisp harmonic pluck (1100→880 Hz) + glass overtone (2640 Hz) |
| | `perk_omega_lance_strike` | Orbital Lance (`L141-155`, spatial, HIGH, 180 ms, 2v) | **Procedural** | Blinding sky-borne Tesla/solar-mirror beam discharge + scorched thud | DSP (~320 ms): sharp noise crack + crackling FM arc buzz + deep sub-drop (160→38 Hz, soft-clipped) |
| | `perk_omega_reactor_loop` | While `REACTOR` active (non-spatial, loop, NORMAL) | **Procedural** | Seething pressurized core hum + rhythmic radiator chug + static | DSP (seamless loop): 4 Hz AM-modulated 65 Hz hum + low-passed furnace noise + sparse corona clicks |
| | `perk_omega_reactor_nova` | Cooling Nova (`L176-197`, spatial, CRITICAL, 300 ms) | **Sampled** | Catastrophic pressure-vessel purge: steam shriek into iron-bell shockwave | `massive steam explosion`, `boiler rupture blast`, `pressure vessel burst deep` |
| **Death Blossom** (`death_blossom`, LEGENDARY)<br>`DeathBlossomSystem.java:40-48` | `perk_death_blossom_fire` | Radial ring burst (`L42-48`, non-spatial, HIGH, 150 ms, 2v) | **Sampled** | Brass turret spin-clack into simultaneous black-powder volley + steam ring | `gatling volley burst`, `clockwork turret deploy`, `multi barrel cannon snap`, `pressurized steam burst ring` |
| | `perk_death_blossom_windup` *(opt)* | ~0.25s before ring fires (non-spatial, LOW, 400 ms) | **Sampled** | Rapid escapement spring wind-up ticking tighter | `clockwork spring wind up fast`, `revolver cylinder spin quick` |
| **Last Stand** (`last_stand`, RARE)<br>`LastStandPerkSystem.java:26-49` | `perk_last_stand_enter` | Cross `<=30%` HP (`L44-45`, non-spatial, CRITICAL, 400 ms) | **Procedural** | Locomotive relief valve slamming wide + low brass horn stinger | DSP (~380 ms): saturated brass fifth drone (110+165 Hz) + swept high steam roar + 70→38 Hz sub-drop |
| | `perk_last_stand_loop` | While active (non-spatial, loop, LOW, vol `0.22`) | **Procedural** | Slow muffled cast-iron engine chug / hydraulic heartbeat | DSP (seamless loop): rhythmic double-pulse low sine thump (52 Hz) + faint filtered steam puff |
| | `perk_last_stand_exit` | Recover `>33%` HP (`L46-47`, non-spatial, MED, 400 ms) | **Procedural** | Downward steam bleed sigh + governor ratchet relaxing | DSP (~340 ms): falling bandpass pink noise (2.0→0.4 kHz) + 2 soft modal ratchet clicks |
| **Juggernaut** (`juggernaut`, LEGENDARY)<br>`CollisionSystem.java:86-135` | `perk_juggernaut_ram` | `HitSourceType.BULLDOZE` (`L133`, spatial, HIGH, 110 ms, 3v) | **Sampled** | Locomotive cowcatcher ramming scrap & bone — meaty crunch + iron scrape *(opt: pitch-down `player_step` `-0.10..-0.18`)* | `heavy metal ram impact`, `car bumper crunch thud`, `iron door slam body`, `steam train buffer hit` |

#### Priority P1 — Build-Defining Procs & Tactical Feedback

| Perk (`id`, Rarity) & Hooks | Cue ID & Clip ID | Trigger Event | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Shrapnel Carapace** (`shrapnel_carapace`, RARE)<br>`RetaliationSystem.java:83-87,103-119` | `perk_shrapnel_carapace_burst` | Hit/block radial burst (spatial/player, HIGH, 100 ms) | **Sampled** | Tight black-powder squib blowing brass hull pins into bright steel-shard zings | `grenade shrapnel metallic spray`, `shotgun brass casing burst`, `ricochet metal debris scatter`, `firecracker black powder pop` |
| | `perk_shrapnel_carapace_ready` | Cooldown hits 0 (non-spatial, LOW, vol `0.28`) | **Sampled** | Quick twin-pin spring latch clicking back under tension | `spring latch snap metal`, `brass buckle click tight`, `grenade pin slide` |
| **Shrapnel Burst** (`shrapnel_burst`, RARE)<br>`CollisionSystem.java:339-367` | `perk_shrapnel_burst` | Explosion spawns 4/6/8 fragments (spatial, MED, 60 ms, 3v, ~20 ms delay) | **Sampled** | Cast-iron crack fanning into high-speed hot-iron fragment whiz-past | `shrapnel spray metallic whiz`, `frag canister burst iron debris`, `hot metal shard scatter`, `bullets whizzing spray` |
| **Pain Engine** (`pain_engine`, UNCOMMON)<br>`RetaliationSystem.java:89-100`, `WeaponSystem.java:311-317`, `OnKillSystem.java:133-140` | `perk_pain_engine_charge` | Charge increases (non-spatial, LOW, 120 ms, pitch by charge) | **Procedural** | Compressed piston intake thump + ascending brass ratchet clicks | DSP (~110 ms): short 90→160 Hz intake thump + 2 modal ratchet clicks (1.1/1.9 kHz) |
| | `perk_pain_engine_armed` | Cross `storedCharge >= 15.0` (non-spatial, HIGH, 200 ms) | **Procedural** | Heavy iron sear click + lower brass solenoid ping (distinct from `overcharge_ready`) | DSP (~150 ms): crisp metallic click (`1950 Hz`) + resonant sine ping (`390→585 Hz`) |
| | `perk_pain_engine_fire` | Kinetic Slug fired (`L312-316`, non-spatial, HIGH, 50 ms) | **Procedural** | Thundering spring-hammer breech release + supersonic pressurized slug crack | DSP (~190 ms): 150→36 Hz soft-clipped sub-punch + HP crack transient + short metallic breech ring |
| | `perk_pain_engine_killheal` | Kill heal restores HP (`L133-140`, non-spatial, LOW, 180 ms) | **Procedural** | Reuse `perk_bloodthirst_heal` (`+0.08` pitch variant) | Same as `bloodthirst` |
| **Assassin's Mark** (`assassins_mark`, UNCOMMON)<br>`AssassinsMarkSystem.java:36-119`, `OnKillSystem.java:143-163` | `perk_mark_acquire` | Priority foe marked (spatial, MED, 250 ms, 1v) | **Procedural** | Brass camera-iris snap + menacing high brass chime | DSP (~140 ms): 8 ms shutter click + FM bell ping (1320+1980 Hz, fast decay) |
| | `perk_mark_kill_focus` | Marked foe slain → Focus buff (non-spatial, HIGH, 150 ms, 1v) | **Procedural** | Heavy steel hammer-cock + rising bowed-metal tension shimmer | DSP (~260 ms): sharp strike click + BP sweep (400→1400 Hz) + subtle fifth harmonic |
| | `perk_mark_vital_burst` | Lv3 radial burst (spatial, HIGH, 80 ms, 2v) | **Sampled** | Viscous wet-pressure pop + crimson-flash brass valve blowout | `steam valve burst sharp`, `black powder flash pan pop`, `heavy punch gore burst`, `rivet pop metallic ring` |
| | `perk_mark_expire` *(opt)* | Mark times out unkilled (spatial, LOW, 500 ms, 1v) | **Procedural** | Muted unwinding watch spring / brass tick-down | DSP (~70 ms): 2 tiny descending modal escapement clicks (1.4→0.9 kHz, very quiet) |
| **Bloodthirst** (`bloodthirst`, UNCOMMON)<br>`OnKillSystem.java:75-100` | `perk_bloodthirst_heal` | Kill restores HP (`L91-99`, non-spatial, LOW, 220 ms, 1v) | **Procedural** | Short pressurized copper siphon draw + soft warm glass thrum | DSP (~130 ms): rising swept BP noise siphon (500→1.8 kHz) + warm 220→330 Hz triangle swell (low vol) |

#### Priority P2 — Momentum, Economy, Utility & Polish

| Perk (`id`, Rarity) & Hooks | Cue ID & Clip ID | Trigger Event | Source Rec | Victorian / Steampunk Recipe | Search Keywords / DSP Sketch |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Lucky Strikes** (`lucky_strikes`, UNCOMMON)<br>`LuckyStrikesHitEffect.java:29-55` | `perk_lucky_bonus_shot` | Crit spawns bonus round (non-spatial, MED, 80 ms, 3v) | **Sampled** | Snappy revolver-cylinder click-lock + tight derringer/cordite pop | `brass bolt action snap`, `revolver cylinder cock click`, `miniature derringer pop`, `compressed air snap` |
| **Rampage** (`rampage`, RARE)<br>`OnKillSystem.java:116-124`, `RampageSystem.java:28-49` | `perk_rampage_stack` | Stack increments (non-spatial, NORMAL, 90 ms, 2v, pitch by stack) | **Procedural** | Pressurized boiler check-valve tick + brass ratchet click rising per stack | DSP (~60 ms): crisp modal ratchet tick (1.4/2.6 kHz) + tiny steam puff |
| | `perk_rampage_max` | Hit `maxStacks` (non-spatial, HIGH, 300 ms) | **Procedural** | Over-pressured locomotive whistle burst + heavy piston lock-in roar | DSP (~280 ms): detuned steam-whistle fifth chord (620+930 Hz + breath noise) + 110→55 Hz sub-drop |
| | `perk_rampage_expire` | Decay hits 0 (non-spatial, LOW, 250 ms) | **Procedural** | Rapid pressurized steam bleed-off / air-brake sigh | DSP (~240 ms): descending bandpass pink noise (2.4→0.5 kHz, smooth fade) |
| **Soul Harvest** (`soul_harvest`, RARE)<br>`OnKillSystem.java:194-213` | `perk_soul_harvest_spawn` | Once per kill proc (spatial, NORMAL, 90 ms, 3v) | **Procedural** | Vacuum siphon inhale pulling ember through glass phial + whistle launch | DSP (~240 ms): reverse-env BP noise inhale → rising airy FM harmonic (320→780 Hz) |
| | `perk_soul_harvest_hit` *(opt)* | Dart hit (spatial, LOW, 70 ms, 2v) | **Procedural** | Delicate alchemical glass shard pierce + faint metallic ring | DSP (~80 ms): high modal glass ping (2800/4150 Hz) + brief filtered noise snap |
| **Bullet Trail** (`bullet_trail`, RARE)<br>`TrailZoneSystem.java:96-129` | `perk_bullet_trail_ignite` | Rate-limited volley start (spatial, LOW, 180 ms, 2v) | **Procedural** | Quick kerosene/pitch flare-up *(NEVER trigger per emitted segment — max 180!)* | DSP (~170 ms): fast-attack low-passed noise whoosh (180→1400→400 Hz) + tiny crackle pops |
| | `perk_bullet_trail_burn_loop` *(opt)* | While active segments > 0 (non-spatial, loop, LOW) | **Procedural** | Low steady tar/oil-fire sizzle & ember crackle bed | DSP (seamless loop): warm low-passed noise bed + sparse random crackle impulses |
| | `perk_bullet_trail_tick` *(opt)* | Trail damage tick (spatial, LOW, 160 ms, 2v) | **Procedural** | Brief searing hiss when enemy crosses burning pitch | DSP (~75 ms): short high-mid bandpass sizzle burst (2.5–6 kHz) |
| **Jackpot** (`jackpot`, UNCOMMON)<br>`LevelUpUIBuilder.java:280-308` | `ui_perk_reroll` | Reroll clicked (UI, non-spatial, HIGH, 80 ms) | **Sampled** | Brass tumbler / slot-wheel ratchet spin ending in crisp escapement click | `brass ratchet wheel spin`, `antique cash register drawer`, `clockwork tumbler clack`, `mechanical dice cup shake` |
| | `ui_perk_banish` | Banish clicked (UI, non-spatial, HIGH, 80 ms) | **Sampled** | Heavy iron stamp/seal slam + brief pressure-vent hiss | `heavy iron stamp slam`, `brass pneumatic latch`, `steam valve puff`, `guillotine bolt lock` |
| | `ui_jackpot_acquire` *(opt)* | First grant / Lv3 extra slot reveal (UI, HIGH) | **Sampled** | Sovereign gold coin cascade onto brass tray + warm bell overtone | `gold coin cascade brass tray`, `brass service bell` *(optional procedural E5+B5 chime tail)* |

---

### 4.3 Pure Passive Perks — No Dedicated SFX Needed (13 Perks)

| Perk (`id`, Rarity) | ECS Hook(s) | Why No Dedicated SFX Needed | Optional Subtle Juice Modifier |
| :--- | :--- | :--- | :--- |
| **Heavy Ordnance** (`heavy_ordnance`, UNCOMMON) | `StatRecalculationSystem.java:140-144,187-190,239,268`, `PierceContinuationRule.java` | Pure damage/cooldown/pierce modifier | `-0.05` pitch on weapon shot; share optional **Sampled** `combat_pierce` armor-punch cue (`bullet pierce sheet metal`) |
| **Bullet Hose** (`bullet_hose`, UNCOMMON) | `StatRecalculationSystem.java:187-193,239` | Pure fire rate/damage/inaccuracy modifier | `+0.03..+0.06` slight pitch lift & tighter transient when fire rate > +40% |
| **Choke Tube** (`choke_tube`, UNCOMMON) | `StatRecalculationSystem.java:192-194,237,239` | Pure spread/speed/crit modifier | Slightly crisper high-mid punch on `wall_of_lead_shotgun` |
| **Extended Barrel** (`extended_barrel`, COMMON) | `StatRecalculationSystem.java:185-186,194-195` | Pure velocity/range/flat damage modifier | Subtle `+0.02`/lvl pitch lift or whip-crack hint |
| **Depleted Uranium** (`depleted_uranium`, COMMON) | `StatRecalculationSystem.java:142-144,239,268-269`, `PierceContinuationRule.java` | Pure pierce/damage modifier | Share optional **Sampled** `combat_pierce` cue in `PierceContinuationRule.java` |
| **Surgical Precision** (`surgical_precision`, COMMON) | `CombatResolutionSystem.java:144-166` | Pure crit chance / multiplier boost | `+0.03` pitch lift on `combat_crit` at Lv2–3 |
| **Homing Instinct** (`homing_instinct`, UNCOMMON) | `HomingSystem.java:41-103` | Continuous per-bullet steering would fatigue audio | Optional heavily throttled (`>=250 ms`) `perk_homing_whistle` brass gyro-whistle |
| **Thick Skin** (`thick_skin`, COMMON) | `StatRecalculationSystem.java:352-383` | Pure `+maxHp` and L3 scaling | `-0.04..-0.08` pitch-down on `player_hurt` / `player_step` for heavier chassis |
| **Second Wind** (`second_wind`, COMMON) | `HpRegenSystem.java:28-42` | Slow passive HP/s regen shouldn't tick | Single subtle warm brass chime/hiss only on hitting `100%` HP from low |
| **Adrenaline Rush** (`adrenaline_rush`, RARE) | `StatRecalculationSystem.java:239,255` | Pure speed/fire-rate/damage glass-cannon boost | Cadence naturally accelerates `player_step`; optional `+0.03..+0.06` pitch lift |
| **Supply Runner** (`supply_runner`, COMMON) | `StatRecalculationSystem.java:248,255`, `MagnetSystem.java:38` | Pure pickup radius & move speed | Cadence accelerates naturally via `footstepDistance` |
| **Scavenger** (`scavenger`, COMMON) | `XpProcessingSystem.java:34`, `StatRecalculationSystem.java:248-249,363` | Pure pickup radius, XP mult & scaling | Fix globally missing `level_up` UI fanfare (brass bell / steam whistle) |
| **Loaded Dice** (`loaded_dice`, RARE) | `StatRecalculationSystem.java:185-186,236-238,250` | Pure damage variance & luck/crit boost | Optional `perk_loaded_dice_jackpot` brass coin/dice-clack layer on top-10% crit rolls |

---

### 4.4 Consolidated Production Roadmap

#### A. Immediate Fixes — 9 Currently Silent Wired Cues
- [ ] **Non-perk critical gaps:** `enemy_death_light` (3–4 vars, Sampled), `level_up` (1–2 vars, Sampled brass bell/whistle), `perk_select` (2 vars, Sampled mechanical click/latch), `enemy_gunner_fire` (2–3 vars, Sampled brass carbine crack).
- [ ] **Perk silent placeholders:** `combat_ricochet` (**Procedural**, 4 modal variants), `player_dodge` (**Procedural**, 3 swept-noise variants), `perk_cheat_death` (**Hybrid**), `perk_cryo_shatter` (**Sampled**, 2–3 vars), `siege_deploy` (split into `siege_deploy_anchor` + `siege_repulse_blast`, **Sampled**).

#### B. Sampled SFX Sourcing Priority List (Reduced — Heavy Physical Stars Only)
- [ ] **Weapons (`sampled/weapons/`):** Blunderbuss blast (3), shotgun shell load / rack lock / dry fire (2–3 each), vintage Gatling shot (4), Gatling redline whistle / overheat trip / cooldown ready (1–2 each), Howitzer boom + recoil slide (3+2), artillery shell shockwave (2), proximity mine drop (2), railgun knife-switch engage (1), `combat_pierce` sheet-metal punch (3). *(Seeker Barrage, overheat loop, railgun charge loop/lock, and siege undeploy are now **Procedural**.)*
- [ ] **Combat & Defense (`sampled/combat/` & `sampled/perks/`):** Juggernaut cowcatcher ram (3), Iron Plates anvil/steam deflection (2), Cheat Death main burst (1), Shrapnel Carapace / Shrapnel Burst spray (2 each), Cryo shatter & freeze (2–3 each), Tesla coil crack upgrades (3–4, or keep existing root MP3s), black-powder explosions + cook-off (3+2), Death Blossom turret burst (2), Omega breaker on/off + Reactor nova (1–2 each), Lucky Strikes revolver snap (2), Assassin's Mark Lv3 vital burst (2). *(Ricochet, Dodge, Bloodthirst, Soul Harvest, Overcharge, Rampage, Pain Engine, Last Stand, Bullet Trail, and most secondary ticks/loops are now **Procedural**.)*
- [ ] **UI (`sampled/ui/`):** Brass bell + whistle `level_up` (1), tactile latch `perk_select` (2), `ui_perk_reroll` ratchet wheel (2), `ui_perk_banish` iron stamp (1–2), gold coin cascade (1).

**Ready-to-Drop Sampled Asset Checklist** *(zero code edits required — drop files, run `:core:generateAssetList`, launch game)*:

| Drop Path (`assets/sounds/sampled/...`) | Cue ID | Notes |
| :--- | :--- | :--- |
| `weapons/gun_shotgun_shell_load_01.wav` (+ `_02`) | `shotgun_shell_load` | Wired |
| `weapons/gun_shotgun_rack_lock_01.wav` | `shotgun_reload_complete` | Wired (`delayMs: 70`) |
| `weapons/gun_shotgun_dry_01.wav` | `shotgun_dry_fire` | Wired |
| `weapons/gun_railgun_engage_01.wav` | `railgun_charge_engage` | Wired |
| `weapons/gun_minigun_redline_01.wav` | `gatling_redline_warn` | Wired |
| `weapons/gun_minigun_overheat_trip_01.wav` | `gatling_overheat_trip` | Wired |
| `weapons/gun_minigun_ready_01.wav` | `gatling_cooldown_ready` | Wired |
| `weapons/gun_minigun_dry_01.wav` | `gatling_dry_fire` | Wired |
| `weapons/siege_deploy_anchor_01.wav` | `siege_deploy` | Wired |
| `weapons/siege_repulse_blast_01.wav` | `siege_repulse` | Wired |
| `weapons/siege_cannon_shockwave_01.wav` (+ `_02`) | `siege_cannon_shockwave` | Wired (falls back to `perk_explosion` until present) |
| `weapons/siege_mine_plant_01.wav` (+ `_02`) | `siege_mine_deploy` | Wired |
| `weapons/enemy_gunner_fire_01.wav` (+ `_02.._03`) | `enemy_gunner_fire` | Wave 4A |
| `enemies/enemy_death_light_01.wav` (+ `_02.._04`) | `enemy_death_light` | Wave 4A |
| `combat/combat_pierce_01.wav` (+ `_02.._03`) | `combat_pierce` | Wired |
| `perks/perk_cryo_shatter_01.wav` (+ `_02.._03`) | `perk_cryo_shatter` | Wave 4B |
| `perks/perk_cryo_freeze_01.wav` (+ `_02`) | `perk_cryo_freeze` | Wired |
| `perks/perk_cheat_death_01.wav` | `perk_cheat_death` | Hybrid (`proc_cheat_death_sub` already audible) |
| `perks/perk_juggernaut_ram_01.wav` (+ `_02.._03`) | `perk_juggernaut_ram` | Wired |
| `perks/perk_shrapnel_carapace_burst_01.wav` (+ `_02`) | `perk_shrapnel_carapace_burst` | Wired |
| `perks/perk_shrapnel_carapace_ready_01.wav` | `perk_shrapnel_carapace_ready` | Wired |
| `perks/perk_shrapnel_burst_01.wav` (+ `_02`) | `perk_shrapnel_burst` | Wired (`delayMs: 20`) |
| `perks/perk_death_blossom_windup_01.wav` | `perk_death_blossom_windup` | Wired |
| `perks/perk_death_blossom_fire_01.wav` (+ `_02`) | `perk_death_blossom_fire` | Wired |
| `perks/perk_omega_mode_on_01.wav` | `perk_omega_mode_on` | Wired |
| `perks/perk_omega_mode_off_01.wav` | `perk_omega_mode_off` | Wired |
| `perks/perk_omega_reactor_nova_01.wav` | `perk_omega_reactor_nova` | Wired |
| `perks/perk_lucky_bonus_shot_01.wav` (+ `_02`) | `perk_lucky_bonus_shot` | Wired |
| `perks/perk_mark_vital_burst_01.wav` (+ `_02`) | `perk_mark_vital_burst` | Wired |
| `ui/level_up_01.wav` | `level_up` | Wave 4A |
| `ui/perk_select_01.wav` (+ `_02`) | `perk_select` | Wave 4A |
| `ui/ui_perk_reroll_01.wav` (+ `_02`) | `ui_perk_reroll` | Wired |
| `ui/ui_perk_banish_01.wav` | `ui_perk_banish` | Wired |

#### C. Procedural Synthesis Plan (Desktop-Only Native — Organized by DSP Building Block)
Because the game targets **Desktop (LWJGL3) only**, `ProceduralSoundSynth.java` (`InMemoryWavHandle`) runs natively at startup with zero runtime GC. Expand it with **multi-variant seeded banks** (3–4 variants per clip ID) organized around 5 reusable DSP primitives:

- [x] **1. Modal Resonator Bank** *(damped inharmonic/brass sines + 2–10 ms strike — realistic metal/glass/clockwork)*:
  - `proc_combat_ricochet`, `proc_pinball_bell`, `proc_mark_acquire`, `proc_mark_kill_focus`, `proc_mark_expire`, `proc_rampage_stack`, `proc_iron_plates_recharge`, `proc_iron_plates_cdr`, `proc_cheat_death_ready`, `proc_railgun_lock`, `proc_soul_harvest_hit`.
- [x] **2. Swept Filtered Noise & Steam** *(white noise + swept resonant bandpass/HP envelopes)*:
  - `proc_player_dodge`, `proc_bloodthirst_heal`, `proc_soul_harvest_spawn`, `proc_rampage_expire`, `proc_last_stand_exit`, `proc_siege_undeploy`, `proc_minigun_overheat_loop`, `proc_cryo_chill`, `proc_bullet_trail_ignite`, `proc_bullet_trail_burn_loop`, `proc_bullet_trail_tick`.
- [x] **3. Electrical, Arc, FM & Chrono** *(impulse trains, 100/120 Hz buzz, detuned oscillators, FM chords)*:
  - Existing 5 Chaos Theory cues (`proc_chaos_singularity`, `proc_chaos_collapse`, `proc_chaos_rift`, `proc_chaos_warp`, `proc_chaos_paradox` + optional `proc_chaos_paradox_echo`), `proc_overcharge`, `proc_overcharge_ready`, `proc_railgun_charge_loop`, `proc_omega_prism_fire`, `proc_omega_lance_strike`, `proc_omega_reactor_loop`, `proc_cheat_death_expire`, `proc_lightning_stun`.
- [x] **4. Sub-Bass Punches, Heartbeats & Variable-Flight Projectiles** *(pitch-enveloped sines + soft-clip saturation)*:
  - [x] **Seeker Barrage (3-stage per projectile):** `proc_seeker_launch`, `proc_seeker_midflight`, `proc_seeker_hit`, `proc_seeker_dud`.
  - [x] **Procedural perk punches & loops:** `proc_pain_engine_charge`, `proc_pain_engine_armed`, `proc_pain_engine_fire`, `proc_last_stand_enter`, `proc_last_stand_loop`, `proc_rampage_max`.
  - [x] **Hybrid sub-drop sweeteners:** `proc_railgun_sub` (full charge only), `proc_iron_plates_sub`, `proc_cheat_death_sub`.
- [x] **5. Per-Shot Variation Micro-Sweeteners (Section 3.6)**:
  - `proc_shotgun_sweetener` (4 seeded variants), `proc_minigun_sweetener` (4 seeded variants), `proc_hit_sweetener` (4 seeded variants).
