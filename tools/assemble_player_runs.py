#!/usr/bin/env python3
"""
Assemble all 8 directional player run GLB files from player_steampunk.blend and
raw_models/main_character/*.fbx with world-space upper-body animation masking.

Keeps lower body (Hips + legs) from each directional Mixamo run clip while locking
Spine/Spine1/Spine2 and all Spine2 descendants (neck, head, shoulders, arms, hands)
to the shouldered aim pose from the 'run' action in player_steampunk.blend, aligned
to exact -90 deg (-Y forward) in Blender world space.

Usage:
  blender -b --python tools/assemble_player_runs.py
"""

import math
import os
import sys

import bpy
from mathutils import Matrix, Quaternion, Vector


REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
BLEND_PATH = os.path.join(REPO_ROOT, "raw_models", "assembled", "player_steampunk.blend")
FBX_DIR = os.path.join(REPO_ROOT, "raw_models", "main_character")
OUT_DIR = os.path.join(REPO_ROOT, "raw_models", "assembled")

RUN_CLIPS = [
    ("player_run_f", "Run.fbx"),
    ("player_run_fr", "Run Forward Right.fbx"),
    ("player_run_r", "Run Right.fbx"),
    ("player_run_br", "Run Backward Right.fbx"),
    ("player_run_b", "Run Backwards.fbx"),
    ("player_run_bl", "Run Backward Left.fbx"),
    ("player_run_l", "Run Left.fbx"),
    ("player_run_fl", "Run Forward Left.fbx"),
]

SPINE_CHAIN = ["mixamorig:Spine", "mixamorig:Spine1", "mixamorig:Spine2"]
SPINE_FRACS = [0.25, 0.35 / 0.75, 1.0]
UPPER_ROOT = "mixamorig:Spine2"
TARGET_BARREL_YAW_DEG = -90.0
REF_ACTION_NAME = "run"
EXPORT_OBJECTS = ("Hero_Armature", "Hero_Body", "Weapon_Rifle", "Muzzle")

# Post-export verification thresholds (12 evenly spaced fractional frames)
VERIFY_SAMPLES = 12
VERIFY_YAW_TOL_DEG = 0.1
VERIFY_PITCH_REF_DEG = 4.97
VERIFY_PITCH_TOL_DEG = 0.2
VERIFY_MAX_STOCK_LAT_M = 0.035


def get_descendants(arm, root_name):
    res = []

    def walk(bone):
        for child in bone.children:
            res.append(child.name)
            walk(child)

    walk(arm.data.bones[root_name])
    return res


def set_action_with_slot(arm, act):
    arm.animation_data.action = act
    if hasattr(arm.animation_data, "action_slot") and getattr(act, "slots", None):
        arm.animation_data.action_slot = act.slots[0]


def set_scene_frame_float(scene, frame_float):
    frame_int = int(math.floor(frame_float))
    subframe = float(frame_float - frame_int)
    scene.frame_set(frame_int, subframe=subframe)


def extract_reference_pose(scene, arm, weapon_obj, muzzle_obj, upper_bones):
    ref_act = bpy.data.actions[REF_ACTION_NAME]
    set_action_with_slot(arm, ref_act)
    scene.frame_set(1)
    bpy.context.view_layer.update()

    ref_spine_quats = {}
    for bn in SPINE_CHAIN:
        pb = arm.pose.bones[bn]
        pb.rotation_mode = "QUATERNION"
        ref_spine_quats[bn] = pb.rotation_quaternion.copy()

    ref_upper_quats = {}
    for bn in upper_bones:
        pb = arm.pose.bones[bn]
        pb.rotation_mode = "QUATERNION"
        ref_upper_quats[bn] = pb.rotation_quaternion.copy()

    q_sp2_ref = (arm.matrix_world @ arm.pose.bones[UPPER_ROOT].matrix).to_quaternion()
    mp = muzzle_obj.matrix_world.translation
    wp = weapon_obj.matrix_world.translation
    ref_barrel_yaw = math.atan2(mp.y - wp.y, mp.x - wp.x)
    yaw_corr = math.radians(TARGET_BARREL_YAW_DEG) - ref_barrel_yaw
    q_sp2_target = (Quaternion((0.0, 0.0, 1.0), yaw_corr) @ q_sp2_ref).normalized()

    return ref_spine_quats, ref_upper_quats, q_sp2_target


