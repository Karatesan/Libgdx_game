#!/usr/bin/env python3
"""
Blender 360-degree sprite baker + LibGDX TextureAtlas packer for Entropy Architect.

Works locally with Blender or in Google Colab using only Python stdlib plus
Blender's built-in bpy, mathutils, and numpy (no external pip dependencies).

Usage:
  blender -b --python tools/bake_sprites.py -- batch <raw_models_dir> <out_sprites_dir> [--pitch 45.0]
  blender -b --python tools/bake_sprites.py -- bake <model> <out_dir> <size_m> <res> [num_angles] [yaw_offset] [char|weapon] [--pitch 45.0]
  blender -b --python tools/bake_sprites.py -- --help
"""

import argparse
import json
import math
import os
import shutil
import sys
import tempfile

import bpy
import numpy as np
from mathutils import Vector


# Default batch definitions (standardized filenames inside raw_models_dir).
# Characters use 16 full-360° angles with shift_y=0.30 (feet pinned to 20% from bottom).
# Weapons use 36 full-360° angles (10° steps) centered with shift_y=0.0.
BATCH_SPECS = [
    {"key": "player", "aliases": ("Main_combat",), "mode": "char", "size_m": 1.10, "res": 128, "num_angles": 16, "yaw_offset": 0.0},
    {"key": "enemy_standard", "aliases": ("Standard_enemy_combat",), "mode": "char", "size_m": 1.10, "res": 128, "num_angles": 16, "yaw_offset": 0.0},
    {"key": "enemy_swarmer", "aliases": ("Swarmer_enemy_combat",), "mode": "char", "size_m": 0.80, "res": 96, "num_angles": 16, "yaw_offset": 0.0},
    {"key": "enemy_tank", "aliases": ("Tank_enemy_combat",), "mode": "char", "size_m": 1.60, "res": 192, "num_angles": 16, "yaw_offset": 0.0},
    {"key": "weapon_basic", "aliases": ("Basic_weapon",), "mode": "weapon", "size_m": 0.85, "res": 96, "num_angles": 36, "yaw_offset": 0.0},
    {"key": "weapon_shotgun", "aliases": ("Shotgun",), "mode": "weapon", "size_m": 0.90, "res": 96, "num_angles": 36, "yaw_offset": 0.0},
    {"key": "weapon_minigun", "aliases": ("Minigun",), "mode": "weapon", "size_m": 0.95, "res": 96, "num_angles": 36, "yaw_offset": 0.0},
    {"key": "weapon_railgun", "aliases": ("Railgun",), "mode": "weapon", "size_m": 1.05, "res": 96, "num_angles": 36, "yaw_offset": 0.0},
    {"key": "weapon_siege", "aliases": ("Main_siege_protocol",), "mode": "weapon", "size_m": 1.05, "res": 96, "num_angles": 36, "yaw_offset": 0.0},
]

SUPPORTED_EXTS = (".glb", ".gltf", ".fbx")
ALPHA_THRESHOLD = 4
TRIM_MARGIN = 1
ATLAS_PAD = 2
CHAR_SHIFT_Y = 0.30


def get_script_args():
    if "--" in sys.argv:
        return sys.argv[sys.argv.index("--") + 1:]
    return []


def next_pow2(value):
    p = 1
    while p < value:
        p <<= 1
    return p


def find_model_file(models_dir, key, aliases=(), explicit_file=None):
    if explicit_file:
        candidate = os.path.join(models_dir, explicit_file)
        if os.path.isfile(candidate):
            return candidate
    for stem in (key, *aliases):
        for ext in SUPPORTED_EXTS:
            candidate = os.path.join(models_dir, f"{stem}{ext}")
            if os.path.isfile(candidate):
                return candidate
    return None


def configure_color_management(scene):
    for vt in ("AgX", "Filmic", "Standard"):
        try:
            scene.view_settings.view_transform = vt
            break
        except TypeError:
            continue
    scene.view_settings.look = "None"
    scene.view_settings.exposure = 0.0
    scene.view_settings.gamma = 1.0


