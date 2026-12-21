# Steampunk 3D Asset Pipeline & Reusable Prompt Guide

Self-contained style bible, copy-paste image-generation prompt templates, TRELLIS 2 Colab (L4 GPU) runbook, Mixamo rigging guide, and Blender MCP assembly recipes (including the **Siege Cannon barrel stretch + tripod + power hose**) for **Entropy Architect**.

---

## 1. Master Style Bible (Visual Consistency Lock)

Every asset generated for Entropy Architect must share these exact visual rules so new characters, enemies, bosses, and props look like they come from the same game:

- **Art Style:** Hand-painted stylized **matte PBR 3D cartoon render** — chunky, readable diorama proportions inspired by *Death's Door* / *Torchlight* / stylized *League of Legends*.
- **Readability Target:** PC-first **`200 px/m` supersampled sprites** rendered at **45° isometric camera pitch** (`IsoProjection.Y_SCALE = 0.72f`, `IsoProjection.WORLD_UNITS_PER_METER = 58.0f`, `--pitch 45.0 --px-per-m 200.0`). Use **`320×320` px** canvases for standing humanoids (`~185 px` baked hero height, supersampled cleanly to `~109–145` screen px at 1080p/1440p and native-crisp at 4K) and **`768×768` px** for long-barrel Siege setups (alpha trimming discards empty margins at zero atlas cost). Favor **bold silhouette anchors & medium-scale color blocks/rivets** over tiny filigree or 1px micro-noise.
- **Lighting & Backdrop:** Flat solid neutral light-grey studio background (`#E6E6E6`), soft even diffuse studio lighting, **zero floor shadows**, zero rim glow, zero smoke/sparks/fire, zero text or labels, generous empty margin on all four sides.
- **Watertight TRELLIS 2 / Mixamo Rules:**
  - Strictly **chunky, solid, watertight geometry** — no thin loose wires, dangling hoses, floating shards, paper-thin torn strips, or coiled springs.
  - Keep **missing armor / battle damage** solid: exposed areas always reveal **chunky rusted iron joints, rods, or hydraulic pistons** underneath.
  - Characters and enemies stay **empty-handed** (no handheld weapons) and **weapons exclude tripods/hoses** so auto-rigging and Image-to-3D never warp thin parts. Add hoses, tripods, and held weapons cleanly in **Blender MCP**.

### Faction Color Palettes

| Faction | Role | Colors |
| :--- | :--- | :--- |
| **Player / Allies** | Cool, crisp, high-value hero read | Deep Navy Coat `#1F2A44` · Warm Gold Brass `#D4A143` · Cream Cloth `#DDD6C7` · Warm Chestnut Leather `#6B4226` · Dark Gunmetal `#2D323C` · **Cyan Aether Glow `#2EE8FF`** |
| **Enemies** | Warm, scarred, industrial foundry read | Dark Cast Iron `#282C33` · Tarnished Copper `#A6633C` · Teal-Green Verdigris (around rivets/seams) · Orange-Brown Rust Streaks · Black Furnace Soot · Muted Burgundy Cloth `#4A2328` · **Molten Furnace Glow `#FF3B1F`–`#FF5A1F`** |

> **Why this split works:** Even during frantic bullet-hell waves, the cool navy/gold/cyan hero separates instantly from warm iron/copper/orange furnace enemies.

---

## 2. Copy-Paste Reusable Asset Prompts (for New Conversations)

Attach an existing approved render (e.g., our Alternate player front render or an approved enemy front render) alongside the prompt to lock style across sessions.

### Template A — Character / Enemy Front A-Pose

```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) and Mixamo auto-rig ready FRONT A-POSE reference image of [ASSET NAME & ROLE] designed to read crisply at 320×320 (200 px/m supersampled; ~110–185 px on screen) isometric 45° sprite scale.

Style lock: Match the EXACT hand-painted stylized matte PBR 3D cartoon art style, lighting, plain solid neutral light-grey studio background (#E6E6E6), and generous framing margins of the attached reference image (chunky diorama proportions inspired by Death's Door / Torchlight; bold readable shapes, no noisy micro-filigree).

Faction Palette:
- [Pick PLAYER palette (#1F2A44 navy, #D4A143 brass, #DDD6C7 cream, #6B4226 leather, #2D323C gunmetal, #2EE8FF cyan glow) OR ENEMY palette (#282C33 cast iron, #A6633C tarnished copper, teal-green verdigris, orange-brown rust, black soot, #4A2328 burgundy cloth, #FF3B1F-#FF5A1F molten orange glow)]

Pose & Proportions:
- Full-body standing bipedal character in a strict symmetrical front-facing A-pose (arms straight angled ~40–45° downward clear of the torso, empty/clawed/fisted hands with NO handheld weapon, legs straight, feet shoulder-width apart facing straight forward).
- Silhouette / build: [e.g., squat gremlin rusher / average soldier / ultra-broad armored juggernaut]

Design (keep bold & uncluttered for 320×320):
- Head: [helmet/hat/visor/eyes]
- Torso: [armor slabs / coat / furnace core / vents]
- Shoulders & Back Peek: [pauldrons / exhaust pipe tips / wind-up key peek]
- Arms & Hands: [bracers / pistons / gloves / claws]
- Legs & Boots: [trousers / greaves / boots / knee plates]

Wear & Asymmetric Damage (optional — medium-scale, chunky & readable):
- Viewer's LEFT (= character's RIGHT): [e.g., intact battered pauldron / bolted copper scrap patch on knee]
- Viewer's RIGHT (= character's LEFT): [e.g., missing pauldron exposing solid rusted ball-joint]
- Surface wear: [rust streaks around rivets, soot scorching above furnace grates, dents, verdigris spots]

Strict TRELLIS 2 & Mixamo constraints: Strictly watertight chunky solid forms. Missing armor always reveals solid chunky structure underneath. NO thin loose wires/tubes/hoses sticking out, NO floating shards, NO separate handheld weapon, NO smoke/fire/sparks, NO floor shadow, NO text or labels.
```

