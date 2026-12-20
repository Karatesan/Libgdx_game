# Plan: Baking Combined Player + Weapon Sprites in Blender (Option 2)

This guide documents how to replace the runtime hand-socket weapon overlay (`renderHeldWeapon`) with **pre-baked combined player+weapon sprite sheets** rendered directly from Blender via `tools/bake_sprites.py`.

Use this approach if you want true 3D occlusion between the player's arms/coat/shoulders and each gun across all 360° angles, baked weapon contact shadows on the coat, and exact per-frame muzzle tip alignment.

---

## 1. Blender Scene Preparation

### 1.1 Fix `Main_siege_protocol` yaw directly in the source / batch spec
Measured from the current `assets/sprites/entities.png` sheet (`player_siege`, 36 angles):
- Frame `33` (`330°`) faces East (`+X`)
- Frame `6` (`60°`) faces North (`+Y`)
- Frame `15` (`150°`) faces West (`-X`)
- Frame `24` (`240°`) faces South (`-Y`)

The model currently has a constant **`+30°` CCW offset** relative to LibGDX aim angles (`atan2`). When you next re-bake sprites:
1. Update `yaw_offset` for `player_siege` in `tools/bake_sprites.py` `BATCH_SPECS` from `90.0` to **`60.0`** (verify after baking that `idx=0` points straight East `+X`).
2. Once re-baked with `yaw_offset: 60.0`, reset `IsoProjection.SIEGE_YAW_OFFSET_DEG` in Java from `-30f` to `0f`.

### 1.2 Create Combined Player + Weapon `.glb` / `.blend` Assemblies
For each weapon archetype, build a combined mesh/hierarchy using `Main_combat` as the base:
- `player_basic` (`Main_combat` + `Basic_weapon`)
- `player_shotgun` (`Main_combat` + `Shotgun`)
- `player_minigun` (`Main_combat` + `Minigun`)
- `player_railgun` (`Main_combat` + `Railgun`)

Recommended steps in Blender:
1. Import `Main_combat` and center its feet at `(0, 0, 0)` facing `+X` (or match your existing `yaw_offset`).
2. Import the weapon mesh, scale it proportionally to the player's hands (`weapon_size / player_height` matching `~0.4–0.65m` depending on gun class), and position/parent it to the right/dominant hand bone (or the root `OffsetNode` if the mesh is static).
3. If the hands are slightly open/closed differently per weapon (e.g. two-handed rifle grip for `Shotgun`/`Railgun`/`Minigun` vs. compact pistol grip for `Basic_weapon`), tweak the arm pose in Blender and save as separate `.glb` files (`player_basic.glb`, `player_shotgun.glb`, `player_minigun.glb`, `player_railgun.glb`) in your `raw_models_dir`.
4. **Add a `Muzzle` empty marker** (`Add -> Empty -> Plain Axes`, named exactly `Muzzle`) positioned right at the center of the barrel exit pointing forward along `+X` (or the barrel axis). Parenting `Muzzle` under the same hierarchy as the weapon lets the baker compute exact per-angle muzzle coordinates automatically.
5. Keep all characters normalized to the same world height (`size_m: 1.10`) so foot-contact grounding stays consistent across weapon swaps.

---

## 2. Extend `tools/bake_sprites.py`

### 2.1 Add Combined Entries to `BATCH_SPECS`
Add 4 new entries (keep the existing `player` and `weapon_*` entries as fallbacks during migration, or remove them once verified to save atlas space):

```python
{"key": "player_basic",   "aliases": ("Main_combat_basic",),   "mode": "char", "size_m": 1.10, "res": 128, "num_angles": 36, "yaw_offset": 90.0},
{"key": "player_shotgun", "aliases": ("Main_combat_shotgun",), "mode": "char", "size_m": 1.10, "res": 128, "num_angles": 36, "yaw_offset": 90.0},
{"key": "player_minigun", "aliases": ("Main_combat_minigun",), "mode": "char", "size_m": 1.10, "res": 128, "num_angles": 36, "yaw_offset": 90.0},
{"key": "player_railgun", "aliases": ("Main_combat_railgun",), "mode": "char", "size_m": 1.10, "res": 128, "num_angles": 36, "yaw_offset": 90.0},
```

> **Note:** Use `36` angles (`10°` steps) for combined player+weapon sprites so aiming feels silky smooth (16 angles feels noticeably choppy for a gun barrel). Keep `enemy_*` at 16 angles to conserve atlas memory.

### 2.2 Keep Weapon Framing Consistent (No Bounding-Box Drift)
In `setup_scene_and_import(...)`:
- Right now `cx, cy, cz` are computed from the combined mesh bounding box. For a long gun like `Railgun` or `Minigun`, the barrel extends far in front of the player, which **shifts the player's torso backward away from `(0, 0)`** if centered by bounding box!
- **Fix for combined player+weapon assemblies:** Center `cx, cy` on the **character body mesh only** (e.g. name the character mesh `PlayerBody` or exclude meshes whose name contains `Weapon`/`Muzzle` from the `cx, cy` pivot calculation), and set `cz` to `min(zs)` of the body/feet. That guarantees the player's feet stay pinned directly over the contact shadow regardless of barrel length.

