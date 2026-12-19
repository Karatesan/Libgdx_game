import bpy, sys, os, math
from mathutils import Vector

# Użycie: blender -b --python bake_sprites.py -- model.fbx out_dir wzrost_m rozdzielczosc liczba_klatek
argv = sys.argv[sys.argv.index("--") + 1:]
INPUT_FILE = argv[0]
OUT_DIR = argv[1]
TARGET_HEIGHT = float(argv[2])
RES = int(argv[3])
NUM_FRAMES = int(argv[4]) if len(argv) > 4 else 8

os.makedirs(OUT_DIR, exist_ok=True)
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene

# 1. Import (.fbx z Mixamo lub statyczny .glb)
ext = os.path.splitext(INPUT_FILE)[1].lower()
if ext == ".fbx":
    bpy.ops.import_scene.fbx(filepath=INPUT_FILE)
else:
    bpy.ops.import_scene.gltf(filepath=INPUT_FILE)

imported = list(scene.objects)
roots = [o for o in imported if o.parent is None]
meshes = [o for o in imported if o.type == 'MESH']

# 2. Normalizacja wzrostu, wyśrodkowanie X/Y i stopy na Z = 0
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
        xs.append(w.x); ys.append(w.y); zs.append(w.z)

scale = TARGET_HEIGHT / max(max(zs) - min(zs), 1e-4)
cx = (min(xs) + max(xs)) * 0.5
cy = (min(ys) + max(ys)) * 0.5
offset_node.scale = (scale, scale, scale)
offset_node.location = (-cx * scale, -cy * scale, -min(zs) * scale)
bpy.context.view_layer.update()

# 3. Wymuszenie jednolitej matowej faktury (styl dioramy)
for mat in bpy.data.materials:
    if not mat.use_nodes:
        continue
    for node in mat.node_tree.nodes:
        if node.type == 'BSDF_PRINCIPLED':
            r_in = node.inputs.get("Roughness")
            if r_in:
                for link in list(r_in.links):
                    mat.node_tree.links.remove(link)
                r_in.default_value = 0.88
            s_in = node.inputs.get("Specular IOR Level")
            if s_in:
                s_in.default_value = 0.2

# 4. Stała kamera ortograficzna (100 px = 1 metr, stopy na 20% od dołu)
cam_data = bpy.data.cameras.new("IsoCam")
cam_data.type = 'ORTHO'
cam_data.ortho_scale = RES / 100.0
cam_data.shift_y = 0.30
cam = bpy.data.objects.new("IsoCam", cam_data)
scene.collection.objects.link(cam)
pitch = math.radians(35.264)
cam.location = (0.0, -10.0 * math.cos(pitch), 10.0 * math.sin(pitch))
cam.rotation_euler = (math.radians(90.0 - 35.264), 0.0, 0.0)
scene.camera = cam

# 5. Stałe światło kierunkowe + miękkie wypełnienie
sun_data = bpy.data.lights.new("KeySun", type='SUN')
sun_data.energy = 3.0
sun_data.angle = math.radians(15.0)
sun = bpy.data.objects.new("KeySun", sun_data)
scene.collection.objects.link(sun)
sun.rotation_euler = (math.radians(45), math.radians(15), math.radians(-35))

world = bpy.data.worlds.new("World")
scene.world = world
world.use_nodes = True
bg = world.node_tree.nodes.get("Background")
if bg:
    bg.inputs[0].default_value = (0.75, 0.78, 0.85, 1.0)
    bg.inputs[1].default_value = 0.65

# 6. Konfiguracja renderu z przezroczystością
try:
    scene.render.engine = 'BLENDER_EEVEE_NEXT'
except TypeError:
    scene.render.engine = 'BLENDER_EEVEE'
scene.render.film_transparent = True
scene.render.resolution_x = RES
scene.render.resolution_y = RES
scene.render.image_settings.file_format = 'PNG'
scene.render.image_settings.color_mode = 'RGBA'

# 7. Próbkowanie klatek z pętli animacji
actions = bpy.data.actions
if actions and NUM_FRAMES > 1:
    f_start, f_end = actions[0].frame_range
    step = (f_end - f_start) / NUM_FRAMES
    frames = [int(round(f_start + i * step)) for i in range(NUM_FRAMES)]
else:
    frames = [1]

# 8. Wypiek 5 kierunków (obracamy model, nie kamerę - kierunek światła zostaje stały)
directions = [("S", 0), ("SE", 45), ("E", 90), ("NE", 135), ("N", 180)]
base_name = os.path.splitext(os.path.basename(INPUT_FILE))[0]

for dir_name, deg in directions:
    pivot.rotation_euler.z = math.radians(deg)
    for idx, f in enumerate(frames):
        scene.frame_set(f)
        scene.render.filepath = os.path.join(OUT_DIR, f"{base_name}_{dir_name}_{idx:02d}.png")
        bpy.ops.render.render(write_still=True)
