#!/usr/bin/env python3
"""
Reusable SM64 3D Model (.obj + .mtl + textures) & Schematic (.schem / .schematic) -> Minecraft 1.20.1 .nbt converter.

Usage examples:
  # Import an SM64 decomp OBJ mesh (with .mtl & textures) and drop it straight into Peach's Castle Courtyard:
  python3 mario64-mod/tools/import_sm64_model.py path/to/castle_grounds.obj --for-zone courtyard --scale 0.015

  # Auto-scale an OBJ so its largest dimension is 96 blocks, rotate 180 deg around Y, and write custom .nbt:
  python3 mario64-mod/tools/import_sm64_model.py path/to/bobomb.obj --target-size 96 --rotate-y 180 -o out.nbt

  # Convert a WorldEdit / Sponge .schem schematic into a drop-in mario64_dimension structure:
  python3 mario64-mod/tools/import_sm64_model.py path/to/castle.schem --for-zone lobby

  # Run built-in smoke test (synthesizes a test .obj/.mtl + .schem and validates round-trip .nbt):
  python3 mario64-mod/tools/import_sm64_model.py --self-test
"""

from __future__ import annotations

import argparse
import gzip
import json
import math
import os
import sys
import tempfile
from pathlib import Path
from typing import Dict, List, Optional, Tuple

SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))

from nbt_util import (
    StructureBuilder,
    TAG_BYTE_ARRAY,
    TAG_COMPOUND,
    TAG_INT,
    TAG_SHORT,
    nbt_byte_array,
    nbt_compound,
    nbt_int,
    nbt_short,
    read_nbt_file,
    write_nbt_file,
)

try:
    from PIL import Image  # type: ignore

    HAS_PIL = True
except ImportError:
    HAS_PIL = False


# Perceptual RGB palette tuned for vibrant N64 / Super Mario 64 visuals
SM64_PALETTE: List[Tuple[str, Tuple[int, int, int]]] = [
    # Castle marble, quartz & stone
    ("minecraft:smooth_quartz", (236, 230, 223)),
    ("minecraft:quartz_bricks", (228, 221, 214)),
    ("minecraft:white_concrete", (207, 213, 214)),
    ("minecraft:light_gray_concrete", (125, 125, 115)),
    ("minecraft:stone_bricks", (122, 121, 122)),
    ("minecraft:stone", (125, 125, 125)),
    ("minecraft:cobblestone", (127, 127, 127)),
    ("minecraft:mossy_cobblestone", (110, 118, 94)),
    ("minecraft:gray_concrete", (54, 57, 61)),
    ("minecraft:black_concrete", (8, 10, 15)),
    ("minecraft:obsidian", (20, 18, 29)),
    # Castle spires, carpets, bricks & warm tones
    ("minecraft:red_concrete", (142, 32, 32)),
    ("minecraft:red_wool", (160, 39, 34)),
    ("minecraft:red_terracotta", (143, 61, 46)),
    ("minecraft:bricks", (150, 97, 83)),
    ("minecraft:orange_concrete", (224, 97, 0)),
    ("minecraft:terracotta", (152, 94, 67)),
    ("minecraft:yellow_concrete", (240, 175, 21)),
    ("minecraft:gold_block", (246, 208, 61)),
    ("minecraft:smooth_sandstone", (224, 214, 170)),
    ("minecraft:sandstone", (216, 203, 155)),
    # Lush N64 grass, leaves & woods
    ("minecraft:lime_concrete", (94, 168, 24)),
    ("minecraft:grass_block", (98, 166, 65)),
    ("minecraft:moss_block", (89, 109, 45)),
    ("minecraft:green_concrete", (73, 91, 36)),
    ("minecraft:green_terracotta", (76, 83, 42)),
    ("minecraft:oak_leaves[persistent=true]", (66, 112, 42)),
    ("minecraft:oak_planks", (162, 130, 78)),
    ("minecraft:spruce_planks", (114, 84, 48)),
    ("minecraft:dark_oak_planks", (66, 43, 20)),
    ("minecraft:oak_log", (109, 85, 50)),
    ("minecraft:dirt", (134, 96, 67)),
    ("minecraft:coarse_dirt", (119, 85, 59)),
    ("minecraft:brown_concrete", (96, 59, 31)),
    # Sky, water, stained glass & accents
    ("minecraft:light_blue_concrete", (35, 137, 198)),
    ("minecraft:cyan_concrete", (21, 119, 136)),
    ("minecraft:blue_concrete", (44, 46, 143)),
    ("minecraft:water", (46, 102, 216)),
    ("minecraft:pink_concrete", (213, 101, 142)),
    ("minecraft:magenta_concrete", (169, 48, 159)),
    ("minecraft:purple_concrete", (100, 31, 156)),
]

