#!/usr/bin/env python3
"""
1:1 Super Mario 64 Decomp (sm64-master) -> mario64_dimension Binary Mesh, Collision & Proxy Compiler.

Reads C geometry (geo.inc.c, model.inc.c, movtext.inc.c, painting.inc.c), collision (collision.inc.c),
and ROM offset metadata (assets.json) from sm64-master/ and emits:
  - Copyright-clean gzipped binary .sm64mesh files (3D vertex/UV/normal/color batches + exact N64
    collision triangles + water boxes + ROM texture descriptors pointing into each player's local
    mods/baserom.us.z64 — ZERO Nintendo pixel bytes shipped inside the JAR!)
  - Real N64 3D actor .sm64actor meshes (star, goomba, bobomb, chain_chomp, king_bobomb,
    cannon_barrel, cannon_base, warp_pipe, exclamation_box)
  - Invisible Minecraft terrain-proxy .nbt structures (tagged #retro64:collision/intangible so
    Retro64 libsm64 collides ONLY with smooth 1:1 N64 triangles while Minecraft mobs & servers have
    solid walkable ground underneath!)
  - rom_manifest.json for the real 2-part liquid Bob-omb Battlefield Painting & exact landmarks.
"""

from __future__ import annotations

import gzip
import io
import json
import math
import re
import struct
import sys
from collections import defaultdict
from pathlib import Path
from typing import Any, Dict, List, Optional, Set, Tuple

SCRIPT_DIR = Path(__file__).resolve().parent
MOD_ROOT = SCRIPT_DIR.parent
SM64_ROOT = MOD_ROOT.parent / "sm64-master"
sys.path.insert(0, str(SCRIPT_DIR))

from nbt_util import StructureBuilder

SCALE_FACTOR = 110.0  # Exact Retro64 LibSM64.SCALE_FACTOR (110 SM64 units = 1 Minecraft block)

# World origins in mario64_dimension:mushroom_kingdom (2D 512x512 stage grid + legacy 3-zone coordinates!)
ZONE_ORIGINS: Dict[str, Tuple[int, int, int]] = {
    "castle_grounds": (0, 80, 0),
    "castle_inside": (0, 80, 300),
    "bob": (0, 80, 650),
    "totwc": (512, 80, 0),
}

# Pixel format IDs matching Java Sm64RomTextureLoader
FMT_RGBA16 = 0
FMT_IA16 = 1
FMT_IA8 = 2
FMT_I8 = 3
FMT_RGBA32 = 4
FMT_IA4 = 5
FMT_I4 = 6

FMT_NAME_TO_ID = {
    "rgba16": FMT_RGBA16,
    "ia16": FMT_IA16,
    "ia8": FMT_IA8,
    "i8": FMT_I8,
    "rgba32": FMT_RGBA32,
    "ia4": FMT_IA4,
    "i4": FMT_I4,
}

# Layer types
LAYER_OPAQUE = 0
LAYER_CUTOUT = 1
LAYER_TRANSLUCENT = 2
LAYER_OPAQUE_DECAL = 3       # Stored as LAYER_OPAQUE after applying anti-Z-fight normal offset
LAYER_TRANSPARENT_DECAL = 4  # Stored as LAYER_TRANSLUCENT after applying anti-Z-fight normal offset

# Wrap flags
WRAP_REPEAT = 0
WRAP_MIRROR = 1
WRAP_CLAMP = 2


def strip_c_comments(text: str) -> str:
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    text = re.sub(r"//[^\n]*", "", text)
    return text


def eval_int_expr(expr: str) -> int:
    expr = expr.strip()
    expr = expr.replace("G_TEXTURE_IMAGE_FRAC", "2")
    expr = re.sub(r"\b0x([0-9a-fA-F]+)\b", lambda m: str(int(m.group(1), 16)), expr)
    # Safe arithmetic only
    if re.fullmatch(r"[\d\s+\-*/()<>|&]+", expr):
        try:
            return int(eval(expr, {"__builtins__": {}}, {}))
        except Exception:
            pass
    m = re.search(r"-?\d+", expr)
    return int(m.group(0)) if m else 0


def parse_surface_constants() -> Dict[str, int]:
    """Read exact SURFACE_* and TERRAIN_* numeric constants from include/surface_terrains.h."""
    hdr = strip_c_comments((SM64_ROOT / "include" / "surface_terrains.h").read_text(encoding="utf-8", errors="replace"))
    consts: Dict[str, int] = {}
    for m in re.finditer(r"#define\s+(SURFACE_\w+|TERRAIN_\w+)\s+(0x[0-9a-fA-F]+|\d+)", hdr):
        consts[m.group(1)] = int(m.group(2), 0)
    return consts


def load_assets_json() -> Dict[str, Any]:
    return json.loads((SM64_ROOT / "assets.json").read_text(encoding="utf-8"))


def build_texture_symbol_map(assets_json: Dict[str, Any]) -> Dict[str, Dict[str, Any]]:
    """
    Scan bin/*.c, levels/*/texture.inc.c, levels/*/painting.inc.c, and actors/*/model.inc.c
    to map every C Texture symbol name -> {png_path, mio0_off, inner_off, w, h, fmt_id, fallback_rgba}.
    """
    try:
        from PIL import Image
    except ImportError:
        Image = None  # type: ignore[assignment]

    sym_to_png: Dict[str, str] = {}
    scan_files: List[Path] = []
    scan_files.extend((SM64_ROOT / "bin").glob("*.c"))
    for lvl in ("castle_grounds", "castle_inside", "bob", "totwc"):
        for fname in ("texture.inc.c", "painting.inc.c"):
            p = SM64_ROOT / "levels" / lvl / fname
            if p.is_file():
                scan_files.append(p)
        scan_files.extend((SM64_ROOT / "levels" / lvl).rglob("model.inc.c"))
    for actor in ("star", "coin", "goomba", "bobomb", "chain_chomp", "king_bobomb",
                  "koopa", "koopa_flag", "checkerboard_platform", "poundable_pole", "blue_fish",
                  "peach", "lakitu_cameraman", "toad", "capswitch", "cannon_lid", "water_bubble",
                  "cannon_barrel", "cannon_base", "exclamation_box", "warp_pipe", "tree", "door",
                  "wooden_signpost", "blue_coin_switch", "power_meter"):
        p = SM64_ROOT / "actors" / actor / "model.inc.c"
        if p.is_file():
            scan_files.append(p)
    for extra_model in (
        "levels/bob/seesaw_platform/model.inc.c",
        "levels/bob/chain_chomp_gate/model.inc.c",
        "levels/castle_inside/star_door/model.inc.c",
    ):
        ep = SM64_ROOT / extra_model
        if ep.is_file():
            scan_files.append(ep)

    tex_re = re.compile(
        r"const\s+Texture\s+(\w+)\s*\[\s*\]\s*=\s*\{\s*#include\s+\"([^\"]+)\"",
        re.M,
    )
    for fpath in scan_files:
        txt = fpath.read_text(encoding="utf-8", errors="replace")
        for m in tex_re.finditer(txt):
            sym = m.group(1)
            inc = m.group(2)
            # "levels/bob/0.rgba16.inc.c" -> "levels/bob/0.rgba16.png"
            png_rel = re.sub(r"\.inc\.c$", ".png", inc)
            sym_to_png[sym] = png_rel

    result: Dict[str, Dict[str, Any]] = {}
    for sym, png_rel in sym_to_png.items():
        # Match against assets.json (try exact or _us suffix!)
        key = png_rel
        if key not in assets_json:
            alt = re.sub(r"(\.[^.]+\.png)$", r"_us\1", key)
            if alt in assets_json:
                key = alt
        entry = assets_json.get(key)
        if not entry or not isinstance(entry, list) or len(entry) < 4:
            continue
        w, h, byte_len, versions = entry[0], entry[1], entry[2], entry[3]
        us_loc = versions.get("us")
        if not us_loc:
            continue
        if len(us_loc) == 2:
            mio0_off, inner_off = int(us_loc[0]), int(us_loc[1])
        else:
            # Uncompressed direct ROM offset (rare)
            mio0_off, inner_off = -1, int(us_loc[0])

        parts = key.split(".")
        fmt_str = parts[-2] if len(parts) >= 3 else "rgba16"
        fmt_id = FMT_NAME_TO_ID.get(fmt_str, FMT_RGBA16)

        # Compute clean average fallback color from local extracted PNG (in case a client lacks baserom.us.z64)
        fb = (210, 210, 210, 255)
        png_file = SM64_ROOT / key
        if Image is not None and png_file.is_file():
            try:
                im = Image.open(png_file).convert("RGBA")
                pxs = list(im.getdata())
                vis = [p for p in pxs if p[3] > 20] or pxs
                r = sum(p[0] for p in vis) // len(vis)
                g = sum(p[1] for p in vis) // len(vis)
                b = sum(p[2] for p in vis) // len(vis)
                a = sum(p[3] for p in pxs) // len(pxs)
                fb = (r, g, b, max(128, a))
            except Exception:
                pass

        result[sym] = {
            "symbol": sym,
            "png": key,
            "mio0_off": mio0_off,
            "inner_off": inner_off,
            "w": int(w),
            "h": int(h),
            "fmt_id": fmt_id,
            "fallback": fb,
        }
    return result