def apply_pastel_matte_materials():
    """Soften materials into a Death's Door matte faded-pastel diorama finish."""
    for mat in bpy.data.materials:
        if not mat.use_nodes or mat.node_tree is None:
            continue
        nt = mat.node_tree
        for node in list(nt.nodes):
            if node.type != "BSDF_PRINCIPLED":
                continue

            # Matte roughness
            r_in = node.inputs.get("Roughness")
            if r_in is not None:
                for link in list(r_in.links):
                    nt.links.remove(link)
                r_in.default_value = 0.88

            # Soft low specular
            s_in = node.inputs.get("Specular IOR Level") or node.inputs.get("Specular")
            if s_in is not None:
                for link in list(s_in.links):
                    nt.links.remove(link)
                s_in.default_value = 0.18

            # Subtle HSV desaturation + slight lift on Base Color
            bc_in = node.inputs.get("Base Color")
            if bc_in is None:
                continue

            # Avoid double-injecting if node already feeds from our HSV node
            already_pastel = any(
                link.from_node.name == "EA_PastelHSV" for link in bc_in.links
            )
            if already_pastel:
                continue

            hsv = nt.nodes.new("ShaderNodeHueSaturation")
            hsv.name = "EA_PastelHSV"
            hsv.inputs["Hue"].default_value = 0.5
            hsv.inputs["Saturation"].default_value = 0.80
            hsv.inputs["Value"].default_value = 1.04
            hsv.inputs["Fac"].default_value = 1.0

            if bc_in.is_linked:
                src_socket = bc_in.links[0].from_socket
                nt.links.remove(bc_in.links[0])
                nt.links.new(src_socket, hsv.inputs["Color"])
            else:
                hsv.inputs["Color"].default_value = tuple(bc_in.default_value)

            nt.links.new(hsv.outputs["Color"], bc_in)


def setup_scene_and_import(input_file, target_size, res, is_weapon, pitch_deg):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene

    ext = os.path.splitext(input_file)[1].lower()
    if ext == ".fbx":
        bpy.ops.import_scene.fbx(filepath=input_file)
    elif ext in (".glb", ".gltf"):
        bpy.ops.import_scene.gltf(filepath=input_file)
    else:
        raise ValueError(f"Unsupported model extension: {ext}")

    imported = list(scene.objects)
    roots = [o for o in imported if o.parent is None]
    meshes = [o for o in imported if o.type == "MESH"]
    if not meshes:
        raise RuntimeError(f"No mesh objects found in {input_file}")

    # Normalize scale & pivot (char: Z-height + feet at Z=0 | weapon: max-axis + centered)
    pivot = bpy.data.objects.new("Pivot", None)
    offset_node = bpy.data.objects.new("OffsetNode", None)
    scene.collection.objects.link(pivot)
    scene.collection.objects.link(offset_node)
    offset_node.parent = pivot
    for r in roots:
        r.parent = offset_node

    bpy.context.view_layer.update()
    depsgraph = bpy.context.evaluated_depsgraph_get()
    xs, ys, zs = [], [], []
    for m in meshes:
        eval_m = m.evaluated_get(depsgraph)
        for v in eval_m.bound_box:
            w = eval_m.matrix_world @ Vector(v)
            xs.append(w.x)
            ys.append(w.y)
            zs.append(w.z)

    dx, dy, dz = max(xs) - min(xs), max(ys) - min(ys), max(zs) - min(zs)
    ref_dim = max(dx, dy, dz) if is_weapon else dz
    scale = target_size / max(ref_dim, 1e-4)

    cx = (min(xs) + max(xs)) * 0.5
    cy = (min(ys) + max(ys)) * 0.5
    cz = (min(zs) + max(zs)) * 0.5 if is_weapon else min(zs)

    offset_node.scale = (scale, scale, scale)
    offset_node.location = (-cx * scale, -cy * scale, -cz * scale)
    bpy.context.view_layer.update()

    # Pastel matte material pass
    apply_pastel_matte_materials()

    # Fixed orthographic isometric camera (100 px = 1 meter)
    cam_data = bpy.data.cameras.new("IsoCam")
    cam_data.type = "ORTHO"
    cam_data.ortho_scale = res / 100.0
    cam_data.shift_y = 0.0 if is_weapon else CHAR_SHIFT_Y
    cam = bpy.data.objects.new("IsoCam", cam_data)
    scene.collection.objects.link(cam)
    pitch_rad = math.radians(pitch_deg)
    cam.location = (0.0, -10.0 * math.cos(pitch_rad), 10.0 * math.sin(pitch_rad))
    cam.rotation_euler = (math.radians(90.0 - pitch_deg), 0.0, 0.0)
    scene.camera = cam

    # Warm pastel key sun + cool rim light + lavender-slate ambient fill
    key_data = bpy.data.lights.new("KeySun", type="SUN")
    key_data.color = (1.0, 0.95, 0.88)
    key_data.energy = 2.8
    key_data.angle = math.radians(18.0)
    key = bpy.data.objects.new("KeySun", key_data)
    scene.collection.objects.link(key)
    key.rotation_euler = (math.radians(45.0), math.radians(15.0), math.radians(-35.0))

    rim_data = bpy.data.lights.new("RimSun", type="SUN")
    rim_data.color = (0.78, 0.85, 1.0)
    rim_data.energy = 0.85
    rim_data.angle = math.radians(20.0)
    rim = bpy.data.objects.new("RimSun", rim_data)
    scene.collection.objects.link(rim)
    rim.rotation_euler = (math.radians(35.0), math.radians(-15.0), math.radians(145.0))

    world = bpy.data.worlds.new("World")
    scene.world = world
    world.use_nodes = True
    bg = world.node_tree.nodes.get("Background")
    if bg is not None:
        bg.inputs[0].default_value = (0.68, 0.72, 0.84, 1.0)
        bg.inputs[1].default_value = 0.72

    # Transparent RGBA PNG output
    try:
        scene.render.engine = "BLENDER_EEVEE_NEXT"
    except TypeError:
        scene.render.engine = "BLENDER_EEVEE"

    configure_color_management(scene)
    scene.render.film_transparent = True
    scene.render.resolution_x = res
    scene.render.resolution_y = res
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"

    return scene, pivot