### 2.3 Export Exact Muzzle Coordinates (`sprites/muzzles.json`)
During `render_model_frames(...)`, if `bpy.data.objects.get("Muzzle")` exists:
1. After setting `pivot.rotation_euler.z`, call `bpy.context.view_layer.update()`.
2. Read the world-space position `mw = muzzle.matrix_world.translation` (relative to the character's foot pivot at `(0, 0, 0)`).
3. Convert meters to pixels (`* 100.0`) or store normalized offsets relative to `orig` frame size (`u, v`), or project through `bpy_extras.object_utils.world_to_camera_view(scene, cam, mw)`.
4. Write `assets/sprites/muzzles.json` keyed by region name:

```json
{
  "player_basic":   [{"dx": 18.4, "dy": 2.1, "z": 20.5}, ...],
  "player_shotgun": [{"dx": 23.1, "dy": 1.6, "z": 21.0}, ...],
  "player_siege":   [{"dx": 28.5, "dy": 0.0, "z": 22.8}, ...]
}
```
This lets bullets, smoke, and muzzle flashes spawn from the *exact pixel* of the barrel exit on every angle without manual constant tuning.

---

## 3. Atlas Packing & Memory Budget

Current `assets/sprites/entities.atlas` is `2048×2048` (`~16 MB` RGBA8888 uncompressed in GPU VRAM).
Approximate trimmed area per new combined weapon set (`36` frames at `128×128`, ~65–85% filled):
- 4 combined sets × 36 frames = **144 frames**
- Roughly `~1.0M–1.5M` extra pixels after alpha trimming.

Options:
- **Recommended:** Remove the now-redundant separate `weapon_basic`, `weapon_shotgun`, `weapon_minigun`, `weapon_railgun` (144 frames) and base `player` (16 frames) once combined sprites are verified. Total sheet size should stay comfortably inside **`2048×2048`**.
- **Fallback:** If packing overflows `2048×2048`, increase max atlas page size in `tools/bake_sprites.py` to `4096×4096` (keep in mind older/budget Android GPUs prefer ≤ `2048×2048` per page, or split into two LibGDX atlas pages).

Run the baker:
```powershell
blender -b --python tools/bake_sprites.py -- batch <raw_models_dir> assets/sprites --pitch 45.0
```

---

## 4. Minimal Java Integration (`core/src/`)

### 4.1 `SpriteBank.java`
Add optional region arrays loaded from `entities.atlas` with graceful fallback:
```java
private Array<TextureAtlas.AtlasRegion> playerBasicFrames;
private Array<TextureAtlas.AtlasRegion> playerShotgunFrames;
private Array<TextureAtlas.AtlasRegion> playerMinigunFrames;
private Array<TextureAtlas.AtlasRegion> playerRailgunFrames;

public Array<TextureAtlas.AtlasRegion> getPlayerCombinedFrames(WeaponVisualType type) {
    if (type == null) return playerBasicFrames;
    return switch (type) {
        case SHOTGUN -> playerShotgunFrames;
        case MINIGUN -> playerMinigunFrames;
        case RAILGUN -> playerRailgunFrames;
        default -> playerBasicFrames;
    };
}
```
Optionally load `sprites/muzzles.json` using LibGDX `JsonReader` into a small `float[5][36][3]` lookup table (zero GC at runtime).

### 4.2 `RenderSystem.java`
In the standing branch of `renderPlayerAndWeapon(...)`:
1. Check `Array<TextureAtlas.AtlasRegion> combined = spriteBank.getPlayerCombinedFrames(weaponType);`.
2. If `combined != null && combined.size > 0`:
   - Select the angle frame with `SpriteBank.selectRegion(combined, transform.rotation)`.
   - Apply subtle backward recoil shift along `-aimDir` (just like `player_siege` does now) instead of moving a separate gun sprite.
   - Draw the single combined sprite with `anchorNormY = 0.11f` and skip `renderHeldWeapon(...)`.
3. Otherwise fall back transparently to the current `player` + `renderHeldWeapon(...)` hand-socket rig.

### 4.3 `IsoProjection.java` / `WeaponSystem.java` / `EntityFactory.java`
- Keep `IsoProjection.weaponMuzzleDistance(...)` as fallback, or override `(muzzleX, muzzleY)` from `spriteBank.getMuzzleOffset(type, angleDeg)` if `muzzles.json` is loaded.
- Keep `BulletComponent.spawnSweepPending = true` so frame-1 swept collision always covers `[playerCenter → muzzle → nextPos]`.

---

## 5. Verification Checklist After Switching
- All 4 weapon sets (`BASIC`, `SHOTGUN`, `MINIGUN`, `RAILGUN`) + `player_siege` face exact East at `index 0` (`0°`).
- Rotating 360° in-game keeps feet anchored squarely inside the dual-layer contact shadow (no barrel-length pivot shift).
- Bullets, gunsmoke puffs, and directional muzzle flashes originate cleanly at the baked barrel mouth across all cardinal and diagonal angles.
- Headless `:core:balance` still works cleanly with `SpriteBank` never loaded (`effectsLayer == null`).
