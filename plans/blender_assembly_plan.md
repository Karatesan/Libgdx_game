# Blender MCP Assembly & Sprite Animation Plan — Player & Siege Cannon

Living checklist tracking what is **done** and what is **left** to get the animated hero (`player_steampunk` + `player_siege`) rendered and firing in-game in **Entropy Architect**.

Related style & prompt guide: [steampunk_3d_asset_pipeline_and_prompts.md](steampunk_3d_asset_pipeline_and_prompts.md)

---

## Status Summary

| Phase | Status | Notes |
| :--- | :---: | :--- |
| 1. Blender MCP inspection & asset audit | **DONE** | Blender 5.3.1; 5 Mixamo FBX + 2 TRELLIS 2 GLBs audited |
| 2. Hero PBR texture recovery | **DONE** | Re-linked packed 4K PBR material from `D:\Projekty\Assety\main.glb` (`Mat_Hero_PBR`) |
| 3. Standing hero assembly (`player_steampunk`) | **DONE** | `rifle.glb` attached (`Child Of` + `Damped Track`), `Muzzle` empty, 3-node cyan emissive |
| 4. Siege Cannon barrel stretch (≥2.0×) | **DONE** | Piecewise **2.15×** stretch (`0.479 m` → `1.030 m`); stock/grip/receiver & muzzle cap kept 1:1 |
| 5. Siege Protocol assembly (`player_siege`) | **DONE** | Re-calibrated on `siege_kneel_shoot` f1; leveled cannon (`~5.6°` grip→muzzle), lowered `Siege_Tripod` (`Z=0`), `Siege_PowerHose`, `Muzzle` empty, 3-node cyan emissive |
| 6. Master `.blend` & 5 `.glb` exports | **DONE** | Saved in `raw_models/assembled/`; `player_siege_idle.glb` exported as frame 1 aimed hold |
| 7. Sprite baker upgrade (`tools/bake_sprites.py`) | **DONE** | Multi-frame animation sampling, per-frame body-only X/Y centering, `muzzles.json` export |
| 8. Bake atlas (`assets/sprites/entities.atlas` + `entities.png` + `muzzles.json`) | **DONE** | 252 frames packed into `1024×512` `entities.png` + 12 regions in `muzzles.json` |
| 9. Java runtime wiring (`SpriteBank.java` + `RenderSystem.java`) | **DONE** | Loaded animated regions + `muzzles.json`, wired idle/run/run_shoot/siege switching |
| 10. In-game verification & polish | **TODO** | Compile check, visual inspection of run cycle, Siege tripod grounding, and muzzle flash alignment |

---

## Completed Outputs (`raw_models/assembled/`)

All original files in `raw_models/` remain untouched.

| File | Size | Contents / Frames |
| :--- | ---: | :--- |
| `player_steampunk.blend` | 64.77 MB | Master rig + `idle` (`1–94`), `run` (`1–23`), `run_shoot` (`1–29`), `Weapon_Rifle`, `Muzzle`, 3-node cyan emissive |
| `player_siege.blend` | 61.69 MB | Master rig + `siege_kneel_shoot` (`1–25`, default active), `siege_kneel_idle` (`1–52`), 2.15× stretched `Weapon_SiegeCannon`, lowered `Siege_Tripod`, editable `Siege_PowerHose` curve + `Siege_HoseRings`, `Muzzle`, 3-node cyan emissive |
| `player_idle.glb` | 65.06 MB | Baked rifle + `Muzzle`, frames `1–94` |
| `player_run.glb` | 65.00 MB | Baked rifle + `Muzzle`, frames `1–23` |
| `player_run_shoot.glb` | 65.01 MB | Baked rifle + `Muzzle`, frames `1–29` |
| `player_siege_idle.glb` | 62.21 MB | Baked aimed frame 1 hold (cannon, tripod, hose, `Muzzle` locked to `player_siege_shoot.glb`) |
| `player_siege_shoot.glb` | 62.28 MB | Baked leveled cannon + tripod + hose + `Muzzle`, frames `1–25` |

