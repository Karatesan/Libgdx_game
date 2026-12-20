# Player Visual Quality, 8-Way Locomotion, Data-Driven Muzzle & Painterly Floor Overhaul Plan

> **Purpose:** Complete, self-contained execution blueprint so another agent can implement the entire overhaul from scratch with zero missing context. Every phase states the **issue / root cause**, **justification for the change**, **exact files & symbols**, **implementation details & math**, and **verification criteria**.

Related docs:
- [blender_assembly_plan.md](blender_assembly_plan.md)
- [steampunk_3d_asset_pipeline_and_prompts.md](steampunk_3d_asset_pipeline_and_prompts.md)

---

## 1. Executive Summary & Locked User Decisions

This overhaul upgrades the PC-first visual pipeline for the player character (`player_steampunk` + `player_siege`) and the arena floor in **Entropy Architect** (LibGDX / Java 17 / Ashley ECS / Blender 5.3.1).

### Locked User Decisions
| Decision | Choice | Notes |
| :--- | :--- | :--- |
| **Target Platform** | **PC-first** (Desktop LWJGL3) | Ignore mobile VRAM constraints for now, while still packing into `≤ 4096×4096` multi-page LibGDX `.atlas` sheets (`entities.png`, `entities2.png`, ...) for GPU safety and zero Java code changes. |
| **Texel Density** | **`200 px/m`** | Sharp even on 4K displays; supersampled cleanly on 1080p/1440p. |
| **8-Way Run Frames** | **`12` frames per clip** | All 8 Mixamo directional rifle-aiming locomotion clips from `raw_models/main_character/`. |
| **Player Visual Size** | **~1.5× bigger WITHOUT upscaling blur** | Do **NOT** upscale low-res textures with a blind sprite scale constant. Instead, pair `IsoProjection.WORLD_UNITS_PER_METER = 58.0f` (`1.5×` current) with **`200 px/m`** baking so textures are **supersampled** (downsampled `~185 px → 107–143 screen px` via mipmaps). Keep gameplay hitbox `size: 30` in `assets/data/blueprints/player.json` unchanged (user accepted the slightly tighter FOV feel). |
| **Floor Overhaul** | **Option A** | AI painterly seamless stone base (`assets/sprites/floor_pastel.png` via `image-generator` / Nano Banana) + irrational-scale macro wash overlay + deterministic zero-GC infinite ground scatter. |
| **Enemies** | **Keep procedural fallback** | Do not merge `_backup_pre_anim/` enemy sprites; user will add animations to 3D enemy models separately. |

### Why Player Scale Must Be Tied to `px_per_m` (Supersampling Math)
- **Previous baseline:**
  - `assets/data/blueprints/player.json`: `size = 30`.
  - `RenderSystem.java`: `CHAR_SPRITE_SCALE = 1.65f`, `orig = 160`, baked at `100 px/m`.
  - Effective `unitScale = (30 * 1.65) / 128 = 0.3867` world units / baked px.
  - `1.0` baked meter = `38.67` world units (`player_idle` `92 px` tall → `35.6` world units ≈ `71` screen px at 1080p with `CAMERA_ZOOM = 0.75f`).
  - Multiplying `CHAR_SPRITE_SCALE` by `1.5×` on a `100 px/m` atlas would **upscale** a `92 px` sprite to `107–143` screen px, causing softness/blur.
- **New scale-independent formula:**
  - Define `IsoProjection.WORLD_UNITS_PER_METER = 58.0f` (`1.50×` of `38.67`).
  - Hero stands `~0.944 m * 58.0 = 54.8` world units tall (`~109` screen px at 1080p, `~145` px at 1440p, `~218` px at 4K).
  - Bake at `px_per_m = 200.0` (`player_idle` ≈ `185 px` tall in atlas).
  - Runtime `unitScale = WORLD_UNITS_PER_METER / px_per_m = 58.0 / 200.0 = 0.29` world units / atlas px.
  - **Result:** On 1080p and 1440p we are **downsampling** (`185 px → 109–145 px`) with mipmaps — razor sharp! Re-baking later at `160` or `250 px/m` changes **only sharpness**, never on-screen size or muzzle alignment.

---

## 2. Verified Baseline Audit (Hard Facts)

Do **not** waste turns re-auditing these facts; they were verified directly against Blender 5.3.1, `muzzles.json`, and `core/src/`:

- **Blender binary:** `D:\blender\blender.exe` (Blender 5.3.1). System `python` is **not** on PATH — run Python/numpy/Pillow/py_compile scripts via Blender's bundled Python (`& "D:\blender\blender.exe" -b --python <script.py>`).
- **Standing master scene:** `raw_models/assembled/player_steampunk.blend` (30 FPS, frames `1..94`):
  - Objects: `Hero_Armature` (`mixamorig:*`), `Hero_Body` (parent `Hero_Armature`, `Mat_Hero_PBR` + 3-node cyan emissive), `Weapon_Rifle` (parent `world.001`), `Muzzle` empty (parent `Weapon_Rifle`), plus scene `Camera`, `Light`, `world`, `world.001`.
  - Existing actions: `idle` (`1..94`), `run` (`1..23`), `run_shoot` (`1..29`).
  - `Weapon_Rifle` constraints: `Grip_RightHand` (`CHILD_OF` → `Hero_Armature` / `mixamorig:RightHand`) and `Foregrip_LeftHand` (`DAMPED_TRACK` → `Hero_Armature` / `mixamorig:LeftHand`).