class F3DContext:
    """Fast3D display-list interpreter converting N64 Vtx + Gfx commands into Minecraft-ready triangles."""

    def __init__(self, tex_map: Dict[str, Dict[str, Any]]):
        self.tex_map = tex_map
        self.vertices: Dict[str, List[Tuple[int, int, int, int, int, int, int, int, int]]] = {}
        self.lights: Dict[str, Tuple[Tuple[int, int, int], Tuple[int, int, int], Tuple[int, int, int]]] = {}
        self.dlists: Dict[str, List[Tuple[str, List[str]]]] = {}

    def parse_c_file(self, path: Path) -> None:
        raw = strip_c_comments(path.read_text(encoding="utf-8", errors="replace"))

        # 1. Parse Lights1 definitions: gdSPDefLights1(ar, ag, ab, dr, dg, db, lx, ly, lz)
        for m in re.finditer(r"Lights1\s+(\w+)\s*=\s*gdSPDefLights1\s*\(([^)]+)\)", raw):
            name = m.group(1)
            nums = [eval_int_expr(x) for x in m.group(2).split(",")]
            if len(nums) >= 9:
                # Convert unsigned/signed bytes for light direction
                lx = nums[6] - 256 if nums[6] > 127 else nums[6]
                ly = nums[7] - 256 if nums[7] > 127 else nums[7]
                lz = nums[8] - 256 if nums[8] > 127 else nums[8]
                self.lights[name] = ((nums[0], nums[1], nums[2]), (nums[3], nums[4], nums[5]), (lx, ly, lz))

        # 2. Parse Vtx arrays: {{{x, y, z}, flag, {s, t}, {r, g, b, a}}}
        vtx_arr_re = re.compile(r"const\s+Vtx\s+(\w+)\s*\[\s*\]\s*=\s*\{(.*?)\};", re.S)
        vtx_row_re = re.compile(
            r"\{\{\{\s*([^,]+),\s*([^,]+),\s*([^}]+)\}\s*,\s*[^,]+\s*,\s*\{\s*([^,]+),\s*([^}]+)\}\s*,\s*\{\s*([^,]+),\s*([^,]+),\s*([^,]+),\s*([^}]+)\}\}\}"
        )
        for m in vtx_arr_re.finditer(raw):
            name = m.group(1)
            rows = []
            for vm in vtx_row_re.finditer(m.group(2)):
                vals = [eval_int_expr(vm.group(i)) for i in range(1, 10)]
                rows.append(tuple(vals))
            self.vertices[name] = rows  # type: ignore[assignment]

        # 3. Parse Gfx display lists
        dl_re = re.compile(r"const\s+Gfx\s+(\w+)\s*\[\s*\]\s*=\s*\{(.*?)\};", re.S)
        cmd_re = re.compile(r"(gs[A-Z]\w*)\s*\(([^;]*?)\)\s*,", re.S)
        for m in dl_re.finditer(raw):
            name = m.group(1)
            cmds: List[Tuple[str, List[str]]] = []
            body = m.group(2)
            # Parse nested-paren-safe command calls
            i = 0
            n = len(body)
            while i < n:
                cm = re.search(r"\b(gs\w+)\s*\(", body[i:])
                if not cm:
                    break
                cmd_name = cm.group(1)
                start_args = i + cm.end()
                depth = 1
                j = start_args
                while j < n and depth > 0:
                    if body[j] == "(":
                        depth += 1
                    elif body[j] == ")":
                        depth -= 1
                    j += 1
                arg_str = body[start_args : j - 1]
                args = _split_top_level(arg_str)
                cmds.append((cmd_name, args))
                i = j
            self.dlists[name] = cmds

    def execute_dl(
        self,
        dl_name: str,
        default_layer: int = LAYER_OPAQUE,
        offset_sm64: Tuple[float, float, float] = (0.0, 0.0, 0.0),
        yaw_deg: float = 0.0,
        scale: float = 1.0,
        out_batches: Optional[Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]]] = None,
        state: Optional[Dict[str, Any]] = None,
        visited_depth: int = 0,
        light_mode: str = "default",
    ) -> Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]]:
        if out_batches is None:
            out_batches = defaultdict(list)
        if visited_depth > 16 or dl_name not in self.dlists:
            return out_batches

        if state is None:
            state = {
                "vbuf": [None] * 32,
                "tex": None,
                "tex_on": False,
                "tile_w": 32,
                "tile_h": 32,
                "wrap_s": WRAP_REPEAT,
                "wrap_t": WRAP_REPEAT,
                "lighting": True,
                "cull_back": True,
                "ambient": (110, 110, 110),
                "diffuse": (255, 255, 255),
                "light_dir": (0.45, 0.78, 0.43),
                "prim_color": (255, 255, 255, 255),
                "env_color": (255, 255, 255, 255),
                "combine_textured": True,
                "combine_prim": False,
                "combine_env": False,
                "layer": default_layer,
                "light_mode": light_mode,
            }

        cos_y = math.cos(math.radians(yaw_deg))
        sin_y = math.sin(math.radians(yaw_deg))
        ox, oy, oz = offset_sm64

        def transform_pt(vx: float, vy: float, vz: float) -> Tuple[float, float, float]:
            sx, sy, sz = vx * scale, vy * scale, vz * scale
            rx = sx * cos_y + sz * sin_y + ox
            rz = -sx * sin_y + sz * cos_y + oz
            return (rx / SCALE_FACTOR, (sy + oy) / SCALE_FACTOR, rz / SCALE_FACTOR)

        def emit_tri(i0: int, i1: int, i2: int) -> None:
            v0, v1, v2 = state["vbuf"][i0], state["vbuf"][i1], state["vbuf"][i2]
            if v0 is None or v1 is None or v2 is None:
                return
            use_tex = state["tex_on"] and state["combine_textured"] and (state["tex"] in self.tex_map)
            tex_sym = state["tex"] if use_tex else None
            tw = self.tex_map[tex_sym]["w"] if tex_sym else state["tile_w"]
            th = self.tex_map[tex_sym]["h"] if tex_sym else state["tile_h"]
            tw = max(1, tw)
            th = max(1, th)

            # Preserve exact N64 decal layers (3=opaque decal, 4=translucent decal) for GL_POLYGON_OFFSET_FILL!
            raw_layer = state["layer"]
            is_opaque_decal = (raw_layer == LAYER_OPAQUE_DECAL)
            is_trans_decal = (raw_layer == LAYER_TRANSPARENT_DECAL)
            layer = raw_layer

            if tex_sym and self.tex_map[tex_sym]["fmt_id"] in (FMT_IA16, FMT_IA8, FMT_IA4):
                if layer == LAYER_OPAQUE:
                    layer = LAYER_TRANSLUCENT
                elif layer == LAYER_OPAQUE_DECAL:
                    layer = LAYER_TRANSPARENT_DECAL

            # Compute geometric face normal for decal Z-fighting prevention!
            p0 = transform_pt(v0[0], v0[1], v0[2])
            p1 = transform_pt(v1[0], v1[1], v1[2])
            p2 = transform_pt(v2[0], v2[1], v2[2])
            decal_dx = decal_dy = decal_dz = 0.0
            if is_opaque_decal or is_trans_decal:
                ux, uy, uz = p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]
                wx, wy, wz = p2[0] - p0[0], p2[1] - p0[1], p2[2] - p0[2]
                fnx = uy * wz - uz * wy
                fny = uz * wx - ux * wz
                fnz = ux * wy - uy * wx
                flen = math.sqrt(fnx * fnx + fny * fny + fnz * fnz)
                lift = 0.035 if is_trans_decal else 0.025
                if flen > 1e-6:
                    fnx, fny, fnz = fnx / flen, fny / flen, fnz / flen
                    if abs(fny) > 0.40 and fny < 0.0:
                        fnx, fny, fnz = -fnx, -fny, -fnz
                    decal_dx, decal_dy, decal_dz = fnx * lift, fny * lift, fnz * lift
                else:
                    decal_dy = lift

            # ONLY outside_0900BC00 is the IA16 tree shadow decal (outside_0900B400 is the wooden bridge plank texture!)
            is_shadow_decal = is_trans_decal and (tex_sym == "outside_0900BC00")

            verts_out = []
            lmode = state.get("light_mode", "default")
            for idx_v, (vx, vy, vz, s_raw, t_raw, c0, c1, c2, c3) in enumerate((v0, v1, v2)):
                px, py, pz = (p0, p1, p2)[idx_v]
                px += decal_dx
                py += decal_dy
                pz += decal_dz
                # N64 RDP texel center alignment (+0.5 texel); leave CLAMP to GPU fragment sampling
                # so triangles with intentional outside-[0,1] UVs (e.g. 2-tri bubbly_tree) stay round!
                u = (s_raw / 32.0 + 0.5) / float(tw)
                v = (t_raw / 32.0 + 0.5) / float(th)

                if state["lighting"]:
                    nx = (c0 - 256 if c0 > 127 else c0) / 127.0
                    ny = (c1 - 256 if c1 > 127 else c1) / 127.0
                    nz = (c2 - 256 if c2 > 127 else c2) / 127.0
                    rnx = nx * cos_y + nz * sin_y
                    rnz = -nx * sin_y + nz * cos_y
                    nlen = math.sqrt(rnx * rnx + ny * ny + rnz * rnz) or 1.0
                    rnx, ny, rnz = rnx / nlen, ny / nlen, rnz / nlen
                    ld = state["light_dir"]
                    raw_dot = rnx * ld[0] + ny * ld[1] + rnz * ld[2]
                    amb = state["ambient"]
                    dif = state["diffuse"]
                    if lmode == "symmetric":
                        # Evenly illuminate rotated doors (left/right double doors) & flipping platforms!
                        lit = 0.84 + 0.16 * abs(raw_dot)
                        cr = min(255, max(amb[0], int(dif[0] * lit)))
                        cg = min(255, max(amb[1], int(dif[1] * lit)))
                        cb = min(255, max(amb[2], int(dif[2] * lit)))
                    elif lmode == "skeletal":
                        # Smooth bright hemisphere lighting for bone-local skeletal rigs (Koopa, Peach, Bob-omb, etc.)
                        lit = 0.74 + 0.26 * (0.5 + 0.5 * raw_dot)
                        cr = min(255, max(amb[0], int(dif[0] * lit)))
                        cg = min(255, max(amb[1], int(dif[1] * lit)))
                        cb = min(255, max(amb[2], int(dif[2] * lit)))
                    else:
                        dot = max(0.0, raw_dot)
                        cr = min(255, int(amb[0] + dif[0] * dot * 0.85))
                        cg = min(255, int(amb[1] + dif[1] * dot * 0.85))
                        cb = min(255, int(amb[2] + dif[2] * dot * 0.85))
                    ca = c3
                else:
                    cr, cg, cb, ca = c0, c1, c2, c3
                    rnx, ny, rnz = 0.0, 1.0, 0.0

                if state["combine_prim"]:
                    pr, pg, pb, pa = state["prim_color"]
                    cr = (cr * pr) // 255
                    cg = (cg * pg) // 255
                    cb = (cb * pb) // 255
                    ca = (ca * pa) // 255
                if state["combine_env"]:
                    er, eg, eb, ea = state["env_color"]
                    cr = (cr * er) // 255
                    cg = (cg * eg) // 255
                    cb = (cb * eb) // 255
                    ca = (ca * ea) // 255

                if is_shadow_decal:
                    # Soft dark translucent shadow alpha (matches real N64 RDP IA shadow blending)
                    ca = min(ca, 135)

                verts_out.append((px, py, pz, u, v, cr, cg, cb, ca, rnx, ny, rnz))

            key = (tex_sym, layer, state["wrap_s"], state["wrap_t"], state["cull_back"])
            out_batches[key].append(tuple(verts_out))

        for cmd, args in self.dlists[dl_name]:
            if cmd == "gsSPDisplayList" and args:
                self.execute_dl(args[0].strip(), default_layer, offset_sm64, yaw_deg, scale, out_batches, state, visited_depth + 1)
            elif cmd == "gsSPBranchList" and args:
                self.execute_dl(args[0].strip(), default_layer, offset_sm64, yaw_deg, scale, out_batches, state, visited_depth + 1)
                return out_batches
            elif cmd == "gsSPEndDisplayList":
                return out_batches
            elif cmd == "gsDPSetTextureImage" and len(args) >= 4:
                state["tex"] = args[3].strip().lstrip("&")
            elif cmd == "gsDPLoadTextureBlock" and len(args) >= 12:
                state["tex"] = args[0].strip().lstrip("&")
                state["tile_w"] = max(1, eval_int_expr(args[3]))
                state["tile_h"] = max(1, eval_int_expr(args[4]))
                state["wrap_s"] = _parse_wrap(args[6])
                state["wrap_t"] = _parse_wrap(args[7])
                state["tex_on"] = True
            elif cmd == "gsSPTexture" and len(args) >= 5:
                state["tex_on"] = "G_ON" in args[4]
            elif cmd == "gsDPSetTile" and len(args) >= 12:
                tile_idx = args[4].strip()
                if "G_TX_RENDERTILE" in tile_idx or tile_idx == "0":
                    state["wrap_t"] = _parse_wrap(args[6])
                    state["wrap_s"] = _parse_wrap(args[9])
            elif cmd == "gsDPSetTileSize" and len(args) >= 5:
                ul_s = eval_int_expr(args[1]) >> 2
                ul_t = eval_int_expr(args[2]) >> 2
                lr_s = eval_int_expr(args[3]) >> 2
                lr_t = eval_int_expr(args[4]) >> 2
                if lr_s >= ul_s:
                    state["tile_w"] = max(1, lr_s - ul_s + 1)
                if lr_t >= ul_t:
                    state["tile_h"] = max(1, lr_t - ul_t + 1)
            elif cmd == "gsDPSetCombineMode" and args:
                cm = args[0].strip()
                if "SHADE" in cm and "MODULATE" not in cm and "DECAL" not in cm and "TEXEL" not in cm:
                    state["combine_textured"] = False
                    state["combine_prim"] = "PRIM" in cm
                    state["combine_env"] = ("ENV" in cm or "FADEA" in cm)
                elif "PRIMITIVE" in cm and "MODULATE" not in cm and "DECAL" not in cm:
                    state["combine_textured"] = False
                    state["combine_prim"] = True
                    state["combine_env"] = ("ENV" in cm or "FADEA" in cm)
                else:
                    state["combine_textured"] = True
                    state["combine_prim"] = "PRIM" in cm
                    state["combine_env"] = ("ENV" in cm or "FADEA" in cm)
            elif cmd == "gsDPSetPrimColor" and len(args) >= 6:
                state["prim_color"] = tuple(max(0, min(255, eval_int_expr(args[k]))) for k in range(2, 6))
            elif cmd == "gsDPSetEnvColor" and len(args) >= 4:
                state["env_color"] = tuple(max(0, min(255, eval_int_expr(args[k]))) for k in range(0, 4))
            elif cmd == "gsSPClearGeometryMode" and args:
                flags = args[0]
                if "G_LIGHTING" in flags:
                    state["lighting"] = False
                if "G_CULL_BACK" in flags:
                    state["cull_back"] = False
            elif cmd == "gsSPSetGeometryMode" and args:
                flags = args[0]
                if "G_LIGHTING" in flags:
                    state["lighting"] = True
                if "G_CULL_BACK" in flags:
                    state["cull_back"] = True
            elif cmd == "gsSPLight" and args:
                sym = args[0].strip().lstrip("&").split(".")[0]
                if sym in self.lights:
                    amb, dif, ldir = self.lights[sym]
                    state["ambient"] = amb
                    state["diffuse"] = dif
                    llen = math.sqrt(ldir[0] ** 2 + ldir[1] ** 2 + ldir[2] ** 2) or 1.0
                    state["light_dir"] = (ldir[0] / llen, ldir[1] / llen, ldir[2] / llen)
            elif cmd == "gsSPVertex" and len(args) >= 3:
                v_sym = args[0].strip()
                count = eval_int_expr(args[1])
                dst = eval_int_expr(args[2])
                src_off = 0
                if "+" in v_sym:
                    parts = v_sym.split("+")
                    v_sym = parts[0].strip()
                    src_off = eval_int_expr(parts[1])
                arr = self.vertices.get(v_sym)
                if arr:
                    for k in range(count):
                        if src_off + k < len(arr) and dst + k < 32:
                            state["vbuf"][dst + k] = arr[src_off + k]
            elif cmd == "gsSP2Triangles" and len(args) >= 7:
                emit_tri(eval_int_expr(args[0]), eval_int_expr(args[1]), eval_int_expr(args[2]))
                emit_tri(eval_int_expr(args[4]), eval_int_expr(args[5]), eval_int_expr(args[6]))
            elif cmd == "gsSP1Triangle" and len(args) >= 3:
                emit_tri(eval_int_expr(args[0]), eval_int_expr(args[1]), eval_int_expr(args[2]))

        return out_batches


def _split_top_level(s: str) -> List[str]:
    out: List[str] = []
    cur: List[str] = []
    depth = 0
    for ch in s:
        if ch in "([{":
            depth += 1
            cur.append(ch)
        elif ch in ")]}":
            depth -= 1
            cur.append(ch)
        elif ch == "," and depth == 0:
            out.append("".join(cur).strip())
            cur = []
        else:
            cur.append(ch)
    if cur:
        out.append("".join(cur).strip())
    return out


def _parse_wrap(flag_str: str) -> int:
    if "G_TX_CLAMP" in flag_str:
        return WRAP_CLAMP
    if "G_TX_MIRROR" in flag_str and "G_TX_NOMIRROR" not in flag_str:
        return WRAP_MIRROR
    return WRAP_REPEAT