### Key Technical Notes
- **Texture recovery:** Mixamo FBX files referenced missing `D:\Projekty\Assety\textures\packed\Image_0`. Pulled packed 4K PBR textures from `D:\Projekty\Assety\main.glb`.
- **Siege pose fix:** Mixamo's `siege_kneel_idle.fbx` is a low-ready rest pose (hands at `Z ≈ 0.30`, shoulder at `Z ≈ 0.39`). Both `player_siege_idle.glb` and `player_siege_shoot.glb` are now calibrated on the aimed `siege_kneel_shoot` stance with the stock tucked into the shoulder pocket, both hands wrapped around grip/foregrip, and a lowered tripod (`hub Z = 0.388`, feet flat at `Z = 0.0`).
- **3-Node Cyan Emissive Glow:** Applied HSV hue-masked `#2EE8FF` emission (`EA_CyanEmit_SepHSV` + `EA_CyanEmit_Map`) to `Mat_Hero_PBR`, `Mat_Rifle`, and `Mat_SiegeCannon`.
- **Baker upgrades (`tools/bake_sprites.py`):**
  - Added animated specs: `player_idle` (16 dirs × 1f), `player_run` (16 dirs × 6f), `player_run_shoot` (16 dirs × 2f), `player_siege_idle` (36 dirs × 1f), `player_siege_shoot` (36 dirs × 2f) — all at `160×160`.
  - **Body-only per-frame pivot centering:** Excludes `Weapon_*`, `Siege_*`, and `Muzzle` so Mixamo's `-Y` root forward motion in `Run` / `Run_shoot` stays pinned in-place and the long Siege Cannon does not push feet off-center.
  - **`muzzles.json` export:** Projects the `Muzzle` Empty via `world_to_camera_view` into normalized `[u, v]` and bottom-left pixel `[px, py]` offsets per region and direction index.
  - Passed `python -m py_compile tools/bake_sprites.py`.

---

## Remaining Work (To Get Animated Characters In-Game)

### Step 8 — Bake Sprite Atlas
Run Blender headless to bake the assembled models into `assets/sprites/` (also include any enemy `.glb`s you want packed in the same atlas):

```powershell
& "D:\blender\blender.exe" -b --python "tools/bake_sprites.py" -- batch "raw_models/assembled" "assets/sprites" --pitch 45.0
```

Outputs:
- `assets/sprites/entities.png`
- `assets/sprites/entities.atlas` (regions: `player_idle`, `player_run_f00..f05`, `player_run_shoot_f00..f01`, `player_siege_idle`, `player_siege_shoot_f00..f01`)
- `assets/sprites/muzzles.json`

*(Tip: `player_siege_idle` / `player_siege_shoot` default to `size_m: 0.78` in `BATCH_SPECS` to stay proportional to standing `1.10 m`; override via `raw_models/assembled/manifest.json` if desired.)*

### Step 9 — Java Integration (`core/src/`)
- **`SpriteBank.java`:**
  - Load animated region arrays (`player_idle`, `player_run_f00..f05`, `player_run_shoot_f00..f01`, `player_siege_idle`, `player_siege_shoot_f00..f01`), falling back cleanly to static `player` / `player_siege` if missing.
  - Parse `sprites/muzzles.json` for per-region, per-angle muzzle spawn offsets.
- **Player rendering & VFX:**
  - Pick animation state based on movement, firing, and active `SiegeProtocolComponent` (cycle `run` frames while moving, pulse `shoot` frames on fire).
  - Spawn bullets, muzzle flashes, and weapon archetype VFX from the exact `muzzles.json` offset instead of a hardcoded radius.

### Step 10 — Verification & Polish
- Compile check: `./gradlew :core:compileJava -q --console=plain --warning-mode=none`.
- Visual check in-game:
  - Verify player feet stay pinned over contact shadow during `run` / `run_shoot`.
  - Verify Siege Protocol tripod stays grounded, barrel is level, and muzzle flashes align with the stretched barrel tip at all angles.
  - Tune `size_m`, animation playback FPS, or cyan emissive intensity if needed.
