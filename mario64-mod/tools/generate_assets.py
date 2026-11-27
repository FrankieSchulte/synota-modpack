#!/usr/bin/env python3
"""
Procedural high-craft pixel-art texture & retro N64 Vorbis (.ogg) audio generator
for mario64_dimension. Produces zero-dependency, self-contained mod assets.
"""

from __future__ import annotations

import json
import math
import os
import random
import struct
import subprocess
import tempfile
import wave
from pathlib import Path
from typing import List, Tuple

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "mario64_dimension"
TEX_BLOCK = ASSETS / "textures" / "block"
TEX_ITEM = ASSETS / "textures" / "item"
TEX_ENTITY = ASSETS / "textures" / "entity"
TEX_ARMOR = ASSETS / "textures" / "models" / "armor"
SOUNDS_DIR = ASSETS / "sounds"


def ensure_dirs() -> None:
    for d in (TEX_BLOCK, TEX_ITEM, TEX_ENTITY, TEX_ARMOR, SOUNDS_DIR):
        d.mkdir(parents=True, exist_ok=True)


def clamp(v: float, lo: int = 0, hi: int = 255) -> int:
    return max(lo, min(hi, int(round(v))))


def save_png(img: Image.Image, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, format="PNG")


# ============================================================================
# 1. BLOCK TEXTURES
# ============================================================================
def gen_pipe_textures() -> None:
    # Green Warp Pipe Side (cylindrical specular N64 shading!)
    for name, base_rgb, collar_rgb in (
        ("green_warp_pipe", (28, 178, 48), (44, 212, 68)),
        ("return_warp_pipe", (26, 152, 168), (242, 198, 46)),
    ):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
        px = img.load()
        for y in range(16):
            is_lip = y < 5
            for x in range(16):
                # Cylindrical light profile with glossy bright left-center stripe
                nx = (x - 5.5) / 8.0
                shade = 1.0 - 0.58 * (nx * nx)
                if x in (4, 5):
                    shade += 0.38
                elif x == 6:
                    shade += 0.16
                elif x in (13, 14, 15):
                    shade *= 0.62
                if y == 4:
                    shade *= 0.55  # Deep shadow under pipe rim
                elif y == 0:
                    shade += 0.15
                c = collar_rgb if is_lip else base_rgb
                px[x, y] = (clamp(c[0] * shade), clamp(c[1] * shade), clamp(c[2] * shade), 255)
        save_png(img, TEX_BLOCK / f"{name}_side.png")

        # Pipe top with glossy rim and deep black/swirling hole!
        top = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
        tpx = top.load()
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 7.5, y - 7.5)
                if d < 4.8:
                    if name == "return_warp_pipe":
                        # Shimmering Overworld return glow inside hole
                        glow = max(0.0, 1.0 - d / 5.0)
                        tpx[x, y] = (clamp(40 + 140 * glow), clamp(120 + 115 * glow), clamp(190 + 65 * glow), 255)
                    else:
                        tpx[x, y] = (10, 18, 12, 255)
                elif d < 5.6:
                    tpx[x, y] = (clamp(collar_rgb[0] * 0.45), clamp(collar_rgb[1] * 0.45), clamp(collar_rgb[2] * 0.45), 255)
                else:
                    hi = 1.25 if (x + y) < 13 else 0.82
                    tpx[x, y] = (clamp(collar_rgb[0] * hi), clamp(collar_rgb[1] * hi), clamp(collar_rgb[2] * hi), 255)
        save_png(top, TEX_BLOCK / f"{name}_top.png")


def gen_peach_stained_glass() -> None:
    """32x32 ornate Princess Peach Stained-Glass Window mosaic!"""
    img = Image.new("RGBA", (32, 32), (105, 195, 255, 255))
    d = ImageDraw.Draw(img)
    # Radiant golden sunburst sky backdrop
    for y in range(32):
        for x in range(32):
            ang = math.atan2(y - 16, x - 16)
            ray = int((ang + math.pi) / (math.pi / 6)) % 2
            if ray == 0:
                img.putpixel((x, y), (118, 206, 255, 255))
            else:
                img.putpixel((x, y), (165, 224, 255, 255))
    # Outer leaded border & gold filigree
    d.rectangle([0, 0, 31, 31], outline=(52, 42, 34, 255), width=2)
    d.rectangle([2, 2, 29, 29], outline=(245, 208, 72, 255), width=1)
    # Golden halo behind Peach
    d.ellipse([9, 3, 22, 16], fill=(255, 232, 118, 255), outline=(80, 60, 35, 255))
    # Peach's Golden Hair
    d.polygon([(11, 10), (20, 10), (22, 20), (10, 20)], fill=(252, 212, 62, 255), outline=(90, 64, 24, 255))
    # Peach's Pink Royal Gown
    d.polygon([(13, 16), (18, 16), (24, 29), (7, 29)], fill=(248, 128, 186, 255), outline=(120, 42, 80, 255))
    d.polygon([(11, 21), (20, 21), (22, 29), (9, 29)], fill=(255, 164, 210, 255))
    # Face
    d.ellipse([12, 8, 19, 15], fill=(255, 222, 196, 255), outline=(110, 74, 58, 255))
    # Eyes
    img.putpixel((14, 11), (36, 112, 214, 255))
    img.putpixel((17, 11), (36, 112, 214, 255))
    # Royal Gold Crown + Ruby Jewel
    d.polygon([(12, 8), (13, 4), (15, 7), (16, 3), (17, 7), (19, 4), (19, 8)], fill=(255, 216, 48, 255), outline=(112, 80, 18, 255))
    img.putpixel((16, 6), (226, 36, 66, 255))
    # Sapphire brooch on dress
    d.rectangle([15, 17, 16, 18], fill=(42, 138, 248, 255))
    # Subtle stained-glass lead grid lines
    for gx in (0, 31):
        d.line([(gx, 0), (gx, 31)], fill=(45, 38, 32, 255))
    save_png(img, TEX_BLOCK / "peach_stained_glass.png")