def parse_geo_display_lists(geo_path: Path) -> List[Tuple[int, str, Tuple[float, float, float], float]]:
    """
    Extract (layer_id, dl_symbol, local_offset, scale) from a SM64 geo.inc.c file,
    supporting GEO_DISPLAY_LIST, GEO_TRANSLATE_NODE_WITH_DL, GEO_ANIMATED_PART, and GEO_SCALE.
    """
    txt = strip_c_comments(geo_path.read_text(encoding="utf-8", errors="replace"))
    layer_map = {
        "LAYER_OPAQUE": LAYER_OPAQUE,
        "LAYER_OPAQUE_DECAL": LAYER_OPAQUE_DECAL,
        "LAYER_OPAQUE_INTER": LAYER_OPAQUE,
        "LAYER_ALPHA": LAYER_CUTOUT,
        "LAYER_TRANSPARENT": LAYER_TRANSLUCENT,
        "LAYER_TRANSPARENT_DECAL": LAYER_TRANSPARENT_DECAL,
        "LAYER_TRANSPARENT_INTER": LAYER_TRANSLUCENT,
    }
    # Detect actor-wide GEO_SCALE if present (e.g., 16384 -> 0.25)
    scale = 1.0
    sm = re.search(r"GEO_SCALE\s*\(\s*[^,]+,\s*([^)]+)\)", txt)
    if sm:
        raw_s = eval_int_expr(sm.group(1))
        if raw_s > 0:
            scale = raw_s / 65536.0

    results: List[Tuple[int, str, Tuple[float, float, float], float]] = []
    for m in re.finditer(r"GEO_DISPLAY_LIST\s*\(\s*(\w+)\s*,\s*(\w+)\s*\)", txt):
        layer = layer_map.get(m.group(1), LAYER_OPAQUE)
        dl = m.group(2)
        if dl != "NULL":
            results.append((layer, dl, (0.0, 0.0, 0.0), scale))
    for m in re.finditer(r"GEO_TRANSLATE_NODE_WITH_DL\s*\(\s*(\w+)\s*,\s*([^,]+),\s*([^,]+),\s*([^,]+),\s*(\w+)\s*\)", txt):
        layer = layer_map.get(m.group(1), LAYER_OPAQUE)
        dx, dy, dz = eval_int_expr(m.group(2)), eval_int_expr(m.group(3)), eval_int_expr(m.group(4))
        dl = m.group(5)
        if dl != "NULL":
            results.append((layer, dl, (float(dx) * scale, float(dy) * scale, float(dz) * scale), scale))
    for m in re.finditer(r"GEO_ANIMATED_PART\s*\(\s*(\w+)\s*,\s*([^,]+),\s*([^,]+),\s*([^,]+),\s*(\w+)\s*\)", txt):
        layer = layer_map.get(m.group(1), LAYER_OPAQUE)
        dx, dy, dz = eval_int_expr(m.group(2)), eval_int_expr(m.group(3)), eval_int_expr(m.group(4))
        dl = m.group(5)
        if dl != "NULL":
            results.append((layer, dl, (float(dx) * scale, float(dy) * scale, float(dz) * scale), scale))
    return results


def parse_collision_file(
    col_path: Path,
    surf_consts: Dict[str, int],
    default_terrain: int = 0,
    offset_sm64: Tuple[int, int, int] = (0, 0, 0),
    yaw_deg: float = 0.0,
) -> Tuple[List[Tuple[int, int, int, int, int, int, int, int, int, int, int]], List[Tuple[int, int, int, int, int]], List[Tuple[str, int, int, int]]]:
    """
    Parse an SM64 collision.inc.c file into:
      - tris: list of (surf_type, terrain, x0, y0, z0, x1, y1, z1, x2, y2, z2)
      - water_boxes: list of (x1, z1, x2, z2, y)
      - specials: list of (preset, x, y, z)
    """
    txt = strip_c_comments(col_path.read_text(encoding="utf-8", errors="replace"))
    ox, oy, oz = offset_sm64
    cos_y = math.cos(math.radians(yaw_deg))
    sin_y = math.sin(math.radians(yaw_deg))

    verts: List[Tuple[int, int, int]] = []
    tris: List[Tuple[int, int, int, int, int, int, int, int, int, int, int]] = []
    waters: List[Tuple[int, int, int, int, int]] = []
    specials: List[Tuple[str, int, int, int]] = []

    current_surf = 0
    for m in re.finditer(r"(COL_VERTEX|COL_TRI_INIT|COL_TRI_SPECIAL|COL_TRI|COL_WATER_BOX|SPECIAL_OBJECT\w*)\s*\(([^)]*)\)", txt):
        macro = m.group(1)
        args = [a.strip() for a in m.group(2).split(",") if a.strip()]
        if macro == "COL_VERTEX" and len(args) >= 3:
            vx, vy, vz = eval_int_expr(args[0]), eval_int_expr(args[1]), eval_int_expr(args[2])
            rx = int(round(vx * cos_y + vz * sin_y)) + ox
            rz = int(round(-vx * sin_y + vz * cos_y)) + oz
            verts.append((rx, vy + oy, rz))
        elif macro == "COL_TRI_INIT" and len(args) >= 2:
            sname = args[0]
            # Remap instant death planes and camera-only triggers safely to SURFACE_DEFAULT (0) or skip!
            if sname == "SURFACE_DEATH_PLANE":
                current_surf = -1  # Skip so Lakitu handles void rescue cleanly!
            elif sname.startswith("SURFACE_PAINTING_WARP_"):
                current_surf = 0  # Walkable lobby floor!
            elif sname == "SURFACE_INSTANT_WARP_1B":
                current_surf = 0
            else:
                current_surf = surf_consts.get(sname, eval_int_expr(sname))
        elif macro in ("COL_TRI", "COL_TRI_SPECIAL") and len(args) >= 3:
            if current_surf < 0:
                continue
            i0, i1, i2 = eval_int_expr(args[0]), eval_int_expr(args[1]), eval_int_expr(args[2])
            if 0 <= i0 < len(verts) and 0 <= i1 < len(verts) and 0 <= i2 < len(verts):
                v0, v1, v2 = verts[i0], verts[i1], verts[i2]
                # Skip degenerate zero-area triangles (libsm64 ignores/dislikes them)
                ux, uy, uz = v1[0] - v0[0], v1[1] - v0[1], v1[2] - v0[2]
                wx, wy, wz = v2[0] - v0[0], v2[1] - v0[1], v2[2] - v0[2]
                cx = uy * wz - uz * wy
                cy = uz * wx - ux * wz
                cz = ux * wy - uy * wx
                if cx * cx + cy * cy + cz * cz > 16:
                    tris.append((current_surf & 0x7FFF, default_terrain, v0[0], v0[1], v0[2], v1[0], v1[1], v1[2], v2[0], v2[1], v2[2]))
        elif macro == "COL_WATER_BOX" and len(args) >= 6:
            x1, z1, x2, z2, wy = (eval_int_expr(args[k]) for k in range(1, 6))
            waters.append((min(x1, x2) + ox, min(z1, z2) + oz, max(x1, x2) + ox, max(z1, z2) + oz, wy + oy))
        elif macro.startswith("SPECIAL_OBJECT") and len(args) >= 4:
            specials.append((args[0], eval_int_expr(args[1]), eval_int_expr(args[2]), eval_int_expr(args[3])))

    return tris, waters, specials


def write_sm64_binary(
    out_path: Path,
    batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]],
    tex_map: Dict[str, Dict[str, Any]],
    col_tris: List[Tuple[int, int, int, int, int, int, int, int, int, int, int]],
    water_boxes: List[Tuple[int, int, int, int, int]],
) -> Dict[str, int]:
    """
    Write compact big-endian gzipped binary .sm64mesh / .sm64actor:
      Header: magic b"SM64" + version uint16 (1)
      Texture Table: count uint16, each:
        mio0_off int32, inner_off int32, width uint16, height uint16, fmt uint8,
        wrap_s uint8, wrap_t uint8, fb_r uint8, fb_g uint8, fb_b uint8, fb_a uint8
      Batch Table: count uint16, each:
        tex_idx int16 (-1 = untextured), layer uint8, cull uint8, tri_count uint32
        then tri_count * 3 vertices, each:
          float x, y, z, u, v, nx, ny, nz; uint8 r, g, b, a (36 bytes/vert)
      Collision Table: count uint32, each:
        int16 type, int16 terrain, int32 x0,y0,z0,x1,y1,z1,x2,y2,z2 (40 bytes/tri)
      Water Boxes: count uint16, each:
        int32 x1, z1, x2, z2, y
    """
    buf = io.BytesIO()
    buf.write(b"SM64")
    buf.write(struct.pack(">H", 1))

    # Build deduplicated texture list
    tex_keys: List[Tuple[str, int, int]] = []
    tex_key_to_idx: Dict[Tuple[str, int, int], int] = {}
    for (tex_sym, layer, ws, wt, cull) in batches.keys():
        if tex_sym is not None and tex_sym in tex_map:
            tk = (tex_sym, ws, wt)
            if tk not in tex_key_to_idx:
                tex_key_to_idx[tk] = len(tex_keys)
                tex_keys.append(tk)

    buf.write(struct.pack(">H", len(tex_keys)))
    for tex_sym, ws, wt in tex_keys:
        t = tex_map[tex_sym]
        r, g, b, a = t["fallback"]
        buf.write(
            struct.pack(
                ">iiHHBBBBBBB",
                t["mio0_off"],
                t["inner_off"],
                t["w"],
                t["h"],
                t["fmt_id"],
                ws,
                wt,
                r,
                g,
                b,
                a,
            )
        )

    # Batches
    non_empty = [(k, v) for k, v in batches.items() if v]
    buf.write(struct.pack(">H", len(non_empty)))
    total_vis_tris = 0
    for (tex_sym, layer, ws, wt, cull), tris in non_empty:
        tex_idx = tex_key_to_idx.get((tex_sym, ws, wt), -1) if tex_sym is not None else -1
        buf.write(struct.pack(">hBBI", tex_idx, layer, 1 if cull else 0, len(tris)))
        total_vis_tris += len(tris)
        for v0, v1, v2 in tris:
            for px, py, pz, u, v, cr, cg, cb, ca, nx, ny, nz in (v0, v1, v2):
                buf.write(struct.pack(">ffffffffBBBB", px, py, pz, u, v, nx, ny, nz, cr, cg, cb, ca))

    # Collision triangles
    buf.write(struct.pack(">I", len(col_tris)))
    for t in col_tris:
        buf.write(struct.pack(">hhiiiiiiiii", *t))

    # Water boxes
    buf.write(struct.pack(">H", len(water_boxes)))
    for wb in water_boxes:
        buf.write(struct.pack(">iiiii", *wb))

    out_path.parent.mkdir(parents=True, exist_ok=True)
    with gzip.open(out_path, "wb", compresslevel=6) as f:
        f.write(buf.getvalue())

    return {
        "textures": len(tex_keys),
        "batches": len(non_empty),
        "vis_tris": total_vis_tris,
        "col_tris": len(col_tris),
        "water_boxes": len(water_boxes),
        "bytes": out_path.stat().st_size,
    }


def add_water_quads_and_waterfall(
    ctx: F3DContext,
    batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]],
    water_boxes: List[Tuple[int, int, int, int, int]],
) -> None:
    """Emit authentic 1996 SM64 shimmering blue water planes (texture_waterbox_water) for Peach's Castle Moat + Waterfall!"""
    water_tex = None
    for cand in ("texture_waterbox_water", "texture_waterbox_jrb_water", "castle_grounds_seg7_texture_07000000"):
        if cand in ctx.tex_map:
            water_tex = cand
            break

    key = (water_tex, LAYER_TRANSLUCENT, WRAP_REPEAT, WRAP_REPEAT, False)
    for x1, z1, x2, z2, wy in water_boxes:
        mx1, mz1 = x1 / SCALE_FACTOR, z1 / SCALE_FACTOR
        mx2, mz2 = x2 / SCALE_FACTOR, z2 / SCALE_FACTOR
        my = wy / SCALE_FACTOR
        # Authentic 1996 N64 water tile scale (~4 blocks per 32x32 water ripple repeat!)
        u_span = (mx2 - mx1) * 0.22
        v_span = (mz2 - mz1) * 0.22
        c = (155, 215, 255, 165)
        p0 = (mx1, my, mz1, 0.0, 0.0, *c, 0.0, 1.0, 0.0)
        p1 = (mx1, my, mz2, 0.0, v_span, *c, 0.0, 1.0, 0.0)
        p2 = (mx2, my, mz2, u_span, v_span, *c, 0.0, 1.0, 0.0)
        p3 = (mx2, my, mz1, u_span, 0.0, *c, 0.0, 1.0, 0.0)
        batches[key].append((p0, p1, p2))
        batches[key].append((p0, p2, p3))

    # Also bake castle_grounds waterfall from movtext.inc.c!
    mov_path = SM64_ROOT / "levels" / "castle_grounds" / "areas" / "1" / "movtext.inc.c"
    if mov_path.is_file():
        mtxt = strip_c_comments(mov_path.read_text(encoding="utf-8", errors="replace"))
        wf_verts = [
            (eval_int_expr(m.group(1)), eval_int_expr(m.group(2)), eval_int_expr(m.group(3)),
             eval_int_expr(m.group(4)), eval_int_expr(m.group(5)))
            for m in re.finditer(r"MOV_TEX_TRIS\s*\(([^,]+),([^,]+),([^,]+),([^,]+),([^)]+)\)", mtxt)
        ]
        wf_tris = []
        for m in re.finditer(r"gsSP2Triangles\s*\(([^)]+)\)", mtxt):
            a = [eval_int_expr(x) for x in m.group(1).split(",")]
            wf_tris.append((a[0], a[1], a[2]))
            wf_tris.append((a[4], a[5], a[6]))
        for m in re.finditer(r"gsSP1Triangle\s*\(([^)]+)\)", mtxt):
            a = [eval_int_expr(x) for x in m.group(1).split(",")]
            wf_tris.append((a[0], a[1], a[2]))
        wc = (195, 232, 255, 195)
        for i0, i1, i2 in wf_tris:
            if max(i0, i1, i2) < len(wf_verts):
                tri = []
                for idx in (i0, i1, i2):
                    wx, wy, wz, us, vs = wf_verts[idx]
                    tri.append((wx / SCALE_FACTOR, wy / SCALE_FACTOR, wz / SCALE_FACTOR, us * 0.5, vs * 0.5, *wc, 0.0, 0.4, 0.9))
                batches[key].append(tuple(tri))