def assemble_clip(key, fbx_name):
    fbx_path = os.path.join(FBX_DIR, fbx_name)
    out_path = os.path.join(OUT_DIR, f"{key}.glb")
    if not os.path.isfile(fbx_path):
        raise FileNotFoundError(f"Missing FBX: {fbx_path}")

    bpy.ops.wm.open_mainfile(filepath=BLEND_PATH)
    scene = bpy.context.scene
    arm = bpy.data.objects["Hero_Armature"]
    weapon_obj = bpy.data.objects["Weapon_Rifle"]
    muzzle_obj = bpy.data.objects["Muzzle"]

    upper_bones = get_descendants(arm, UPPER_ROOT)
    masked_bones = SPINE_CHAIN + upper_bones

    ref_spine_quats, ref_upper_quats, q_sp2_target = extract_reference_pose(
        scene, arm, weapon_obj, muzzle_obj, upper_bones
    )

    # Import Mixamo FBX and grab its action, then discard dummy objects
    existing_objs = set(bpy.data.objects)
    bpy.ops.import_scene.fbx(filepath=fbx_path)
    new_objs = [o for o in bpy.data.objects if o not in existing_objs]
    src_arm = next((o for o in new_objs if o.type == "ARMATURE"), None)
    if src_arm is None or src_arm.animation_data is None or src_arm.animation_data.action is None:
        raise RuntimeError(f"No armature action found in {fbx_path}")
    src_act = src_arm.animation_data.action
    baked_act = src_act.copy()
    baked_act.name = f"{key}_masked"
    for obj in new_objs:
        bpy.data.objects.remove(obj, do_unlink=True)

    set_action_with_slot(arm, baked_act)
    f0 = int(round(baked_act.frame_range[0]))
    f1 = int(round(baked_act.frame_range[1]))
    scene.frame_start = f0
    scene.frame_end = f1

    arm_q = arm.matrix_world.to_quaternion()
    arm_q_inv = arm_q.inverted()
    weapon_world_mats = {}

    for f in range(f0, f1 + 1):
        scene.frame_set(f)
        bpy.context.view_layer.update()

        # Override spine chain and upper-body descendants with reference local rotations
        for bn in SPINE_CHAIN:
            pb = arm.pose.bones[bn]
            pb.rotation_mode = "QUATERNION"
            pb.rotation_quaternion = ref_spine_quats[bn].copy()
            pb.location = (0.0, 0.0, 0.0)
        for bn in upper_bones:
            pb = arm.pose.bones[bn]
            pb.rotation_mode = "QUATERNION"
            pb.rotation_quaternion = ref_upper_quats[bn].copy()
            pb.location = (0.0, 0.0, 0.0)
        bpy.context.view_layer.update()

        # Distribute world-space twist delta from current Spine2 to target across Spine -> Spine1 -> Spine2
        for bn, frac in zip(SPINE_CHAIN, SPINE_FRACS):
            q_cur = (arm.matrix_world @ arm.pose.bones[UPPER_ROOT].matrix).to_quaternion()
            q_rem = q_sp2_target @ q_cur.inverted()
            if q_rem.w < 0.0:
                q_rem.negate()
            q_step = Quaternion((1.0, 0.0, 0.0, 0.0)).slerp(q_rem, frac)
            q_da = arm_q_inv @ q_step @ arm_q
            pb = arm.pose.bones[bn]
            mc = pb.matrix.copy()
            pb.matrix = Matrix.LocRotScale(mc.to_translation(), q_da @ mc.to_quaternion(), mc.to_scale())
            bpy.context.view_layer.update()

        # Capture evaluated Weapon_Rifle world transform (with Grip_RightHand & Foregrip_LeftHand constraints active)
        weapon_world_mats[f] = weapon_obj.matrix_world.copy()

        # Keyframe masked bones (rotation_quaternion + zeroed location)
        for bn in masked_bones:
            pb = arm.pose.bones[bn]
            pb.keyframe_insert(data_path="rotation_quaternion", frame=f)
            pb.keyframe_insert(data_path="location", frame=f)

    # Bake Weapon_Rifle world-space transforms directly onto unparented, constraint-free object
    # so glTF reliably exports its animated world trajectory alongside the root-motion armature.
    for c in list(weapon_obj.constraints):
        weapon_obj.constraints.remove(c)
    weapon_obj.parent = None
    weapon_obj.rotation_mode = "QUATERNION"
    if weapon_obj.animation_data is None:
        weapon_obj.animation_data_create()
    weapon_act = bpy.data.actions.new(name=f"{key}_weapon_baked")
    weapon_obj.animation_data.action = weapon_act
    prev_rot = None
    for f in range(f0, f1 + 1):
        loc, rot, scl = weapon_world_mats[f].decompose()
        if prev_rot is not None and prev_rot.dot(rot) < 0.0:
            rot.negate()
        prev_rot = rot.copy()
        weapon_obj.location = loc
        weapon_obj.rotation_quaternion = rot
        weapon_obj.scale = scl
        weapon_obj.keyframe_insert(data_path="location", frame=f)
        weapon_obj.keyframe_insert(data_path="rotation_quaternion", frame=f)
        weapon_obj.keyframe_insert(data_path="scale", frame=f)

    # Export clean GLB containing only character, weapon, and muzzle
    bpy.ops.object.select_all(action="DESELECT")
    for name in EXPORT_OBJECTS:
        bpy.data.objects[name].select_set(True)

    bpy.ops.export_scene.gltf(
        filepath=out_path,
        export_format="GLB",
        use_selection=True,
        export_animations=True,
        export_animation_mode="SCENE",
        export_anim_scene_split_object=False,
        export_bake_animation=True,
        export_force_sampling=True,
    )
    print(f"[assemble_player_runs] Exported {key}.glb ({fbx_name}, frames {f0}..{f1})")
    return out_path