def render_model_frames(input_file, out_dir, region_name, size_m, res, num_angles, yaw_offset, is_weapon, pitch_deg):
    os.makedirs(out_dir, exist_ok=True)
    scene, pivot = setup_scene_and_import(os.path.abspath(input_file), size_m, res, is_weapon, pitch_deg)
    scene.frame_set(1)

    rendered = []
    # Full 360° counter-clockwise turntable matching LibGDX atan2 (0=+X East, 90=+Y North)
    for idx in range(num_angles):
        deg = idx * (360.0 / num_angles)
        pivot.rotation_euler.z = math.radians(deg + yaw_offset)
        frame_path = os.path.join(out_dir, f"{region_name}_{idx:02d}.png")
        scene.render.filepath = frame_path
        bpy.ops.render.render(write_still=True)
        rendered.append((region_name, idx, frame_path))

    return rendered


def load_and_trim_frame(path):
    """Load an RGBA PNG via Blender into a bottom-to-top numpy float32 array and trim alpha."""
    img = bpy.data.images.load(path, check_existing=False)
    try:
        w, h = img.size[0], img.size[1]
        buf = np.empty(w * h * 4, dtype=np.float32)
        img.pixels.foreach_get(buf)
        arr = buf.reshape((h, w, 4))  # Row 0 = bottom in Blender
    finally:
        bpy.data.images.remove(img)

    alpha_u8 = np.clip(arr[:, :, 3] * 255.0, 0.0, 255.0)
    ys, xs = np.nonzero(alpha_u8 > ALPHA_THRESHOLD)

    if ys.size == 0 or xs.size == 0:
        # Empty frame fallback: preserve a minimal 1x1 pixel at bottom-left
        return {
            "pixels": arr[0:1, 0:1, :].copy(),
            "orig_w": w,
            "orig_h": h,
            "trim_w": 1,
            "trim_h": 1,
            "offset_x": 0,
            "offset_y": 0,
        }

    min_x = max(0, int(xs.min()) - TRIM_MARGIN)
    max_x = min(w - 1, int(xs.max()) + TRIM_MARGIN)
    min_y = max(0, int(ys.min()) - TRIM_MARGIN)  # bottom-left origin
    max_y = min(h - 1, int(ys.max()) + TRIM_MARGIN)

    trimmed = arr[min_y:max_y + 1, min_x:max_x + 1, :].copy()
    trim_h, trim_w = trimmed.shape[0], trimmed.shape[1]

    return {
        "pixels": trimmed,
        "orig_w": w,
        "orig_h": h,
        "trim_w": trim_w,
        "trim_h": trim_h,
        "offset_x": min_x,
        "offset_y": min_y,  # bottom-left offset matches LibGDX .atlas convention
    }


def try_shelf_pack(items, atlas_w, pad):
    """Pack items top-down using PNG coordinates (y=0 at top). Returns (placements, needed_h)."""
    x = pad
    y = pad
    row_h = 0
    placements = []
    for item in items:
        tw, th = item["trim_w"], item["trim_h"]
        if tw + pad * 2 > atlas_w:
            return None, 0
        if x + tw + pad > atlas_w:
            x = pad
            y += row_h + pad
            row_h = 0
        placements.append((item, x, y))
        x += tw + pad
        if th > row_h:
            row_h = th
    total_h = y + row_h + pad
    return placements, total_h