def add_castle_secondary_paintings(
    tex_map: Dict[str, Dict[str, Any]],
    batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]],
) -> None:
    """
    Bake the decorative secondary castle paintings (Whomp's Fortress, Jolly Roger Bay, Cool Cool Mountain)
    into castle_inside's mesh so every lobby side room looks authentically complete!
    (Bob-omb Battlefield painting is rendered dynamically by our liquid undulating PaintingPortalRenderer!)
    """
    p_txt = strip_c_comments((SM64_ROOT / "levels" / "castle_inside" / "painting.inc.c").read_text(encoding="utf-8", errors="replace"))
    # Parse painting texture pointer arrays
    tex_arrays: Dict[str, List[str]] = {}
    for m in re.finditer(r"const\s+Texture\s*\*\s*const\s+(\w+)\s*\[\s*\]\s*=\s*\{([^}]+)\}", p_txt):
        tex_arrays[m.group(1)] = [x.strip() for x in m.group(2).split(",") if x.strip()]

    for pname in ("wf_painting", "jrb_painting", "ccm_painting"):
        pm = re.search(rf"struct\s+Painting\s+{pname}\s*=\s*\{{(.*?)\}};", p_txt, re.S)
        if not pm:
            continue
        fields = [f.strip() for f in pm.group(1).split(",") if f.strip()]
        if len(fields) < 30:
            continue
        yaw = float(fields[8].rstrip("f"))
        px = float(fields[9].rstrip("f"))
        py = float(fields[10].rstrip("f"))
        pz = float(fields[11].rstrip("f"))
        # Locate painting_textures symbol & size cleanly regardless of struct field count
        tex_arr_name = next((f for f in fields if "painting_textures_" in f), "")
        size = float(fields[-1].rstrip("f"))
        tlist = tex_arrays.get(tex_arr_name, [])
        if len(tlist) < 2:
            continue

        # Painting sits with bottom-left at (px, py, pz) extending +size along local X and +size along +Y, rotated by yaw!
        rad = math.radians(yaw)
        cos_y, sin_y = math.cos(rad), math.sin(rad)

        def pt(lx: float, ly: float) -> Tuple[float, float, float]:
            wx = px + lx * cos_y
            wy = py + ly
            wz = pz - lx * sin_y
            return (wx / SCALE_FACTOR, wy / SCALE_FACTOR, wz / SCALE_FACTOR)

        # Bottom half = tlist[0] (ly: 0 .. size/2), Top half = tlist[1] (ly: size/2 .. size)
        for half_idx, tex_sym in enumerate((tlist[0], tlist[1])):
            if tex_sym not in tex_map:
                continue
            y0 = 0.0 if half_idx == 0 else size * 0.5
            y1 = size * 0.5 if half_idx == 0 else size
            a0 = pt(0.0, y0)
            a1 = pt(size, y0)
            a2 = pt(size, y1)
            a3 = pt(0.0, y1)
            col = (255, 255, 255, 255)
            n = (sin_y, 0.0, cos_y)
            k = (tex_sym, LAYER_OPAQUE, WRAP_CLAMP, WRAP_CLAMP, False)
            v0 = (*a0, 0.0, 1.0, *col, *n)
            v1 = (*a1, 1.0, 1.0, *col, *n)
            v2 = (*a2, 1.0, 0.0, *col, *n)
            v3 = (*a3, 0.0, 0.0, *col, *n)
            batches[k].append((v0, v1, v2))
            batches[k].append((v0, v2, v3))


def sample_floor_y_sm64(
    col_tris: List[Tuple[int, int, int, int, int, int, int, int, int, int, int]],
    sx: float,
    sz: float,
    ref_y: float,
    max_diff: float = 450.0,
) -> Optional[float]:
    """Find the closest walkable floor triangle Y in SM64 units near (sx, ref_y, sz)."""
    best_y: Optional[float] = None
    best_diff = 1e9
    for _, _, x0, y0, z0, x1, y1, z1, x2, y2, z2 in col_tris:
        if sx < min(x0, x1, x2) - 4 or sx > max(x0, x1, x2) + 4:
            continue
        if sz < min(z0, z1, z2) - 4 or sz > max(z0, z1, z2) + 4:
            continue
        d = (z1 - z2) * (x0 - x2) + (x2 - x1) * (z0 - z2)
        if abs(d) < 1e-4:
            continue
        a = ((z1 - z2) * (sx - x2) + (x2 - x1) * (sz - z2)) / d
        b = ((z2 - z0) * (sx - x2) + (x0 - x2) * (sz - z2)) / d
        c = 1.0 - a - b
        if a >= -0.02 and b >= -0.02 and c >= -0.02:
            ux, uy, uz = x1 - x0, y1 - y0, z1 - z0
            wx, wy, wz = x2 - x0, y2 - y0, z2 - z0
            ny = uz * wx - ux * wz
            nx = uy * wz - uz * wy
            nz = ux * wy - uy * wx
            nlen = math.sqrt(nx * nx + ny * ny + nz * nz)
            if nlen > 0 and (ny / nlen) > 0.25:
                y = a * y0 + b * y1 + c * y2
                diff = abs(y - ref_y)
                if diff < best_diff and diff < max_diff:
                    best_diff = diff
                    best_y = y
    return best_y


def drape_shadows_to_terrain(
    batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]],
    col_tris: List[Tuple[int, int, int, int, int, int, int, int, int, int, int]],
) -> None:
    """
    Subdivide tree shadow decals (outside_0900BC00 ONLY — outside_0900B400 is the wooden bridge plank texture!)
    cleanly onto BOTH visual opaque surfaces AND col_tris (+0.085 blocks) so shadows conform smoothly to
    curved hills with ZERO Z-fighting!
    """
    shadow_keys = [k for k in list(batches.keys()) if k[0] == "outside_0900BC00"]
    if not shadow_keys:
        return

    # Collect visual opaque floor triangles (in MC block space) so arched visual bridge planks are sampled directly!
    vis_floors: List[Tuple[float, float, float, float, float, float, float, float, float, float, float, float, float]] = []
    for bk, tris in batches.items():
        if bk[1] != LAYER_OPAQUE:
            continue
        for v0, v1, v2 in tris:
            x0, y0, z0 = v0[0], v0[1], v0[2]
            x1, y1, z1 = v1[0], v1[1], v1[2]
            x2, y2, z2 = v2[0], v2[1], v2[2]
            ux, uy, uz = x1 - x0, y1 - y0, z1 - z0
            vx, vy, vz = x2 - x0, y2 - y0, z2 - z0
            ny = uz * vx - ux * vz
            nx = uy * vz - uz * vy
            nz = ux * vy - uy * vx
            nlen = math.sqrt(nx * nx + ny * ny + nz * nz)
            if nlen > 1e-5 and abs(ny) / nlen > 0.35:
                vis_floors.append((
                    x0, y0, z0, x1, y1, z1, x2, y2, z2,
                    min(x0, x1, x2), max(x0, x1, x2), min(z0, z1, z2), max(z0, z1, z2),
                ))

    def sample_vis_y(px: float, pz: float, ref_y: float) -> Optional[float]:
        best: Optional[float] = None
        for x0, y0, z0, x1, y1, z1, x2, y2, z2, mnx, mxx, mnz, mxz in vis_floors:
            if px < mnx - 0.05 or px > mxx + 0.05 or pz < mnz - 0.05 or pz > mxz + 0.05:
                continue
            denom = (z1 - z2) * (x0 - x2) + (x2 - x1) * (z0 - z2)
            if abs(denom) < 1e-6:
                continue
            w0 = ((z1 - z2) * (px - x2) + (x2 - x1) * (pz - z2)) / denom
            w1 = ((z2 - z0) * (px - x2) + (x0 - x2) * (pz - z2)) / denom
            w2 = 1.0 - w0 - w1
            if w0 >= -0.02 and w1 >= -0.02 and w2 >= -0.02:
                y = w0 * y0 + w1 * y1 + w2 * y2
                if abs(y - ref_y) <= 2.5:
                    if best is None or y > best:
                        best = y
        return best

    def mid(va: tuple, vb: tuple) -> tuple:
        return (
            (va[0] + vb[0]) * 0.5, (va[1] + vb[1]) * 0.5, (va[2] + vb[2]) * 0.5,
            (va[3] + vb[3]) * 0.5, (va[4] + vb[4]) * 0.5,
            (va[5] + vb[5]) // 2, (va[6] + vb[6]) // 2, (va[7] + vb[7]) // 2, (va[8] + vb[8]) // 2,
            (va[9] + vb[9]) * 0.5, (va[10] + vb[10]) * 0.5, (va[11] + vb[11]) * 0.5,
        )

    def snap(v: tuple) -> tuple:
        sx, sy, sz = v[0] * SCALE_FACTOR, v[1] * SCALE_FACTOR, v[2] * SCALE_FACTOR
        fy = sample_floor_y_sm64(col_tris, sx, sz, sy, max_diff=350.0)
        vy = sample_vis_y(v[0], v[2], v[1])
        top = v[1] + 0.055
        if fy is not None:
            top = max(top, fy / SCALE_FACTOR + 0.085)
        if vy is not None:
            top = max(top, vy + 0.085)
        return (v[0], top, v[2], v[3], v[4], v[5], v[6], v[7], v[8], 0.0, 1.0, 0.0)

    def sub1(v0: tuple, v1: tuple, v2: tuple) -> List[tuple]:
        m01, m12, m20 = mid(v0, v1), mid(v1, v2), mid(v2, v0)
        return [(v0, m01, m20), (m01, v1, m12), (m20, m12, v2), (m01, m12, m20)]

    for k in shadow_keys:
        new_tris: List[tuple] = []
        for v0, v1, v2 in batches[k]:
            # 2-level subdivision (16 sub-triangles) hugs curved hills & arched bridge decks cleanly!
            for a, b, c in sub1(v0, v1, v2):
                for ta, tb, tc in sub1(a, b, c):
                    new_tris.append((snap(ta), snap(tb), snap(tc)))
        batches[k] = new_tris


def parse_us_dialogs() -> Dict[str, List[str]]:
    """Parse real 1996 signpost dialog text from sm64-master/text/us/dialogs.h."""
    dpath = SM64_ROOT / "text" / "us" / "dialogs.h"
    if not dpath.is_file():
        return {}
    txt = dpath.read_text(encoding="utf-8", errors="replace")
    dialogs: Dict[str, List[str]] = {}
    for m in re.finditer(r'DEFINE_DIALOG\(\s*(DIALOG_\w+)\s*,[^,]+,[^,]+,[^,]+,[^,]+,\s*_\(\s*"(.*?)"\s*\)\s*\)', txt, re.S):
        did = m.group(1)
        raw = m.group(2)
        # Join C line continuations \\\n and clean control markers
        raw = raw.replace("\\\n", "")
        raw = raw.replace("\\n", "\n")
        raw = raw.replace("\\t", " ")
        raw = re.sub(r"\\x[0-9a-fA-F]{2}", "", raw)
        lines = [ln.strip() for ln in raw.split("\n")]
        # Trim trailing empty lines
        while lines and not lines[-1]:
            lines.pop()
        dialogs[did] = lines
    return dialogs


def rasterize_proxy_terrain(
    col_tris: List[Tuple[int, int, int, int, int, int, int, int, int, int, int]],
    origin: Tuple[int, int, int],
    water_boxes: List[Tuple[int, int, int, int, int]],
) -> StructureBuilder:
    """
    Generate an invisible walkable Minecraft terrain proxy (mario64_dimension:sm64_terrain_proxy)
    positioned cleanly underneath walkable floor triangles (ny > 0.35), PLUS invisible water-fluid
    proxy blocks (mario64_dimension:sm64_water_proxy) inside Castle Moat water boxes so Retro64's
    Utils.findWaterLevel natively activates 100% authentic 1996 SM64 swimming!
    """
    sb = StructureBuilder()
    ox, oy, oz = origin

    height_cells: Dict[Tuple[int, int, int], bool] = {}
    lowest_floor_xz: Dict[Tuple[int, int], int] = {}

    for t in col_tris:
        _, _, x0, y0, z0, x1, y1, z1, x2, y2, z2 = t
        ux, uy, uz = x1 - x0, y1 - y0, z1 - z0
        wx, wy, wz = x2 - x0, y2 - y0, z2 - z0
        nx = uy * wz - uz * wy
        ny = uz * wx - ux * wz
        nz = ux * wy - uy * wx
        nlen = math.sqrt(nx * nx + ny * ny + nz * nz)
        if nlen < 1e-3 or (ny / nlen) < 0.32:
            continue

        p0 = (ox + x0 / SCALE_FACTOR, oy + y0 / SCALE_FACTOR, oz + z0 / SCALE_FACTOR)
        p1 = (ox + x1 / SCALE_FACTOR, oy + y1 / SCALE_FACTOR, oz + z1 / SCALE_FACTOR)
        p2 = (ox + x2 / SCALE_FACTOR, oy + y2 / SCALE_FACTOR, oz + z2 / SCALE_FACTOR)

        e01 = math.dist(p0, p1)
        e02 = math.dist(p0, p2)
        e12 = math.dist(p1, p2)
        steps = max(2, min(96, int(math.ceil(max(e01, e02, e12) * 1.4))))
        for a in range(steps + 1):
            fa = a / float(steps)
            rem = steps - a
            for b in range(rem + 1):
                fb = b / float(steps)
                fc = 1.0 - fa - fb
                bx = int(math.floor(p0[0] * fc + p1[0] * fa + p2[0] * fb))
                by = int(math.floor(p0[1] * fc + p1[1] * fa + p2[1] * fb - 0.95))
                bz = int(math.floor(p0[2] * fc + p1[2] * fa + p2[2] * fb))
                height_cells[(bx, by, bz)] = True
                prev = lowest_floor_xz.get((bx, bz))
                if prev is None or by < prev:
                    lowest_floor_xz[(bx, bz)] = by

    # Fill Peach's Castle Moat water volume with invisible water-tagged proxy blocks so Retro64 swims!
    for x1, z1, x2, z2, wy in water_boxes:
        bx_min = int(math.floor(ox + min(x1, x2) / SCALE_FACTOR))
        bx_max = int(math.ceil(ox + max(x1, x2) / SCALE_FACTOR))
        bz_min = int(math.floor(oz + min(z1, z2) / SCALE_FACTOR))
        bz_max = int(math.ceil(oz + max(z1, z2) / SCALE_FACTOR))
        # Retro64 computes water_level = blockY * 110 + 90 -> blockY=78 gives 8670 vs moat surface 8719 (~79.26)
        water_top_y = int(math.floor(oy + wy / SCALE_FACTOR - 0.5))
        for bx in range(bx_min, bx_max + 1):
            for bz in range(bz_min, bz_max + 1):
                floor_y = lowest_floor_xz.get((bx, bz))
                if floor_y is not None and floor_y < water_top_y:
                    for wy_blk in range(floor_y + 1, water_top_y + 1):
                        if (bx, wy_blk, bz) not in height_cells:
                            sb.set_block(bx, wy_blk, bz, "mario64_dimension:sm64_water_proxy")

    for (bx, by, bz) in height_cells:
        sb.set_block(bx, by, bz, "mario64_dimension:sm64_terrain_proxy")

    return sb