def verify_glb(key, glb_path):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.import_scene.gltf(filepath=glb_path)
    scene = bpy.context.scene
    arm = next(o for o in scene.objects if o.type == "ARMATURE")
    weapon_obj = next(o for o in scene.objects if o.name.startswith("Weapon_"))
    muzzle_obj = bpy.data.objects.get("Muzzle")
    if muzzle_obj is None:
        raise RuntimeError(f"Muzzle missing in {glb_path}")
    if weapon_obj.animation_data is None or weapon_obj.animation_data.action is None:
        raise RuntimeError(
            f"Weapon_Rifle has no active animation action in {glb_path} "
            f"(available actions: {[a.name for a in bpy.data.actions]})"
        )

    ad = arm.animation_data
    f_start, f_end = float(ad.action.frame_range[0]), float(ad.action.frame_range[1])
    span = max(f_end - f_start, 0.0)
    samples = [f_start + (i / VERIFY_SAMPLES) * span for i in range(VERIFY_SAMPLES)]

    max_yaw_err = 0.0
    max_pitch_err = 0.0
    max_stock_lat = -1e9
    min_yaw = 1e9
    max_yaw = -1e9
    min_pitch = 1e9
    max_pitch = -1e9
    min_stock = 1e9
    max_hand_dist = 0.0

    for fnum in samples:
        set_scene_frame_float(scene, fnum)
        bpy.context.view_layer.update()

        mp = muzzle_obj.matrix_world.translation
        wp = weapon_obj.matrix_world.translation
        rh = arm.matrix_world @ arm.pose.bones["mixamorig:RightHand"].head
        max_hand_dist = max(max_hand_dist, float((wp - rh).length))
        bdir_muzzle = (mp - wp).normalized()
        byaw = math.degrees(math.atan2(bdir_muzzle.y, bdir_muzzle.x))

        bvis = (weapon_obj.matrix_world.to_3x3() @ Vector((-1.0, 0.0, 0.0))).normalized()
        bpitch = math.degrees(math.asin(max(-1.0, min(1.0, bvis.z))))

        # Stock lateral offset vs right shoulder along torso right axis
        deps = bpy.context.evaluated_depsgraph_get()
        ew = weapon_obj.evaluated_get(deps)
        verts = [ew.matrix_world @ Vector(v) for v in ew.bound_box]
        stock_pt = min(verts, key=lambda v: (v - wp).dot(bdir_muzzle))

        rsh = arm.matrix_world @ arm.pose.bones["mixamorig:RightArm"].head
        lsh = arm.matrix_world @ arm.pose.bones["mixamorig:LeftArm"].head
        right_v = rsh - lsh
        right_v.z = 0.0
        right_v.normalize()
        stock_lat = float((stock_pt - rsh).dot(right_v))

        yaw_err = abs((byaw - TARGET_BARREL_YAW_DEG + 180.0) % 360.0 - 180.0)
        pitch_err = abs(bpitch - VERIFY_PITCH_REF_DEG)
        max_yaw_err = max(max_yaw_err, yaw_err)
        max_pitch_err = max(max_pitch_err, pitch_err)
        max_stock_lat = max(max_stock_lat, stock_lat)
        min_stock = min(min_stock, stock_lat)
        min_yaw = min(min_yaw, byaw)
        max_yaw = max(max_yaw, byaw)
        min_pitch = min(min_pitch, bpitch)
        max_pitch = max(max_pitch, bpitch)

    ok = (
        max_yaw_err <= VERIFY_YAW_TOL_DEG
        and max_pitch_err <= VERIFY_PITCH_TOL_DEG
        and 0.0 <= min_stock
        and max_stock_lat <= VERIFY_MAX_STOCK_LAT_M
        and max_hand_dist <= 0.03
    )
    return {
        "key": key,
        "frames": f"{f_start:.1f}..{f_end:.1f}",
        "yaw_range": (min_yaw, max_yaw),
        "pitch_range": (min_pitch, max_pitch),
        "stock_range": (min_stock, max_stock_lat),
        "max_hand_dist": max_hand_dist,
        "max_yaw_err": max_yaw_err,
        "max_pitch_err": max_pitch_err,
        "max_stock_lat": max_stock_lat,
        "ok": ok,
    }