- **Siege master scene:** `raw_models/assembled/player_siege.blend` (30 FPS, frames `1..25`):
  - `player_siege_idle.glb` was previously fixed and exported as a 2-frame kneeling hold (`Hero_Body Z=[-0.0087, 0.6119]`, `dz=0.6206 m`, muzzle locked within `0.0018 m` of `player_siege_shoot.glb`).
- **Already-fixed baker & runtime items (do NOT regress):**
  - `tools/bake_sprites.py` already excludes hidden `Icosphere` helper meshes (`glTF_not_exported`), uses float subframe sampling, pins X/Y centering to the `Hips` bone, and locks `base_min_z`.
  - `VisualComponent.java` already has `runCyclePhase`.
  - `RenderSystem.java` already uses `runCyclePhase` and `anchorNormY = 0.20f` for baked player/siege sprites.
  - Current `assets/sprites/entities.atlas` is `4096×2048` (508 frames, `CLIPPED: 0`) at `100 px/m`.

### Verified Audit of `raw_models/main_character/` (All 8 Run Clips)
| Source FBX | Frames | Root Travel `(X, Y)` m | Loop Seam `(LF, RF)` m | Hand Heights `LH_z / RH_z` m | Rifle Dir `RH→LH` deg | Chest Fwd deg |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `Run.fbx` | `1..23` | `(+0.00, -1.21)` | `(0.027, 0.027)` | `0.67 / 0.65` | **`-78.2°`** | `-110.6°` |
| `Run_shoot.fbx` | `1..29` | `(+0.00, -1.01)` | `(0.001, 0.001)` | `0.68 / 0.65` | **`-78.4°`** | `-111.7°` |
| `Run Forward Right.fbx` | `1..16` | `(-0.90, -0.90)` | `(0.000, 0.000)` | `0.64 / 0.63` | **`-62.6°`** | `-131.7°` |
| `Run Right.fbx` | `1..16` | `(-1.27, +0.00)` | `(0.000, 0.000)` | `0.62 / 0.60` | **`-65.2°`** | `-150.7°` |
| `Run Backward Right.fbx` | `1..16` | `(-0.90, +0.90)` | `(0.000, 0.000)` | `0.65 / 0.63` | **`-58.2°`** | `-90.0°` |
| `Run Backwards.fbx` | `1..17` | `(+0.00, +0.77)` | `(0.000, 0.000)` | `0.74 / 0.71` | **`-70.0°`** | `-135.2°` |
| `Run Backward Left.fbx` | `1..16` | `(+0.90, +0.90)` | `(0.000, 0.000)` | `0.63 / 0.62` | **`-62.1°`** | `-117.1°` |
| `Run Left.fbx` | `1..16` | `(+1.27, -0.00)` | `(0.000, 0.000)` | `0.64 / 0.63` | **`-63.4°`** | `-132.1°` |
| `Run Forward Left.fbx` | `1..16` | `(+0.90, -0.90)` | `(0.000, 0.000)` | `0.63 / 0.62` | **`-58.1°`** | `-95.5°` |

**Key findings:**
1. All 7 new clips are **perfect `0.000 m` seamless loops** and **already hold the rifle aimed level at chest height** (`LH_z / RH_z = 0.62–0.74 m`). We do **NOT** need 8 separate `run_shoot` clips.
2. Mixamo's strafe/diagonal clips twist the rifle aim **`12–18°` right of `-Y`** (`RH→LH = -58.1°..-70.0°` vs `Run.fbx` `-78.2°`). **`auto_align_muzzle` in `bake_sprites.py` is mandatory** to cancel this twist per clip so barrels always aim straight at the cursor.