def gen_castle_tiles_and_blocks() -> None:
    # Checkered Castle Tile (16x16 classic Peach's Castle cream + warm marble olive/gold checks)
    chk = Image.new("RGBA", (16, 16), (240, 232, 215, 255))
    cpx = chk.load()
    for y in range(16):
        for x in range(16):
            dark = ((x // 8) + (y // 8)) % 2 == 1
            bevel = (x % 8 in (0, 7)) or (y % 8 in (0, 7))
            if dark:
                base = (158, 138, 108) if not bevel else (132, 114, 88)
            else:
                base = (242, 236, 224) if not bevel else (218, 210, 194)
            vein = ((x * 5 + y * 3) % 13 == 0)
            if vein:
                base = (clamp(base[0] - 10), clamp(base[1] - 10), clamp(base[2] - 8))
            cpx[x, y] = (*base, 255)
    save_png(chk, TEX_BLOCK / "checkered_castle_tile.png")

    # Sun Carpet (32x32 crimson carpet + glowing golden SM64 sun emblem & rays!)
    sun = Image.new("RGBA", (32, 32), (176, 28, 36, 255))
    spx = sun.load()
    for y in range(32):
        for x in range(32):
            dx, dy = x - 15.5, y - 15.5
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            ray_wave = math.sin(ang * 8.0)
            if r < 6.4:
                glow = 1.0 - r / 9.0
                spx[x, y] = (clamp(250), clamp(195 + 50 * glow), clamp(35 + 55 * glow), 255)
            elif r < 11.2 + ray_wave * 3.4:
                spx[x, y] = (242, 184, 34, 255)
            elif r < 14.5:
                spx[x, y] = (188, 32, 40, 255)
            else:
                # Woven crimson/gold trim edge
                is_trim = (x in (0, 1, 30, 31)) or (y in (0, 1, 30, 31))
                spx[x, y] = (232, 178, 42, 255) if is_trim else (158, 24, 32, 255)
    save_png(sun, TEX_BLOCK / "sun_carpet.png")

    # Star Door (32x32 rich varnished oak castle door with golden 5-point Star emblem!)
    door = Image.new("RGBA", (32, 32), (124, 72, 34, 255))
    dd = ImageDraw.Draw(door)
    for x in range(32):
        shade = 0.92 + 0.12 * math.sin(x * 0.9)
        c = (clamp(126 * shade), clamp(74 * shade), clamp(36 * shade), 255)
        dd.line([(x, 0), (x, 31)], fill=c)
    dd.rectangle([0, 0, 31, 31], outline=(74, 42, 18, 255), width=2)
    dd.rectangle([3, 3, 28, 28], outline=(235, 190, 48, 255), width=1)
    # Draw crisp 5-point Star in center
    pts = []
    for i in range(10):
        ang = -math.pi / 2 + i * math.pi / 5
        rad = 9.5 if i % 2 == 0 else 4.2
        pts.append((16 + math.cos(ang) * rad, 16 + math.sin(ang) * rad))
    dd.polygon(pts, fill=(255, 214, 44, 255), outline=(140, 96, 12, 255))
    # Eyes on star door emblem
    dd.line([(14, 14), (14, 17)], fill=(25, 20, 12, 255))
    dd.line([(18, 14), (18, 17)], fill=(25, 20, 12, 255))
    save_png(door, TEX_BLOCK / "star_door.png")

    # Exclamation Blocks: Yellow, Red, and Empty cooldown wireframe
    for name, fill_rgb, border_rgb in (
        ("exclamation_block_yellow", (246, 198, 26), (176, 122, 12)),
        ("exclamation_block_red", (222, 42, 42), (138, 18, 22)),
    ):
        ex = Image.new("RGBA", (16, 16), (*fill_rgb, 255))
        ed = ImageDraw.Draw(ex)
        ed.rectangle([0, 0, 15, 15], outline=(*border_rgb, 255), width=1)
        ed.line([(1, 1), (14, 1)], fill=(255, 245, 180, 255))
        ed.line([(1, 1), (1, 14)], fill=(255, 245, 180, 255))
        ed.line([(14, 2), (14, 14)], fill=(*border_rgb, 255))
        ed.line([(2, 14), (14, 14)], fill=(*border_rgb, 255))
        # Bold white '!' with dark shadow
        ed.rectangle([7, 3, 9, 10], fill=(40, 24, 12, 255))
        ed.rectangle([7, 12, 9, 13], fill=(40, 24, 12, 255))
        ed.rectangle([6, 2, 8, 9], fill=(255, 255, 255, 255))
        ed.rectangle([6, 11, 8, 12], fill=(255, 255, 255, 255))
        save_png(ex, TEX_BLOCK / f"{name}.png")

    # Empty wireframe ! block
    emp = Image.new("RGBA", (16, 16), (255, 240, 160, 55))
    ed = ImageDraw.Draw(emp)
    ed.rectangle([0, 0, 15, 15], outline=(235, 210, 110, 210), width=1)
    ed.rectangle([6, 3, 8, 9], fill=(255, 255, 255, 120))
    ed.rectangle([6, 11, 8, 12], fill=(255, 255, 255, 120))
    save_png(emp, TEX_BLOCK / "exclamation_block_empty.png")

    # Course Warp Pad (16x16 circular gold-inlaid stone warp pad)
    pad = Image.new("RGBA", (16, 16), (146, 146, 152, 255))
    ppx = pad.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 3.5:
                ppx[x, y] = (248, 210, 62, 255)
            elif d < 5.0:
                ppx[x, y] = (232, 232, 240, 255)
            elif d < 6.4:
                ppx[x, y] = (214, 168, 36, 255)
            else:
                ppx[x, y] = (128, 128, 136, 255) if (x + y) % 2 == 0 else (144, 144, 152, 255)
    save_png(pad, TEX_BLOCK / "course_warp_pad.png")

    # Painting frame block texture (fallback / particle texture)
    frm = Image.new("RGBA", (16, 16), (212, 168, 42, 255))
    fd = ImageDraw.Draw(frm)
    fd.rectangle([0, 0, 15, 15], outline=(128, 86, 18, 255), width=2)
    fd.rectangle([3, 3, 12, 12], fill=(74, 168, 242, 255))
    save_png(frm, TEX_BLOCK / "painting_frame.png")


def gen_paintings() -> None:
    """
    Generate rich 128x128 N64 paintings rendered by our custom undulating liquid BlockEntityRenderer:
      - painting_bobomb_canvas.png (Bob-omb Battlefield!)
      - painting_castle_canvas.png (Peach's Castle!)
    """
    # 1. Bob-omb Battlefield Painting (128x128)
    bob = Image.new("RGBA", (128, 128), (76, 178, 252, 255))
    d = ImageDraw.Draw(bob)
    # Bright vertical sky gradient
    for y in range(128):
        t = y / 128.0
        r = clamp(68 + 90 * t)
        g = clamp(165 + 65 * t)
        b = clamp(255)
        d.line([(0, y), (127, y)], fill=(r, g, b, 255))
    # Fluffy N64 clouds
    for cx, cy, cr in ((26, 24, 12), (38, 22, 14), (50, 26, 10), (96, 22, 11), (108, 25, 13)):
        d.ellipse([cx - cr, cy - cr // 2, cx + cr, cy + cr // 2], fill=(252, 254, 255, 255))
    # Distant green Bob-omb Mountain with spiraling beige path
    d.polygon([(14, 108), (58, 34), (74, 34), (118, 108)], fill=(64, 166, 52, 255))
    d.polygon([(38, 72), (58, 34), (74, 34), (94, 72)], fill=(76, 188, 60, 255))
    # Summit flat stone crown
    d.rectangle([52, 32, 80, 38], fill=(168, 164, 158, 255))
    # Spiral path ribbon
    d.line([(28, 96), (92, 84), (42, 64), (82, 50), (62, 37)], fill=(224, 200, 146, 255), width=5)
    # Lush grassy foreground meadow
    d.rectangle([0, 92, 127, 127], fill=(58, 174, 46, 255))
    d.rectangle([0, 92, 127, 98], fill=(82, 206, 62, 255))
    # Hero Iconic Black Bob-omb foreground center-right + playful pink Bob-omb Buddy left!
    # Big Black Bob-omb (center 72, 78)
    d.ellipse([48, 52, 98, 102], fill=(24, 28, 44, 255), outline=(10, 12, 20, 255), width=2)
    d.ellipse([54, 58, 72, 74], fill=(56, 64, 92, 255))  # Specular shine
    # Eyes
    d.ellipse([58, 66, 68, 82], fill=(255, 255, 255, 255))
    d.ellipse([74, 66, 84, 82], fill=(255, 255, 255, 255))
    # Yellow shoes
    d.ellipse([50, 96, 70, 110], fill=(246, 184, 24, 255), outline=(120, 76, 10, 255))
    d.ellipse([76, 96, 96, 110], fill=(246, 184, 24, 255), outline=(120, 76, 10, 255))
    # Golden wind-up key on side
    d.ellipse([96, 68, 110, 86], outline=(246, 204, 42, 255), width=4)
    # Lit sparking fuse!
    d.line([(72, 52), (76, 40), (84, 36)], fill=(230, 224, 210, 255), width=3)
    d.ellipse([80, 31, 90, 41], fill=(255, 212, 46, 255))
    d.ellipse([83, 34, 87, 38], fill=(255, 76, 28, 255))
    # Cute Pink Bob-omb Buddy on the left (32, 90)
    d.ellipse([18, 76, 46, 104], fill=(242, 96, 152, 255), outline=(146, 36, 82, 255), width=2)
    d.ellipse([24, 83, 30, 92], fill=(255, 255, 255, 255))
    d.ellipse([34, 83, 40, 92], fill=(255, 255, 255, 255))
    d.ellipse([19, 100, 31, 109], fill=(246, 188, 28, 255))
    d.ellipse([33, 100, 45, 109], fill=(246, 188, 28, 255))
    # Subtle inner golden picture border
    d.rectangle([0, 0, 127, 127], outline=(218, 174, 44, 255), width=4)
    save_png(bob, TEX_BLOCK / "painting_bobomb_canvas.png")

    # 2. Peach's Castle Painting (128x128) for Overworld prank portal!
    cas = Image.new("RGBA", (128, 128), (92, 192, 255, 255))
    cd = ImageDraw.Draw(cas)
    for y in range(128):
        t = y / 128.0
        cd.line([(0, y), (127, y)], fill=(clamp(84 + 80 * t), clamp(178 + 60 * t), 255, 255))
    # Fluffy clouds
    for cx, cy, cr in ((24, 22, 12), (100, 26, 14), (88, 22, 10)):
        cd.ellipse([cx - cr, cy - cr // 2, cx + cr, cy + cr // 2], fill=(252, 254, 255, 255))
    # Rolling green hills
    cd.ellipse([-20, 76, 80, 140], fill=(64, 176, 52, 255))
    cd.ellipse([54, 78, 152, 140], fill=(56, 164, 46, 255))
    # Castle main white body
    cd.rectangle([34, 56, 94, 98], fill=(242, 236, 226, 255), outline=(170, 162, 150, 255))
    # Side turrets + Red conical spires!
    for tx in (32, 86):
        cd.rectangle([tx, 48, tx + 10, 98], fill=(236, 228, 218, 255), outline=(165, 156, 144, 255))
        cd.polygon([(tx - 2, 48), (tx + 5, 26), (tx + 12, 48)], fill=(204, 38, 42, 255), outline=(130, 20, 24, 255))
    # Grand central spire
    cd.rectangle([54, 38, 74, 62], fill=(246, 240, 232, 255), outline=(170, 162, 150, 255))
    cd.polygon([(50, 38), (64, 10), (78, 38)], fill=(214, 42, 46, 255), outline=(136, 22, 26, 255))
    # Peach Stained-Glass Window emblem in center!
    cd.ellipse([56, 58, 72, 74], fill=(255, 176, 214, 255), outline=(238, 194, 42, 255), width=2)
    # Grand Castle Arch Doorway
    cd.rectangle([57, 80, 71, 98], fill=(122, 68, 30, 255), outline=(232, 186, 42, 255))
    # Sparkling blue moat + wooden bridge
    cd.rectangle([0, 98, 127, 118], fill=(42, 134, 242, 255))
    cd.polygon([(52, 98), (76, 98), (84, 126), (44, 126)], fill=(176, 122, 68, 255), outline=(112, 72, 34, 255))
    cd.rectangle([0, 116, 127, 127], fill=(66, 184, 54, 255))
    cd.polygon([(50, 116), (78, 116), (86, 127), (42, 127)], fill=(184, 132, 76, 255))
    cd.rectangle([0, 0, 127, 127], outline=(218, 174, 44, 255), width=4)
    save_png(cas, TEX_BLOCK / "painting_castle_canvas.png")

    # Miniature 16x16 item icons for the two paintings
    save_png(bob.resize((16, 16), Image.Resampling.NEAREST), TEX_ITEM / "painting_bobomb_portal.png")
    save_png(cas.resize((16, 16), Image.Resampling.NEAREST), TEX_ITEM / "castle_painting_portal.png")


# ============================================================================
# 2. ITEM & ARMOR TEXTURES
# ============================================================================
def gen_items_and_armor() -> None:
    # Power Star Trophy (16x16 gleaming golden 5-point SM64 star with cute eyes!)
    star = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    sd = ImageDraw.Draw(star)
    pts = []
    for i in range(10):
        ang = -math.pi / 2 + i * math.pi / 5
        rad = 7.4 if i % 2 == 0 else 3.2
        pts.append((7.5 + math.cos(ang) * rad, 8.0 + math.sin(ang) * rad))
    sd.polygon(pts, fill=(255, 214, 34, 255), outline=(176, 118, 10, 255))
    sd.ellipse([5, 6, 10, 11], fill=(255, 238, 110, 255))
    # Classic SM64 vertical oval eyes
    sd.line([(6, 7), (6, 9)], fill=(18, 14, 10, 255))
    sd.line([(9, 7), (9, 9)], fill=(18, 14, 10, 255))
    # Sparkle glints
    star.putpixel((2, 2), (255, 255, 210, 255))
    star.putpixel((13, 3), (255, 255, 210, 255))
    save_png(star, TEX_ITEM / "power_star_trophy.png")

    # Red Plumber's Cap item (16x16)
    cap = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    cd = ImageDraw.Draw(cap)
    # Red dome
    cd.ellipse([2, 3, 13, 12], fill=(224, 28, 28, 255), outline=(136, 12, 12, 255))
    # Bright visor bill
    cd.rectangle([2, 10, 14, 12], fill=(188, 18, 18, 255), outline=(112, 10, 10, 255))
    cd.line([(4, 4), (10, 4)], fill=(255, 102, 102, 255))
    # White circular crest + red 'M'
    cd.ellipse([5, 4, 10, 9], fill=(255, 255, 255, 255))
    for px, py in ((6, 8), (6, 7), (6, 6), (7, 7), (8, 6), (9, 6), (9, 7), (9, 8)):
        cap.putpixel((px, py), (218, 24, 24, 255))
    save_png(cap, TEX_ITEM / "plumbers_cap.png")

    # Armor Layer 1 texture (64x32 standard Minecraft helmet UV layout!)
    # Helmet faces in 64x32:
    #   Top: (8..15, 0..7)
    #   Front: (8..15, 8..15)
    #   Right: (0..7, 8..15), Left: (16..23, 8..15), Back: (24..31, 8..15)
    #   Hat Overlay (32..63, 0..15) -> visor front at (40..47, 8..15)!
    arm = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    ad = ImageDraw.Draw(arm)
    # Main cap crown (top + sides down to brow line y=12 so player eyes show cleanly!)
    ad.rectangle([8, 0, 15, 7], fill=(228, 30, 30, 255))
    ad.rectangle([0, 8, 31, 11], fill=(216, 26, 26, 255))
    ad.rectangle([0, 11, 31, 12], fill=(168, 16, 16, 255))
    # White crest + red 'M' on Front face (x=8..15, y=8..11)
    ad.rectangle([10, 8, 13, 11], fill=(255, 255, 255, 255))
    for mx, my in ((10, 9), (10, 10), (11, 9), (12, 9), (13, 9), (13, 10)):
        arm.putpixel((mx, my), (220, 22, 22, 255))
    # Cap brim on outer helmet layer (front x=40..47, y=11..12)
    ad.rectangle([40, 11, 47, 12], fill=(196, 20, 20, 255))
    ad.rectangle([40, 8, 47, 10], fill=(238, 42, 42, 180))
    save_png(arm, TEX_ARMOR / "plumbers_cap_layer_1.png")


# ============================================================================
# 3. ENTITY UV TEXTURES
# ============================================================================
def gen_entity_textures() -> None:
    # 1. Power Star (64x32) & Collected Ghost Blue Star (64x32)
    for fname, base, hi, rim, eye in (
        ("power_star.png", (255, 212, 34, 255), (255, 244, 132, 255), (218, 152, 12, 255), (16, 12, 10, 255)),
        ("power_star_collected.png", (96, 188, 255, 175), (186, 232, 255, 200), (54, 128, 220, 175), (18, 42, 86, 200)),
    ):
        st = Image.new("RGBA", (64, 32), base)
        d = ImageDraw.Draw(st)
        # Subtle warm radial highlight across body UV region
        for y in range(32):
            for x in range(64):
                if (x + y) % 7 == 0:
                    st.putpixel((x, y), hi)
                elif y > 24:
                    st.putpixel((x, y), rim)
        # Front face of star core cube (UV box at texOffs(0, 0), size 8x8x4 -> front face x=4..11, y=4..11)
        d.rectangle([4, 4, 11, 11], fill=base)
        d.rectangle([5, 5, 10, 10], fill=hi)
        # Iconic vertical oval SM64 eyes on front face (and mirrored on back face x=16..23, y=4..11!)
        for bx in (4, 16):
            d.rectangle([bx + 2, 6, bx + 2, 9], fill=eye)
            d.rectangle([bx + 5, 6, bx + 5, 9], fill=eye)
            st.putpixel((bx + 2, 6), (255, 255, 255, 255))
            st.putpixel((bx + 5, 6), (255, 255, 255, 255))
        save_png(st, TEX_ENTITY / fname)

    # 2. Yellow Coin & Red Coin (32x32)
    for fname, outer, inner, slot in (
        ("yellow_coin.png", (236, 178, 18), (255, 224, 64), (174, 116, 8)),
        ("red_coin.png", (196, 24, 32), (246, 62, 66), (122, 10, 16)),
    ):
        coin = Image.new("RGBA", (32, 32), (*outer, 255))
        cd = ImageDraw.Draw(coin)
        # Coin disc cube texOffs(0,0), size 8x8x2 -> front x=2..9, y=2..9; back x=12..19, y=2..9
        for bx in (2, 12):
            cd.rectangle([bx, 2, bx + 7, 9], fill=(*outer, 255))
            cd.rectangle([bx + 1, 3, bx + 6, 8], fill=(*inner, 255))
            cd.rectangle([bx + 3, 4, bx + 4, 7], fill=(*slot, 255))
        save_png(coin, TEX_ENTITY / fname)

    # 3. Goomba (64x32):
    #   Head cap texOffs(0, 0), size 10x8x10 -> front face x=10..19, y=10..17
    #   Stem body texOffs(0, 18), size 6x5x6 -> tan beige
    #   Feet texOffs(40, 0), size 4x3x5 -> dark espresso brown
    gm = Image.new("RGBA", (64, 32), (148, 86, 42, 255))
    gd = ImageDraw.Draw(gm)
    # Brown mushroom cap shading
    gd.rectangle([0, 0, 39, 17], fill=(152, 86, 42, 255))
    gd.rectangle([10, 0, 19, 9], fill=(172, 102, 52, 255))
    # Front face of Goomba head (x=10..19, y=10..17)
    gd.rectangle([10, 10, 19, 17], fill=(158, 92, 46, 255))
    # Angry furrowed black eyebrows
    gd.line([(11, 11), (14, 13)], fill=(24, 14, 8, 255))
    gd.line([(18, 11), (15, 13)], fill=(24, 14, 8, 255))
    # Big white eyes + black pupils
    gd.rectangle([11, 13, 13, 15], fill=(255, 255, 255, 255))
    gd.rectangle([16, 13, 18, 15], fill=(255, 255, 255, 255))
    gm.putpixel((13, 14), (16, 12, 10, 255))
    gm.putpixel((16, 14), (16, 12, 10, 255))
    # Frown + cute little fangs
    gd.line([(12, 16), (17, 16)], fill=(40, 20, 12, 255))
    gm.putpixel((12, 15), (255, 255, 255, 255))
    gm.putpixel((17, 15), (255, 255, 255, 255))
    # Tan stem body region (y=18..31, x=0..28)
    gd.rectangle([0, 18, 29, 31], fill=(238, 208, 166, 255))
    # Dark brown waddling feet (x=40..63, y=0..15)
    gd.rectangle([40, 0, 63, 15], fill=(58, 34, 20, 255))
    save_png(gm, TEX_ENTITY / "goomba.png")

    # 4. Bob-omb (64x32) & Flash variant
    #   Body cube texOffs(0, 0), size 10x10x10 -> front x=10..19, y=10..19
    #   Feet texOffs(40, 0), size 4x3x5 -> bright yellow-orange
    #   Wind-up key texOffs(40, 12), size 2x6x6 -> gleaming gold
    #   Fuse texOffs(0, 22), size 2x4x2 -> white/spark
    for fname, body_c, shine_c in (
        ("bob_omb.png", (22, 26, 42, 255), (56, 66, 98, 255)),
        ("bob_omb_flash.png", (245, 76, 48, 255), (255, 232, 186, 255)),
    ):
        bm = Image.new("RGBA", (64, 32), body_c)
        bd = ImageDraw.Draw(bm)
        bd.rectangle([10, 0, 19, 9], fill=shine_c)
        # Cute tall white Bob-omb eyes on front face (x=10..19, y=10..19)
        bd.rectangle([12, 12, 13, 16], fill=(255, 255, 255, 255))
        bd.rectangle([16, 12, 17, 16], fill=(255, 255, 255, 255))
        # Yellow shoes
        bd.rectangle([40, 0, 63, 11], fill=(246, 188, 24, 255))
        # Golden wind-up key
        bd.rectangle([40, 12, 63, 31], fill=(252, 212, 46, 255))
        # Fuse
        bd.rectangle([0, 22, 15, 31], fill=(238, 234, 220, 255))
        bd.rectangle([0, 22, 15, 24], fill=(255, 128, 36, 255))
        save_png(bm, TEX_ENTITY / fname)

    # 5. Chain Chomp (64x32):
    #   Upper/Lower jaw spheres texOffs(0, 0), size 14x8x14 -> glossy black metal with fierce eyes & jagged white fangs!
    #   Mouth interior texOffs(0, 22) -> bright crimson
    cc = Image.new("RGBA", (64, 32), (18, 20, 28, 255))
    cd = ImageDraw.Draw(cc)
    # Glossy metallic top highlight
    cd.rectangle([14, 0, 27, 13], fill=(48, 52, 68, 255))
    # Front face of upper jaw (x=14..27, y=14..21)
    cd.rectangle([14, 14, 27, 21], fill=(24, 26, 36, 255))
    # Giant glaring white eyes + tiny black pupils
    cd.rectangle([16, 15, 19, 18], fill=(255, 255, 255, 255))
    cd.rectangle([22, 15, 25, 18], fill=(255, 255, 255, 255))
    cd.rectangle([18, 16, 18, 17], fill=(12, 12, 16, 255))
    cd.rectangle([23, 16, 23, 17], fill=(12, 12, 16, 255))
    # Jagged white fangs along bottom edge of upper jaw (y=20..21)
    for fx in range(14, 28, 2):
        cd.rectangle([fx, 20, fx, 21], fill=(252, 252, 255, 255))
    # Crimson inner mouth & tooth region (y=22..31)
    cd.rectangle([0, 22, 63, 31], fill=(184, 24, 38, 255))
    for fx in range(14, 28, 2):
        cd.rectangle([fx, 22, fx, 24], fill=(255, 255, 255, 255))
    save_png(cc, TEX_ENTITY / "chain_chomp.png")

    # 6. King Bob-omb (64x64):
    #   Body texOffs(0, 0), size 16x16x16 -> royal deep navy + front face x=16..31, y=16..31
    #   Mustache texOffs(0, 34), size 16x5x3 -> snowy bushy white
    #   Crown texOffs(34, 34), size 10x6x10 -> royal gleaming gold + red/blue gems
    #   Arms/Gloves texOffs(0, 46) -> crisp white gloves
    #   Boots texOffs(24, 46) -> bright royal yellow-gold
    kb = Image.new("RGBA", (64, 64), (16, 20, 40, 255))
    kd = ImageDraw.Draw(kb)
    kd.rectangle([16, 0, 31, 15], fill=(42, 52, 88, 255))
    # Front face eyes (bright glowing white/yellow ovals!)
    kd.rectangle([19, 19, 22, 24], fill=(255, 250, 214, 255))
    kd.rectangle([25, 19, 28, 24], fill=(255, 250, 214, 255))
    kd.rectangle([20, 21, 21, 22], fill=(255, 186, 24, 255))
    kd.rectangle([26, 21, 27, 22], fill=(255, 186, 24, 255))
    # Bushy white mustache region
    kd.rectangle([0, 32, 33, 45], fill=(248, 250, 255, 255))
    # Royal golden crown + rubies/sapphires
    kd.rectangle([34, 32, 63, 49], fill=(252, 206, 34, 255))
    for gx in (38, 46, 54):
        kd.rectangle([gx, 42, gx + 1, 44], fill=(224, 28, 42, 255))
    # White royal gloves
    kd.rectangle([0, 46, 23, 63], fill=(246, 248, 252, 255))
    # Yellow boots & giant gold wind-up key
    kd.rectangle([24, 46, 63, 63], fill=(248, 192, 24, 255))
    save_png(kb, TEX_ENTITY / "king_bob_omb.png")

    # 7. Launch Cannon (64x32): dark metallic iron barrel + gold muzzle collar
    cn = Image.new("RGBA", (64, 32), (38, 42, 48, 255))
    cnd = ImageDraw.Draw(cn)
    cnd.rectangle([0, 0, 63, 6], fill=(64, 70, 80, 255))
    cnd.rectangle([0, 24, 63, 31], fill=(224, 178, 38, 255))  # Gold muzzle ring
    save_png(cn, TEX_ENTITY / "launch_cannon.png")


# ============================================================================
# 4. SYNTHESIZED RETRO N64 AUDIO (.ogg via ffmpeg libvorbis)
# ============================================================================
SAMPLE_RATE = 44100


def write_ogg(name: str, samples: List[float]) -> None:
    """Convert normalized float PCM samples [-1, 1] -> Vorbis .ogg via ffmpeg."""
    out_ogg = SOUNDS_DIR / f"{name}.ogg"
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tf:
        wav_path = tf.name
    try:
        with wave.open(wav_path, "wb") as wf:
            wf.setnchannels(1)
            wf.setsampwidth(2)
            wf.setframerate(SAMPLE_RATE)
            pcm = bytearray()
            for s in samples:
                v = max(-32767, min(32767, int(s * 32767.0)))
                pcm.extend(struct.pack("<h", v))
            wf.writeframes(pcm)
        subprocess.run(
            ["ffmpeg", "-y", "-loglevel", "error", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "4", str(out_ogg)],
            check=True,
        )
    finally:
        if os.path.exists(wav_path):
            os.remove(wav_path)


def synth_note(freq: float, dur: float, wave_type: str = "triangle", amp: float = 0.5, decay: float = 4.0) -> List[float]:
    n = int(SAMPLE_RATE * dur)
    out = []
    for i in range(n):
        t = i / SAMPLE_RATE
        env = math.exp(-decay * t) * min(1.0, t / 0.008)
        phase = 2.0 * math.pi * freq * t
        if wave_type == "square":
            v = 1.0 if math.sin(phase) >= 0 else -1.0
        elif wave_type == "triangle":
            v = (2.0 / math.pi) * math.asin(math.sin(phase))
        elif wave_type == "bell":
            v = 0.7 * math.sin(phase) + 0.22 * math.sin(phase * 2.0) + 0.08 * math.sin(phase * 3.0)
        else:
            v = math.sin(phase)
        out.append(v * env * amp)
    return out


def mix_into(buf: List[float], start_sec: float, chunk: List[float]) -> None:
    idx = int(start_sec * SAMPLE_RATE)
    end = idx + len(chunk)
    if end > len(buf):
        buf.extend([0.0] * (end - len(buf)))
    for i, s in enumerate(chunk):
        buf[idx + i] = max(-0.98, min(0.98, buf[idx + i] + s))


def gen_all_sounds() -> None:
    rng = random.Random(64)

    # 1. pipe_warp: iconic 3-step descending retro warp pipe chug
    pipe: List[float] = []
    for pulse in range(3):
        t0 = pulse * 0.17
        dur = 0.14
        n = int(SAMPLE_RATE * dur)
        seg = []
        for i in range(n):
            t = i / SAMPLE_RATE
            f = 420.0 - 220.0 * (t / dur) - pulse * 24.0
            env = math.sin(math.pi * (t / dur))
            v = 0.55 * (1.0 if math.sin(2 * math.pi * f * t) >= 0 else -1.0)
            seg.append(v * env * 0.45)
        mix_into(pipe, t0, seg)
    write_ogg("pipe_warp", pipe)

    # 2. painting_splash: liquid water splash + dreamy ascending N64 bell arpeggio!
    splash: List[float] = [0.0] * int(SAMPLE_RATE * 1.15)
    # Filtered watery splash burst (0.0 -> 0.45s)
    lp = 0.0
    for i in range(int(SAMPLE_RATE * 0.55)):
        t = i / SAMPLE_RATE
        env = math.exp(-5.8 * t) * min(1.0, t / 0.015)
        noise = rng.uniform(-1.0, 1.0)
        lp = lp * 0.78 + noise * 0.22
        # Add resonant bubbly water pitch glides
        bubble = math.sin(2 * math.pi * (280.0 + 480.0 * t + 90.0 * math.sin(42 * t)) * t) * 0.45
        splash[i] = (lp * 0.85 + bubble * 0.5) * env * 0.58
    # Dreamy sparkling portal shimmer arpeggio (C5 E5 G5 B5 D6 G6)
    for k, freq in enumerate((523.25, 659.25, 783.99, 987.77, 1174.66, 1567.98)):
        mix_into(splash, 0.06 + k * 0.075, synth_note(freq, 0.42, "bell", amp=0.28, decay=5.2))
    write_ogg("painting_splash", splash)

    # 3. jump_1, jump_2, jump_3 (ascending springy retro hops -> celebratory triple jump sparkle!)
    for idx, (f0, f1, dur, sparkle) in enumerate(
        (
            (260.0, 560.0, 0.16, False),
            (330.0, 740.0, 0.20, False),
            (420.0, 1120.0, 0.34, True),
        ),
        start=1,
    ):
        n = int(SAMPLE_RATE * dur)
        seg = []
        ph = 0.0
        for i in range(n):
            t = i / SAMPLE_RATE
            frac = t / dur
            f = f0 + (f1 - f0) * (frac ** 0.75)
            ph += 2 * math.pi * f / SAMPLE_RATE
            env = math.exp(-4.5 * frac) * min(1.0, t / 0.006)
            seg.append(math.sin(ph) * env * 0.48)
        if sparkle:
            for k, sf in enumerate((880.0, 1108.73, 1318.51, 1760.0)):
                mix_into(seg, 0.05 + k * 0.045, synth_note(sf, 0.22, "bell", amp=0.26, decay=7.0))
        write_ogg(f"jump_{idx}", seg)

    # 4. long_jump: swooshing energetic arc launch
    lj = []
    ph = 0.0
    for i in range(int(SAMPLE_RATE * 0.28)):
        t = i / SAMPLE_RATE
        f = 300.0 + 540.0 * math.sin(min(1.0, t / 0.28) * math.pi * 0.7)
        ph += 2 * math.pi * f / SAMPLE_RATE
        env = math.exp(-5.0 * t)
        lj.append((0.65 * math.sin(ph) + 0.35 * (rng.uniform(-1, 1) * math.exp(-8 * t))) * env * 0.45)
    write_ogg("long_jump", lj)

    # 5. ground_pound_spin: crisp airborne flip whistle
    gps = []
    ph = 0.0
    for i in range(int(SAMPLE_RATE * 0.20)):
        t = i / SAMPLE_RATE
        f = 740.0 - 260.0 * math.sin(t * 28.0)
        ph += 2 * math.pi * f / SAMPLE_RATE
        gps.append(math.sin(ph) * math.exp(-5.5 * t) * 0.42)
    write_ogg("ground_pound_spin", gps)

    # 6. ground_pound_thud: punchy bass slam + shockwave pop
    gpt = []
    ph = 0.0
    for i in range(int(SAMPLE_RATE * 0.32)):
        t = i / SAMPLE_RATE
        f = 155.0 * math.exp(-9.0 * t) + 42.0
        ph += 2 * math.pi * f / SAMPLE_RATE
        thump = math.sin(ph) * math.exp(-8.5 * t)
        crack = rng.uniform(-1, 1) * math.exp(-24.0 * t) * 0.65
        gpt.append(max(-0.98, min(0.98, (thump * 0.85 + crack) * 0.78)))
    write_ogg("ground_pound_thud", gpt)

    # 7. wall_kick: snappy crisp spring pop
    wk = []
    ph = 0.0
    for i in range(int(SAMPLE_RATE * 0.17)):
        t = i / SAMPLE_RATE
        f = 340.0 + 620.0 * (t / 0.17)
        ph += 2 * math.pi * f / SAMPLE_RATE
        wk.append((0.7 * math.sin(ph) + 0.3 * rng.uniform(-1, 1) * math.exp(-32 * t)) * math.exp(-8 * t) * 0.48)
    write_ogg("wall_kick", wk)

    # 8. coin_yellow: iconic B5 -> E6 sparkling coin chime!
    cy: List[float] = []
    mix_into(cy, 0.0, synth_note(987.77, 0.085, "bell", amp=0.45, decay=9.0))
    mix_into(cy, 0.075, synth_note(1318.51, 0.36, "bell", amp=0.52, decay=6.0))
    write_ogg("coin_yellow", cy)

    # 9. coin_red: crisp bright crystalline ruby bell (Java pitches this up 1..8!)
    cr: List[float] = []
    mix_into(cr, 0.0, synth_note(783.99, 0.32, "bell", amp=0.50, decay=6.2))
    mix_into(cr, 0.04, synth_note(1174.66, 0.34, "bell", amp=0.32, decay=7.0))
    write_ogg("coin_red", cr)

    # 10. star_fanfare: joyful triumphant N64 Power Star fanfare!
    sf: List[float] = []
    melody = [
        (0.00, 523.25, 0.14),  # C5
        (0.12, 659.25, 0.14),  # E5
        (0.24, 783.99, 0.14),  # G5
        (0.36, 1046.50, 0.24),  # C6
        (0.56, 880.00, 0.14),  # A5
        (0.68, 987.77, 0.14),  # B5
        (0.80, 1046.50, 0.65),  # C6 triumphant chord!
    ]
    for t0, freq, dur in melody:
        mix_into(sf, t0, synth_note(freq, dur + 0.18, "bell", amp=0.40, decay=3.8))
        mix_into(sf, t0, synth_note(freq * 0.5, dur + 0.18, "triangle", amp=0.22, decay=4.2))
    # Final C major sparkle chord
    for freq in (523.25, 659.25, 783.99, 1318.51, 1567.98):
        mix_into(sf, 0.80, synth_note(freq, 0.95, "bell", amp=0.20, decay=2.8))
    write_ogg("star_fanfare", sf)

    # 11. star_spawn: magical cascading chime when a hidden Star appears!
    ss: List[float] = []
    for k, freq in enumerate((587.33, 739.99, 880.0, 1174.66, 1479.98, 1760.0)):
        mix_into(ss, k * 0.065, synth_note(freq, 0.40, "bell", amp=0.34, decay=5.0))
    write_ogg("star_spawn", ss)

    # 12. cannon_fire: booming N64 launch cannon blast!
    cf = []
    ph = 0.0
    for i in range(int(SAMPLE_RATE * 0.58)):
        t = i / SAMPLE_RATE
        f = 190.0 * math.exp(-7.0 * t) + 36.0
        ph += 2 * math.pi * f / SAMPLE_RATE
        boom = math.sin(ph) * math.exp(-5.0 * t) * 0.85
        blast = rng.uniform(-1, 1) * math.exp(-9.0 * t) * 0.72
        cf.append(max(-0.98, min(0.98, (boom + blast) * 0.75)))
    write_ogg("cannon_fire", cf)

    # 13. goomba_stomp: bouncy cartoonish squish-pop!
    gs = []
    ph = 0.0
    for i in range(int(SAMPLE_RATE * 0.18)):
        t = i / SAMPLE_RATE
        f = 520.0 * math.exp(-10.0 * t) + 180.0 + 260.0 * math.sin(t * 50.0) * math.exp(-12 * t)
        ph += 2 * math.pi * f / SAMPLE_RATE
        gs.append(math.sin(ph) * math.exp(-9.0 * t) * 0.55)
    write_ogg("goomba_stomp", gs)

    # 14. chomp_bark: metallic snappy Chain Chomp bark/snap!
    cb = []
    ph = 0.0
    for i in range(int(SAMPLE_RATE * 0.24)):
        t = i / SAMPLE_RATE
        f = 180.0 + 160.0 * math.exp(-14.0 * t)
        ph += 2 * math.pi * f / SAMPLE_RATE
        v = (0.6 * (1.0 if math.sin(ph) >= 0 else -1.0) + 0.4 * rng.uniform(-1, 1)) * math.exp(-10.0 * t)
        cb.append(v * 0.52)
    write_ogg("chomp_bark", cb)

    # 15. lakitu_rescue: cheerful retro rescue slide whistle!
    lr: List[float] = []
    mix_into(lr, 0.0, synth_note(523.25, 0.14, "bell", amp=0.38, decay=6.0))
    mix_into(lr, 0.12, synth_note(659.25, 0.14, "bell", amp=0.38, decay=6.0))
    mix_into(lr, 0.24, synth_note(783.99, 0.28, "bell", amp=0.42, decay=5.0))
    write_ogg("lakitu_rescue", lr)

    # 16. star_door_chime: mystical castle star door chime
    sd: List[float] = []
    for k, freq in enumerate((659.25, 880.0, 1046.5, 1318.51)):
        mix_into(sd, k * 0.08, synth_note(freq, 0.45, "bell", amp=0.30, decay=4.5))
    write_ogg("star_door_chime", sd)


# ============================================================================
# 5. BLOCKSTATES, MODELS, SOUNDS.JSON & EN_US.JSON
# ============================================================================
def write_json(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def gen_models_and_json() -> None:
    bs = ASSETS / "blockstates"
    bm = ASSETS / "models" / "block"
    im = ASSETS / "models" / "item"

    # Simple cube_all blocks
    for name in ("peach_stained_glass", "checkered_castle_tile", "sun_carpet", "course_warp_pad"):
        write_json(bs / f"{name}.json", {"variants": {"": {"model": f"mario64_dimension:block/{name}"}}})
        write_json(
            bm / f"{name}.json",
            {"parent": "minecraft:block/cube_all", "textures": {"all": f"mario64_dimension:block/{name}"}},
        )
        write_json(im / f"{name}.json", {"parent": f"mario64_dimension:block/{name}"})

    # 3D Stepped Rim Warp Pipes (Green & Return) — iconic overhanging SM64 pipe rim!
    for name in ("green_warp_pipe", "return_warp_pipe"):
        write_json(bs / f"{name}.json", {"variants": {"": {"model": f"mario64_dimension:block/{name}"}}})
        write_json(
            bm / f"{name}.json",
            {
                "parent": "minecraft:block/block",
                "textures": {
                    "side": f"mario64_dimension:block/{name}_side",
                    "top": f"mario64_dimension:block/{name}_top",
                    "particle": f"mario64_dimension:block/{name}_side",
                },
                "elements": [
                    {
                        "from": [1, 0, 1],
                        "to": [15, 11, 15],
                        "faces": {
                            "north": {"uv": [1, 5, 15, 16], "texture": "#side"},
                            "south": {"uv": [1, 5, 15, 16], "texture": "#side"},
                            "west": {"uv": [1, 5, 15, 16], "texture": "#side"},
                            "east": {"uv": [1, 5, 15, 16], "texture": "#side"},
                            "down": {"uv": [1, 1, 15, 15], "texture": "#top"},
                        },
                    },
                    {
                        "from": [0, 11, 0],
                        "to": [16, 16, 16],
                        "faces": {
                            "north": {"uv": [0, 0, 16, 5], "texture": "#side"},
                            "south": {"uv": [0, 0, 16, 5], "texture": "#side"},
                            "west": {"uv": [0, 0, 16, 5], "texture": "#side"},
                            "east": {"uv": [0, 0, 16, 5], "texture": "#side"},
                            "up": {"uv": [0, 0, 16, 16], "texture": "#top"},
                            "down": {"uv": [0, 0, 16, 16], "texture": "#side"},
                        },
                    },
                ],
            },
        )
        write_json(im / f"{name}.json", {"parent": f"mario64_dimension:block/{name}"})

    # Star Door (directional blockstate)
    write_json(
        bs / "star_door.json",
        {
            "variants": {
                "facing=north": {"model": "mario64_dimension:block/star_door"},
                "facing=east": {"model": "mario64_dimension:block/star_door", "y": 90},
                "facing=south": {"model": "mario64_dimension:block/star_door", "y": 180},
                "facing=west": {"model": "mario64_dimension:block/star_door", "y": 270},
            }
        },
    )
    write_json(
        bm / "star_door.json",
        {"parent": "minecraft:block/cube_all", "textures": {"all": "mario64_dimension:block/star_door"}},
    )
    write_json(im / "star_door.json", {"parent": "mario64_dimension:block/star_door"})

    # Exclamation Block (red=false|true, active=true|false)
    write_json(
        bs / "exclamation_block.json",
        {
            "variants": {
                "red=false,active=true": {"model": "mario64_dimension:block/exclamation_block_yellow"},
                "red=true,active=true": {"model": "mario64_dimension:block/exclamation_block_red"},
                "red=false,active=false": {"model": "mario64_dimension:block/exclamation_block_empty"},
                "red=true,active=false": {"model": "mario64_dimension:block/exclamation_block_empty"},
            }
        },
    )
    for suffix in ("yellow", "red", "empty"):
        write_json(
            bm / f"exclamation_block_{suffix}.json",
            {
                "parent": "minecraft:block/cube_all",
                "render_type": "minecraft:translucent" if suffix == "empty" else "minecraft:solid",
                "textures": {"all": f"mario64_dimension:block/exclamation_block_{suffix}"},
            },
        )
    write_json(im / "exclamation_block.json", {"parent": "mario64_dimension:block/exclamation_block_yellow"})

    # Painting Portals (rendered dynamically in 3D by PaintingPortalRenderer -> empty/particle block model + flat item icons!)
    for name in ("castle_painting_portal", "painting_bobomb_portal"):
        write_json(
            bs / f"{name}.json",
            {
                "variants": {
                    "facing=north": {"model": f"mario64_dimension:block/{name}"},
                    "facing=east": {"model": f"mario64_dimension:block/{name}", "y": 90},
                    "facing=south": {"model": f"mario64_dimension:block/{name}", "y": 180},
                    "facing=west": {"model": f"mario64_dimension:block/{name}", "y": 270},
                }
            },
        )
        write_json(
            bm / f"{name}.json",
            {"textures": {"particle": "mario64_dimension:block/painting_frame"}},
        )
        write_json(
            im / f"{name}.json",
            {"parent": "minecraft:item/generated", "textures": {"layer0": f"mario64_dimension:item/{name}"}},
        )

    # Standalone items
    for name in ("power_star_trophy", "plumbers_cap"):
        write_json(
            im / f"{name}.json",
            {"parent": "minecraft:item/generated", "textures": {"layer0": f"mario64_dimension:item/{name}"}},
        )

    # sounds.json
    sound_names = [
        "pipe_warp",
        "painting_splash",
        "jump_1",
        "jump_2",
        "jump_3",
        "long_jump",
        "ground_pound_spin",
        "ground_pound_thud",
        "wall_kick",
        "coin_yellow",
        "coin_red",
        "star_fanfare",
        "star_spawn",
        "cannon_fire",
        "goomba_stomp",
        "chomp_bark",
        "lakitu_rescue",
        "star_door_chime",
    ]
    sounds_json = {
        s: {
            "subtitle": f"subtitles.mario64_dimension.{s}",
            "sounds": [f"mario64_dimension:{s}"],
        }
        for s in sound_names
    }
    write_json(ASSETS / "sounds.json", sounds_json)

    # en_us.json
    lang = {
        "itemGroup.mario64_dimension": "Super Mario 64 Dimension",
        "block.mario64_dimension.green_warp_pipe": "Suspicious Green Warp Pipe",
        "block.mario64_dimension.return_warp_pipe": "Return Warp Pipe",
        "block.mario64_dimension.castle_painting_portal": "Mysterious Castle Painting",
        "block.mario64_dimension.painting_bobomb_portal": "Bob-omb Battlefield Painting",
        "block.mario64_dimension.peach_stained_glass": "Peach Stained-Glass Window",
        "block.mario64_dimension.checkered_castle_tile": "Checkered Castle Tile",
        "block.mario64_dimension.sun_carpet": "Castle Sun Carpet",
        "block.mario64_dimension.star_door": "Castle Star Door",
        "block.mario64_dimension.exclamation_block": "! Block",
        "block.mario64_dimension.course_warp_pad": "Course Warp Pad",
        "item.mario64_dimension.power_star_trophy": "Power Star Trophy",
        "item.mario64_dimension.plumbers_cap": "Red Plumber's Cap",
        "entity.mario64_dimension.power_star": "Power Star",
        "entity.mario64_dimension.yellow_coin": "Yellow Coin",
        "entity.mario64_dimension.red_coin": "Red Coin",
        "entity.mario64_dimension.goomba": "Goomba",
        "entity.mario64_dimension.bob_omb": "Bob-omb",
        "entity.mario64_dimension.chain_chomp": "Chain Chomp",
        "entity.mario64_dimension.king_bob_omb": "King Bob-omb",
        "entity.mario64_dimension.launch_cannon": "Launch Cannon",
        "subtitles.mario64_dimension.pipe_warp": "Warp pipe whooshes",
        "subtitles.mario64_dimension.painting_splash": "Liquid painting splashes",
        "subtitles.mario64_dimension.jump_1": "Hop",
        "subtitles.mario64_dimension.jump_2": "Double Jump",
        "subtitles.mario64_dimension.jump_3": "Triple Jump!",
        "subtitles.mario64_dimension.long_jump": "Long Jump!",
        "subtitles.mario64_dimension.ground_pound_spin": "Ground Pound spin",
        "subtitles.mario64_dimension.ground_pound_thud": "Ground Pound slam!",
        "subtitles.mario64_dimension.wall_kick": "Wall Kick!",
        "subtitles.mario64_dimension.coin_yellow": "Coin collected",
        "subtitles.mario64_dimension.coin_red": "Red Coin collected",
        "subtitles.mario64_dimension.star_fanfare": "Power Star collected!",
        "subtitles.mario64_dimension.star_spawn": "A Power Star appears!",
        "subtitles.mario64_dimension.cannon_fire": "Launch Cannon fires!",
        "subtitles.mario64_dimension.goomba_stomp": "Goomba squashed",
        "subtitles.mario64_dimension.chomp_bark": "Chain Chomp snaps!",
        "subtitles.mario64_dimension.lakitu_rescue": "Lakitu rescue!",
        "subtitles.mario64_dimension.star_door_chime": "Star Door chimes",
    }
    write_json(ASSETS / "lang" / "en_us.json", lang)


def main() -> None:
    ensure_dirs()
    gen_pipe_textures()
    gen_peach_stained_glass()
    gen_castle_tiles_and_blocks()
    gen_paintings()
    gen_items_and_armor()
    gen_entity_textures()
    gen_all_sounds()
    gen_models_and_json()
    print("[SM64 Assets] Generated all textures, models, blockstates, sounds.json, en_us.json, and 18 .ogg audio clips!")


if __name__ == "__main__":
    main()