# Material-name substring hints -> custom SM64 blocks (optional override!)
MATERIAL_HINTS: List[Tuple[str, str]] = [
    ("stained_glass", "mario64_dimension:peach_stained_glass"),
    ("peach_window", "mario64_dimension:peach_stained_glass"),
    ("sun_carpet", "mario64_dimension:sun_carpet"),
    ("checkered", "mario64_dimension:checkered_castle_tile"),
    ("checker", "mario64_dimension:checkered_castle_tile"),
    ("star_door", "mario64_dimension:star_door[facing=north]"),
    ("bobomb_painting", "mario64_dimension:painting_bobomb_portal[facing=east]"),
    ("warp_pipe", "mario64_dimension:green_warp_pipe"),
    ("water", "minecraft:water"),
    ("moat", "minecraft:water"),
]

ZONE_ANCHORS: Dict[str, Tuple[int, int, int]] = {
    "courtyard": (0, 64, 0),
    "lobby": (0, 64, 240),
    "bobomb": (0, 64, 600),
    "bobomb_battlefield": (0, 64, 600),
}


def nearest_block_for_rgb(rgb: Tuple[int, int, int], cache: Dict[Tuple[int, int, int], str]) -> str:
    # Quantize slightly to speed up large textured meshes
    q = (rgb[0] >> 2, rgb[1] >> 2, rgb[2] >> 2)
    cached = cache.get(q)
    if cached is not None:
        return cached

    r1, g1, b1 = rgb
    best_block = "minecraft:smooth_quartz"
    best_dist = 1e18
    for block_name, (r2, g2, b2) in SM64_PALETTE:
        # Redmean perceptual RGB distance
        rmean = (r1 + r2) * 0.5
        dr = r1 - r2
        dg = g1 - g2
        db = b1 - b2
        dist = ((2.0 + rmean / 256.0) * dr * dr) + (4.0 * dg * dg) + ((2.0 + (255.0 - rmean) / 256.0) * db * db)
        if dist < best_dist:
            best_dist = dist
            best_block = block_name
    cache[q] = best_block
    return best_block


class MaterialInfo:
    def __init__(self, name: str):
        self.name = name
        self.kd: Tuple[int, int, int] = (210, 210, 210)
        self.texture: Optional[object] = None  # PIL Image RGBA
        self.tex_w: int = 0
        self.tex_h: int = 0
        self.override_block: Optional[str] = None
        low = name.lower()
        for hint, block in MATERIAL_HINTS:
            if hint in low:
                self.override_block = block
                break

    def sample_rgb(self, u: float, v: float) -> Tuple[int, int, int]:
        if self.texture is not None and self.tex_w > 0 and self.tex_h > 0:
            uu = u - math.floor(u)
            vv = 1.0 - (v - math.floor(v))
            px = min(self.tex_w - 1, max(0, int(uu * self.tex_w)))
            py = min(self.tex_h - 1, max(0, int(vv * self.tex_h)))
            rgba = self.texture.getpixel((px, py))  # type: ignore[attr-defined]
            return (int(rgba[0]), int(rgba[1]), int(rgba[2]))
        return self.kd