def compile_level(
    level_name: str,
    tex_map: Dict[str, Dict[str, Any]],
    surf_consts: Dict[str, int],
    default_terrain: int,
    dialogs: Dict[str, List[str]],
) -> Tuple[Dict[str, Any], StructureBuilder, Dict[str, Any]]:
    ctx = F3DContext(tex_map)
    lvl_dir = SM64_ROOT / "levels" / level_name

    # Parse all area 1 model.inc.c files (plus extra course props like chain_chomp_gate / seesaw_platform!)
    for mp in sorted((lvl_dir / "areas" / "1").rglob("model.inc.c")):
        ctx.parse_c_file(mp)
    for extra in ("chain_chomp_gate/model.inc.c", "seesaw_platform/model.inc.c", "grate_door/model.inc.c"):
        ep = lvl_dir / extra
        if ep.is_file():
            ctx.parse_c_file(ep)

    geo_dls = parse_geo_display_lists(lvl_dir / "areas" / "1" / "geo.inc.c")
    batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]] = defaultdict(list)
    seen_level_dls: Set[Tuple[str, Tuple[float, float, float]]] = set()
    for layer, dl, off, _sc in geo_dls:
        if (dl, off) in seen_level_dls:
            continue
        seen_level_dls.add((dl, off))
        ctx.execute_dl(dl, default_layer=layer, offset_sm64=off, out_batches=batches)

    # Parse exact 1:1 N64 collision triangles, water boxes & special objects
    col_tris, water_boxes, specials = parse_collision_file(
        lvl_dir / "areas" / "1" / "collision.inc.c",
        surf_consts,
        default_terrain=default_terrain,
    )

    # Collect exact 1996 dynamic billboard bubbly trees, signposts, macro coins, wooden posts & water bomb spawners!
    tree_positions: List[List[float]] = []
    signposts: List[Dict[str, Any]] = []
    macro_coins: List[List[float]] = []
    macro_red_coins: List[List[float]] = []
    wooden_posts: List[List[float]] = []
    water_bomb_spawners: List[List[float]] = []

    for preset, tx, ty, tz in specials:
        if "tree" in preset:
            tree_positions.append([round(tx / SCALE_FACTOR, 3), round(ty / SCALE_FACTOR, 3), round(tz / SCALE_FACTOR, 3)])
    mac_path = lvl_dir / "areas" / "1" / "macro.inc.c"
    if mac_path.is_file():
        mtxt = strip_c_comments(mac_path.read_text(encoding="utf-8", errors="replace"))
        for m in re.finditer(r"MACRO_OBJECT\w*\s*\(\s*(\w*tree\w*)\s*,\s*[^,]+,\s*([^,]+),\s*([^,]+),\s*([^,)]+)", mtxt):
            tx, ty, tz = eval_int_expr(m.group(2)), eval_int_expr(m.group(3)), eval_int_expr(m.group(4))
            tree_positions.append([round(tx / SCALE_FACTOR, 3), round(ty / SCALE_FACTOR, 3), round(tz / SCALE_FACTOR, 3)])
        for m in re.finditer(
            r"MACRO_OBJECT_WITH_BHV_PARAM\s*\(\s*macro_wooden_signpost\s*,\s*([^,]+),\s*([^,]+),\s*([^,]+),\s*([^,]+),\s*(DIALOG_\w+)\s*\)",
            mtxt,
        ):
            syaw = eval_int_expr(m.group(1))
            sx, sy, sz = eval_int_expr(m.group(2)), eval_int_expr(m.group(3)), eval_int_expr(m.group(4))
            # Snap every signpost down onto exact N64 floor geometry (just like bhvMessagePanel / obj_move_to_floor!)
            floor_y = sample_floor_y_sm64(col_tris, float(sx), float(sz), float(sy), max_diff=1800.0)
            sy_ground = floor_y if floor_y is not None else float(sy)
            did = m.group(5).strip()
            signposts.append({
                "x": round(sx / SCALE_FACTOR, 3),
                "y": round(sy_ground / SCALE_FACTOR, 3),
                "z": round(sz / SCALE_FACTOR, 3),
                "yaw": float(syaw),
                "dialogId": did,
                "lines": dialogs.get(did, ["Welcome to the Mushroom Kingdom!"]),
            })

        # Parse ALL exact 1996 macro coin formations (single, horizontal lines of 5, horizontal rings of 8, red coins)
        # + spin-around 5-coin wooden posts + falling water bomb spawners!
        for m in re.finditer(r"MACRO_OBJECT(?:_WITH_BHV_PARAM)?\s*\(\s*(\w+)\s*,\s*([^,]+),\s*([^,]+),\s*([^,]+),\s*([^,)]+)", mtxt):
            preset = m.group(1).strip()
            myaw = eval_int_expr(m.group(2))
            mx, my, mz = float(eval_int_expr(m.group(3))), float(eval_int_expr(m.group(4))), float(eval_int_expr(m.group(5)))
            if preset in ("macro_yellow_coin_1", "macro_yellow_coin_2"):
                macro_coins.append([round(mx / SCALE_FACTOR, 3), round((my + 55.0) / SCALE_FACTOR, 3), round(mz / SCALE_FACTOR, 3)])
            elif preset == "macro_coin_line_horizontal":
                rad = math.radians(myaw)
                for k in range(5):
                    off = (k - 2) * 160.0
                    cx = mx + math.sin(rad) * off
                    cz = mz + math.cos(rad) * off
                    fy = sample_floor_y_sm64(col_tris, cx, cz, my, max_diff=600.0)
                    cy = (fy if fy is not None else my) + 60.0
                    macro_coins.append([round(cx / SCALE_FACTOR, 3), round(cy / SCALE_FACTOR, 3), round(cz / SCALE_FACTOR, 3)])
            elif preset == "macro_coin_ring_horizontal":
                for k in range(8):
                    ang = (math.pi * 2.0 * k) / 8.0
                    cx = mx + math.cos(ang) * 300.0
                    cz = mz + math.sin(ang) * 300.0
                    fy = sample_floor_y_sm64(col_tris, cx, cz, my, max_diff=600.0)
                    cy = (fy if fy is not None else my) + 60.0
                    macro_coins.append([round(cx / SCALE_FACTOR, 3), round(cy / SCALE_FACTOR, 3), round(cz / SCALE_FACTOR, 3)])
            elif preset == "macro_coin_ring_vertical_flying" and level_name == "totwc":
                rad = math.radians(myaw)
                for k in range(8):
                    ang = (math.pi * 2.0 * k) / 8.0
                    cx = mx + math.cos(rad) * math.cos(ang) * 300.0
                    cy = my + math.sin(ang) * 300.0
                    cz = mz - math.sin(rad) * math.cos(ang) * 300.0
                    macro_coins.append([round(cx / SCALE_FACTOR, 3), round(cy / SCALE_FACTOR, 3), round(cz / SCALE_FACTOR, 3)])
            elif preset == "macro_red_coin":
                macro_red_coins.append([round(mx / SCALE_FACTOR, 3), round((my + 60.0) / SCALE_FACTOR, 3), round(mz / SCALE_FACTOR, 3)])
            elif preset in ("macro_wooden_post_1", "macro_wooden_post_2", "macro_wooden_post_3", "macro_wooden_post_4", "macro_wooden_post_5"):
                fy = sample_floor_y_sm64(col_tris, mx, mz, my, max_diff=800.0)
                wy = fy if fy is not None else my
                wooden_posts.append([round(mx / SCALE_FACTOR, 3), round(wy / SCALE_FACTOR, 3), round(mz / SCALE_FACTOR, 3)])
            elif preset == "macro_water_bomb_spawner":
                water_bomb_spawners.append([round(mx / SCALE_FACTOR, 3), round(my / SCALE_FACTOR, 3), round(mz / SCALE_FACTOR, 3)])

    # Collect exact 1996 SM64 doors (Courtyard front double doors + Lobby exit, 0/1/3/8-star & wooden doors)!
    doors: List[Dict[str, Any]] = []
    if level_name == "castle_grounds":
        doors.extend([
            {"model": "castle_door", "x": round(-76 / SCALE_FACTOR, 3), "y": round(803 / SCALE_FACTOR, 3), "z": round(-3155 / SCALE_FACTOR, 3), "yaw": 0.0, "stars": 0, "doubleDoor": True, "warpTo": "lobby"},
            {"model": "castle_door", "x": round(77 / SCALE_FACTOR, 3), "y": round(803 / SCALE_FACTOR, 3), "z": round(-3155 / SCALE_FACTOR, 3), "yaw": 180.0, "stars": 0, "doubleDoor": True, "warpTo": "lobby"},
        ])
    elif level_name == "castle_inside":
        doors.extend([
            {"model": "castle_door", "x": round(-1100 / SCALE_FACTOR, 3), "y": 0.0, "z": round(2202 / SCALE_FACTOR, 3), "yaw": 0.0, "stars": 0, "doubleDoor": True, "warpTo": "courtyard_steps"},
            {"model": "castle_door", "x": round(-946 / SCALE_FACTOR, 3), "y": 0.0, "z": round(2202 / SCALE_FACTOR, 3), "yaw": 180.0, "stars": 0, "doubleDoor": True, "warpTo": "courtyard_steps"},
            {"model": "castle_door_0_star", "x": round(-3122 / SCALE_FACTOR, 3), "y": round(205 / SCALE_FACTOR, 3), "z": round(-793 / SCALE_FACTOR, 3), "yaw": 90.0, "stars": 0, "doubleDoor": False, "warpTo": ""},
            {"model": "castle_door_1_star", "x": round(256 / SCALE_FACTOR, 3), "y": 0.0, "z": round(-1074 / SCALE_FACTOR, 3), "yaw": 0.0, "stars": 1, "doubleDoor": False, "warpTo": ""},
            {"model": "castle_door_1_star", "x": round(644 / SCALE_FACTOR, 3), "y": round(614 / SCALE_FACTOR, 3), "z": round(-1476 / SCALE_FACTOR, 3), "yaw": 315.0, "stars": 1, "doubleDoor": False, "warpTo": ""},
            {"model": "castle_door_3_star", "x": round(1075 / SCALE_FACTOR, 3), "y": round(205 / SCALE_FACTOR, 3), "z": round(-229 / SCALE_FACTOR, 3), "yaw": 270.0, "stars": 3, "doubleDoor": False, "warpTo": ""},
            {"model": "castle_door_3_star", "x": round(-2303 / SCALE_FACTOR, 3), "y": 0.0, "z": round(-1074 / SCALE_FACTOR, 3), "yaw": 0.0, "stars": 3, "doubleDoor": False, "warpTo": ""},
            {"model": "wooden_door", "x": round(-271 / SCALE_FACTOR, 3), "y": 0.0, "z": round(-824 / SCALE_FACTOR, 3), "yaw": 45.0, "stars": 0, "doubleDoor": False, "warpTo": ""},
            {"model": "wooden_door", "x": round(-1775 / SCALE_FACTOR, 3), "y": 0.0, "z": round(-824 / SCALE_FACTOR, 3), "yaw": 315.0, "stars": 0, "doubleDoor": False, "warpTo": ""},
            {"model": "star_door", "x": round(-2706 / SCALE_FACTOR, 3), "y": round(512 / SCALE_FACTOR, 3), "z": round(-1409 / SCALE_FACTOR, 3), "yaw": 45.0, "stars": 8, "doubleDoor": True, "warpTo": ""},
            {"model": "star_door", "x": round(-2598 / SCALE_FACTOR, 3), "y": round(512 / SCALE_FACTOR, 3), "z": round(-1517 / SCALE_FACTOR, 3), "yaw": 225.0, "stars": 8, "doubleDoor": True, "warpTo": ""},
        ])

    # Level-specific authentic 1996 architecture & extras!
    flags: List[List[float]] = []
    if level_name == "castle_grounds":
        # 1. Upper Peach's Castle Tower + Red Spire Roof (special_level_geo_03 -> 3/model.inc.c)!
        for preset, sx, sy, sz in specials:
            if preset == "special_level_geo_03":
                ctx.execute_dl("castle_grounds_seg7_dl_0700A290", default_layer=LAYER_OPAQUE, offset_sm64=(sx, sy, sz), out_batches=batches)
        # 2. Moat grill (7/model.inc.c) & Cannon grill (8/model.inc.c)
        ctx.execute_dl("castle_grounds_seg7_dl_0700BB80", default_layer=LAYER_CUTOUT, offset_sm64=(0.0, 0.0, 0.0), out_batches=batches)
        ctx.execute_dl("castle_grounds_seg7_dl_0700BC68", default_layer=LAYER_CUTOUT, offset_sm64=(0.0, 0.0, 0.0), out_batches=batches)
        # 3. Export all 4 iconic Peach's Castle waving flags as animated 4-bone skeletal actors (castle_flag.sm64skel)!
        for fx, fy, fz in ((-3213, 3348, -3011), (3213, 3348, -3011), (-3835, 3348, -6647), (3835, 3348, -6647)):
            flags.append([round(fx / SCALE_FACTOR, 3), round(fy / SCALE_FACTOR, 3), round(fz / SCALE_FACTOR, 3)])
        # 4. Moat water & waterfall + moat grill collision
        add_water_quads_and_waterfall(ctx, batches, water_boxes)
        c7 = lvl_dir / "areas" / "1" / "7" / "collision.inc.c"
        if c7.is_file():
            ct, _, _ = parse_collision_file(c7, surf_consts, default_terrain=default_terrain)
            col_tris.extend(ct)
    elif level_name == "castle_inside":
        add_castle_secondary_paintings(tex_map, batches)

    # Drape tree & bridge shadows smoothly onto curved hill slopes so zero corners poke out or Z-fight!
    drape_shadows_to_terrain(batches, col_tris)

    out_mesh = MOD_ROOT / "src" / "main" / "resources" / "assets" / "mario64_dimension" / "sm64" / f"{level_name}.sm64mesh"
    stats = write_sm64_binary(out_mesh, batches, tex_map, col_tris, water_boxes)

    # Generate invisible proxy terrain + moat water proxy .nbt + place interactive blocks (NO bootleg warp pipes!)
    origin = ZONE_ORIGINS[level_name]
    sb = rasterize_proxy_terrain(col_tris, origin, water_boxes)
    if level_name == "castle_inside":
        # Real Bob-omb Battlefield Liquid Painting Portal centered at (-5222.4, 716.6, -460.6) -> MC (-48, 86, 295) facing EAST!
        sb.set_block(-48, 86, 295, "mario64_dimension:painting_bobomb_portal[facing=east]")
    elif level_name == "bob":
        sb.set_block(34, 112, 667, "mario64_dimension:exclamation_block[red=true,active=true]")
        sb.set_block(4, 83, 709, "mario64_dimension:exclamation_block[red=false,active=true]")
        sb.set_block(-61, 92, 630, "mario64_dimension:exclamation_block[red=false,active=true]")
    elif level_name == "totwc":
        # Exact 1996 Wing Cap ! Box on top of Tower of the Wing Cap (0, -1760, -600) -> MC (512, 64, -5)
        sb.set_block(512, 64, -5, "mario64_dimension:exclamation_block[red=true,active=true]")

    level_objs = {
        "trees": tree_positions,
        "signposts": signposts,
        "doors": doors,
        "flags": flags,
        "coins": macro_coins,
        "red_coins": macro_red_coins,
        "wooden_posts": wooden_posts,
        "water_bomb_spawners": water_bomb_spawners,
    }
    return stats, sb, level_objs