### Template B — Exact 180° Back A-Pose

> **Mirroring Rule (always double-check before sending!):**  
> - **Viewer's LEFT** in the FRONT view (= character's RIGHT) moves to **Viewer's RIGHT** in the BACK view.  
> - **Viewer's RIGHT** in the FRONT view (= character's LEFT) moves to **Viewer's LEFT** in the BACK view.

```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) and Mixamo auto-rig ready 180° BACK A-POSE reference image of the exact [ASSET NAME] shown in the attached front reference image.

Exact continuity: Rotate the attached front render exactly 180° straight behind. Match the hand-painted stylized matte PBR 3D cartoon style, proportions, height, armor colors, weathering, camera elevation, flat solid #E6E6E6 light-grey studio background, soft even diffuse lighting, and framing margins identically.

Pose: Full-body strict symmetrical back-facing A-pose (arms straight angled ~40–45° downward clear of the torso, empty hands, legs straight, heels shoulder-width apart facing away).

CRITICAL LEFT<->RIGHT MIRRORING (rotated 180° from front view):
- Viewer's LEFT side (= character's LEFT): [copy details from Viewer's RIGHT of the front image]
- Viewer's RIGHT side (= character's RIGHT): [copy details from Viewer's LEFT of the front image]

Back Focal Feature (gives front-vs-back clarity at 45° isometric):
- [e.g., brass-and-cyan Aether Core backpack / riveted copper furnace boiler tank / oversized brass wind-up key / pressurized twin-chimney steam boiler]
- Match any exhaust pipes, key tips, or regulator edges peeking behind the shoulders in the front render.

Strict TRELLIS 2 & Mixamo constraints: Strictly watertight chunky solid forms. NO long dangling hoses/wires sticking out into space, NO floating debris, NO weapon, NO smoke/fire/sparks, NO floor shadow, NO text or labels.
```

### Template C — Standalone Weapon / Prop

```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) ready reference image of a standalone [WEAPON OR PROP NAME] for Entropy Architect.

Style lock: Match the EXACT hand-painted stylized matte PBR 3D cartoon style, chunky diorama proportions, and [PLAYER / ENEMY] material palette of the attached reference image(s).

View & Framing:
- Horizontal side profile angled slightly (~10–15° 3/4 view) so barrel thickness, scope/top depth, and side sockets are clearly visible for Image-to-3D reconstruction.
- Barrel pointing straight left. Centered with generous empty margin on all four sides (16:9 horizontal framing; nothing cropped).

Design (chunky, watertight, readable at 320×320 / 200 px/m):
- Primary body: [e.g., dark gunmetal #2D323C receiver & barrel / twin-rail channel]
- Trim & optics: [e.g., bold warm brass #D4A143 rings, collars, chunky scope]
- Glow accents: [e.g., bright glowing cyan #2EE8FF barrel strip / caged condenser vial]
- Attachment points (so Blender can rig/kitbash cleanly): [e.g., clean ergonomic wooden #6B4226 buttstock, pistol grip, front handguard, flat underside tripod mount block, circular brass side-socket port for hose]

Strict TRELLIS 2 constraints: Strictly watertight chunky solid forms. NO tripod/bipod attached, NO dangling hose, NO thin loose wires or fragile filigree, NO floating sparks/lightning/smoke, NO hands or character, NO ground shadow, NO text or labels. Plain solid #E6E6E6 light-grey studio background with soft even diffuse lighting.
```

### Template D — Seamless Painterly Arena Floor Tile (`assets/sprites/floor_pastel.png`)

```text
Generate a seamless top-down orthographic 2D game floor texture (1024×1024 square) in a Death's Door inspired faded pastel watercolor and gouache art style: weathered irregular rounded stone flagstones, muted sage-slate (#586368), warm chalky stone (#747872), dusty lavender-slate shadows (#464C59), soft faded moss peeking between worn crevices, subtle paper and stone grain.

Lighting & Framing constraints: Completely flat even diffuse lighting, NO harsh directional shadows, NO dark black outlines, NO sharp geometric brick grids, NO text, NO characters, cleanly tileable across all four edges.
```