def parse_mtl(mtl_path: Path) -> Dict[str, MaterialInfo]:
    materials: Dict[str, MaterialInfo] = {}
    if not mtl_path.is_file():
        return materials
    current: Optional[MaterialInfo] = None
    for raw_line in mtl_path.read_text(encoding="utf-8", errors="replace").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split()
        cmd = parts[0]
        if cmd == "newmtl" and len(parts) >= 2:
            name = " ".join(parts[1:])
            current = MaterialInfo(name)
            materials[name] = current
        elif current is not None and cmd == "Kd" and len(parts) >= 4:
            r = max(0, min(255, int(round(float(parts[1]) * 255.0))))
            g = max(0, min(255, int(round(float(parts[2]) * 255.0))))
            b = max(0, min(255, int(round(float(parts[3]) * 255.0))))
            current.kd = (r, g, b)
        elif current is not None and cmd == "map_Kd" and len(parts) >= 2 and HAS_PIL:
            tex_rel = parts[-1].replace("\\", "/")
            tex_path = (mtl_path.parent / tex_rel).resolve()
            if tex_path.is_file():
                try:
                    img = Image.open(tex_path).convert("RGBA")
                    current.texture = img
                    current.tex_w, current.tex_h = img.size
                except Exception:
                    pass
    return materials


def load_obj(obj_path: Path) -> Tuple[List[Tuple[float, float, float]], List[Tuple[float, float]], List[Tuple[Tuple[int, int, int], Optional[Tuple[int, int, int]], str]], Dict[str, MaterialInfo]]:
    verts: List[Tuple[float, float, float]] = []
    uvs: List[Tuple[float, float]] = []
    tris: List[Tuple[Tuple[int, int, int], Optional[Tuple[int, int, int]], str]] = []
    materials: Dict[str, MaterialInfo] = {}
    current_mtl = "default"

    for raw_line in obj_path.read_text(encoding="utf-8", errors="replace").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split()
        cmd = parts[0]
        if cmd == "mtllib" and len(parts) >= 2:
            mtl_file = obj_path.parent / " ".join(parts[1:])
            materials.update(parse_mtl(mtl_file))
        elif cmd == "usemtl" and len(parts) >= 2:
            current_mtl = " ".join(parts[1:])
        elif cmd == "v" and len(parts) >= 4:
            verts.append((float(parts[1]), float(parts[2]), float(parts[3])))
        elif cmd == "vt" and len(parts) >= 3:
            uvs.append((float(parts[1]), float(parts[2])))
        elif cmd == "f" and len(parts) >= 4:
            face_v: List[int] = []
            face_vt: List[Optional[int]] = []
            for tok in parts[1:]:
                comps = tok.split("/")
                vi = int(comps[0])
                vi = vi - 1 if vi > 0 else len(verts) + vi
                face_v.append(vi)
                if len(comps) >= 2 and comps[1]:
                    ti = int(comps[1])
                    ti = ti - 1 if ti > 0 else len(uvs) + ti
                    face_vt.append(ti)
                else:
                    face_vt.append(None)
            # Fan triangulate polygon faces
            for i in range(1, len(face_v) - 1):
                v_tri = (face_v[0], face_v[i], face_v[i + 1])
                vt0, vt1, vt2 = face_vt[0], face_vt[i], face_vt[i + 1]
                vt_tri = (vt0, vt1, vt2) if (vt0 is not None and vt1 is not None and vt2 is not None) else None
                tris.append((v_tri, vt_tri, current_mtl))
    return verts, uvs, tris, materials


