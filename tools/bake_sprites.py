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
import hashlib
import json
import math
import os
import shutil
import sys
import tempfile

import bpy
from bpy_extras.object_utils import world_to_camera_view
import numpy as np
from mathutils import Vector


# Default batch definitions (standardized filenames inside raw_models_dir).
# yaw_offset aligns index 0 to +X East (matching LibGDX atan2: 0=+X East, 90=+Y North).
# Characters (incl. player_siege) use shift_y=0.30 (feet pinned to 20% from bottom).
# Weapons use 36 full-360° angles (10° steps) centered with shift_y=0.0.
DEFAULT_PX_PER_METER = 200.0
HERO_UNIFORM_SCALE = 1.10 / 0.944  # Uniform scale across idle, 8-way run, and Siege

BATCH_SPECS = [
    {"key": "player", "aliases": ("Main_combat",), "mode": "char", "size_m": 1.10, "res": 256, "num_angles": 16, "yaw_offset": 90.0},
    {"key": "player_idle", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 1.10, "res": 320, "num_angles": 36, "yaw_offset": 90.0, "anim_frames": 1, "auto_align_muzzle": True},
    {"key": "player_run_f", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 1.10, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
    {"key": "player_run_fr", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 1.10, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
    {"key": "player_run_r", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 1.10, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
    {"key": "player_run_br", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 1.10, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
    {"key": "player_run_b", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 1.10, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
    {"key": "player_run_bl", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 1.10, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
    {"key": "player_run_l", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 1.10, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
    {"key": "player_run_fl", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 1.10, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 12, "auto_align_muzzle": True, "phase_offset": 0.0},
    {"key": "player_siege_idle", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 0.72, "res": 768, "num_angles": 36, "yaw_offset": 90.0, "anim_frames": 1, "auto_align_muzzle": True},
    {"key": "player_siege_shoot", "aliases": (), "mode": "char", "uniform_scale": HERO_UNIFORM_SCALE, "size_m": 0.72, "res": 768, "num_angles": 36, "yaw_offset": 90.0, "anim_frames": 2, "auto_align_muzzle": True, "align_frame0_only": True},
    {"key": "enemy_standard", "aliases": ("Standard_enemy_combat",), "mode": "char", "size_m": 1.05, "res": 320, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 10},
    {"key": "enemy_swarmer", "aliases": ("Swarmer_enemy_combat",), "mode": "char", "size_m": 0.68, "res": 256, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 10},
    {"key": "enemy_tank", "aliases": ("Tank_enemy_combat",), "mode": "char", "size_m": 1.55, "res": 512, "num_angles": 16, "yaw_offset": 90.0, "anim_frames": 10},
    {"key": "weapon_basic", "aliases": ("Basic_weapon",), "mode": "weapon", "size_m": 0.85, "res": 192, "num_angles": 36, "yaw_offset": 180.0},
    {"key": "weapon_shotgun", "aliases": ("Shotgun",), "mode": "weapon", "size_m": 0.90, "res": 192, "num_angles": 36, "yaw_offset": 270.0},
    {"key": "weapon_minigun", "aliases": ("Minigun",), "mode": "weapon", "size_m": 0.95, "res": 192, "num_angles": 36, "yaw_offset": 90.0},
    {"key": "weapon_railgun", "aliases": ("Railgun",), "mode": "weapon", "size_m": 1.05, "res": 192, "num_angles": 36, "yaw_offset": 90.0},
    {"key": "player_siege", "aliases": ("Main_siege_protocol", "weapon_siege"), "mode": "char", "size_m": 1.25, "res": 320, "num_angles": 36, "yaw_offset": 90.0},
]

PROP_PREFIXES = ("Weapon_", "Siege_", "Muzzle")

SUPPORTED_EXTS = (".glb", ".gltf", ".fbx")
ALPHA_THRESHOLD = 4
TRIM_MARGIN = 1
ATLAS_PAD = 8
DILATE_ITERS = 4
MAX_PAGE_SIZE = 4096
CHAR_SHIFT_Y = 0.30
CACHE_SCHEMA_VERSION = "v2_dilated_3dmuzzle"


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


def get_pivot_meshes(meshes, is_weapon):
    """For characters, compute pivot/height from body mesh(es) only (excluding Weapon_*, Siege_*, Muzzle)."""
    if is_weapon:
        return meshes
    body = [m for m in meshes if not m.name.startswith(PROP_PREFIXES)]
    return body if body else meshes


def compute_world_bounds(objs):
    bpy.context.view_layer.update()
    depsgraph = bpy.context.evaluated_depsgraph_get()
    xs, ys, zs = [], [], []
    for m in objs:
        eval_m = m.evaluated_get(depsgraph)
        for v in eval_m.bound_box:
            w = eval_m.matrix_world @ Vector(v)
            xs.append(w.x)
            ys.append(w.y)
            zs.append(w.z)
    return min(xs), max(xs), min(ys), max(ys), min(zs), max(zs)


def set_scene_frame_float(scene, frame_float):
    """Evaluate exact floating-point frame position using integer frame + subframe."""
    frame_int = int(math.floor(frame_float))
    subframe = float(frame_float - frame_int)
    scene.frame_set(frame_int, subframe=subframe)


def get_hips_world_xy():
    """Return evaluated world-space (x, y) of the visible armature's Hips bone, or None."""
    bpy.context.view_layer.update()
    depsgraph = bpy.context.evaluated_depsgraph_get()
    for obj in bpy.context.scene.objects:
        if obj.type != "ARMATURE" or not obj.visible_get() or obj.hide_render:
            continue
        eval_arm = obj.evaluated_get(depsgraph)
        if eval_arm.pose is None:
            continue
        for pb in eval_arm.pose.bones:
            if "hips" in pb.name.lower():
                w = eval_arm.matrix_world @ pb.head
                return float(w.x), float(w.y)
    return None


def get_action_frame_samples(num_samples, phase_offset=0.0):
    """Return evenly spaced float frame positions across the active animation range."""
    if num_samples <= 1:
        return [1.0]
    f_start = None
    f_end = None
    # Prefer active action(s) on visible armature objects
    for obj in bpy.context.scene.objects:
        if obj.type != "ARMATURE" or not obj.visible_get() or obj.hide_render:
            continue
        ad = obj.animation_data
        if ad is not None and ad.action is not None:
            s, e = float(ad.action.frame_range[0]), float(ad.action.frame_range[1])
            if e > s:
                f_start = s if f_start is None else min(f_start, s)
                f_end = e if f_end is None else max(f_end, e)
    if f_start is None or f_end is None:
        for act in bpy.data.actions:
            s, e = float(act.frame_range[0]), float(act.frame_range[1])
            if e > s:
                f_start = s if f_start is None else min(f_start, s)
                f_end = e if f_end is None else max(f_end, e)
    if f_start is None or f_end is None or f_end <= f_start:
        return [1.0]
    # For looping animations avoid duplicating the exact seam frame
    span = f_end - f_start
    return [f_start + (((i / num_samples) + phase_offset) % 1.0) * span for i in range(num_samples)]


def setup_scene_and_import(input_file, target_size, res, is_weapon, pitch_deg, px_per_m=DEFAULT_PX_PER_METER, uniform_scale=None):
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
    visible_imported = [
        o for o in imported
        if o.visible_get()
        and not o.hide_render
        and not any(c.name == "glTF_not_exported" for c in o.users_collection)
    ]
    roots = [o for o in visible_imported if o.parent is None]
    meshes = [o for o in visible_imported if o.type == "MESH"]
    if not meshes:
        raise RuntimeError(f"No visible mesh objects found in {input_file}")

    # Normalize scale & pivot (char: body-only Z-height + feet at Z=0 | weapon: max-axis + centered)
    pivot = bpy.data.objects.new("Pivot", None)
    offset_node = bpy.data.objects.new("OffsetNode", None)
    scene.collection.objects.link(pivot)
    scene.collection.objects.link(offset_node)
    offset_node.parent = pivot
    for r in roots:
        r.parent = offset_node

    pivot_meshes = get_pivot_meshes(meshes, is_weapon)
    scene.frame_set(1)
    min_x, max_x, min_y, max_y, min_z, max_z = compute_world_bounds(pivot_meshes)

    dx, dy, dz = max_x - min_x, max_y - min_y, max_z - min_z
    ref_dim = max(dx, dy, dz) if is_weapon else dz
    scale = float(uniform_scale) if uniform_scale is not None else (target_size / max(ref_dim, 1e-4))

    cx = (min_x + max_x) * 0.5
    cy = (min_y + max_y) * 0.5
    cz = (min_z + max_z) * 0.5 if is_weapon else min_z

    offset_node.scale = (scale, scale, scale)
    offset_node.location = (-cx * scale, -cy * scale, -cz * scale)
    bpy.context.view_layer.update()

    # Pastel matte material pass
    apply_pastel_matte_materials()

    # Fixed orthographic isometric camera (px_per_m pixels = 1 baked meter)
    cam_data = bpy.data.cameras.new("IsoCam")
    cam_data.type = "ORTHO"
    cam_data.ortho_scale = res / float(px_per_m)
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
    scene.render.filter_size = 1.0
    scene.render.resolution_x = res
    scene.render.resolution_y = res
    scene.render.resolution_percentage = 100
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"

    return scene, pivot, offset_node, pivot_meshes, scale, cz


def find_weapon_obj_for_muzzle(muzzle_obj):
    if muzzle_obj is not None and muzzle_obj.parent is not None:
        return muzzle_obj.parent
    for obj in bpy.context.scene.objects:
        if obj.name.startswith(("Weapon_", "Siege_")) and obj.type in ("MESH", "EMPTY"):
            return obj
    return None


def wrap_signed_deg(deg):
    r = (deg + 180.0) % 360.0 - 180.0
    return r


def render_model_frames(
    input_file,
    out_dir,
    region_name,
    size_m,
    res,
    num_angles,
    yaw_offset,
    is_weapon,
    pitch_deg,
    anim_frames=1,
    px_per_m=DEFAULT_PX_PER_METER,
    uniform_scale=None,
    auto_align_muzzle=False,
    align_frame0_only=False,
    phase_offset=0.0,
):
    os.makedirs(out_dir, exist_ok=True)
    scene, pivot, offset_node, pivot_meshes, scale, base_cz = setup_scene_and_import(
        os.path.abspath(input_file), size_m, res, is_weapon, pitch_deg,
        px_per_m=px_per_m, uniform_scale=uniform_scale,
    )
    muzzle_obj = bpy.data.objects.get("Muzzle")
    weapon_obj = find_weapon_obj_for_muzzle(muzzle_obj)
    frame_numbers = get_action_frame_samples(anim_frames, phase_offset=phase_offset)

    effective_yaw_offset = float(yaw_offset)
    if auto_align_muzzle and muzzle_obj is not None and weapon_obj is not None:
        pivot.rotation_euler.z = 0.0
        sum_dx, sum_dy = 0.0, 0.0
        align_frames = frame_numbers[:1] if align_frame0_only else frame_numbers
        for fnum in align_frames:
            set_scene_frame_float(scene, fnum)
            bpy.context.view_layer.update()
            mp = muzzle_obj.matrix_world.translation
            wp = weapon_obj.matrix_world.translation
            sum_dx += float(mp.x - wp.x)
            sum_dy += float(mp.y - wp.y)
        if math.hypot(sum_dx, sum_dy) > 1e-4:
            avg_deg = math.degrees(math.atan2(sum_dy, sum_dx))
            effective_yaw_offset = -avg_deg
            print(
                f"[bake_sprites] auto_align_muzzle {region_name} (f0_only={align_frame0_only}): "
                f"raw_barrel_deg={avg_deg:+.2f} -> effective_yaw_offset={effective_yaw_offset:+.2f}"
            )
    elif auto_align_muzzle:
        print(f"[bake_sprites] WARN auto_align_muzzle skipped for {region_name}: muzzle={muzzle_obj} weapon={weapon_obj}")

    base_min_z = None
    if not is_weapon:
        pivot.rotation_euler.z = 0.0
        offset_node.location = (0.0, 0.0, 0.0)
        for fnum in frame_numbers:
            set_scene_frame_float(scene, fnum)
            bpy.context.view_layer.update()
            _, _, _, _, min_z, _ = compute_world_bounds(pivot_meshes)
            base_min_z = min_z if base_min_z is None else min(base_min_z, min_z)

    rendered = []
    muzzles = {}
    idx0_barrel_errs = []
    anchor_y = 0.50 if is_weapon else (0.50 - CHAR_SHIFT_Y)
    for fi, fnum in enumerate(frame_numbers):
        set_scene_frame_float(scene, fnum)
        # Re-center body X/Y per frame so Mixamo root motion stays pinned in-place
        pivot.rotation_euler.z = 0.0
        offset_node.location = (0.0, 0.0, 0.0)
        bpy.context.view_layer.update()
        if is_weapon:
            min_x, max_x, min_y, max_y, min_z, max_z = compute_world_bounds(pivot_meshes)
            cx = (min_x + max_x) * 0.5
            cy = (min_y + max_y) * 0.5
            cz = (min_z + max_z) * 0.5
        else:
            hips_xy = get_hips_world_xy()
            if hips_xy is not None:
                cx, cy = hips_xy
            else:
                min_x, max_x, min_y, max_y, _, _ = compute_world_bounds(pivot_meshes)
                cx = (min_x + max_x) * 0.5
                cy = (min_y + max_y) * 0.5
            cz = base_min_z if base_min_z is not None else base_cz
        # offset_node already has scale applied; subtract world-space body center
        offset_node.location = (-cx, -cy, -cz)
        bpy.context.view_layer.update()

        reg = region_name if anim_frames <= 1 else f"{region_name}_f{fi:02d}"
        if muzzle_obj is not None:
            muzzles[reg] = {
                "orig_w": res,
                "orig_h": res,
                "anchor_y": round(anchor_y, 4),
                "px_per_m": float(px_per_m),
                "dirs": [],
            }

        # Full 360° counter-clockwise turntable matching LibGDX atan2 (0=+X East, 90=+Y North)
        for idx in range(num_angles):
            deg = idx * (360.0 / num_angles)
            pivot.rotation_euler.z = math.radians(deg + effective_yaw_offset)
            bpy.context.view_layer.update()

            if muzzle_obj is not None:
                mw = muzzle_obj.matrix_world.translation
                ndc = world_to_camera_view(scene, scene.camera, mw)
                muzzles[reg]["dirs"].append({
                    "index": idx,
                    "u": round(float(ndc.x), 4),
                    "v": round(float(ndc.y), 4),
                    "px": round(float(ndc.x * res), 2),
                    "py": round(float(ndc.y * res), 2),
                    "mx": round(float(mw.x), 4),
                    "my": round(float(mw.y), 4),
                    "mz": round(float(mw.z), 4),
                })
                if idx == 0 and weapon_obj is not None:
                    wp = weapon_obj.matrix_world.translation
                    b_deg = math.degrees(math.atan2(mw.y - wp.y, mw.x - wp.x))
                    idx0_barrel_errs.append(wrap_signed_deg(b_deg))

            frame_path = os.path.join(out_dir, f"{reg}_{idx:02d}.png")
            scene.render.filepath = frame_path
            bpy.ops.render.render(write_still=True)
            rendered.append((reg, idx, frame_path))

    if idx0_barrel_errs:
        avg_err = sum(idx0_barrel_errs) / len(idx0_barrel_errs)
        max_abs_err = max(abs(e) for e in idx0_barrel_errs)
        print(
            f"[bake_sprites] barrel_yaw_err {region_name}: "
            f"avg={avg_err:+.2f}deg max_abs={max_abs_err:.2f}deg"
        )

    return rendered, muzzles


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


def dilate_sprite_rgb(pixels, pad=DILATE_ITERS, iterations=DILATE_ITERS):
    """Pad a trimmed RGBA sprite by `pad` px and bleed edge RGB into transparent pixels
    so MipMapLinearLinear sampling never produces dark black outlines or mip bleed."""
    th, tw, _ = pixels.shape
    out = np.zeros((th + pad * 2, tw + pad * 2, 4), dtype=np.float32)
    out[pad:pad + th, pad:pad + tw, :] = pixels
    alpha = out[:, :, 3].copy()  # never modify alpha channel
    valid = (alpha > (1.0 / 255.0))
    rgb = out[:, :, :3]
    # Ensure fully transparent pixels start at zero RGB so sums only accumulate valid pixels
    rgb[~valid] = 0.0

    shifts = [(-1, 0), (1, 0), (0, -1), (0, 1), (-1, -1), (-1, 1), (1, -1), (1, 1)]
    for _ in range(iterations):
        sum_rgb = np.zeros_like(rgb)
        count = np.zeros(alpha.shape, dtype=np.float32)
        for dy, dx in shifts:
            sv = np.roll(np.roll(valid, dy, axis=0), dx, axis=1)
            sr = np.roll(np.roll(rgb, dy, axis=0), dx, axis=1)
            # Zero out wraparound borders
            if dy == -1:
                sv[-1, :] = False
            elif dy == 1:
                sv[0, :] = False
            if dx == -1:
                sv[:, -1] = False
            elif dx == 1:
                sv[:, 0] = False
            mask_f = sv.astype(np.float32)
            sum_rgb += sr * mask_f[:, :, None]
            count += mask_f
        fill = (~valid) & (count > 0.0)
        if not np.any(fill):
            break
        rgb[fill] = sum_rgb[fill] / count[fill, None]
        valid[fill] = True

    out[:, :, :3] = rgb
    out[:, :, 3] = alpha
    return out


def pack_pages_shelf(sorted_items, max_page_size, pad):
    """Shelf-pack items sequentially across multiple <= max_page_size RGBA pages."""
    pages = []
    remaining = list(sorted_items)
    while remaining:
        page_w = max_page_size
        x = pad
        y = pad
        row_h = 0
        placements = []
        next_remaining = []
        for item in remaining:
            tw, th = item["trim_w"], item["trim_h"]
            if tw + pad * 2 > page_w or th + pad * 2 > max_page_size:
                raise RuntimeError(
                    f"Frame {item['region_name']}_{item['index']} ({tw}x{th}) exceeds max page {max_page_size}"
                )
            if x + tw + pad > page_w:
                if y + row_h + pad + th + pad > max_page_size:
                    next_remaining.append(item)
                    continue
                x = pad
                y += row_h + pad
                row_h = 0
            elif y + th + pad > max_page_size:
                next_remaining.append(item)
                continue
            placements.append((item, x, y))
            x += tw + pad
            if th > row_h:
                row_h = th
        needed_h = y + row_h + pad
        needed_w = max((px + it["trim_w"] + pad for it, px, _ in placements), default=256)
        final_w = min(max_page_size, max(256, next_pow2(needed_w)))
        final_h = min(max_page_size, max(256, next_pow2(needed_h)))
        # Re-pack cleanly inside shrunk final_w if needed to avoid shifting coordinates
        if final_w < page_w:
            shrunk, shrunk_h = try_shelf_pack([it for it, _, _ in placements], final_w, pad)
            if shrunk is not None and next_pow2(shrunk_h) <= final_h:
                placements = shrunk
                final_h = min(max_page_size, max(256, next_pow2(shrunk_h)))
            else:
                final_w = page_w
        pages.append((final_w, final_h, placements))
        remaining = next_remaining
    return pages


def pack_atlas(items, out_sprites_dir):
    """Shelf-pack trimmed items into multi-page <= 4096x4096 entities*.png with RGB dilation
    and write LibGDX entities.atlas with MipMapLinearLinear headers."""
    os.makedirs(out_sprites_dir, exist_ok=True)
    # Sort tallest first for tighter shelf packing
    sorted_items = sorted(items, key=lambda it: (-it["trim_h"], -it["trim_w"], it["region_name"], it["index"]))

    pages = pack_pages_shelf(sorted_items, MAX_PAGE_SIZE, ATLAS_PAD)
    atlas_lines = []

    for p_idx, (atlas_w, atlas_h, placements) in enumerate(pages):
        png_name = "entities.png" if p_idx == 0 else f"entities{p_idx + 1}.png"
        png_path = os.path.abspath(os.path.join(out_sprites_dir, png_name))

        canvas = np.zeros((atlas_h, atlas_w, 4), dtype=np.float32)
        for item, px, py_top in placements:
            tw, th = item["trim_w"], item["trim_h"]
            bottom_y = atlas_h - (py_top + th)
            dilated = dilate_sprite_rgb(item["pixels"], pad=DILATE_ITERS, iterations=DILATE_ITERS)
            # Copy dilated patch safely clamped to canvas bounds
            src_y0 = max(0, DILATE_ITERS - bottom_y)
            src_x0 = max(0, DILATE_ITERS - px)
            dst_y0 = max(0, bottom_y - DILATE_ITERS)
            dst_x0 = max(0, px - DILATE_ITERS)
            dst_y1 = min(atlas_h, bottom_y + th + DILATE_ITERS)
            dst_x1 = min(atlas_w, px + tw + DILATE_ITERS)
            src_y1 = src_y0 + (dst_y1 - dst_y0)
            src_x1 = src_x0 + (dst_x1 - dst_x0)
            canvas[dst_y0:dst_y1, dst_x0:dst_x1, :] = dilated[src_y0:src_y1, src_x0:src_x1, :]

        out_img = bpy.data.images.new(f"entities_atlas_{p_idx}", width=atlas_w, height=atlas_h, alpha=True, float_buffer=False)
        out_img.pixels.foreach_set(canvas.ravel())
        out_img.filepath_raw = png_path
        out_img.file_format = "PNG"
        out_img.save()
        bpy.data.images.remove(out_img)

        if p_idx > 0:
            atlas_lines.append("")  # Required blank line separating pages in LibGDX TextureAtlas
        atlas_lines.extend([
            png_name,
            f"size: {atlas_w},{atlas_h}",
            "format: RGBA8888",
            "filter: MipMapLinearLinear,Linear",
            "repeat: none",
        ])

        placements_by_key = sorted(placements, key=lambda p: (p[0]["region_name"], p[0]["index"]))
        for item, px, py_top in placements_by_key:
            atlas_lines.extend([
                item["region_name"],
                "  rotate: false",
                f"  xy: {px}, {py_top}",
                f"  size: {item['trim_w']}, {item['trim_h']}",
                f"  orig: {item['orig_w']}, {item['orig_h']}",
                f"  offset: {item['offset_x']}, {item['offset_y']}",
                f"  index: {item['index']}",
            ])
        print(f"[bake_sprites] Page {p_idx + 1}: {png_path} ({atlas_w}x{atlas_h}), {len(placements)} frames")

    # Clean up stale higher-numbered pages from previous bakes
    stale_idx = len(pages) + 1
    while True:
        stale_path = os.path.join(out_sprites_dir, f"entities{stale_idx}.png")
        if os.path.isfile(stale_path):
            os.remove(stale_path)
            print(f"[bake_sprites] Removed stale atlas page: {stale_path}")
            stale_idx += 1
        else:
            break

    atlas_path = os.path.abspath(os.path.join(out_sprites_dir, "entities.atlas"))
    with open(atlas_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(atlas_lines) + "\n")

    print(f"[bake_sprites] Packed {len(items)} frames across {len(pages)} page(s) -> {atlas_path}")


def compute_cache_key(model_path, spec_dict):
    st = os.stat(model_path)
    payload = {
        "schema": CACHE_SCHEMA_VERSION,
        "file": os.path.basename(model_path),
        "mtime_ns": st.st_mtime_ns,
        "size": st.st_size,
        **spec_dict,
    }
    raw = json.dumps(payload, sort_keys=True).encode("utf-8")
    return hashlib.sha256(raw).hexdigest()[:16]


def load_cached_model(cache_dir):
    meta_path = os.path.join(cache_dir, "meta.json")
    npz_path = os.path.join(cache_dir, "frames.npz")
    if not (os.path.isfile(meta_path) and os.path.isfile(npz_path)):
        return None
    with open(meta_path, "r", encoding="utf-8") as f:
        meta = json.load(f)
    npz = np.load(npz_path)
    items = []
    for i, entry in enumerate(meta["items"]):
        item = dict(entry)
        item["pixels"] = npz[f"f{i}"].astype(np.float32) / 255.0
        items.append(item)
    return items, meta["muzzles"]


def save_cached_model(cache_dir, items, muzzles):
    os.makedirs(cache_dir, exist_ok=True)
    meta_items = []
    arrays = {}
    for i, it in enumerate(items):
        meta_items.append({
            "region_name": it["region_name"],
            "index": it["index"],
            "orig_w": it["orig_w"],
            "orig_h": it["orig_h"],
            "trim_w": it["trim_w"],
            "trim_h": it["trim_h"],
            "offset_x": it["offset_x"],
            "offset_y": it["offset_y"],
        })
        arrays[f"f{i}"] = np.clip(np.round(it["pixels"] * 255.0), 0, 255).astype(np.uint8)
    np.savez_compressed(os.path.join(cache_dir, "frames.npz"), **arrays)
    with open(os.path.join(cache_dir, "meta.json"), "w", encoding="utf-8") as f:
        json.dump({"items": meta_items, "muzzles": muzzles}, f)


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

    cache_root = os.path.join(models_dir, ".bake_cache")
    temp_root = tempfile.mkdtemp(prefix="ea_bake_")
    all_items = []
    all_muzzles = {
        "_meta": {
            "px_per_m": float(args.px_per_m),
            "char_shift_y": CHAR_SHIFT_Y,
            "anchor_y": round(0.50 - CHAR_SHIFT_Y, 4),
        }
    }
    try:
        baked_count = 0
        cached_count = 0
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
            uniform_scale = override.get("uniform_scale", spec.get("uniform_scale"))
            if uniform_scale is not None:
                uniform_scale = float(uniform_scale)
            res = int(override.get("res", spec["res"]))
            num_angles = int(override.get("num_angles", spec["num_angles"]))
            yaw_offset = float(override.get("yaw_offset", spec["yaw_offset"]))
            anim_frames = int(override.get("anim_frames", spec.get("anim_frames", 1)))
            phase_offset = float(override.get("phase_offset", spec.get("phase_offset", 0.0)))
            auto_align_muzzle = bool(override.get("auto_align_muzzle", spec.get("auto_align_muzzle", False)))
            align_frame0_only = bool(override.get("align_frame0_only", spec.get("align_frame0_only", False)))
            is_weapon = (override.get("mode", spec["mode"]).lower() == "weapon")

            cache_params = {
                "size_m": size_m,
                "uniform_scale": uniform_scale,
                "res": res,
                "px_per_m": float(args.px_per_m),
                "num_angles": num_angles,
                "yaw_offset": yaw_offset,
                "anim_frames": anim_frames,
                "phase_offset": phase_offset,
                "pitch_deg": float(args.pitch),
                "auto_align_muzzle": auto_align_muzzle,
                "is_weapon": is_weapon,
            }
            if align_frame0_only:
                cache_params["align_frame0_only"] = True
            cache_key = compute_cache_key(model_path, cache_params)
            model_cache_dir = os.path.join(cache_root, f"{key}_{cache_key}")
            if not args.no_cache:
                hit = load_cached_model(model_cache_dir)
                if hit is not None:
                    items, muzzles = hit
                    all_items.extend(items)
                    all_muzzles.update(muzzles)
                    cached_count += 1
                    print(f"[bake_sprites] Cache HIT {key}: {len(items)} frames")
                    continue

            print(
                f"[bake_sprites] Baking {key} ({os.path.basename(model_path)}): "
                f"{num_angles} dirs x {anim_frames}f, {res}px, px/m={args.px_per_m}, "
                f"scale={uniform_scale if uniform_scale is not None else f'size={size_m}m'}, "
                f"auto_align={auto_align_muzzle}, phase={phase_offset}, pitch={args.pitch}"
            )
            frames, muzzles = render_model_frames(
                input_file=model_path,
                out_dir=os.path.join(temp_root, key),
                region_name=key,
                size_m=size_m,
                res=res,
                num_angles=num_angles,
                yaw_offset=yaw_offset,
                is_weapon=is_weapon,
                pitch_deg=args.pitch,
                anim_frames=anim_frames,
                px_per_m=args.px_per_m,
                uniform_scale=uniform_scale,
                auto_align_muzzle=auto_align_muzzle,
                align_frame0_only=align_frame0_only,
                phase_offset=phase_offset,
            )
            items = []
            for region_name, idx, path in frames:
                data = load_and_trim_frame(path)
                data["region_name"] = region_name
                data["index"] = idx
                items.append(data)
            save_cached_model(model_cache_dir, items, muzzles)
            all_items.extend(items)
            all_muzzles.update(muzzles)
            baked_count += 1

        if not all_items:
            print("[bake_sprites] WARN: No models found to bake. Nothing written.")
            return

        pack_atlas(all_items, out_dir)
        muzzles_path = os.path.join(out_dir, "muzzles.json")
        with open(muzzles_path, "w", encoding="utf-8") as f:
            json.dump(all_muzzles, f, indent=2)
        print(f"[bake_sprites] Exported muzzle offsets for {len(all_muzzles) - 1} region(s) -> {muzzles_path}")
        print(f"[bake_sprites] Done! Baked {baked_count} model(s), cached {cached_count}, {len(all_items)} total frames.")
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
        f"{args.num_angles} dirs x {args.anim_frames}f, {args.res}px, px/m={args.px_per_m}, size={args.size_m}m, "
        f"yaw_offset={args.yaw_offset}, mode={args.mode}, pitch={args.pitch}"
    )
    _, muzzles = render_model_frames(
        input_file=model_path,
        out_dir=out_dir,
        region_name=base_name,
        size_m=args.size_m,
        res=args.res,
        num_angles=args.num_angles,
        yaw_offset=args.yaw_offset,
        is_weapon=is_weapon,
        pitch_deg=args.pitch,
        anim_frames=args.anim_frames,
        px_per_m=args.px_per_m,
    )
    if muzzles:
        muzzles_path = os.path.join(out_dir, "muzzles.json")
        with open(muzzles_path, "w", encoding="utf-8") as f:
            json.dump(muzzles, f, indent=2)
        print(f"[bake_sprites] Saved muzzle offsets -> {muzzles_path}")
    print(f"[bake_sprites] Saved frames to {out_dir}")


def build_parser():
    parser = argparse.ArgumentParser(
        prog="blender -b --python tools/bake_sprites.py --",
        description="Bake 360-degree Death's Door-style pastel isometric sprites and pack LibGDX entities.atlas.",
    )
    sub = parser.add_subparsers(dest="command", required=True)

    p_batch = sub.add_parser("batch", help="Bake all models from raw_models/ and pack entities.atlas + entities*.png.")
    p_batch.add_argument("raw_models_dir", help="Folder containing player*.glb, enemy_*.glb, weapon_*.glb, optional manifest.json.")
    p_batch.add_argument("out_sprites_dir", help="Output folder (e.g. assets/sprites).")
    p_batch.add_argument("--pitch", type=float, default=45.0, help="Isometric camera pitch in degrees (default: 45.0).")
    p_batch.add_argument("--px-per-m", type=float, default=DEFAULT_PX_PER_METER, help="Baked texel density in pixels/meter (default: 200.0).")
    p_batch.add_argument("--no-cache", action="store_true", help="Force re-rendering all models, ignoring .bake_cache.")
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
    p_bake.add_argument("--px-per-m", type=float, default=DEFAULT_PX_PER_METER, help="Baked texel density in pixels/meter (default: 200.0).")
    p_bake.add_argument("--anim-frames", type=int, default=1, help="Number of evenly spaced animation frames to bake (default: 1).")
    p_bake.set_defaults(func=cmd_bake)

    return parser


def main():
    parser = build_parser()
    script_args = get_script_args()
    args = parser.parse_args(script_args)
    args.func(args)


if __name__ == "__main__":
    main()