> **Runtime floor layering:** After generating the base tile, run a seamlessness offset/cosine-blend check (no mirroring) and save as `assets/sprites/floor_pastel.png`. `SpriteBank` auto-loads it with `MipMapLinearLinear,Linear` mipmaps, while `RenderSystem` layers an irrational-scale (`4.37×`) low-frequency macro wash overlay and deterministic zero-GC infinite ground scatter (moss tufts, cracks, pebbles, petals, rune slabs) to eliminate repetition across long runs.

---

## 3. TRELLIS 2 (Google Colab L4 GPU — 24 GB VRAM) & Mixamo Runbook

### Colab Runtime Settings
- **GPU:** Select **L4 GPU (24 GB VRAM)** + enable **High-RAM** (≥32 GB RAM, ≥40 GB disk for TRELLIS.2-4B + DINOv3 + `rembg` weights).
- **Resolution:** Use **`512³` or `1024³` cascade**. Do **NOT** use `1536³` on a 24 GB L4 (triggers CUDA OOM). Both `512³`–`1024³` exceed `200 px/m` (`320×320`) sprite fidelity — prefer **`1024³`** when L4 VRAM allows for crisper `200 px/m` surface detail.
- **VRAM Flag:** Enable **low-VRAM / sequential module offloading** so the 1.3B flow models swap cleanly inside 24 GB.
- **Background Tip:** If `rembg` clips hat brims or coat-tails, pre-remove the `#E6E6E6` studio backdrop cleanly before uploading.

### Export & Mixamo Animation Plan