def pack_atlas(frame_entries, out_sprites_dir):
    """Trim, shelf-pack into power-of-2 entities.png, and write LibGDX entities.atlas."""
    os.makedirs(out_sprites_dir, exist_ok=True)
    items = []
    total_area = 0
    for region_name, idx, path in frame_entries:
        data = load_and_trim_frame(path)
        data["region_name"] = region_name
        data["index"] = idx
        items.append(data)
        total_area += (data["trim_w"] + ATLAS_PAD) * (data["trim_h"] + ATLAS_PAD)

    # Sort tallest first for tighter shelf packing
    sorted_items = sorted(items, key=lambda it: (-it["trim_h"], -it["trim_w"], it["region_name"], it["index"]))

    est_side = max(256, next_pow2(int(math.sqrt(max(total_area, 1)) * 1.15)))
    atlas_w = est_side
    placements = None
    atlas_h = 0
    while atlas_w <= 8192:
        placements, needed_h = try_shelf_pack(sorted_items, atlas_w, ATLAS_PAD)
        if placements is not None:
            pow2_h = next_pow2(needed_h)
            if pow2_h <= atlas_w * 2:
                atlas_h = pow2_h
                break
        atlas_w *= 2

    if placements is None or atlas_h > 8192:
        raise RuntimeError(f"Failed to pack {len(items)} frames into an atlas <= 8192px.")

    # Blender image buffer is bottom-to-top: row 0 = bottom, row atlas_h-1 = top.
    # For a placement at PNG top-left (px, py_top) with height th:
    # its bottom row in Blender coordinates is bottom_y = atlas_h - (py_top + th).
    canvas = np.zeros((atlas_h, atlas_w, 4), dtype=np.float32)
    for item, px, py_top in placements:
        tw, th = item["trim_w"], item["trim_h"]
        bottom_y = atlas_h - (py_top + th)
        canvas[bottom_y:bottom_y + th, px:px + tw, :] = item["pixels"]

    png_path = os.path.abspath(os.path.join(out_sprites_dir, "entities.png"))
    atlas_path = os.path.abspath(os.path.join(out_sprites_dir, "entities.atlas"))

    out_img = bpy.data.images.new("entities_atlas", width=atlas_w, height=atlas_h, alpha=True, float_buffer=False)
    out_img.pixels.foreach_set(canvas.ravel())
    out_img.filepath_raw = png_path
    out_img.file_format = "PNG"
    out_img.save()
    bpy.data.images.remove(out_img)

    # Restore deterministic order in entities.atlas (region name, frame index)
    placements_by_key = sorted(placements, key=lambda p: (p[0]["region_name"], p[0]["index"]))

    lines = [
        "entities.png",
        f"size: {atlas_w},{atlas_h}",
        "format: RGBA8888",
        "filter: Linear,Linear",
        "repeat: none",
    ]
    for item, px, py_top in placements_by_key:
        lines.extend([
            item["region_name"],
            "  rotate: false",
            f"  xy: {px}, {py_top}",
            f"  size: {item['trim_w']}, {item['trim_h']}",
            f"  orig: {item['orig_w']}, {item['orig_h']}",
            f"  offset: {item['offset_x']}, {item['offset_y']}",
            f"  index: {item['index']}",
        ])

    with open(atlas_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")

    print(f"[bake_sprites] Packed {len(items)} frames into {png_path} ({atlas_w}x{atlas_h}) and {atlas_path}")


def cmd_batch(args):
    models_dir = os.path.abspath(args.raw_models_dir)
    out_dir = os.path.abspath(args.out_sprites_dir)
    if not os.path.isdir(models_dir):
        print(f"[bake_sprites] ERROR: Models directory not found: {models_dir}", file=sys.stderr)
        sys.exit(1)

    manifest = {}
    manifest_path = os.path.join(models_dir, "manifest.json")
    if os.path.isfile(manifest_path):
        with open(manifest_path, "r", encoding="utf-8") as f:
            manifest = json.load(f)
        print(f"[bake_sprites] Loaded overrides from {manifest_path}")

    temp_root = tempfile.mkdtemp(prefix="ea_bake_")
    all_frames = []
    try:
        baked_count = 0
        for spec in BATCH_SPECS:
            key = spec["key"]
            aliases = spec.get("aliases", ())
            override = manifest.get(key, {}) if isinstance(manifest, dict) else {}
            model_path = find_model_file(models_dir, key, aliases, override.get("file"))
            if model_path is None:
                expected = ", ".join((key, *aliases))
                print(f"[bake_sprites] WARN: Missing model for '{key}' (expected one of: {expected} with .glb/.gltf/.fbx) — skipping.")
                continue

            size_m = float(override.get("size_m", spec["size_m"]))
            res = int(override.get("res", spec["res"]))
            num_angles = int(override.get("num_angles", spec["num_angles"]))
            yaw_offset = float(override.get("yaw_offset", spec["yaw_offset"]))
            is_weapon = (override.get("mode", spec["mode"]).lower() == "weapon")

            print(
                f"[bake_sprites] Baking {key} ({os.path.basename(model_path)}): "
                f"{num_angles} dirs, {res}px, size={size_m}m, yaw_offset={yaw_offset}, pitch={args.pitch}"
            )
            frames = render_model_frames(
                input_file=model_path,
                out_dir=os.path.join(temp_root, key),
                region_name=key,
                size_m=size_m,
                res=res,
                num_angles=num_angles,
                yaw_offset=yaw_offset,
                is_weapon=is_weapon,
                pitch_deg=args.pitch,
            )
            all_frames.extend(frames)
            baked_count += 1

        if not all_frames:
            print("[bake_sprites] WARN: No models found to bake. Nothing written.")
            return

        pack_atlas(all_frames, out_dir)
        print(f"[bake_sprites] Done! Baked {baked_count} model(s), {len(all_frames)} total frames.")
    finally:
        shutil.rmtree(temp_root, ignore_errors=True)


def cmd_bake(args):
    model_path = os.path.abspath(args.model)
    out_dir = os.path.abspath(args.out_dir)
    if not os.path.isfile(model_path):
        print(f"[bake_sprites] ERROR: Model file not found: {model_path}", file=sys.stderr)
        sys.exit(1)

    base_name = os.path.splitext(os.path.basename(model_path))[0]
    is_weapon = (args.mode.lower() == "weapon")
    print(
        f"[bake_sprites] Single bake {base_name}: "
        f"{args.num_angles} dirs, {args.res}px, size={args.size_m}m, "
        f"yaw_offset={args.yaw_offset}, mode={args.mode}, pitch={args.pitch}"
    )
    render_model_frames(
        input_file=model_path,
        out_dir=out_dir,
        region_name=base_name,
        size_m=args.size_m,
        res=args.res,
        num_angles=args.num_angles,
        yaw_offset=args.yaw_offset,
        is_weapon=is_weapon,
        pitch_deg=args.pitch,
    )
    print(f"[bake_sprites] Saved frames to {out_dir}")


def build_parser():
    parser = argparse.ArgumentParser(
        prog="blender -b --python tools/bake_sprites.py --",
        description="Bake 360-degree Death's Door-style pastel isometric sprites and pack LibGDX entities.atlas.",
    )
    sub = parser.add_subparsers(dest="command", required=True)

    p_batch = sub.add_parser("batch", help="Bake all models from raw_models/ and pack entities.atlas + entities.png.")
    p_batch.add_argument("raw_models_dir", help="Folder containing player.glb, enemy_*.glb, weapon_*.glb, optional manifest.json.")
    p_batch.add_argument("out_sprites_dir", help="Output folder (e.g. assets/sprites).")
    p_batch.add_argument("--pitch", type=float, default=45.0, help="Isometric camera pitch in degrees (default: 45.0).")
    p_batch.set_defaults(func=cmd_batch)

    p_bake = sub.add_parser("bake", help="Bake a single model into PNG frames for quick inspection.")
    p_bake.add_argument("model", help="Path to .glb, .gltf, or .fbx file.")
    p_bake.add_argument("out_dir", help="Directory to write <name>_00.png.. frames.")
    p_bake.add_argument("size_m", type=float, help="Target size in meters (height for char, max axis for weapon).")
    p_bake.add_argument("res", type=int, help="Square frame resolution in pixels.")
    p_bake.add_argument("num_angles", type=int, nargs="?", default=16, help="Number of 360-deg frames (default: 16).")
    p_bake.add_argument("yaw_offset", type=float, nargs="?", default=0.0, help="Initial yaw offset in degrees (default: 0.0).")
    p_bake.add_argument("mode", nargs="?", choices=("char", "weapon"), default="char", help="char or weapon (default: char).")
    p_bake.add_argument("--pitch", type=float, default=45.0, help="Isometric camera pitch in degrees (default: 45.0).")
    p_bake.set_defaults(func=cmd_bake)

    return parser


def main():
    parser = build_parser()
    script_args = get_script_args()
    args = parser.parse_args(script_args)
    args.func(args)


if __name__ == "__main__":
    main()