def voxelize_obj(
    obj_path: Path,
    scale: Optional[float] = None,
    target_size: Optional[float] = None,
    axis_up: str = "Y",
    rotate_y_deg: float = 0.0,
    flip_z: bool = False,
    use_material_hints: bool = True,
) -> StructureBuilder:
    verts, uvs, tris, materials = load_obj(obj_path)
    if not verts or not tris:
        raise ValueError(f"OBJ file has no geometry: {obj_path}")

    # Transform vertices (axis-up conversion + Y rotation + optional Z flip)
    rad = math.radians(rotate_y_deg)
    cos_r, sin_r = math.cos(rad), math.sin(rad)
    transformed: List[Tuple[float, float, float]] = []
    for vx, vy, vz in verts:
        if axis_up.upper() == "Z":
            vx, vy, vz = vx, vz, -vy
        if flip_z:
            vz = -vz
        rx = vx * cos_r - vz * sin_r
        rz = vx * sin_r + vz * cos_r
        transformed.append((rx, vy, rz))

    xs = [v[0] for v in transformed]
    ys = [v[1] for v in transformed]
    zs = [v[2] for v in transformed]
    span_x = max(xs) - min(xs)
    span_y = max(ys) - min(ys)
    span_z = max(zs) - min(zs)
    max_span = max(span_x, span_y, span_z, 1e-6)

    if scale is None:
        if target_size is not None:
            scale = target_size / max_span
        else:
            # Sensible default: fit to ~80 blocks if huge (SM64 decomp uses ~100 units/meter!), else 1:1
            scale = (80.0 / max_span) if max_span > 256.0 else 1.0

    # Center X/Z around 0 and place bottom at Y=0
    cx = (min(xs) + max(xs)) * 0.5
    min_y = min(ys)
    cz = (min(zs) + max(zs)) * 0.5

    scaled = [((vx - cx) * scale, (vy - min_y) * scale, (vz - cz) * scale) for (vx, vy, vz) in transformed]

    sb = StructureBuilder()
    color_cache: Dict[Tuple[int, int, int], str] = {}
    default_mtl = MaterialInfo("default")

    # Conservative surface sampling voxelizer (fast, exact, watertight on edges)
    for (i0, i1, i2), vt_tri, mtl_name in tris:
        p0, p1, p2 = scaled[i0], scaled[i1], scaled[i2]
        mtl = materials.get(mtl_name, default_mtl)

        # Edge lengths determine sampling density (>= 2 samples per voxel along each edge)
        e01 = math.dist(p0, p1)
        e02 = math.dist(p0, p2)
        e12 = math.dist(p1, p2)
        steps = max(1, int(math.ceil(max(e01, e02, e12) * 1.8)))
        # Cap degenerate gigantic single triangles cleanly
        steps = min(steps, 256)

        uv0 = uvs[vt_tri[0]] if vt_tri is not None else (0.5, 0.5)
        uv1 = uvs[vt_tri[1]] if vt_tri is not None else (0.5, 0.5)
        uv2 = uvs[vt_tri[2]] if vt_tri is not None else (0.5, 0.5)

        for a in range(steps + 1):
            fa = a / float(steps)
            rem = steps - a
            for b in range(rem + 1):
                fb = b / float(steps)
                fc = 1.0 - fa - fb
                vx = int(round(p0[0] * fc + p1[0] * fa + p2[0] * fb))
                vy = int(round(p0[1] * fc + p1[1] * fa + p2[1] * fb))
                vz = int(round(p0[2] * fc + p1[2] * fa + p2[2] * fb))
                if use_material_hints and mtl.override_block is not None:
                    blk = mtl.override_block
                else:
                    u = uv0[0] * fc + uv1[0] * fa + uv2[0] * fb
                    v = uv0[1] * fc + uv1[1] * fa + uv2[1] * fb
                    rgb = mtl.sample_rgb(u, v)
                    blk = nearest_block_for_rgb(rgb, color_cache)
                sb.set_block(vx, vy, vz, blk)

    return sb


def _decode_varints(data: bytes) -> List[int]:
    out: List[int] = []
    i = 0
    n = len(data)
    while i < n:
        val = 0
        shift = 0
        while True:
            if i >= n:
                break
            b = data[i]
            i += 1
            val |= (b & 0x7F) << shift
            if (b & 0x80) == 0:
                break
            shift += 7
        out.append(val)
    return out