### Verified Current Muzzle & Rendering Bugs
| Bug | File & Location | Exact Root Cause |
| :--- | :--- | :--- |
| **Siege barrel 30° off aim line** | `IsoProjection.java:26`, `RenderSystem.java:584` | Legacy `SIEGE_YAW_OFFSET_DEG = -30f` rotates the newly assembled `player_siege_idle` / `player_siege_shoot` (whose true yaw error in `muzzles.json` is only `-2.19°`) by 30° away from where bullets fire. |
| **Muzzle flash & bullets detached from gun** | `WeaponSystem.java:174-178`, `EntityFactory.java:274-277` | Both ignore `SpriteBank.getMuzzleUV()` and use hardcoded circles (`20.0` rifle vs actual `~23.5–27`; `28.5` Siege vs actual **`44.5`**) and hardcoded `WEAPON_HOVER_Z = 17.5f` (vs actual rifle `+25.7`, Siege `+13.5`). |
| **Close/mid-range cursor parallax** | `PlayerInputSystem.java:44-46` | Mouse unprojects onto ground `Z=0` (`displayToWorldY(mousePos.y)`), while bullets and flashes render shifted up by `+WEAPON_HOVER_Z` (`+17.5` screen px). |
| **Blurry player sprite** | `tools/bake_sprites.py:238,465` | `100 px/m` density + `filter: Linear,Linear` (no mipmaps) + EEVEE default `filter_size = 1.5` Gaussian blur. |
| **Crisp, repetitive brick floor** | `SpriteBank.java:341-421` | Procedural `256×256` `4×4` rectangular grid with sharp 1px bevels repeating every `140` world units. |
| **16-dir standing aim snapping (`±11.25°`)** | `tools/bake_sprites.py` `BATCH_SPECS` | `player_idle` only has 16 dirs; bumping `player_idle` to `36` dirs (`10°` steps) reduces max error to `±5°` for only +20 frames. |

---

## 3. Step-by-Step Implementation Plan

### Phase 1 — Assemble 8-Way Locomotion GLBs (`raw_models/assembled/`)

**Issue:** Only `player_run.glb` (forward) exists; backpedaling and strafing play forward-running legs.
**Justification:** All 7 new clips in `raw_models/main_character/` already aim the rifle level with `0.000 m` seams, so assembling one unified 8-way locomotion set covers both running and run-and-gun with half the VRAM and bake time.

#### Target Mapping
| Output GLB (`raw_models/assembled/`) | Source FBX (`raw_models/main_character/`) | Note |
| :--- | :--- | :--- |
| `player_run_f.glb` | `Run.fbx` *(or copy/reuse existing `player_run.glb`)* | Keep `player_run.glb` too if fallback desired, or remove duplicate from batch |
| `player_run_fr.glb` | `Run Forward Right.fbx` | Forward + Right strafe |
| `player_run_r.glb` | `Run Right.fbx` | Pure Right strafe |
| `player_run_br.glb` | `Run Backward Right.fbx` | Backward + Right strafe |
| `player_run_b.glb` | `Run Backwards.fbx` | Pure backpedal |
| `player_run_bl.glb` | `Run Backward Left.fbx` | Backward + Left strafe |
| `player_run_l.glb` | `Run Left.fbx` | Pure Left strafe |
| `player_run_fl.glb` | `Run Forward Left.fbx` | Forward + Left strafe |

#### Procedure (Headless Blender Script)
1. For each target FBX (do **NOT** overwrite `player_steampunk.blend` unless saving cleanly as a separate file):
   - Open `raw_models/assembled/player_steampunk.blend` fresh (`read_mainfile`).
   - Import the Mixamo FBX (`bpy.ops.import_scene.fbx(filepath=...)`), record its newly created armature's `action`, copy/link that action onto `Hero_Armature`, and delete the temporary imported objects so only the assembled hero + rifle + `Muzzle` remain.
   - Set `scene.frame_start = int(round(act.frame_range[0]))`, `scene.frame_end = int(round(act.frame_range[1]))`.
   - Ensure `Weapon_Rifle` retains `Grip_RightHand` (`CHILD_OF` → `mixamorig:RightHand`) and `Foregrip_LeftHand` (`DAMPED_TRACK` → `mixamorig:LeftHand`).
   - **Bake visual keyframes** onto `Weapon_Rifle` across `frame_start..frame_end` (unparent from `world.001` cleanly by sampling evaluated `matrix_world` at every frame, clearing constraints in-memory, and inserting `location`, `rotation_euler`, `scale` keyframes). This matches how `player_run.glb` / `player_siege_idle.glb` export cleanly to glTF without relying on runtime constraints.
   - Select **only** `["Hero_Armature", "Hero_Body", "Weapon_Rifle", "Muzzle"]` and export via:
     ```python
     bpy.ops.export_scene.gltf(
         filepath=out_glb,
         export_format='GLB',
         use_selection=True,
         export_animations=True,
         export_frame_range=True,
         export_force_sampling=True,
         export_animation_mode='ACTIVE_ACTIONS',
         export_apply=False,
     )
     ```
2. **Verify every exported `.glb`** by re-importing into a factory-empty scene and printing:
   - Visible `Hero_Body` bounds (`dz` expected `~0.85–0.96 m`, `abs(min_z) < 0.05`).
   - Presence of `Muzzle` and `Weapon_Rifle` with valid world distance (`> 0.30 m` from weapon origin).
   - Action frame range matching source FBX.
   - **Foot-phase audit:** Print left foot vs right foot `rel_pos = foot - hips` projected onto each clip's **travel direction** at `pct = 0%, 25%, 50%, 75%`. Record which clips start on opposite foot relative to `player_run_f` so we can assign `phase_offset` (e.g. `0.5`) in `BATCH_SPECS` so curving between octants keeps legs in lockstep!
   - **Height normalization audit:** Record each clip's `body_dz` so `size_m` in `BATCH_SPECS` uses `size_m = 1.10 * (clip_body_dz / 0.944)` — guaranteeing zero height pop across octants!