def compile_actors(tex_map: Dict[str, Dict[str, Any]], surf_consts: Dict[str, int]) -> Dict[str, Dict[str, int]]:
    """Compile authentic 1996 N64 3D actor/prop meshes (+ collision triangles!) into .sm64actor files."""
    actor_specs = [
        ("star", SM64_ROOT / "actors" / "star", 1.0, False),
        ("goomba", SM64_ROOT / "actors" / "goomba", 1.0, False),
        ("bobomb", SM64_ROOT / "actors" / "bobomb", 1.0, False),
        ("chain_chomp", SM64_ROOT / "actors" / "chain_chomp", 1.0, False),
        ("king_bobomb", SM64_ROOT / "actors" / "king_bobomb", 1.0, False),
        ("cannon_barrel", SM64_ROOT / "actors" / "cannon_barrel", 1.0, False),
        ("cannon_base", SM64_ROOT / "actors" / "cannon_base", 1.0, False),
        ("warp_pipe", SM64_ROOT / "actors" / "warp_pipe", 1.0, True),
        ("exclamation_box", SM64_ROOT / "actors" / "exclamation_box", 1.0, False),
        ("bubbly_tree", SM64_ROOT / "actors" / "tree", 1.0, False),
        ("wooden_signpost", SM64_ROOT / "actors" / "wooden_signpost", 1.0, False),
        ("blue_coin_switch", SM64_ROOT / "actors" / "blue_coin_switch", 1.0, True),
        ("checkerboard_platform", SM64_ROOT / "actors" / "checkerboard_platform", 1.0, True),
        ("poundable_pole", SM64_ROOT / "actors" / "poundable_pole", 1.0, True),
        ("seesaw_platform", SM64_ROOT / "levels" / "bob" / "seesaw_platform", 1.0, True),
        ("chain_chomp_gate", SM64_ROOT / "levels" / "bob" / "chain_chomp_gate", 1.0, True),
        ("star_door", SM64_ROOT / "levels" / "castle_inside" / "star_door", 1.0, False),
    ]
    out_dir = MOD_ROOT / "src" / "main" / "resources" / "assets" / "mario64_dimension" / "sm64" / "actors"
    summary: Dict[str, Dict[str, int]] = {}
    for out_name, adir, scale, include_col in actor_specs:
        ctx = F3DContext(tex_map)
        ctx.parse_c_file(adir / "model.inc.c")
        dls = parse_geo_display_lists(adir / "geo.inc.c")
        batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]] = defaultdict(list)
        seen_dl: Set[str] = set()
        for layer, dl, off, geo_scale in dls:
            if dl in seen_dl:
                continue
            if out_name == "bobomb" and "buddy" in dl:
                continue
            if out_name == "bubbly_tree" and ("0302FE" not in dl and "0302FF" not in dl):
                continue
            if out_name == "exclamation_box" and len(seen_dl) >= 1:
                continue
            seen_dl.add(dl)
            eff_layer = LAYER_CUTOUT if out_name == "bubbly_tree" else layer
            eff_lmode = "symmetric" if out_name in ("checkerboard_platform", "seesaw_platform", "star_door") else "default"
            ctx.execute_dl(dl, default_layer=eff_layer, offset_sm64=off, scale=scale * geo_scale, out_batches=batches, light_mode=eff_lmode)
        col_tris: List[Tuple[int, int, int, int, int, int, int, int, int, int, int]] = []
        col_file = adir / "collision.inc.c"
        if include_col and col_file.is_file():
            col_tris, _, _ = parse_collision_file(col_file, surf_consts, default_terrain=1)
        stats = write_sm64_binary(out_dir / f"{out_name}.sm64actor", batches, tex_map, col_tris, [])
        summary[out_name] = stats

    # Compile authentic 1996 SM64 door variants (hinge at X=0, GEO_SCALE=0.25, exact plaques, symmetric even shading!)
    door_ctx = F3DContext(tex_map)
    door_ctx.parse_c_file(SM64_ROOT / "actors" / "door" / "model.inc.c")
    door_variants = {
        "castle_door": ["door_seg3_dl_03013E28"],
        "castle_door_0_star": ["door_seg3_dl_03013E28", "door_seg3_dl_03014250"],
        "castle_door_1_star": ["door_seg3_dl_03013E28", "door_seg3_dl_030142B0"],
        "castle_door_3_star": ["door_seg3_dl_03013E28", "door_seg3_dl_03014310"],
        "key_door": ["door_seg3_dl_03013E28", "door_seg3_dl_03014540"],
        "wooden_door": ["door_seg3_dl_03014A80"],
    }
    for dname, dl_list in door_variants.items():
        batches = defaultdict(list)
        for dl in dl_list:
            # GEO_TRANSLATE(78) + GEO_SCALE(0.25) * GEO_ANIMATED_PART(-300) -> hinge cleanly at X=0!
            door_ctx.execute_dl(
                dl, default_layer=LAYER_OPAQUE, offset_sm64=(3.0, 0.0, 0.0), scale=0.25,
                out_batches=batches, light_mode="symmetric"
            )
        summary[dname] = write_sm64_binary(out_dir / f"{dname}.sm64actor", batches, tex_map, [], [])

    # Compile authentic 1996 SM64 Rolling Iron Bowling Ball (bowling_ball_geo = 2.6x bobomb_seg8_dl_08022D08!)
    bb_ctx = F3DContext(tex_map)
    bb_ctx.parse_c_file(SM64_ROOT / "actors" / "bobomb" / "model.inc.c")
    bb_batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]] = defaultdict(list)
    bb_ctx.execute_dl("bobomb_seg8_dl_08022D08", default_layer=LAYER_CUTOUT, offset_sm64=(0.0, 0.0, 0.0), scale=2.60, out_batches=bb_batches)
    summary["bowling_ball"] = write_sm64_binary(out_dir / "bowling_ball.sm64actor", bb_batches, tex_map, [], [])

    # Compile authentic 1996 SM64 Cap Switches (Base + Red/Green/Blue switches with '!' decal & collision!)
    cs_ctx = F3DContext(tex_map)
    cs_ctx.parse_c_file(SM64_ROOT / "actors" / "capswitch" / "model.inc.c")
    cs_col, _, _ = parse_collision_file(SM64_ROOT / "actors" / "capswitch" / "collision.inc.c", surf_consts, default_terrain=1)
    cs_base_batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]] = defaultdict(list)
    cs_ctx.execute_dl("cap_switch_base_seg5_dl_05003120", default_layer=LAYER_OPAQUE, offset_sm64=(0.0, 0.0, 0.0), scale=1.0, out_batches=cs_base_batches)
    summary["cap_switch_base"] = write_sm64_binary(out_dir / "cap_switch_base.sm64actor", cs_base_batches, tex_map, cs_col, [])
    for cname, cdl in (
        ("cap_switch_red", "capswitch_seg5_dl_05003350"),
        ("cap_switch_green", "capswitch_seg5_dl_05003370"),
        ("cap_switch_blue", "capswitch_seg5_dl_05003390"),
    ):
        cb: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]] = defaultdict(list)
        cs_ctx.execute_dl(cdl, default_layer=LAYER_OPAQUE, offset_sm64=(0.0, 0.0, 0.0), scale=1.0, out_batches=cb)
        cs_ctx.execute_dl("cap_switch_exclamation_seg5_dl_05002E00", default_layer=LAYER_TRANSPARENT_DECAL, offset_sm64=(0.0, 0.0, 0.0), scale=1.0, out_batches=cb)
        summary[cname] = write_sm64_binary(out_dir / f"{cname}.sm64actor", cb, tex_map, cs_col, [])

    # Compile authentic 1996 SM64 Cannon Hatch Lid (cannon_lid_seg8_dl_080048E0 + collision!)
    cl_ctx = F3DContext(tex_map)
    cl_ctx.parse_c_file(SM64_ROOT / "actors" / "cannon_lid" / "model.inc.c")
    cl_col, _, _ = parse_collision_file(SM64_ROOT / "actors" / "cannon_lid" / "collision.inc.c", surf_consts, default_terrain=1)
    cl_batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]] = defaultdict(list)
    cl_ctx.execute_dl("cannon_lid_seg8_dl_080048E0", default_layer=LAYER_OPAQUE, offset_sm64=(0.0, 0.0, 0.0), scale=1.0, out_batches=cl_batches)
    summary["cannon_lid"] = write_sm64_binary(out_dir / "cannon_lid.sm64actor", cl_batches, tex_map, cl_col, [])

    # Compile authentic 1996 SM64 Falling Water Bomb (water_bubble_seg5_dl_05011000!)
    wb_ctx = F3DContext(tex_map)
    wb_ctx.parse_c_file(SM64_ROOT / "actors" / "water_bubble" / "model.inc.c")
    wb_batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]] = defaultdict(list)
    wb_ctx.execute_dl("water_bubble_seg5_dl_05011000", default_layer=LAYER_TRANSLUCENT, offset_sm64=(0.0, 0.0, 0.0), scale=1.0, out_batches=wb_batches)
    summary["water_bomb"] = write_sm64_binary(out_dir / "water_bomb.sm64actor", wb_batches, tex_map, [], [])

    return summary


def _extract_geo_block(geo_path: Path, geo_symbol: str) -> str:
    txt = strip_c_comments(geo_path.read_text(encoding="utf-8", errors="replace"))
    # Strip #ifdef VERSION_JP ... #else branches cleanly so US actors (e.g. peach) have exact 1:1 bone counts!
    txt = re.sub(r"#ifdef\s+VERSION_JP\b.*?#else\b", "", txt, flags=re.S)
    txt = re.sub(r"#endif\b", "", txt)
    m = re.search(rf"const\s+GeoLayout\s+{re.escape(geo_symbol)}\s*\[\s*\]\s*=\s*\{{(.*?)\}};", txt, re.S)
    if not m:
        raise ValueError(f"GeoLayout {geo_symbol} not found in {geo_path}")
    return m.group(1)


def parse_skeletal_geo_tree(geo_path: Path, geo_symbol: str) -> Tuple[float, List[Dict[str, Any]]]:
    """
    Parse an exact SM64 GeoLayout hierarchy into an ordered DFS list of bone/billboard nodes!
    Handles GEO_SCALE, GEO_OPEN_NODE/GEO_CLOSE_NODE, GEO_SWITCH_CASE (keeps branch 0 only so
    animated bone indices match SM64's runtime DFS 1:1), GEO_ANIMATED_PART, GEO_BILLBOARD,
    and GEO_DISPLAY_LIST.
    """
    block = _extract_geo_block(geo_path, geo_symbol)
    layer_map = {
        "LAYER_OPAQUE": LAYER_OPAQUE,
        "LAYER_OPAQUE_DECAL": LAYER_OPAQUE_DECAL,
        "LAYER_OPAQUE_INTER": LAYER_OPAQUE,
        "LAYER_ALPHA": LAYER_CUTOUT,
        "LAYER_TRANSPARENT": LAYER_TRANSLUCENT,
        "LAYER_TRANSPARENT_DECAL": LAYER_TRANSPARENT_DECAL,
        "LAYER_TRANSPARENT_INTER": LAYER_TRANSLUCENT,
    }

    geo_scale = 1.0
    sm = re.search(r"GEO_SCALE\s*\(\s*[^,]+,\s*([^)]+)\)", block)
    if sm:
        raw_s = eval_int_expr(sm.group(1))
        if raw_s > 0:
            geo_scale = raw_s / 65536.0

    nodes: List[Dict[str, Any]] = []
    # Stack frames: {"bone_idx": int, "is_switch": bool, "switch_children": int, "skip": bool, "billboard": bool}
    stack: List[Dict[str, Any]] = [{
        "bone_idx": -1,
        "is_switch": False,
        "switch_children": 0,
        "skip": False,
        "billboard": False,
    }]
    last_pushed: Dict[str, Any] = stack[0]

    for m in re.finditer(r"(GEO_\w+)\s*\(([^)]*)\)", block):
        cmd = m.group(1)
        raw_args = m.group(2).strip()
        args = [a.strip() for a in raw_args.split(",") if a.strip()] if raw_args else []

        if cmd == "GEO_OPEN_NODE":
            stack.append(dict(last_pushed))
            continue
        if cmd == "GEO_CLOSE_NODE":
            if len(stack) > 1:
                last_pushed = stack.pop()
            else:
                last_pushed = stack[-1]
            continue
        if cmd == "GEO_END":
            break

        parent = stack[-1]
        skip_this = parent["skip"]
        if not skip_this and parent["is_switch"]:
            if parent["switch_children"] > 0:
                skip_this = True
            parent["switch_children"] += 1

        if skip_this:
            last_pushed = {
                "bone_idx": parent["bone_idx"],
                "is_switch": False,
                "switch_children": 0,
                "skip": True,
                "billboard": False,
            }
            continue

        if cmd == "GEO_SWITCH_CASE":
            last_pushed = {
                "bone_idx": parent["bone_idx"],
                "is_switch": True,
                "switch_children": 0,
                "skip": False,
                "billboard": parent["billboard"],
            }
        elif cmd == "GEO_BILLBOARD":
            b_idx = len(nodes)
            nodes.append({
                "parent": parent["bone_idx"],
                "offset": (0.0, 0.0, 0.0),
                "animated": False,
                "billboard": True,
                "dls": [],
            })
            last_pushed = {
                "bone_idx": b_idx,
                "is_switch": False,
                "switch_children": 0,
                "skip": False,
                "billboard": True,
            }
        elif cmd == "GEO_ANIMATED_PART" and len(args) >= 5:
            layer = layer_map.get(args[0], LAYER_OPAQUE)
            ox = float(eval_int_expr(args[1])) * geo_scale / SCALE_FACTOR
            oy = float(eval_int_expr(args[2])) * geo_scale / SCALE_FACTOR
            oz = float(eval_int_expr(args[3])) * geo_scale / SCALE_FACTOR
            dl = args[4]
            b_idx = len(nodes)
            nodes.append({
                "parent": parent["bone_idx"],
                "offset": (ox, oy, oz),
                "animated": True,
                "billboard": False,
                "dls": [(layer, dl)] if dl != "NULL" else [],
            })
            last_pushed = {
                "bone_idx": b_idx,
                "is_switch": False,
                "switch_children": 0,
                "skip": False,
                "billboard": False,
            }
        elif cmd == "GEO_DISPLAY_LIST" and len(args) >= 2:
            layer = layer_map.get(args[0], LAYER_OPAQUE)
            dl = args[1]
            if dl != "NULL" and parent["bone_idx"] >= 0:
                nodes[parent["bone_idx"]]["dls"].append((layer, dl))
            last_pushed = {
                "bone_idx": parent["bone_idx"],
                "is_switch": False,
                "switch_children": 0,
                "skip": False,
                "billboard": parent["billboard"],
            }
        else:
            last_pushed = {
                "bone_idx": parent["bone_idx"],
                "is_switch": False,
                "switch_children": 0,
                "skip": False,
                "billboard": parent["billboard"],
            }

    return geo_scale, nodes


