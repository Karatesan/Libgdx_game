import gc, os

# Set BEFORE importing torch / trellis2 to prevent L4 VRAM fragmentation
os.environ["OPENCV_IO_ENABLE_OPENEXR"] = "1"
os.environ["PYTORCH_CUDA_ALLOC_CONF"] = "expandable_segments:True"

import torch
from PIL import Image
from google.colab import drive, userdata

# 1. Podłączenie Dysku Google i tokenu HF
drive.mount("/content/drive")
os.environ["HF_TOKEN"] = userdata.get("HF_TOKEN")

# 2. Przejście do folderu z kodem TRELLIS.2
if os.path.exists("/content/TRELLIS.2"):
    os.chdir("/content/TRELLIS.2")

import o_voxel
from trellis2.pipelines import Trellis2ImageTo3DPipeline

INPUT_DIR = "/content/drive/MyDrive/trellis/input"
OUTPUT_DIR = "/content/drive/MyDrive/trellis/output"
os.makedirs(INPUT_DIR, exist_ok=True)
os.makedirs(OUTPUT_DIR, exist_ok=True)

# --- Ustawienia pod L4 (24 GB VRAM) + Mixamo / Blender ---
SEED = 42
TEXTURE_SIZE = 2048           # Zmień na 1024, jeśli trafisz na CUDA OOM
CHAR_DECIMATION = 25000       # ~25k tris: idealne pod Mixamo auto-rig
WEAPON_DECIMATION = 10000     # ~10k tris: lekkie i ostre dla broni
WEAPON_KEYWORDS = ("weapon", "carbine", "cannon", "gun", "rifle", "siege")
VALID_EXTS = (".png", ".jpg", ".jpeg", ".webp")

# 3. Załadowanie modelu na kartę L4
pipeline = Trellis2ImageTo3DPipeline.from_pretrained("microsoft/TRELLIS.2-4B")
pipeline.cuda()

images = sorted(
    os.path.join(INPUT_DIR, f)
    for f in os.listdir(INPUT_DIR)
    if f.lower().endswith(VALID_EXTS)
)
print(f"Znaleziono {len(images)} obrazków w {INPUT_DIR}.")

for path in images:
    name = os.path.splitext(os.path.basename(path))[0]
    out_glb = os.path.join(OUTPUT_DIR, f"{name}.glb")

    if os.path.exists(out_glb):
        print(f"Pomijam (już istnieje): {name}.glb")
        continue

    is_weapon = any(k in name.lower() for k in WEAPON_KEYWORDS)
    decimation = WEAPON_DECIMATION if is_weapon else CHAR_DECIMATION
    print(f"\nGeneruję 3D dla: {name} (target={decimation} tris, tex={TEXTURE_SIZE})...")

    mesh = None
    glb = None
    try:
        image = Image.open(path).convert("RGBA")
        with torch.inference_mode():
            mesh = pipeline.run(image, seed=SEED)[0]

        mesh.simplify(16777216)  # oficjalne zabezpieczenie limitu nvdiffrast

        glb = o_voxel.postprocess.to_glb(
            vertices=mesh.vertices,
            faces=mesh.faces,
            attr_volume=mesh.attrs,
            coords=mesh.coords,
            attr_layout=mesh.layout,
            voxel_size=mesh.voxel_size,
            aabb=[[-0.5, -0.5, -0.5], [0.5, 0.5, 0.5]],
            decimation_target=decimation,
            texture_size=TEXTURE_SIZE,
            remesh=True,
            remesh_band=1,
            remesh_project=0,
            verbose=True,
        )
        # extension_webp=False -> osadza standardowe PNG (bezpieczniejsze dla Blendera i Mixamo)
        glb.export(out_glb, extension_webp=False)
        print(f"GOTOWE -> Zapisano na Dysku: {out_glb}")
    except Exception as e:
        print(f"BŁĄD przy {name}: {e}")
    finally:
        del mesh, glb
        gc.collect()
        torch.cuda.empty_cache()

print("\nBatch zakończony!")