---

### Phase 2 — Upgrade `tools/bake_sprites.py`

**File:** [tools/bake_sprites.py](file:///d:/Projekty/Libgdx_game/tools/bake_sprites.py)

| Upgrade | Issue Solved | Implementation Detail |
| :--- | :--- | :--- |
| **`PX_PER_METER = 200.0`** (CLI `--px-per-m 200.0`) | Blurriness at 1.5× scale & 1440p/4K | Set `cam_data.ortho_scale = res / px_per_m`. Double standing `res` `160 → 320` and Siege `res` `384 → 768` so framing margins stay identical with `0` clipping. |
| **Crisp EEVEE + Mipmaps** | Soft Gaussian edges + bilinear minification blur | Set `scene.render.filter_size = 1.0`. Write `filter: MipMapLinearLinear,Linear` in `.atlas` headers (LibGDX auto-generates mipmaps on load). |
| **Multi-page `4096×4096` packer** | Single-page cap blocks `~1,680` frames at `200 px/m` | Replace single-canvas packer with a shelf packer that spills into `entities.png`, `entities2.png`, `entities3.png`, ... (`MAX_PAGE_SIZE = 4096`). Separate each page block in `entities.atlas` with **one blank line** per LibGDX `TextureAtlas` spec: `<png_name>\nsize: W,H\nformat: RGBA8888\nfilter: MipMapLinearLinear,Linear\nrepeat: none` followed by that page's regions. |
| **Per-model bake cache** | Re-rendering 1,680+ frames on minor tweaks wastes minutes | Store trimmed RGBA PNGs (or `.npz`) + muzzle JSON in `raw_models/assembled/.bake_cache/<sha256>/`. Hash `(model_path, mtime_ns, file_size, size_m, res, px_per_m, num_angles, yaw_offset, anim_frames, phase_offset, pitch, auto_align_muzzle)`. Add `--no-cache` CLI flag to force full rebuild. |
| **`auto_align_muzzle` per clip** | Mixamo strafe clips twist rifle `12–18°` right of `-Y` | With `pivot.rotation_euler.z = 0`, sample horizontal vector `v = (muzzle_xy - weapon_xy)` across the clip's frames, compute `avg_deg = atan2(mean_vy, mean_vx)`, and set `effective_yaw_offset = -avg_deg` so index `0` always points dead-on `0°` East (`±0.5°`). |
| **Per-clip `phase_offset`** | Smoothly transition across 8 run octants | Wrap sample time: `u = (i / num_samples + phase_offset) % 1.0`, `f = f_start + u * (f_end - f_start)`. |
| **Scale-independent `muzzles.json` schema** | Hardcoded `/ 128f` & missing texel density metadata | Write top-level `"_meta": {"px_per_m": 200.0, "char_shift_y": 0.30, "anchor_y": 0.20}`. For each region, store `{"orig_w": res, "orig_h": res, "anchor_y": 0.20, "px_per_m": 200.0, "dirs": [{"index": 0, "u": ..., "v": ..., "px": ..., "py": ...}, ...]}`. |

#### Updated `BATCH_SPECS` (Starting Values — Tune `size_m` & `phase_offset` from Phase 1 Audit)
```python
{"key": "player_idle",        "aliases": (), "mode": "char", "size_m": 1.10, "res": 320, "num_angles": 36, "yaw_offset": 90.0, "anim_frames": 1,  "auto_align_muzzle": True},
{"key": "player_run_f",       "aliases": (), "mode": "char", "size_m": 1.04, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
{"key": "player_run_fr",      "aliases": (), "mode": "char", "size_m": 1.04, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
{"key": "player_run_r",       "aliases": (), "mode": "char", "size_m": 1.04, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
{"key": "player_run_br",      "aliases": (), "mode": "char", "size_m": 1.04, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
{"key": "player_run_b",       "aliases": (), "mode": "char", "size_m": 1.04, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
{"key": "player_run_bl",      "aliases": (), "mode": "char", "size_m": 1.04, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
{"key": "player_run_l",       "aliases": (), "mode": "char", "size_m": 1.04, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
{"key": "player_run_fl",      "aliases": (), "mode": "char", "size_m": 1.04, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
{"key": "player_siege_idle",  "aliases": (), "mode": "char", "size_m": 0.72, "res": 768, "num_angles": 36, "yaw_offset": 90.0, "anim_frames": 1,  "auto_align_muzzle": True},
{"key": "player_siege_shoot", "aliases": (), "mode": "char", "size_m": 0.72, "res": 768, "num_angles": 36, "yaw_offset": 90.0, "anim_frames": 2,  "auto_align_muzzle": True},
```

> **Note:** Total frames = `36 + 8×16×12 + 36 + 72 = 1,680` frames (~3 `4096×4096` pages). Also avoid keeping old `player_run.glb` / `player_run_shoot.glb` in the active batch (or remove their entries from `BATCH_SPECS`) so we don't waste an extra page baking unused duplicate clips.

> **Important:** Because `auto_align_muzzle` uses `pivot.rotation_euler.z = 0`, check what `Muzzle` vs `Weapon_*` world orientation is before deciding the sign of `effective_yaw_offset` — verify in Phase 3 audit that `avg_yaw_err <= 1.5°` for **every** region!

---

### Phase 3 — Cold Bake & Automated Verification

1. Syntax check `tools/bake_sprites.py` with Blender's Python (`py_compile.compile(..., doraise=True)`).
2. Run batch bake:
   ```powershell
   & "D:\blender\blender.exe" -b --python "tools/bake_sprites.py" -- batch "raw_models/assembled" "assets/sprites" --pitch 45.0 --px-per-m 200.0
   ```
   *(Estimated cold bake time: ~5–8 minutes in EEVEE. Set `NotificationTimeoutSeconds: 600`.)*
3. Run automated audit script against `assets/sprites/entities.atlas` and `assets/sprites/muzzles.json`:
   - Every page listed in `entities.atlas` exists on disk, dimensions `≤ 4096×4096`, and header specifies `filter: MipMapLinearLinear,Linear`.
   - `CLIPPED: 0` across all `1,680` regions (`offset_x > 0`, `offset_y > 0`, `offset_x + size_w < orig_w`, `offset_y + size_h < orig_h`).
   - `player_idle` trimmed height is `~168–190 px` (double the `100 px/m` `92 px`).
   - Every region in `muzzles.json` has `abs(avg_yaw_err) <= 1.5°` (proving `auto_align_muzzle` eliminated Mixamo's strafe rifle twist and Siege's `-2.19°` offset!).
4. Generate visual contact strips (`player_run_f`, `player_run_b`, `player_run_l`, `player_run_r`, and `player_siege_idle` East + South) and inspect them via `read_file`: feet pinned to red `y=0.20` line, torso centered on cyan X line, smooth loop seam, zero clipping.

---

### Phase 4 — Java Runtime Integration (`core/src/`)

#### 4a. [IsoProjection.java](file:///d:/Projekty/Libgdx_game/core/src/main/java/com/karatesan/game/ecs/systems/render/IsoProjection.java)
- **Fix Siege 30° rotation bug:** Change `SIEGE_YAW_OFFSET_DEG = -30f;` → **`0f`**.
- **Add scale-independent world density constant:**
  ```java
  /** World units corresponding to 1.0 baked Blender meter (~1.5x previous 38.67 scale). */
  public static final float WORLD_UNITS_PER_METER = 58.0f;
  ```
- **Justify:** Separates **how big the hero looks in the world** (`WORLD_UNITS_PER_METER`) from **how sharp the atlas texture is** (`px_per_m` in `muzzles.json`).

#### 4b. [SpriteBank.java](file:///d:/Projekty/Libgdx_game/core/src/main/java/com/karatesan/game/ecs/systems/render/SpriteBank.java)
- **Load 8-way locomotion arrays:**
  - Constant order: `RUN_OCTANT_KEYS = {"player_run_f", "player_run_fr", "player_run_r", "player_run_br", "player_run_b", "player_run_bl", "player_run_l", "player_run_fl"}`.
  - Load into `Array<Array<TextureAtlas.AtlasRegion>>[] playerRunOctants = new Array[8]`, falling back cleanly to legacy `player_run` if missing.
  - Helper: `public Array<Array<TextureAtlas.AtlasRegion>> getPlayerRunOctantFrames(int octant)` and `public String getPlayerRunOctantPrefix(int octant)`.
- **Parse rich `muzzles.json` schema:**
  - Store `float defaultPxPerMeter = 100f;` (parsed from `_meta.px_per_m`).
  - Store `record MuzzleMeta(float pxPerMeter, int origW, int origH, float anchorY, float[][] uvDirs)` in `ObjectMap<String, MuzzleMeta> muzzleMap` (with backward compatibility for old array-only entries).
- **Add single source-of-truth muzzle world coordinate helper:**
  ```java
  public boolean computeMuzzleWorldPos(String regionKey, float angleDeg,
                                       float playerX, float playerY,
                                       float spriteOffsetX, float spriteOffsetY,
                                       Vector2 out) {
      MuzzleMeta meta = muzzleMap.get(regionKey);
      if (meta == null || meta.uvDirs.length == 0) return false;
      float step = 360f / meta.uvDirs.length;
      int idx = Math.floorMod(Math.round(angleDeg / step), meta.uvDirs.length);
      float u = meta.uvDirs[idx][0];
      float v = meta.uvDirs[idx][1];
      float unitScale = IsoProjection.WORLD_UNITS_PER_METER / meta.pxPerMeter;
      float dispY = IsoProjection.worldToDisplayY(playerY) + spriteOffsetY;
      float screenX = playerX + spriteOffsetX + (u - 0.5f) * meta.origW * unitScale;
      float screenY = dispY + (v - meta.anchorY) * meta.origH * unitScale;
      out.set(screenX, (screenY - IsoProjection.WEAPON_HOVER_Z) / IsoProjection.Y_SCALE);
      return true;
  }
  ```
  - **Justification:** Works identically for **any** `px_per_m` (`100`, `160`, `200`), **any** `WORLD_UNITS_PER_METER`, **any** weapon length, **any** animation frame, and **any** recoil kickback offset (`spriteOffsetX/Y`). Note: `RenderSystem` draws elevated combat entities (bullets, muzzle flashes) using `elevatedMatrix` (`translate(0, WEAPON_HOVER_Z) * scale(1, Y_SCALE)`), so converting `screenY → (screenY - WEAPON_HOVER_Z) / Y_SCALE` guarantees the flash and bullet land on the **exact screen pixel** of the baked barrel tip!

#### 4c. [VisualComponent.java](file:///d:/Projekty/Libgdx_game/core/src/main/java/com/karatesan/game/ecs/components/render/VisualComponent.java)
- Add pooled fields:
  - `public int runOctant = 0;` (hysteresis memory so diagonal boundaries never flicker)
  - `public String activeRegionKey = null;` (exact region key rendered this frame, e.g. `"player_run_b_f04"`, `"player_idle"`, `"player_siege_idle"`)
  - `public float activeDrawOffsetX = 0f;` / `public float activeDrawOffsetY = 0f;` (recoil kickback offset so muzzle flash aligns even mid-recoil)
- Reset all of them in `reset()`.

#### 4d. [RenderSystem.java](file:///d:/Projekty/Libgdx_game/core/src/main/java/com/karatesan/game/ecs/systems/render/RenderSystem.java)
- **Scale player & siege using `WORLD_UNITS_PER_METER / pxPerMeter`:**
  - For baked player & siege regions, compute:
    ```java
    float pxPerM = spriteBank.getRegionPxPerMeter(regionKey);
    float origMax = Math.max(origW, origH);
    float targetSize = origMax * (IsoProjection.WORLD_UNITS_PER_METER / pxPerM);
    ```
  - Keep legacy `CHAR_SPRITE_SCALE` path untouched for fallback/unmigrated enemy sprites.
- **Scale player contact shadow proportionally (~1.5×):**
  - Standing: `drawGroundedShadow(transform.x, transform.y, transform.size * 2.28f, transform.size * 1.95f, 0f);`
  - Siege: `drawGroundedShadow(transform.x, transform.y, transform.size * 3.35f, transform.size * 2.85f, 0f);`
- **8-octant locomotion selector with `5°` hysteresis:**
  - Compute `moveAngleDeg = MathUtils.atan2(vel.y, vel.x) * MathUtils.radiansToDegrees`.
  - Compute `relDeg = normalizeSigned180(moveAngleDeg - transform.rotation)`.
  - **Verify sign convention carefully in-game/math:**
    - `relDeg ≈ 0°` → Forward (`0: F`)
    - `relDeg ≈ -45°` → Forward-Right (`1: FR`) *(clockwise from aim in +X right / +Y up world!)*
    - `relDeg ≈ -90°` → Right (`2: R`)
    - `relDeg ≈ -135°` → Back-Right (`3: BR`)
    - `relDeg ≈ ±180°` → Backward (`4: B`)
    - `relDeg ≈ +135°` → Back-Left (`5: BL`)
    - `relDeg ≈ +90°` → Left (`6: L`)
    - `relDeg ≈ +45°` → Forward-Left (`7: FL`)
  - Only switch `visual.runOctant` when `relDeg` exits the current octant's `±(22.5° + 5.0°)` band (zero flickering along 45° diagonals!).
  - Advance one continuous `visual.runCyclePhase` `[0, 1)` across all 8 octants (`cyclesPerSec = 1.45f * MathUtils.lerp(0.65f, 1.05f, moveFactor)`).
- **Shooting while running (unified 8-way + kickback):**
  - Keep the 8-way leg cycle uninterrupted when firing.
  - Apply subtle directional recoil kickback (`computeRecoilOffset`, e.g., `2.5–3.0` world units opposite `aimRad` for rifle, `4.5` for Siege) + `3–4%` squash-stretch on `ws.recoilTimer`, storing kickback in `visual.activeDrawOffsetX/Y`.
- **Update `visual.activeRegionKey` every frame** (`"player_idle"`, `"player_run_<dir>_f%02d"`, `"player_siege_idle"`, `"player_siege_shoot_f%02d"`).

#### 4e. [WeaponSystem.java](file:///d:/Projekty/Libgdx_game/core/src/main/java/com/karatesan/game/ecs/systems/combat/WeaponSystem.java), [EntityFactory.java](file:///d:/Projekty/Libgdx_game/core/src/main/java/com/karatesan/game/ecs/factory/EntityFactory.java), [FirstScreen.java](file:///d:/Projekty/Libgdx_game/core/src/main/java/com/karatesan/game/FirstScreen.java)
- **Headless safety (CRITICAL for `:core:balance` / `BalanceRunner`):** Keep existing constructors unchanged (with `spriteBank = null` default). Add an optional setter `setSpriteBank(SpriteBank spriteBank)` (or overloaded constructor) and wire it in `FirstScreen.java` right after `new SpriteBank()` / `new EntityFactory(...)` / `new WeaponSystem(...)`.
- In **both** `WeaponSystem.triggerWeaponShotFeedback()` and `EntityFactory.createBullet()`:
  - Check `VisualComponent vis = Mappers.visual.get(player)`.
  - If `spriteBank != null && vis != null && vis.activeRegionKey != null && spriteBank.computeMuzzleWorldPos(vis.activeRegionKey, transform.rotation, transform.x, transform.y, vis.activeDrawOffsetX, vis.activeDrawOffsetY, tmpMuzzle)`: use `(tmpMuzzle.x, tmpMuzzle.y)`.
  - Otherwise fall back cleanly to existing `IsoProjection.weaponMuzzleDistance(effectiveType, siegeDeployed)`.
  - Keep `bulletTransform.prevX = playerTransform.x; bulletTransform.prevY = playerTransform.y;` so close-range collision sweep cannot tunnel past adjacent enemies.
  - Note: Cache `String.format` keys in a small static `String[][]` lookup table (`RUN_FRAME_KEYS[8][12]`, `SIEGE_SHOOT_KEYS[2]`) so per-frame `activeRegionKey` assignment stays **zero-GC**.

#### 4f. [PlayerInputSystem.java](file:///d:/Projekty/Libgdx_game/core/src/main/java/com/karatesan/game/ecs/systems/movement/PlayerInputSystem.java)
- Change line 46:
  ```java
  // Before (ground Z=0 plane -> vertical parallax vs bullets at +WEAPON_HOVER_Z):
  // input.aimY = IsoProjection.displayToWorldY(mousePos.y);
  // After (elevated combat plane):
  input.aimY = IsoProjection.displayToWorldY(mousePos.y - IsoProjection.WEAPON_HOVER_Z);
  ```
- **Justification:** Aligns mouse cursor directly with the elevated bullet/muzzle plane so aiming near the player never fires visibly above the cursor.

---

### Phase 5 — Death's Door Painterly Floor Overhaul (Option A)

**Issue:** `SpriteBank.loadOrBuildFloorTexture()` generates a crisp `256×256` `4×4` rectangular brick grid with hard 1px bevels repeating every `140` world units — clashing with the faded-pastel Death's Door aesthetic.

1. **Generate Painterly Base Tile (`image-generator` / Nano Banana):**
   - Prompt specification: *"Seamless top-down orthographic 2D game floor texture, Death's Door inspired faded pastel watercolor and gouache art style, weathered irregular rounded stone flagstones, muted sage-slate (#586368), warm chalky stone (#747872), dusty lavender-slate shadows (#464C59), soft faded moss peeking between worn crevices, subtle paper/stone grain, completely flat even diffuse lighting with NO harsh directional shadows, NO dark black outlines, NO text, NO characters, cleanly tileable across all four edges."*
   - Save raw generated image to artifact/scratch, then run a Blender Python/numpy seamlessness script:
     - Resize to `1024×1024` (if not already).
     - Offset by `(W/2, H/2)` and cosine-blend / Poisson-smooth any cross-seam (avoiding mirroring, which creates obvious kaleidoscope butterflies).
     - Save final seamless texture to **`assets/sprites/floor_pastel.png`** (`SpriteBank` already checks `FLOOR_OVERRIDE_PATH = "sprites/floor_pastel.png"`!).
     - Generate a `2×2` tiled preview PNG and visually inspect it via `read_file` to confirm **zero visible seams**.
   - In `SpriteBank.loadOrBuildFloorTexture()`: enable `Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear` and `custom.generateMipmaps()` (or `new Texture(override, true)`).

2. **Add Non-Repeating Macro Wash Layer (`RenderSystem.drawInfiniteFloor()`):**
   - In `SpriteBank.java`, build a seamless `256×256` multi-octave low-frequency FBM wash texture (`floorMacroWashTexture`, soft shifts between warm sunlit ochre `~1.06`, neutral `1.0`, and cool damp lavender-slate `~0.88`, RGBA with soft alpha or subtle multiplicative draw).
   - Draw it across the visible floor right after the base tile at an **irrational scale ratio `4.37×`** base tile size (`FLOOR_TILE_SCALE` tuned around `0.38–0.48` for a `1024×1024` texture so individual flagstones look proportional to the `1.5×` hero).
   - **Justification:** Destroys visible grid repetition across long runs and adds painterly depth while keeping low contrast behind bullets/enemies.

3. **Add Deterministic Zero-GC Infinite Ground Scatter (`RenderSystem`):**
   - In `SpriteBank.java`, generate 4–6 small (`64×64` or `96×96`) low-contrast painterly ground accent textures (soft moss tuft, hairline stone crack, tiny pale pebble cluster, faint weathered floral petals, subtle rune slab corner).
   - On Pass 1 (ground plane, after floor + macro wash, before blood decals & shadows), iterate over visible coarse world cells `(cx, cy)` (e.g., cell size `220` world units). Use a fast deterministic integer hash `hash(cx, cy)` (zero allocations, infinite arena, never shifts as camera moves) to place 0–2 accents per cell with random jitter, rotation, subtle tint (`alpha 0.25–0.50`), and scale.
   - **Justification:** Makes every screen of the infinite arena look hand-dressed while maintaining zero GC stutter and high gameplay readability.

---

### Phase 6 — Final Verification & Acceptance Checklist

#### Automated Checks
1. **Python baker syntax:** `& "D:\blender\blender.exe" -b --python-expr "import py_compile; py_compile.compile(r'd:\Projekty\Libgdx_game\tools\bake_sprites.py', doraise=True)"` → exit `0`.
2. **Atlas audit:**
   - All pages exist, each `≤ 4096×4096`, `filter: MipMapLinearLinear,Linear`.
   - `CLIPPED: 0` across all `1,680` frames.
   - `player_idle` height `~168–190 px`; all 8 `player_run_*` clips have consistent height (no pop across octants).
   - `muzzles.json`: `abs(avg_yaw_err) <= 1.5°` for **all** regions (idle, 8-way run, Siege idle/shoot).
3. **Visual inspections via `read_file`:**
   - `player_run_f`, `player_run_b`, `player_run_l`, `player_run_r`, `player_siege_idle` contact strips (centered X, feet on `y=0.20`, crisp edges, zero clipping).
   - `2×2` tiled preview of `assets/sprites/floor_pastel.png` (zero visible seams, faded-pastel Death's Door palette).
4. **Java compile:**
   ```powershell
   ./gradlew :core:compileJava -q --console=plain --warning-mode=none
   ```
   → exit code `0`.
5. **Headless balance smoke check:** Confirm `BalanceRunner` / `:core:balance` still runs cleanly with `spriteBank == null` (no OpenGL or NPE regressions).

#### In-Game Manual Checklist
- [ ] Player is ~1.5× larger, razor-sharp (no upscaling blur or shimmering while moving), and grounded over the scaled contact shadow.
- [ ] Moving in all 8 directions relative to aim (`W/A/S/D` while sweeping cursor 360°) plays the matching directional stride cleanly with no diagonal flicker or leg popping.
- [ ] Firing while running keeps 8-way legs uninterrupted with crisp recoil kickback.
- [ ] Muzzle flash, smoke, and bullets spawn **exactly** at the barrel tip for both standard rifle and Siege Cannon across all 360° angles (including straight South and East).
- [ ] Bullets pass directly through the mouse cursor at close, mid, and long range (no vertical parallax offset).
- [ ] Floor looks soft, weathered, faded-pastel, painterly, and non-repetitive with bullets and enemies clearly legible against it.

---

## 4. Pitfalls & Guardrails

- **Hidden `Icosphere` (`glTF_not_exported`):** Blender's glTF importer spawns an invisible `2.0 m` `Icosphere`. Keep the visibility/collection filter in `tools/bake_sprites.py` intact so it never enters bounds calculations.
- **Blender 5.3.1 constraints on glTF export:** Always bake `Weapon_Rifle` constraints (`CHILD_OF` + `DAMPED_TRACK`) into visual keyframes before exporting GLB, otherwise weapons drift or detach.
- **Mixamo `12–18°` strafe twist:** Never assume `yaw_offset = 90.0` aligns strafe/diagonal clips. Always rely on `auto_align_muzzle` and assert `abs(avg_yaw_err) <= 1.5°` post-bake.
- **Octant sign convention (`moveAngle - aimAngle`):** Double-check left vs right strafing visually in-game! If `A`/`D` strafe appears swapped relative to aim, flip the sign of `relDeg` (or swap `FR↔FL`, `R↔L`, `BR↔BL`).
- **Multi-page `.atlas` blank line rule:** LibGDX `TextureAtlas` requires an **empty line** before every new page header block (`entities2.png`). Missing that blank line breaks parsing.
- **Headless simulation compatibility:** Never pass a non-null-required `SpriteBank` into `EntityFactory` or `WeaponSystem` constructors used by `BalanceRunner`. Always keep a clean `null` fallback.
- **Gameplay hitbox:** Do **not** modify `"size": 30` in `assets/data/blueprints/player.json` unless explicitly requested.
- **Do not overwrite master `.blend` files:** Read `player_steampunk.blend` and `player_siege.blend` read-only when generating `.glb` exports.
