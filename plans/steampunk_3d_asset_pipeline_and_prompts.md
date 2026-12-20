# Steampunk 3D Asset Pipeline & Reusable Prompt Guide

Self-contained style bible, copy-paste image-generation prompt templates, TRELLIS 2 Colab (L4 GPU) runbook, Mixamo rigging guide, and Blender MCP assembly recipes (including the **Siege Cannon barrel stretch + tripod + power hose**) for **Entropy Architect**.

---

## 1. Master Style Bible (Visual Consistency Lock)

Every asset generated for Entropy Architect must share these exact visual rules so new characters, enemies, bosses, and props look like they come from the same game:

- **Art Style:** Hand-painted stylized **matte PBR 3D cartoon render** — chunky, readable diorama proportions inspired by *Death's Door* / *Torchlight* / stylized *League of Legends*.
- **Readability Target:** **`160×160` px** sprites rendered at **45° isometric camera pitch** (`IsoProjection.Y_SCALE = 0.72f`, `--pitch 45.0`). Favor **bold silhouette anchors & medium-scale color blocks** over tiny filigree or 1px scratches.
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
Generate a single clean, 3D-modeling / Image-to-3D (TRELLIS 2) and Mixamo auto-rig ready FRONT A-POSE reference image of [ASSET NAME & ROLE] designed to read crisply at 160x160 isometric 45° sprite scale.

Style lock: Match the EXACT hand-painted stylized matte PBR 3D cartoon art style, lighting, plain solid neutral light-grey studio background (#E6E6E6), and generous framing margins of the attached reference image (chunky diorama proportions inspired by Death's Door / Torchlight; bold readable shapes, no noisy micro-filigree).

Faction Palette:
- [Pick PLAYER palette (#1F2A44 navy, #D4A143 brass, #DDD6C7 cream, #6B4226 leather, #2D323C gunmetal, #2EE8FF cyan glow) OR ENEMY palette (#282C33 cast iron, #A6633C tarnished copper, teal-green verdigris, orange-brown rust, black soot, #4A2328 burgundy cloth, #FF3B1F-#FF5A1F molten orange glow)]

Pose & Proportions:
- Full-body standing bipedal character in a strict symmetrical front-facing A-pose (arms straight angled ~40–45° downward clear of the torso, empty/clawed/fisted hands with NO handheld weapon, legs straight, feet shoulder-width apart facing straight forward).
- Silhouette / build: [e.g., squat gremlin rusher / average soldier / ultra-broad armored juggernaut]

Design (keep bold & uncluttered for 160x160):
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

Design (chunky, watertight, readable at 160x160):
- Primary body: [e.g., dark gunmetal #2D323C receiver & barrel / twin-rail channel]
- Trim & optics: [e.g., bold warm brass #D4A143 rings, collars, chunky scope]
- Glow accents: [e.g., bright glowing cyan #2EE8FF barrel strip / caged condenser vial]
- Attachment points (so Blender can rig/kitbash cleanly): [e.g., clean ergonomic wooden #6B4226 buttstock, pistol grip, front handguard, flat underside tripod mount block, circular brass side-socket port for hose]

Strict TRELLIS 2 constraints: Strictly watertight chunky solid forms. NO tripod/bipod attached, NO dangling hose, NO thin loose wires or fragile filigree, NO floating sparks/lightning/smoke, NO hands or character, NO ground shadow, NO text or labels. Plain solid #E6E6E6 light-grey studio background with soft even diffuse lighting.
```

---

## 3. TRELLIS 2 (Google Colab L4 GPU — 24 GB VRAM) & Mixamo Runbook

### Colab Runtime Settings
- **GPU:** Select **L4 GPU (24 GB VRAM)** + enable **High-RAM** (≥32 GB RAM, ≥40 GB disk for TRELLIS.2-4B + DINOv3 + `rembg` weights).
- **Resolution:** Use **`512³` or `1024³` cascade**. Do **NOT** use `1536³` on a 24 GB L4 (triggers CUDA OOM, and `512³`–`1024³` already exceeds `160×160` sprite fidelity).
- **VRAM Flag:** Enable **low-VRAM / sequential module offloading** so the 1.3B flow models swap cleanly inside 24 GB.
- **Background Tip:** If `rembg` clips hat brims or coat-tails, pre-remove the `#E6E6E6` studio backdrop cleanly before uploading.

### Export & Mixamo Animation Plan

| Asset | TRELLIS 2 Export Target | Mixamo Animations (`.fbx`, no weapon) | Sprite `res` (suggested) |
| :--- | :---: | :--- | :---: |
| **Player (Alternate)** | ~15k–25k tris `.glb` | `Rifle Idle`, `Rifle Run`, `Firing Rifle`, `Rifle Kneeling Idle`, `Firing Rifle Kneeling` | `160` |
| **Aether-Carbine** | ~5k–10k tris `.glb` | *(rigid prop — attached in Blender)* | — |
| **Siege Rail-Cannon** | ~8k–12k tris `.glb` | *(rigid prop — stretched + tripod/hose in Blender)* | — |
| **Enemy: Standard** | ~10k–15k tris `.glb` | `Walking` / `Jogging`, `Idle` | `160` |
| **Enemy: Swarmer** | ~6k–10k tris `.glb` | `Mutant Run` / `Fast Run` | `128` *(or `160`)* |
| **Enemy: Tank** | ~12k–18k tris `.glb` | `Heavy Walking` / `Mutant Walking` | `224` *(or `160`)* |

---

## 4. Blender MCP Assembly Recipes

### 4.1 Standing Weapon Attachment (`player_steampunk`)
1. Import the Mixamo-rigged character and `Aether_Carbine.glb` (oriented forward along `-Y`).
2. Position the rifle grip inside `mixamorig:RightHand` on frame 1 and add a **`Child Of`** constraint targeting `mixamorig:RightHand`.
3. Add a **`Damped Track`** constraint on the weapon pointing toward `mixamorig:LeftHand` so the foregrip stays locked to both hands across every frame of `Rifle Run` and `Firing Rifle`.
4. Add a `Plain Axes` Empty named exactly **`Muzzle`** at the center of the barrel exit, parented to the weapon mesh.

### 4.2 Siege Cannon Barrel Stretch + Tripod + Power Hose (`player_siege`)

Because image generators cap at `16:9` and tend to draw slightly shorter barrels, achieve the dramatic **≥2.2× artillery silhouette** cleanly in Blender — keeping the barrel razor-straight and the stock/grip at true hand scale:

1. **Position the kneeling character** using `Rifle Kneeling Idle` (and `Firing Rifle Kneeling` for shoot recoil frames).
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
- Bake at **`--pitch 45.0`** to match `IsoProjection.Y_SCALE = 0.72f`.
- Use **body-only pivot centering** (`cx, cy` computed from the character body mesh only, excluding `Weapon_*` and `Muzzle`) so feet stay pinned squarely over the contact shadow regardless of the stretched Siege Cannon length.
- Recommended key-pose animation budgets (saves VRAM while staying snappy):
  - `player_steampunk`: `idle` (1f) + `run` (6f) + `shoot` (2f)
  - `player_siege`: `idle` (1f) + `shoot` (2f)
- Export `assets/sprites/muzzles.json` from the `Muzzle` Empty so `RenderSystem.java` spawns bullets, smoke, and **procedural archetype VFX** (Shotgun flare cone, Minigun barrel heat/steam, Railgun laser/arcs, Seeker pods) from the exact pixel of the barrel exit.