| Asset | TRELLIS 2 Export Target | Mixamo Animations (`.fbx`, no weapon) | Sprite `res` @ `200 px/m` |
| :--- | :---: | :--- | :---: |
| **Player (standing)** | ~15k–25k tris `.glb` | `Rifle Idle` (`36` dirs × `1f`) + **8-way rifle locomotion** (`Run`, `Run Forward Right`, `Run Right`, `Run Backward Right`, `Run Backwards`, `Run Backward Left`, `Run Left`, `Run Forward Left` — `16` dirs × `12f` each, unified for both running & firing) | `320` (`size_m: 1.04–1.10`) |
| **Player (Siege)** | *(assembled: hero + stretched cannon)* | `Firing Rifle Kneeling` (2-frame hold of f1 for `player_siege_idle` `36` dirs × `1f`; full clip for `player_siege_shoot` `36` dirs × `2f` — do **not** use Mixamo's low-ready `Rifle Kneeling Idle`) | `768` (`size_m: 0.72`) |
| **Aether-Carbine** | ~5k–10k tris `.glb` | *(rigid prop — attached in Blender)* | — |
| **Siege Rail-Cannon** | ~8k–12k tris `.glb` | *(rigid prop — stretched + tripod/hose in Blender)* | — |
| **Enemy: Standard (`1.10 m`)** | ~10k–15k tris `.glb` | `Walking` / `Jogging` (`8–12f`), `Idle` (`1f`) | `320` |
| **Enemy: Swarmer (`0.80 m`)** | ~6k–10k tris `.glb` | `Mutant Run` / `Fast Run` (`8–10f`) | `256` |
| **Enemy: Tank (`1.60 m`)** | ~12k–18k tris `.glb` | `Heavy Walking` / `Mutant Walking` (`8–12f`) | `448` |

**Mixamo Hygiene Notes:**
- Check `0.000 m` loop seams and start-foot phase across multi-directional clips (assign per-clip `phase_offset` in `bake_sprites.py` if any clip starts opposite-footed).
- Mixamo FBX imports may drop packed PBR textures — re-link the 4K material from the source `.glb` if needed.
- Root forward/strafe travel is cancelled automatically via `Hips`-bone X/Y centering in `bake_sprites.py`, and Mixamo's `12–18°` strafe/diagonal rifle twist is compensated automatically via `auto_align_muzzle`.

---

## 4. Blender MCP Assembly Recipes

### 4.1 Standing Weapon Attachment (`player_steampunk`)
1. Import the Mixamo-rigged character and `Aether_Carbine.glb` (oriented forward along `-Y`).
2. Position the rifle grip inside `mixamorig:RightHand` on frame 1 and add a **`Child Of`** constraint targeting `mixamorig:RightHand`.
3. Add a **`Damped Track`** constraint on the weapon pointing toward `mixamorig:LeftHand` so the foregrip stays locked to both hands across every frame of `Rifle Run` and `Firing Rifle`.
4. Add a `Plain Axes` Empty named exactly **`Muzzle`** at the center of the barrel exit, parented to the weapon mesh.
5. **Bake visual keyframes before `.glb` export:** Sample `Weapon_Rifle`'s evaluated world transform on every frame (`frame_start..frame_end`), clear runtime constraints (`Child Of` / `Damped Track`) in-memory, and export **only** `Hero_Armature`, `Hero_Body`, `Weapon_Rifle`, and `Muzzle` so Blender 5.3.1 glTF export preserves exact transforms. Keep the master `.blend` untouched (do not overwrite).

### 4.2 Siege Cannon Barrel Stretch + Tripod + Power Hose (`player_siege`)

Because image generators cap at `16:9` and tend to draw slightly shorter barrels, achieve the dramatic **≥2.2× artillery silhouette** cleanly in Blender — keeping the barrel razor-straight and the stock/grip at true hand scale:

1. **Position the kneeling character on `Firing Rifle Kneeling`:** Calibrate **both** `player_siege_idle` and `player_siege_shoot` on the aimed `Firing Rifle Kneeling` stance (Mixamo's `Rifle Kneeling Idle` is a low-ready rest pose). When exporting `player_siege_idle.glb`, keyframe a **2-frame animated hold** of frame 1 so glTF preserves the kneeling armature pose instead of falling back to standing rest T-pose.
2. **Stretch only the barrel forward of the front brass collar:**
   - Optional overall heft boost: scale the entire `Siege_Cannon` uniformly by **`1.15×–1.25×`**.
   - In **Edit Mode** (or via Blender MCP `execute_blender_code` selecting vertices past the barrel-collar cutoff coordinate along the barrel's forward axis), select **all vertices from the front brass collar through the eagle-head muzzle cap** (leaving the wooden buttstock, pistol grip, trigger guard, receiver, and scope untouched at 1:1 human hand scale).
   - Scale that barrel selection along the barrel's forward axis by **`1.5×–1.8×`** anchored at the front brass collar pivot plane. Result: an oversized, out-of-proportion anti-materiel rail-lance with zero warped grips.
   - *(Tip: After stretching, nudge the forward brass stabilizer collar and underside tripod mount block back to uniform spacing if desired, or select only the smooth rail span between the collars for an undistorted stretch.)*
3. **Add the 3-Legged Ground Tripod (chunky hard-surface geometry):**
   - Anchor a dark-gunmetal pivot cradle right against the cannon's **flat underside mounting block**.
   - Extrude/place **3 chunky tapered gunmetal legs** with small **brass foot pads** planted squarely at `Z = 0` (same ground plane as the kneeling boots/knee).
   - Keep the tripod static (parented to root, *not* the recoiling barrel) so only the cannon slides back `+0.12–0.15m` during shoot recoil frames.
4. **Add the Curved Backpack Power Hose:**
   - Create a **Bezier curve** (`bevel_depth = 0.025–0.035m`, `bevel_resolution = 4`) starting inside the character backpack's **lower brass regulator port**, sweeping in a clean heavy arc along the right/under side, and plugging squarely into the cannon receiver's **circular brass side-socket port**.
   - Assign dark gunmetal rubber (`#2A2E35`, roughness `0.78`) with small brass collar rings at both ends.
5. **Attach `Muzzle` Empty:** Parent a `Plain Axes` Empty named exactly **`Muzzle`** at the center of the stretched eagle-head barrel exit.

### 4.3 3-Node Emissive Glow Restoration (After TRELLIS 2)
TRELLIS 2 exports `Base Color`, `Roughness`, and `Metallic`, **not** an Emissive map. In Blender, restore the cartoon glow with 3 quick nodes per material:
1. Sample `Base Color` → `Separate Color (HSV)` (or color-distance check against target glow hue: cyan `#2EE8FF` for player/weapons, molten orange `#FF4D1A` for enemies).
2. Pass `Value × Saturation` mask through a tight `Map Range` (or `Color Ramp`, e.g. `0.55 → 0.85`) to isolate only the bright glowing cores/rails.
3. Plug `Base Color` into Principled BSDF `Emission Color` and the mask × `2.5–3.5` into `Emission Strength`. Keep non-emissive surfaces matte (`Roughness ~0.80–0.88`).

### 4.4 Sprite Atlas Baking Notes (`tools/bake_sprites.py`)
- **Resolution & Filtering:** Bake PC-first at **`--pitch 45.0 --px-per-m 200.0`** (matches `IsoProjection.Y_SCALE = 0.72f` and supersamples `IsoProjection.WORLD_UNITS_PER_METER = 58.0f`), with `scene.render.filter_size = 1.0` for crisp edges and `.atlas` header `filter: MipMapLinearLinear,Linear` (LibGDX auto-generates mipmaps on load).
- **Multi-page atlas & caching:** Pack across `≤ 4096×4096` pages (`entities.png`, `entities2.png`, ...) separated by a blank line per LibGDX `TextureAtlas` spec (zero Java changes), and use the per-model bake cache (`--no-cache` to force rebuild) so editing one model skips re-rendering unchanged clips.
- **Visibility & grounding hygiene:** Exclude hidden glTF helper meshes (`not o.visible_get()`, `o.hide_render`, `glTF_not_exported` collection) so Blender's invisible `2.0 m` `Icosphere` never shrinks sprites, lifts feet off shadows, or breaks root centering. Sample animations with exact float subframes, pin per-frame X/Y centering to the evaluated `Hips` bone, lock `base_min_z` across the clip to preserve vertical bounce, and apply per-clip `phase_offset` when aligning multi-directional stride loops.
- **Auto-aligned muzzles & metadata-rich `muzzles.json`:** Enable `auto_align_muzzle` per clip (cancels Mixamo's `12–18°` strafe rifle twist and eliminates legacy `SIEGE_YAW_OFFSET_DEG` hacks) and export `_meta.px_per_m`, `orig_w`, `orig_h`, `anchor_y`, and `dirs` in `assets/sprites/muzzles.json` so Java muzzle flashes, smoke, bullets, and **procedural archetype VFX** (Shotgun flare cone, Minigun barrel heat/steam, Railgun laser/arcs, Seeker pods) stay **pixel-locked** to the barrel exit at any resolution or world scale.
- **PC-first animation budgets:**
  - `player_idle`: `36` dirs × `1f` @ `320×320`
  - 8-way `player_run_{f,fr,r,br,b,bl,l,fl}`: `16` dirs × `12f` @ `320×320` (unified for running & firing; recoil kickback sold in code)
  - `player_siege_idle`: `36` dirs × `1f` @ `768×768`
  - `player_siege_shoot`: `36` dirs × `2f` @ `768×768`
  - Enemies (`200 px/m`): `16` dirs × `8–12f` (`320` standard, `256` swarmer, `448` tank)
- **Post-bake audit gate:** Assert `CLIPPED: 0` across every packed region, verify `abs(avg_yaw_err) <= 1.5°` for every region in `muzzles.json`, and visually inspect contact strips against the `y = 0.20` feet anchor line and X center guide.

---

## 5. New Enemy Roster (Wave 4–8 Steampunk Trio — Design, Rigging & Prompts)

All three new enemies are **Mixamo-ready bipedal humanoids** locked to the **Enemy Faction Palette** (Dark Cast Iron `#282C33`, Tarnished Copper `#A6633C`, Teal-Green Verdigris, Orange-Brown Rust, Black Soot, Muted Burgundy Cloth `#4A2328`, Molten Furnace Glow `#FF3B1F`–`#FF5A1F`) so they separate instantly from the cool navy/gold/cyan hero.

### 5.1 Full 6-Enemy Silhouette, Rigging & Atlas Budget Table (`200 px/m`, 45° pitch)

| Enemy | Codename | Debut | Height | Silhouette Read | TRELLIS 2 Tris | Mixamo Animations (`.fbx`, no weapon) | Atlas Prefix | Sprite `res` |
| :--- | :--- | :---: | :---: | :--- | :---: | :--- | :--- | :---: |
| `SWARMER` | Cinder Gremlin | W2 | `0.80 m` | Squat frantic rusher | ~6k–10k | `Mutant Run` / `Fast Run` (`16` dirs × `8–10f`) | `enemy_swarmer` | `256` |
| **`BOILER`** | **Slag-Keg Sapper** | **W4** | **`1.00 m`** | **Round copper potbelly pressure-keg + glowing amber grate** | **~10k–14k** | **`Mutant Run` / `Jogging` (`16` dirs × `8–10f`)** | **`enemy_boiler`** | **`320`** |
| `STANDARD` | Foundry Trooper | W1 | `1.10 m` | Balanced industrial soldier | ~10k–15k | `Walking` / `Jogging` (`16` dirs × `8–12f`) | `enemy_standard` | `320` |
| **`GUNNER`** | **Foundry Rivet-Fusilier** | **W6** | **`1.15 m`** | **Tall burgundy duster coat + stovepipe visor + Cinder-Carbine** | **~12k–16k** | **`Rifle Walk` / `Rifle Run` (`16` dirs × `10–12f`) + `Firing Rifle` (`16` dirs × `1f`)** | **`enemy_gunner`** | **`384`** |
| **`CHARGER`** | **Piston-Horn Rammer** | **W8** | **`1.35 m`** | **Wide hunched iron plow-shoulders + twin curved copper horns** | **~12k–18k** | **`Heavy Walking` + `Bull Charge / Fast Run` (`16` dirs × `8–12f`)** | **`enemy_charger`** | **`384`** |
| `TANK` | Furnace Juggernaut | W3 | `1.60 m` | Massive armored wall | ~12k–18k | `Heavy Walking` / `Mutant Walking` (`16` dirs × `8–12f`) | `enemy_tank` | `448` |

> **Blender note for `GUNNER` (`Cinder-Carbine`):** Rig empty-handed in Mixamo, then attach the standalone `Cinder_Carbine.glb` using the exact Section 4.1 recipe (`Child Of` `mixamorig:RightHand`, `Damped Track` `mixamorig:LeftHand`, `Muzzle` empty at barrel exit) and bake visual keyframes before `.glb` export. Restore molten orange glow (`#FF4D1A`) with the Section 4.3 3-node emissive setup.

---

### 5.2 Boiler — "Slag-Keg Sapper" (`1.00 m`, `320×320`)

#### Front A-Pose Prompt
```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) and Mixamo auto-rig ready FRONT A-POSE reference image of the "Slag-Keg Sapper", a squat volatile furnace-boiler enemy for Entropy Architect, designed to read crisply at 320×320 (200 px/m supersampled) isometric 45° sprite scale.

Style lock: Match the EXACT hand-painted stylized matte PBR 3D cartoon art style, lighting, plain solid neutral light-grey studio background (#E6E6E6), and generous framing margins of the attached reference image (chunky diorama proportions inspired by Death's Door / Torchlight; bold readable shapes, no noisy micro-filigree).

Faction Palette (ENEMY):
- Dark cast iron (#282C33), tarnished copper (#A6633C), teal-green verdigris around rivets/seams, orange-brown rust streaks, black furnace soot, muted burgundy cloth (#4A2328), molten orange-amber furnace glow (#FF3B1F–#FFAA22).

Pose & Proportions:
- Full-body standing bipedal character in a strict symmetrical front-facing A-pose (arms straight angled ~40–45° downward clear of the torso, empty chunky fisted hands with NO weapon, short thick legs straight, feet shoulder-width apart facing straight forward).
- Silhouette / build: Short, squat, top-heavy potbelly keg (~1.00 m scale) with a wide round riveted copper boiler dominating the torso.

Design (bold & uncluttered for 320×320):
- Head: Small domed cast-iron pressure helmet nestled right into the boiler collar with a chunky brass pressure-valve crown on top and a single glowing molten-orange slit visor.
- Torso: Huge bulging riveted tarnished-copper pressure-boiler belly bound by two thick dark cast-iron iron bands, featuring a wide arched front furnace grate glowing intensely molten amber-orange (#FF5A1F to #FFAA22).
- Shoulders & Back Peek: Heavy cast-iron rounded cap pauldrons; stubby twin brass pressure-release valve nubs peeking just behind the shoulders.
- Arms & Hands: Short chunky cast-iron piston-braced arms with thick copper cuffs and heavy fisted iron gauntlets.
- Legs & Boots: Short stubby riveted cast-iron greaves with muted burgundy cloth wraps at the knees and heavy flat iron stomp-boots.

Wear & Asymmetric Damage (medium-scale, chunky):
- Viewer's LEFT (= character's RIGHT): Intact battered copper boiler plate with teal-green verdigris pooling around heavy rivets.
- Viewer's RIGHT (= character's LEFT): Bolted dark cast-iron scrap patch slapped over a dented seam with bright orange-brown rust streaks.
- Surface wear: Dark black soot scorching above the glowing front furnace grate.

Strict TRELLIS 2 & Mixamo constraints: Strictly watertight chunky solid forms. Missing armor always reveals solid chunky structure underneath. NO thin loose wires/tubes/hoses sticking out, NO floating shards, NO separate handheld weapon, NO smoke/fire/sparks, NO floor shadow, NO text or labels.
```

#### 180° Back A-Pose Prompt
```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) and Mixamo auto-rig ready 180° BACK A-POSE reference image of the exact "Slag-Keg Sapper" shown in the attached front reference image.

Exact continuity: Rotate the attached front render exactly 180° straight behind. Match the hand-painted stylized matte PBR 3D cartoon style, proportions, height, armor colors, weathering, camera elevation, flat solid #E6E6E6 light-grey studio background, soft even diffuse lighting, and framing margins identically.

Pose: Full-body strict symmetrical back-facing A-pose (arms straight angled ~40–45° downward clear of the torso, empty hands, legs straight, heels shoulder-width apart facing away).

CRITICAL LEFT<->RIGHT MIRRORING (rotated 180° from front view):
- Viewer's LEFT side (= character's LEFT): Bolted dark cast-iron scrap patch with bright orange-brown rust streaks (copied from Viewer's RIGHT of the front image).
- Viewer's RIGHT side (= character's RIGHT): Intact battered copper boiler plate with teal-green verdigris around rivets (copied from Viewer's LEFT of the front image).

Back Focal Feature (front-vs-back clarity at 45° isometric):
- Huge chunky riveted copper furnace backplate with a round glowing molten-orange rear inspection hatch, an oversized chunky brass shut-off handwheel bolted flush to the lower boiler back, and the stubby twin brass pressure-release valve nubs matching the shoulder peeks from the front render.

Strict TRELLIS 2 & Mixamo constraints: Strictly watertight chunky solid forms. NO long dangling hoses/wires sticking out into space, NO floating debris, NO weapon, NO smoke/fire/sparks, NO floor shadow, NO text or labels.
```

---

### 5.3 Gunner — "Foundry Rivet-Fusilier" (`1.15 m`, `384×384`) + Cinder-Carbine

#### Front A-Pose Prompt
```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) and Mixamo auto-rig ready FRONT A-POSE reference image of the "Foundry Rivet-Fusilier", a tall mid-range industrial rifleman enemy for Entropy Architect, designed to read crisply at 384×384 (200 px/m supersampled) isometric 45° sprite scale.

Style lock: Match the EXACT hand-painted stylized matte PBR 3D cartoon art style, lighting, plain solid neutral light-grey studio background (#E6E6E6), and generous framing margins of the attached reference image (chunky diorama proportions inspired by Death's Door / Torchlight; bold readable shapes, no noisy micro-filigree).

Faction Palette (ENEMY):
- Dark cast iron (#282C33), tarnished copper (#A6633C), teal-green verdigris around rivets/seams, orange-brown rust streaks, black furnace soot, muted burgundy cloth (#4A2328), molten orange glow (#FF3B1F–#FF5A1F).

Pose & Proportions:
- Full-body standing bipedal character in a strict symmetrical front-facing A-pose (arms straight angled ~40–45° downward clear of the torso, empty gloved hands with NO handheld weapon, legs straight, feet shoulder-width apart facing straight forward).
- Silhouette / build: Tall, upright, lean-shouldered industrial marksman (~1.15 m scale) wearing a heavy burgundy duster coat over cast-iron chest armor.

Design (bold & uncluttered for 384×384):
- Head: Tall dark cast-iron stovepipe welding helmet with a bold tarnished-copper horizontal rim band and a single large circular glowing molten-orange cyclops visor lens in the center.
- Torso: Heavy muted burgundy cloth (#4A2328) trench/duster coat flared solidly to mid-thigh, belted with a chunky copper buckle and covered by a slanted cast-iron chestplate with a small glowing orange ammo-furnace slit.
- Shoulders & Back Peek: Asymmetric heavy iron shoulder capelet over the coat; the top caps of a chunky riveted copper ammo-hopper pack peeking behind both shoulders.
- Arms & Hands: Burgundy coat sleeves with heavy dark cast-iron forearm bracers and thick empty soot-stained iron-knuckled gloves.
- Legs & Boots: Heavy dark gunmetal trousers tucked into thick cuffed tarnished-copper knee guards and chunky cast-iron foundry boots.

Wear & Asymmetric Damage (medium-scale, chunky):
- Viewer's LEFT (= character's RIGHT): Intact rounded tarnished-copper pauldron bolted firmly over the burgundy shoulder.
- Viewer's RIGHT (= character's LEFT): Smaller battered cast-iron shoulder plate with a bold orange-brown rust streak and chipped corner.
- Surface wear: Soot darkening along the coat hem, teal-green verdigris around chest rivets and copper belt buckle.

Strict TRELLIS 2 & Mixamo constraints: Strictly watertight chunky solid forms. Keep coat hem thick and solid against legs (no fluttering paper-thin flaps). NO thin loose wires/tubes/hoses sticking out, NO floating shards, NO separate handheld weapon, NO smoke/fire/sparks, NO floor shadow, NO text or labels.
```

#### 180° Back A-Pose Prompt
```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) and Mixamo auto-rig ready 180° BACK A-POSE reference image of the exact "Foundry Rivet-Fusilier" shown in the attached front reference image.

Exact continuity: Rotate the attached front render exactly 180° straight behind. Match the hand-painted stylized matte PBR 3D cartoon style, proportions, height, armor colors, weathering, camera elevation, flat solid #E6E6E6 light-grey studio background, soft even diffuse lighting, and framing margins identically.

Pose: Full-body strict symmetrical back-facing A-pose (arms straight angled ~40–45° downward clear of the torso, empty hands, legs straight, heels shoulder-width apart facing away).

CRITICAL LEFT<->RIGHT MIRRORING (rotated 180° from front view):
- Viewer's LEFT side (= character's LEFT): Smaller battered cast-iron shoulder plate with rust streak and chipped corner (copied from Viewer's RIGHT of the front image).
- Viewer's RIGHT side (= character's RIGHT): Intact rounded tarnished-copper pauldron bolted over the burgundy shoulder (copied from Viewer's LEFT of the front image).

Back Focal Feature (front-vs-back clarity at 45° isometric):
- Compact chunky riveted tarnished-copper slag-ammo hopper backpack mounted solidly to the back of the burgundy coat, with two short thick cast-iron chimney caps matching the shoulder peeks from the front view and a small glowing molten-orange sight-gauge window in the center.

Strict TRELLIS 2 & Mixamo constraints: Strictly watertight chunky solid forms. NO long dangling hoses/wires sticking out into space, NO floating debris, NO weapon, NO smoke/fire/sparks, NO floor shadow, NO text or labels.
```

#### Standalone Weapon Prompt — Cinder-Carbine (Template C)
```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) ready reference image of a standalone "Cinder-Carbine", an industrial steampunk enemy slug-rifle for Entropy Architect.

Style lock: Match the EXACT hand-painted stylized matte PBR 3D cartoon style, chunky diorama proportions, and ENEMY material palette (#282C33 cast iron, #A6633C tarnished copper, teal-green verdigris, orange-brown rust, black soot, #FF3B1F–#FF5A1F molten orange glow) of the attached reference image(s).

View & Framing:
- Horizontal side profile angled slightly (~10–15° 3/4 view) so barrel thickness, top iron sights, and chunky side chamber depth are clearly visible for Image-to-3D reconstruction.
- Barrel pointing straight left. Centered with generous empty margin on all four sides (16:9 horizontal framing; nothing cropped).

Design (chunky, watertight, readable at 384×384 / 200 px/m):
- Primary body: Heavy dark cast-iron (#282C33) boxy receiver and wide stubby cylindrical barrel with thick soot-blackened muzzle bell.
- Trim & details: Bold tarnished-copper (#A6633C) barrel collar bands, chunky top heat-shield shroud, and oversized square iron rivets.
- Glow accents: Bright glowing molten-orange (#FF5A1F) caged furnace-chamber cylinder embedded directly beneath the receiver and glowing orange cooling slots near the muzzle.
- Attachment points: Clean chunky dark soot-stained wooden buttstock, thick pistol grip, and solid rounded underside foregrip for two-handed Mixamo rifle rigging.

Strict TRELLIS 2 constraints: Strictly watertight chunky solid forms. NO tripod/bipod attached, NO dangling hose, NO thin loose wires or fragile filigree, NO floating sparks/smoke, NO hands or character, NO ground shadow, NO text or labels. Plain solid #E6E6E6 light-grey studio background with soft even diffuse lighting.
```

---

### 5.4 Charger — "Piston-Horn Rammer" (`1.35 m`, `384×384`)

#### Front A-Pose Prompt
```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) and Mixamo auto-rig ready FRONT A-POSE reference image of the "Piston-Horn Rammer", a hunched broad-shouldered bulldozer charger enemy for Entropy Architect, designed to read crisply at 384×384 (200 px/m supersampled) isometric 45° sprite scale.

Style lock: Match the EXACT hand-painted stylized matte PBR 3D cartoon art style, lighting, plain solid neutral light-grey studio background (#E6E6E6), and generous framing margins of the attached reference image (chunky diorama proportions inspired by Death's Door / Torchlight; bold readable shapes, no noisy micro-filigree).

Faction Palette (ENEMY):
- Dark cast iron (#282C33), tarnished copper (#A6633C), teal-green verdigris around rivets/seams, orange-brown rust streaks, black furnace soot, muted burgundy cloth (#4A2328), molten orange glow (#FF3B1F–#FF5A1F).

Pose & Proportions:
- Full-body standing bipedal character in a strict symmetrical front-facing A-pose (arms straight angled ~40–45° downward clear of the torso, empty oversized armored fisted gauntlets with NO weapon, legs straight, wide heavy stance shoulder-width apart facing straight forward).
- Silhouette / build: Broad, hulking, slightly hunched forward wedge-shaped rammer (~1.35 m scale) noticeably wider than the Foundry Trooper and slightly leaner/faster-looking than the massive Furnace Juggernaut.

Design (bold & uncluttered for 384×384):
- Head: Low-set turtle-like cast-iron battering helmet tucked deep between massive shoulder slopes, featuring a single wide glowing molten-orange horizontal visor slit.
- Torso: Sloped angular cast-iron locomotive plow chestplate reinforced with a bold riveted tarnished-copper V-shaped bumper keel down the center and small glowing orange exhaust vents flanking the sternum.
- Shoulders & Back Peek: Oversized sloped iron plow-pauldrons crowned with twin thick, chunky, forward-curving tarnished-copper bull-ram horns; two thick blackened cast-iron smokestack exhaust pipes peeking boldly behind the upper back.
- Arms & Hands: Thick hydraulic-rod upper arms with oversized riveted cast-iron piston-gauntlets built for bulldozing.
- Legs & Boots: Heavy dark cast-iron greaves with copper knee-bumpers, muted burgundy thigh straps, and wide spiked-front iron locomotive boots.

Wear & Asymmetric Damage (medium-scale, chunky):
- Viewer's LEFT (= character's RIGHT): Intact polished-edge copper plow horn and clean riveted iron pauldron with light verdigris around bolts.
- Viewer's RIGHT (= character's LEFT): Slightly blunted copper horn with a bolted dark-iron repair collar and heavy orange-brown rust streaks down the chestplate seam.
- Surface wear: Heavy black soot scorching around the back smokestack crowns and front plow vents.

Strict TRELLIS 2 & Mixamo constraints: Strictly watertight chunky solid forms. Keep horns thick, blunt, and firmly fused to the pauldrons. NO thin loose wires/tubes/hoses sticking out, NO floating shards, NO separate handheld weapon, NO smoke/fire/sparks, NO floor shadow, NO text or labels.
```

#### 180° Back A-Pose Prompt
```text
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) and Mixamo auto-rig ready 180° BACK A-POSE reference image of the exact "Piston-Horn Rammer" shown in the attached front reference image.

Exact continuity: Rotate the attached front render exactly 180° straight behind. Match the hand-painted stylized matte PBR 3D cartoon style, proportions, height, armor colors, weathering, camera elevation, flat solid #E6E6E6 light-grey studio background, soft even diffuse lighting, and framing margins identically.

Pose: Full-body strict symmetrical back-facing A-pose (arms straight angled ~40–45° downward clear of the torso, empty hands, wide straight stance facing away).

CRITICAL LEFT<->RIGHT MIRRORING (rotated 180° from front view):
- Viewer's LEFT side (= character's LEFT): Slightly blunted copper horn with bolted dark-iron repair collar and heavy orange-brown rust streaks (copied from Viewer's RIGHT of the front image).
- Viewer's RIGHT side (= character's RIGHT): Intact copper plow horn and clean riveted iron pauldron with light verdigris (copied from Viewer's LEFT of the front image).

Back Focal Feature (front-vs-back clarity at 45° isometric):
- Twin chunky blackened cast-iron angled exhaust smokestacks bolted firmly to a riveted tarnished-copper horizontal steam-manifold block across the upper back (matching the smokestack peeks from the front view), with a glowing molten-orange vertical boiler furnace core set neatly between the shoulder blades.

Strict TRELLIS 2 & Mixamo constraints: Strictly watertight chunky solid forms. NO long dangling hoses/wires sticking out into space, NO floating debris, NO weapon, NO smoke/fire/sparks, NO floor shadow, NO text or labels.
```