def load_schem(schem_path: Path) -> StructureBuilder:
    """Import Sponge Schematic (.schem v2/v3) into a StructureBuilder."""
    _, root = read_nbt_file(str(schem_path))
    # Sponge v3 nests inside "Schematic"
    node = root.get("Schematic", root)

    width = int(node["Width"])
    height = int(node["Height"])
    length = int(node["Length"])

    if "Blocks" in node and isinstance(node["Blocks"], dict):
        # Sponge v3
        blocks_tag = node["Blocks"]
        palette_raw: Dict[str, int] = blocks_tag["Palette"]
        block_data: bytes = blocks_tag["Data"]
    else:
        # Sponge v2
        palette_raw = node["Palette"]
        block_data = node["BlockData"]

    inv_palette: Dict[int, str] = {int(idx): str(name) for name, idx in palette_raw.items()}
    indices = _decode_varints(block_data)

    sb = StructureBuilder()
    expected = width * height * length
    count = min(expected, len(indices))
    for i in range(count):
        state_name = inv_palette.get(indices[i], "minecraft:air")
        if state_name in ("minecraft:air", "minecraft:cave_air", "minecraft:void_air"):
            continue
        # Sponge index order: (y * length + z) * width + x
        y = i // (width * length)
        rem = i % (width * length)
        z = rem // width
        x = rem % width
        sb.set_block(x, y, z, state_name)
    return sb