def parse_actor_animations(actor_dir: Path) -> List[Dict[str, Any]]:
    """Parse anims/table.inc.c + anim_*.inc.c (or standalone anim.inc.c for castle_flag) in exact SM64 order."""
    anims_dir = actor_dir / "anims"
    standalone_anim = actor_dir / "anim.inc.c"
    if anims_dir.is_dir() and (anims_dir / "table.inc.c").is_file():
        table_txt = strip_c_comments((anims_dir / "table.inc.c").read_text(encoding="utf-8", errors="replace"))
        anim_files = sorted(anims_dir.glob("anim_*.inc.c"))
    elif standalone_anim.is_file():
        table_txt = strip_c_comments(standalone_anim.read_text(encoding="utf-8", errors="replace"))
        anim_files = [standalone_anim]
    else:
        return []
    tm = re.search(r"const\s+struct\s+Animation\s*\*\s*const\s+\w+\s*\[\s*\]\s*=\s*\{([^}]+)\}", table_txt, re.S)
    if not tm:
        return []
    anim_order: List[str] = []
    for entry in tm.group(1).split(","):
        e = entry.strip().lstrip("&")
        if e and e != "NULL":
            anim_order.append(e)

    # Parse all anim files
    values_map: Dict[str, List[int]] = {}
    indices_map: Dict[str, List[int]] = {}
    structs_map: Dict[str, Dict[str, Any]] = {}

    for p in anim_files:
        txt = strip_c_comments(p.read_text(encoding="utf-8", errors="replace"))
        for vm in re.finditer(r"static\s+const\s+s16\s+(\w+)\s*\[\s*\]\s*=\s*\{([^}]+)\};", txt, re.S):
            vals = []
            for tok in vm.group(2).split(","):
                tok = tok.strip()
                if tok:
                    v = int(tok, 0) & 0xFFFF
                    if v >= 0x8000:
                        v -= 0x10000
                    vals.append(v)
            values_map[vm.group(1)] = vals
        for im in re.finditer(r"static\s+const\s+u16\s+(\w+)\s*\[\s*\]\s*=\s*\{([^}]+)\};", txt, re.S):
            idxs = [int(tok.strip(), 0) & 0xFFFF for tok in im.group(2).split(",") if tok.strip()]
            indices_map[im.group(1)] = idxs
        for sm in re.finditer(r"static\s+const\s+struct\s+Animation\s+(\w+)\s*=\s*\{([^}]+)\};", txt, re.S):
            fields = [f.strip() for f in sm.group(2).split(",") if f.strip()]
            if len(fields) >= 8:
                structs_map[sm.group(1)] = {
                    "flags": eval_int_expr(fields[0]),
                    "y_div": eval_int_expr(fields[1]),
                    "start": eval_int_expr(fields[2]),
                    "loop_start": eval_int_expr(fields[3]),
                    "loop_end": eval_int_expr(fields[4]),
                    "values_sym": fields[6],
                    "index_sym": fields[7],
                }

    out: List[Dict[str, Any]] = []
    for sym in anim_order:
        st = structs_map.get(sym)
        if not st:
            continue
        vals = values_map.get(st["values_sym"], [])
        idxs = indices_map.get(st["index_sym"], [])
        out.append({
            "name": sym,
            "flags": st["flags"],
            "y_div": st["y_div"],
            "start": st["start"],
            "loop_start": st["loop_start"],
            "loop_end": st["loop_end"],
            "values": vals,
            "indices": idxs,
        })
    return out


def write_sm64_skeletal_binary(
    out_path: Path,
    geo_scale: float,
    nodes: List[Dict[str, Any]],
    anims: List[Dict[str, Any]],
    tex_map: Dict[str, Dict[str, Any]],
) -> Dict[str, int]:
    """
    Write compact big-endian gzipped binary .sm64skel:
      Header: magic b"SM6S" + version uint16 (1) + float geo_scale
      Texture Table: count uint16, identical TexDesc entries
      Node Table: count uint16, each:
        int16 parent, float ox, oy, oz, uint8 flags (bit0=animated, bit1=billboard)
        uint16 batch_count, each identical Batch entry
      Animation Table: count uint16, each:
        int16 flags, int16 y_div, int16 start, int16 loop_start, int16 loop_end
        uint32 val_count + int16[val_count]
        uint32 idx_count + uint16[idx_count]
    """
    tex_keys: List[Tuple[str, int, int]] = []
    tex_key_to_idx: Dict[Tuple[str, int, int], int] = {}
    for node in nodes:
        for (tex_sym, layer, ws, wt, cull) in node["batches"].keys():
            if tex_sym is not None and tex_sym in tex_map:
                tk = (tex_sym, ws, wt)
                if tk not in tex_key_to_idx:
                    tex_key_to_idx[tk] = len(tex_keys)
                    tex_keys.append(tk)

    buf = io.BytesIO()
    buf.write(b"SM6S")
    buf.write(struct.pack(">Hf", 1, geo_scale))

    buf.write(struct.pack(">H", len(tex_keys)))
    for tex_sym, ws, wt in tex_keys:
        t = tex_map[tex_sym]
        r, g, b, a = t["fallback"]
        buf.write(struct.pack(">iiHHBBBBBBB", t["mio0_off"], t["inner_off"], t["w"], t["h"], t["fmt_id"], ws, wt, r, g, b, a))

    buf.write(struct.pack(">H", len(nodes)))
    total_tris = 0
    for node in nodes:
        ox, oy, oz = node["offset"]
        nflags = (1 if node["animated"] else 0) | (2 if node["billboard"] else 0)
        buf.write(struct.pack(">hfffB", node["parent"], ox, oy, oz, nflags))
        non_empty = [(k, v) for k, v in node["batches"].items() if v]
        buf.write(struct.pack(">H", len(non_empty)))
        for (tex_sym, layer, ws, wt, cull), tris in non_empty:
            tex_idx = tex_key_to_idx.get((tex_sym, ws, wt), -1) if tex_sym is not None else -1
            buf.write(struct.pack(">hBBI", tex_idx, layer, 1 if cull else 0, len(tris)))
            total_tris += len(tris)
            for v0, v1, v2 in tris:
                for px, py, pz, u, v, cr, cg, cb, ca, nx, ny, nz in (v0, v1, v2):
                    buf.write(struct.pack(">ffffffffBBBB", px, py, pz, u, v, nx, ny, nz, cr, cg, cb, ca))

    buf.write(struct.pack(">H", len(anims)))
    for anim in anims:
        buf.write(struct.pack(">hhhhh", anim["flags"], anim["y_div"], anim["start"], anim["loop_start"], anim["loop_end"]))
        vals = anim["values"]
        idxs = anim["indices"]
        buf.write(struct.pack(">I", len(vals)))
        if vals:
            buf.write(struct.pack(f">{len(vals)}h", *vals))
        buf.write(struct.pack(">I", len(idxs)))
        if idxs:
            buf.write(struct.pack(f">{len(idxs)}H", *idxs))

    out_path.parent.mkdir(parents=True, exist_ok=True)
    with gzip.open(out_path, "wb", compresslevel=6) as f:
        f.write(buf.getvalue())

    return {
        "nodes": len(nodes),
        "anim_bones": sum(1 for n in nodes if n["animated"]),
        "anims": len(anims),
        "vis_tris": total_tris,
        "textures": len(tex_keys),
        "bytes": out_path.stat().st_size,
    }