def main():
    if not os.path.isfile(BLEND_PATH):
        print(f"[assemble_player_runs] ERROR: Missing blend file: {BLEND_PATH}", file=sys.stderr)
        sys.exit(1)

    exported = []
    for key, fbx_name in RUN_CLIPS:
        glb_path = assemble_clip(key, fbx_name)
        exported.append((key, glb_path))

    print("\n=== POST-EXPORT VERIFICATION (12 fractional samples per clip) ===")
    print(f"{'clip':<15} {'frames':<12} {'yaw (deg)':<18} {'pitch (deg)':<16} {'stock_lat (m)':<18} {'wp-rh':<8} {'status'}")
    print("-" * 98)
    all_ok = True
    for key, glb_path in exported:
        r = verify_glb(key, glb_path)
        all_ok = all_ok and r["ok"]
        status = "PASS" if r["ok"] else "FAIL"
        print(
            f"{r['key']:<15} {r['frames']:<12} "
            f"{r['yaw_range'][0]:+6.2f}..{r['yaw_range'][1]:+6.2f}   "
            f"{r['pitch_range'][0]:+5.2f}..{r['pitch_range'][1]:+5.2f}   "
            f"{r['stock_range'][0]:+6.3f}..{r['stock_range'][1]:+6.3f}   "
            f"{r['max_hand_dist']:.4f}   "
            f"{status}"
        )

    if not all_ok:
        print("\n[assemble_player_runs] ERROR: One or more clips failed verification!", file=sys.stderr)
        sys.exit(1)
    print("\n[assemble_player_runs] All 8 clips assembled and verified successfully.")


if __name__ == "__main__":
    main()