def run_self_test() -> None:
    """Smoke-test both .obj+.mtl voxelization and .schem import end-to-end."""
    with tempfile.TemporaryDirectory() as tmp:
        td = Path(tmp)
        # 1. Test OBJ + MTL (tiny pyramid with red roof & quartz base)
        (td / "test.mtl").write_text(
            "newmtl castle_wall\nKd 0.92 0.90 0.87\nnewmtl roof_red\nKd 0.65 0.12 0.12\n",
            encoding="utf-8",
        )
        (td / "test.obj").write_text(
            "mtllib test.mtl\n"
            "v -4 0 -4\nv 4 0 -4\nv 4 0 4\nv -4 0 4\nv 0 6 0\n"
            "usemtl castle_wall\nf 1 2 3 4\n"
            "usemtl roof_red\nf 1 2 5\nf 2 3 5\nf 3 4 5\nf 4 1 5\n",
            encoding="utf-8",
        )
        sb_obj = voxelize_obj(td / "test.obj", scale=1.0)
        obj_out = td / "obj_out.nbt"
        info1 = sb_obj.write(str(obj_out))
        _, parsed1 = read_nbt_file(str(obj_out))
        assert info1["block_count"] > 50, "OBJ voxelization produced too few blocks"
        assert parsed1["DataVersion"] == 3465
        print(f"[Self-Test OBJ] OK -> size={info1['size']} blocks={info1['block_count']}")

        # 2. Test Sponge v2 .schem
        schem_root = nbt_compound(
            {
                "Version": nbt_int(2),
                "Width": nbt_short(3),
                "Height": nbt_short(2),
                "Length": nbt_short(3),
                "Palette": nbt_compound(
                    {
                        "minecraft:air": nbt_int(0),
                        "minecraft:gold_block": nbt_int(1),
                        "mario64_dimension:sun_carpet": nbt_int(2),
                    }
                ),
                "BlockData": nbt_byte_array(bytes([1, 2, 1, 2, 2, 2, 1, 2, 1] + [0] * 9)),
            }
        )
        schem_path = td / "test.schem"
        write_nbt_file(str(schem_path), schem_root, root_name="Schematic", compress=True)
        sb_schem = load_schem(schem_path)
        schem_out = td / "schem_out.nbt"
        info2 = sb_schem.write(str(schem_out))
        assert info2["block_count"] == 9
        print(f"[Self-Test SCHEM] OK -> size={info2['size']} blocks={info2['block_count']}")


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Convert local .obj (+ .mtl) 3D models or .schem schematics into Minecraft 1.20.1 .nbt structures for mario64_dimension."
    )
    parser.add_argument("input", nargs="?", help="Input .obj or .schem file path")
    parser.add_argument("-o", "--output", help="Output .nbt file path")
    parser.add_argument(
        "--for-zone",
        choices=["courtyard", "lobby", "bobomb", "bobomb_battlefield"],
        help="Drop directly into mario64_dimension structures/ for this zone and update layout.json",
    )
    parser.add_argument("--scale", type=float, default=None, help="Uniform scale multiplier for .obj vertices (e.g. 0.015 for SM64 decomp units)")
    parser.add_argument("--target-size", type=float, default=None, help="Auto-scale .obj so its longest axis matches this many blocks (e.g. 88)")
    parser.add_argument("--axis-up", choices=["Y", "Z"], default="Y", help="Up axis of the .obj mesh (default: Y)")
    parser.add_argument("--rotate-y", type=float, default=0.0, help="Rotate .obj around Y axis in degrees")
    parser.add_argument("--flip-z", action="store_true", help="Mirror Z axis of the .obj mesh")
    parser.add_argument("--no-material-hints", action="store_true", help="Disable automatic custom SM64 block mapping from material names")
    parser.add_argument("--origin", nargs=3, type=int, metavar=("X", "Y", "Z"), help="Override world placement origin written to layout.json")
    parser.add_argument("--self-test", action="store_true", help="Run built-in OBJ + SCHEM conversion verification")
    args = parser.parse_args()

    if args.self_test:
        run_self_test()
        return

    if not args.input:
        parser.error("Provide an input .obj or .schem file (or --self-test)")

    in_path = Path(args.input).expanduser().resolve()
    if not in_path.is_file():
        sys.exit(f"Error: Input file not found: {in_path}")

    ext = in_path.suffix.lower()
    if ext == ".obj":
        sb = voxelize_obj(
            in_path,
            scale=args.scale,
            target_size=args.target_size,
            axis_up=args.axis_up,
            rotate_y_deg=args.rotate_y,
            flip_z=args.flip_z,
            use_material_hints=not args.no_material_hints,
        )
    elif ext in (".schem", ".schematic"):
        sb = load_schem(in_path)
    else:
        sys.exit(f"Error: Unsupported input extension '{ext}'. Use .obj or .schem.")

    structures_dir = SCRIPT_DIR.parent / "src" / "main" / "resources" / "data" / "mario64_dimension" / "structures"
    zone_key = None
    if args.for_zone:
        zone_key = "bobomb_battlefield" if args.for_zone == "bobomb" else args.for_zone
        out_path = structures_dir / f"{zone_key}.nbt"
    elif args.output:
        out_path = Path(args.output).expanduser().resolve()
    else:
        out_path = in_path.with_suffix(".nbt")

    out_path.parent.mkdir(parents=True, exist_ok=True)
    info = sb.write(str(out_path))
    print(
        f"[SM64 Import] Wrote {out_path}\n"
        f"              size={info['size']} blocks={info['block_count']:,} (PIL texture sampling={'ON' if HAS_PIL else 'OFF'})"
    )

    # Update layout.json automatically if --for-zone was specified!
    if zone_key is not None:
        layout_path = structures_dir / "layout.json"
        layout = json.loads(layout_path.read_text(encoding="utf-8")) if layout_path.is_file() else {}
        if args.origin:
            world_origin = list(args.origin)
        else:
            ax, ay, az = ZONE_ANCHORS[zone_key]
            sx, sy, sz = info["size"]
            world_origin = [ax - sx // 2, ay, az - sz // 2]
        layout[zone_key] = {
            "template": f"mario64_dimension:{zone_key}",
            "origin": world_origin,
            "size": info["size"],
            "block_count": info["block_count"],
        }
        layout_path.write_text(json.dumps(layout, indent=2) + "\n", encoding="utf-8")
        print(f"[SM64 Import] Updated {layout_path} entry '{zone_key}' with origin={world_origin}")


if __name__ == "__main__":
    main()