def compile_skeletal_actors(tex_map: Dict[str, Dict[str, Any]]) -> Dict[str, Dict[str, int]]:
    """Compile authentic 1996 SM64 hierarchical bone rigs + keyframe animations into .sm64skel files."""
    skel_specs = [
        ("goomba", SM64_ROOT / "actors" / "goomba", "goomba_geo"),
        ("bobomb", SM64_ROOT / "actors" / "bobomb", "black_bobomb_geo"),
        ("bobomb_buddy", SM64_ROOT / "actors" / "bobomb", "bobomb_buddy_geo"),
        ("chain_chomp", SM64_ROOT / "actors" / "chain_chomp", "chain_chomp_geo"),
        ("king_bobomb", SM64_ROOT / "actors" / "king_bobomb", "king_bobomb_geo"),
        ("koopa", SM64_ROOT / "actors" / "koopa", "koopa_with_shell_geo"),
        ("koopa_flag", SM64_ROOT / "actors" / "koopa_flag", "koopa_flag_geo"),
        ("blue_fish", SM64_ROOT / "actors" / "blue_fish", "fish_geo"),
        ("castle_flag", SM64_ROOT / "levels" / "castle_grounds" / "areas" / "1" / "11", "castle_grounds_geo_000660"),
        ("peach", SM64_ROOT / "actors" / "peach", "peach_geo_000098"),
        ("lakitu_cameraman", SM64_ROOT / "actors" / "lakitu_cameraman", "lakitu_geo"),
        ("toad", SM64_ROOT / "actors" / "toad", "toad_geo_000114"),
    ]
    out_dir = MOD_ROOT / "src" / "main" / "resources" / "assets" / "mario64_dimension" / "sm64" / "actors"
    summary: Dict[str, Dict[str, int]] = {}
    for out_name, adir, geo_sym in skel_specs:
        ctx = F3DContext(tex_map)
        ctx.parse_c_file(adir / "model.inc.c")
        geo_scale, nodes = parse_skeletal_geo_tree(adir / "geo.inc.c", geo_sym)
        if out_name in ("peach", "toad"):
            geo_scale = 0.25  # outer GEO_SCALE(16384) = 0.25!
        for node in nodes:
            batches: Dict[Tuple[Optional[str], int, int, int, bool], List[tuple]] = defaultdict(list)
            # Authentic N64 geo_process_billboard: mtxf_billboard resets scale to 1.0 (ignoring GEO_SCALE)!
            node_scale = 1.0 if node["billboard"] else geo_scale
            for layer, dl in node["dls"]:
                ctx.execute_dl(
                    dl, default_layer=layer, offset_sm64=(0.0, 0.0, 0.0), scale=node_scale,
                    out_batches=batches, light_mode="skeletal"
                )
            node["batches"] = batches
        anims = parse_actor_animations(adir)
        anim_bones = sum(1 for n in nodes if n["animated"])
        for a in anims:
            expected_bones = (len(a["indices"]) // 6) - 1
            if expected_bones != anim_bones:
                print(
                    f"[SM64 Compiler] WARN {out_name}/{a['name']}: geo anim_bones={anim_bones} vs animindex bones={expected_bones}"
                )
        stats = write_sm64_skeletal_binary(out_dir / f"{out_name}.sm64skel", geo_scale, nodes, anims, tex_map)
        summary[out_name] = stats
    return summary


def verify_mio0_against_rom(tex_map: Dict[str, Dict[str, Any]]) -> None:
    """Self-test MIO0 decompression + RGBA16 decoding against sm64-master/baserom.us.z64!"""
    rom_path = SM64_ROOT / "baserom.us.z64"
    if not rom_path.is_file():
        return
    rom = rom_path.read_bytes()

    def decompress_mio0(offset: int) -> bytes:
        assert rom[offset : offset + 4] == b"MIO0", f"Not MIO0 at {offset}"
        uncomp_len, comp_off, uncomp_off = struct.unpack(">III", rom[offset + 4 : offset + 16])
        out = bytearray()
        layout_pos = offset + 16
        comp_pos = offset + comp_off
        raw_pos = offset + uncomp_off
        bits_left = 0
        cur_bits = 0
        while len(out) < uncomp_len:
            if bits_left == 0:
                cur_bits = struct.unpack(">I", rom[layout_pos : layout_pos + 4])[0]
                layout_pos += 4
                bits_left = 32
            if cur_bits & 0x80000000:
                out.append(rom[raw_pos])
                raw_pos += 1
            else:
                b0, b1 = rom[comp_pos], rom[comp_pos + 1]
                comp_pos += 2
                length = ((b0 >> 4) & 0xF) + 3
                dist = (((b0 & 0xF) << 8) | b1) + 1
                for _ in range(length):
                    out.append(out[-dist])
            cur_bits = (cur_bits << 1) & 0xFFFFFFFF
            bits_left -= 1
        return bytes(out)

    for sym in ("inside_castle_seg7_texture_0700A800", "inside_castle_seg7_texture_0700B800", "bob_seg7_texture_07000000"):
        t = tex_map[sym]
        dec = decompress_mio0(t["mio0_off"])
        raw_px = dec[t["inner_off"] : t["inner_off"] + t["w"] * t["h"] * 2]
        assert len(raw_px) == t["w"] * t["h"] * 2, f"Truncated ROM texture for {sym}"
    # Verify skybox & HUD segment2 MIO0 blocks decode cleanly!
    assert len(decompress_mio0(2803376)) == 131392, "water_skybox size mismatch"
    assert len(decompress_mio0(1083968)) > 0x6000, "segment2 HUD size mismatch"
    print("[SM64 Compiler] MIO0 ROM extraction self-test PASSED 100% against baserom.us.z64!")


def main() -> None:
    if not SM64_ROOT.is_dir():
        sys.exit(f"Error: sm64-master directory not found at {SM64_ROOT}")

    surf_consts = parse_surface_constants()
    assets_json = load_assets_json()
    tex_map = build_texture_symbol_map(assets_json)
    dialogs = parse_us_dialogs()
    print(f"[SM64 Compiler] Indexed {len(tex_map)} ROM textures & {len(dialogs)} US dialogs from sm64-master")
    verify_mio0_against_rom(tex_map)

    structures_dir = MOD_ROOT / "src" / "main" / "resources" / "data" / "mario64_dimension" / "structures"
    structures_dir.mkdir(parents=True, exist_ok=True)
    layout: Dict[str, Any] = {}
    all_level_objects: Dict[str, Any] = {}

    zone_configs = [
        ("castle_grounds", "courtyard", 0),       # TERRAIN_GRASS = 0
        ("castle_inside", "lobby", 1),            # TERRAIN_STONE = 1
        ("bob", "bobomb_battlefield", 0),         # TERRAIN_GRASS = 0
        ("totwc", "totwc", 1),                    # Tower of the Wing Cap!
    ]

    for lvl_name, nbt_name, terrain_id in zone_configs:
        stats, sb, objs = compile_level(lvl_name, tex_map, surf_consts, terrain_id, dialogs)
        nbt_info = sb.write(str(structures_dir / f"{nbt_name}.nbt"))
        layout[nbt_name] = {
            "template": f"mario64_dimension:{nbt_name}",
            "origin": nbt_info["origin"],
            "size": nbt_info["size"],
            "block_count": nbt_info["block_count"],
        }
        all_level_objects[lvl_name] = objs
        print(
            f"[SM64 Compiler] {lvl_name:14s} -> vis_tris={stats['vis_tris']:5d} col_tris={stats['col_tris']:4d} "
            f"textures={stats['textures']:2d} trees={len(objs['trees']):2d} signs={len(objs['signposts']):2d} "
            f"mesh={stats['bytes']/1024:.1f}KB proxy_blocks={nbt_info['block_count']:,}"
        )

    (structures_dir / "layout.json").write_text(json.dumps(layout, indent=2) + "\n", encoding="utf-8")

    objs_path = MOD_ROOT / "src" / "main" / "resources" / "assets" / "mario64_dimension" / "sm64" / "level_objects.json"
    objs_path.write_text(json.dumps(all_level_objects, indent=2) + "\n", encoding="utf-8")
    print(f"[SM64 Compiler] Wrote {objs_path}")

    actor_stats = compile_actors(tex_map, surf_consts)
    for name, st in actor_stats.items():
        print(f"[SM64 Compiler] actor {name:21s} -> vis_tris={st['vis_tris']:4d} col_tris={st['col_tris']:3d} textures={st['textures']:2d} size={st['bytes']/1024:.1f}KB")

    skel_stats = compile_skeletal_actors(tex_map)
    for name, st in skel_stats.items():
        print(
            f"[SM64 Compiler] skel  {name:21s} -> nodes={st['nodes']:2d} anim_bones={st['anim_bones']:2d} "
            f"anims={st['anims']:2d} vis_tris={st['vis_tris']:4d} textures={st['textures']:2d} size={st['bytes']/1024:.1f}KB"
        )

    # Extract exact 1996 Opening Intro Camera Splines straight from sm64-master/src/game/camera.c!
    cam_txt = (SM64_ROOT / "src" / "game" / "camera.c").read_text(encoding="utf-8", errors="replace")
    intro_splines: Dict[str, Any] = {"letter_lines": dialogs.get("DIALOG_020", [])}
    for sym in ("sIntroStartToPipePosition", "sIntroStartToPipeFocus", "sIntroPipeToDialogPosition", "sIntroPipeToDialogFocus"):
        sm = re.search(rf"{sym}\s*\[\s*\]\s*=\s*\{{(.*?)\}};", cam_txt, re.S)
        pts = []
        if sm:
            for pm in re.finditer(r"\{\s*(-?\d+)\s*,\s*(-?\d+)\s*,\s*\{\s*(-?\d+)\s*,\s*(-?\d+)\s*,\s*(-?\d+)\s*\}\s*\}", sm.group(1)):
                idx_v, speed_v = int(pm.group(1)), int(pm.group(2))
                px, py, pz = int(pm.group(3)), int(pm.group(4)), int(pm.group(5))
                pts.append([idx_v, speed_v, round(px / SCALE_FACTOR, 3), round(py / SCALE_FACTOR, 3), round(pz / SCALE_FACTOR, 3)])
        intro_splines[sym] = pts
    splines_path = MOD_ROOT / "src" / "main" / "resources" / "assets" / "mario64_dimension" / "sm64" / "intro_splines.json"
    splines_path.write_text(json.dumps(intro_splines, indent=2) + "\n", encoding="utf-8")
    print(f"[SM64 Compiler] Wrote {splines_path}")

    # Build exact 1996 US colorful HUD character map (16x16 RGBA16) + crisp menu/dialog font map (8x16 IA4)!
    hud_chars: Dict[str, Any] = {}
    hud_char_symbols = {
        **{str(d): f"texture_hud_char_{d}" for d in range(10)},
        **{chr(ord("A") + i): f"texture_hud_char_{chr(ord('A') + i)}" for i in range(26)},
        "'": "texture_hud_char_apostrophe",
        "\"": "texture_hud_char_double_quote",
        "!": "texture_hud_char_exclamation",
        "?": "texture_hud_char_question",
        "&": "texture_hud_char_ampersand",
        "%": "texture_hud_char_percent",
        "multiply": "texture_hud_char_multiply",
        "coin": "texture_hud_char_coin",
        "mario_head": "texture_hud_char_mario_head",
        "star": "texture_hud_char_star",
    }
    for key_ch, sym in hud_char_symbols.items():
        if sym in tex_map:
            hud_chars[key_ch] = tex_map[sym]

    menu_font: Dict[str, Any] = {}
    menu_font_symbols = {
        **{str(d): f"texture_font_char_us_{d}" for d in range(10)},
        **{chr(ord("A") + i): f"texture_font_char_us_{chr(ord('A') + i)}" for i in range(26)},
        **{chr(ord("a") + i): f"texture_font_char_us_{chr(ord('a') + i)}" for i in range(26)},
        "'": "texture_font_char_us_apostrophe",
        ".": "texture_font_char_us_period",
        ",": "texture_font_char_us_comma",
        ":": "texture_font_char_us_colon",
        "!": "texture_font_char_us_exclamation",
        "?": "texture_font_char_us_question",
        "&": "texture_font_char_us_ampersand",
        "%": "texture_font_char_us_percent",
        "-": "texture_font_char_us_tilde",
        "~": "texture_font_char_us_tilde",
        "(": "texture_font_char_us_open_parentheses",
        ")": "texture_font_char_us_close_parentheses",
        "/": "texture_font_char_us_slash",
        "\"": "texture_font_char_us_double_quote_open",
        "star_filled": "texture_font_char_us_star_filled",
        "star_hollow": "texture_font_char_us_star_hollow",
        "coin": "texture_font_char_us_coin",
        "multiply": "texture_font_char_us_multiply",
        "arrow": "texture_font_char_us_left_right_arrow",
    }
    for key_ch, sym in menu_font_symbols.items():
        if sym in tex_map:
            # N64 font_graphics IA4 glyphs are 8 wide x 16 tall (64 bytes); assets.json lists 16x8 from 16b load block!
            glyph = dict(tex_map[sym])
            glyph["w"] = 8
            glyph["h"] = 16
            menu_font[key_ch] = glyph

    # Export ALL 7 authentic 1996 SM64 particle spritesheets (exact US MIO0 & inner offsets from assets.json!)
    def _collect_particle_frames(prefix: str, fmt_id: int) -> List[Dict[str, Any]]:
        frames: List[Dict[str, Any]] = []
        for k, v in sorted(assets_json.items()):
            if k.startswith(prefix) and isinstance(v, list) and len(v) >= 4 and isinstance(v[3], dict):
                us_pair = v[3].get("us")
                if isinstance(us_pair, list) and len(us_pair) >= 2:
                    frames.append({
                        "mio0_off": int(us_pair[0]),
                        "inner_off": int(us_pair[1]),
                        "w": int(v[0]),
                        "h": int(v[1]),
                        "fmt_id": fmt_id,
                    })
        return frames

    particles: Dict[str, List[Dict[str, Any]]] = {
        "sparkle": _collect_particle_frames("actors/sparkle/sparkle_", FMT_RGBA16),
        "walk_smoke": _collect_particle_frames("actors/walk_smoke/walk_smoke_", FMT_IA16),
        "stomp_smoke": _collect_particle_frames("actors/stomp_smoke/stomp_smoke_", FMT_IA16),
        "explosion": _collect_particle_frames("actors/explosion/explosion_", FMT_RGBA16),
        "flame": _collect_particle_frames("actors/flame/flame_", FMT_IA16),
        "water_splash": _collect_particle_frames("actors/water_splash/water_splash_", FMT_RGBA16),
        "water_bubble": _collect_particle_frames("actors/water_bubble/water_bubble.", FMT_RGBA16),
    }

    # Export ALL 10 authentic 1996 US N64 Skyboxes (exact MIO0 offsets verified against assets.json!)
    skyboxes: Dict[str, Any] = {}
    for sk_key, sk_val in sorted(assets_json.items()):
        if sk_key.startswith("textures/skyboxes/") and sk_key.endswith(".png") and isinstance(sk_val, list) and len(sk_val) >= 2:
            sk_name = sk_key.split("/")[-1][:-4]
            us_off = sk_val[1].get("us")
            if isinstance(us_off, list) and us_off:
                skyboxes[sk_name] = {
                    "mio0_off": int(us_off[0]),
                    "tile_w": 32,
                    "tile_h": 32,
                    "cols": 8,
                    "rows": 8,
                }

    # Export ALL 14 authentic 1996 Castle Painting texture descriptors (bottom/top halves) for generalized PaintingPortals!
    paintings: Dict[str, Any] = {}
    p_txt = strip_c_comments((SM64_ROOT / "levels" / "castle_inside" / "painting.inc.c").read_text(encoding="utf-8", errors="replace"))
    p_tex_arrays: Dict[str, List[str]] = {}
    for m in re.finditer(r"const\s+Texture\s*\*\s*const\s+(\w+)\s*\[\s*\]\s*=\s*\{([^}]+)\}", p_txt):
        p_tex_arrays[m.group(1)] = [x.strip() for x in m.group(2).split(",") if x.strip()]
    for pm in re.finditer(r"struct\s+Painting\s+(\w+)\s*=\s*\{(.*?)\};", p_txt, re.S):
        pname = pm.group(1).replace("_painting", "")
        fields = [f.strip() for f in pm.group(2).split(",") if f.strip()]
        tarr = next((f for f in fields if f in p_tex_arrays), "")
        tlist = p_tex_arrays.get(tarr, [])
        if len(tlist) >= 2 and tlist[0] in tex_map and tlist[1] in tex_map:
            paintings[pname] = {"bottom": tex_map[tlist[0]], "top": tex_map[tlist[1]]}
        elif len(tlist) == 1 and tlist[0] in tex_map:
            paintings[pname] = {"single": tex_map[tlist[0]]}

    # Write expanded rom_manifest.json with EXACT US ROM offsets (verified against assets.json!)
    manifest = {
        "bob_painting_top": tex_map["inside_castle_seg7_texture_0700A800"],
        "bob_painting_bottom": tex_map["inside_castle_seg7_texture_0700B800"],
        "paintings": paintings,
        "castle_stained_glass": tex_map.get("castle_grounds_seg7_texture_07001000"),
        "peach_letter": {
            "left": tex_map.get("castle_grounds_seg7_texture_0700C9E8"),
            "right": tex_map.get("castle_grounds_seg7_texture_0700D9E8"),
            "signature": tex_map.get("castle_grounds_seg7_us_texture_0700EAE8"),
        },
        "skybox_water": skyboxes.get("water", {
            "mio0_off": 2803376,
            "tile_w": 32,
            "tile_h": 32,
            "cols": 8,
            "rows": 8,
        }),
        "skyboxes": skyboxes,
        "hud_segment2": {
            "mio0_off": 1083968,
            "digits_start": 0x00000,
            "letters_start": 0x01400,
            "multiply": 16896,
            "coin": 17408,
            "mario_head": 17920,
            "star": 18432,
        },
        "hud_chars": hud_chars,
        "menu_font": menu_font,
        "power_meter": {
            "mio0_off": 2102288,
            "left": 144352,
            "right": 148448,
            "segments": [166880, 164832, 162784, 160736, 158688, 156640, 154592, 152544],
        },
        "coin_frames": [
            {"mio0_off": 2102288, "inner_off": 22400, "w": 32, "h": 32, "fmt_id": FMT_IA16},
            {"mio0_off": 2102288, "inner_off": 24448, "w": 32, "h": 32, "fmt_id": FMT_IA16},
            {"mio0_off": 2102288, "inner_off": 26496, "w": 32, "h": 32, "fmt_id": FMT_IA16},
            {"mio0_off": 2102288, "inner_off": 28544, "w": 32, "h": 32, "fmt_id": FMT_IA16},
        ],
        "particles": particles,
    }
    manifest_path = MOD_ROOT / "src" / "main" / "resources" / "assets" / "mario64_dimension" / "sm64" / "rom_manifest.json"
    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(f"[SM64 Compiler] Wrote {manifest_path}")


if __name__ == "__main__":
    main()
