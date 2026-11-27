#!/usr/bin/env python3
"""
Deterministic 1:1-scale Super Mario 64 Structure Template (.nbt) generator for mario64_dimension.

Generates three rich, faithful, playable Minecraft 1.20.1 Structure Templates:
  1. courtyard.nbt          -> Peach's Castle Courtyard (around 0, 64, 0)
  2. lobby.nbt              -> Peach's Castle Grand Lobby (around 0, 64, 240)
  3. bobomb_battlefield.nbt -> Course 1: Bob-omb Battlefield (around 0, 64, 600)

Also writes layout.json describing exact world placement origins so Java's
Sm64StructurePlacer aligns templates, warps, and entities to the exact block.
"""

from __future__ import annotations

import json
import math
import os
import sys
from pathlib import Path
from typing import Dict, List, Tuple

SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))

from nbt_util import StructureBuilder, read_nbt_file


def _hash2(x: int, z: int) -> int:
    h = (x * 374761393 + z * 668265263) ^ 0x5BF03635
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return h ^ (h >> 16)


def place_n64_tree(sb: StructureBuilder, cx: int, base_y: int, cz: int, height: int = 5) -> None:
    """Classic crisp blocky N64 tiered pine/oak tree."""
    for dy in range(height):
        sb.set_block(cx, base_y + dy, cz, "minecraft:oak_log")
    # Tier 1 (wide lower canopy)
    y0 = base_y + height - 2
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if abs(dx) == 2 and abs(dz) == 2:
                continue
            if not (dx == 0 and dz == 0 and y0 < base_y + height):
                sb.set_block(cx + dx, y0, cz + dz, "minecraft:oak_leaves[persistent=true]")
    # Tier 2
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if abs(dx) + abs(dz) <= 3:
                sb.set_block(cx + dx, y0 + 1, cz + dz, "minecraft:oak_leaves[persistent=true]")
    # Tier 3
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            sb.set_block(cx + dx, y0 + 2, cz + dz, "minecraft:oak_leaves[persistent=true]")
    # Tier 4
    for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
        sb.set_block(cx + dx, y0 + 3, cz + dz, "minecraft:oak_leaves[persistent=true]")
    sb.set_block(cx, y0 + 4, cz, "minecraft:oak_leaves[persistent=true]")


def place_cylinder(
    sb: StructureBuilder,
    cx: int,
    cz: int,
    y_min: int,
    y_max: int,
    radius: float,
    wall_block: str,
    fill_block: str | None = None,
    hollow: bool = False,
) -> None:
    r_ceil = int(math.ceil(radius))
    r2 = radius * radius
    inner_r2 = max(0.0, (radius - 1.15) ** 2)
    for x in range(cx - r_ceil, cx + r_ceil + 1):
        for z in range(cz - r_ceil, cz + r_ceil + 1):
            d2 = (x - cx) ** 2 + (z - cz) ** 2
            if d2 <= r2:
                is_edge = d2 >= inner_r2
                for y in range(y_min, y_max + 1):
                    if is_edge or not hollow:
                        sb.set_block(x, y, z, wall_block if is_edge or fill_block is None else fill_block)


def place_cone(
    sb: StructureBuilder,
    cx: int,
    cz: int,
    y_base: int,
    height: int,
    base_radius: float,
    outer_block: str,
    trim_block: str = "minecraft:red_terracotta",
) -> None:
    """Crisp red N64 conical castle turret roof."""
    for dy in range(height):
        frac = 1.0 - (dy / float(height))
        r = max(0.45, base_radius * frac)
        r_ceil = int(math.ceil(r))
        r2 = r * r
        block = trim_block if (dy == 0 or dy % 3 == 0) else outer_block
        for x in range(cx - r_ceil, cx + r_ceil + 1):
            for z in range(cz - r_ceil, cz + r_ceil + 1):
                if (x - cx) ** 2 + (z - cz) ** 2 <= r2:
                    sb.set_block(x, y_base + dy, z, block)
    sb.set_block(cx, y_base + height, cz, "minecraft:gold_block")
    sb.set_block(cx, y_base + height + 1, cz, "minecraft:gold_block")
    sb.set_block(cx, y_base + height + 2, cz, "minecraft:lightning_rod")


# ============================================================================
# ZONE 1: PEACH'S CASTLE COURTYARD (centered around 0, 64, 0)
# ============================================================================
def build_courtyard() -> StructureBuilder:
    sb = StructureBuilder()

    # 1. Base valley terrain, sloped green N64 hills, and moat channel
    for x in range(-36, 37):
        for z in range(-40, 31):
            # Rounded outer meadow mask so edges look organic instead of harsh square
            norm_r = math.hypot(x / 37.5, (z + 4.5) / 37.5)
            if norm_r > 1.04:
                continue

            # Sloped perimeter hills framing the courtyard
            hill = 0
            if z < -18:
                # South / side hills behind arrival pad
                edge_x = max(0.0, abs(x) - 16.0)
                edge_z = max(0.0, (-34.0 - z))
                hill = int(min(9, (edge_x * 0.42) + (edge_z * 0.75)))
            elif z <= -8:
                # Moat banks outside x = +-24
                if abs(x) > 25:
                    hill = int(min(7, (abs(x) - 25) * 0.65))
            else:
                # Side hills flanking the castle
                if abs(x) > 22:
                    hill = int(min(9, (abs(x) - 22) * 0.6))
                if z > 24:
                    hill = max(hill, int(min(8, (z - 24) * 0.85)))

            in_moat = (-18 <= z <= -8) and (-25 <= x <= 25)

            if in_moat:
                # Moat bed at Y=58, water Y=59..63
                sb.set_block(x, 57, z, "minecraft:stone")
                sb.set_block(x, 58, z, "minecraft:sandstone" if (x + z) % 2 == 0 else "minecraft:gravel")
                for y in range(59, 64):
                    sb.set_block(x, y, z, "minecraft:water")
                # Stone embankment edging
                if z in (-18, -8) and abs(x) <= 25:
                    sb.set_block(x, 63, z, "minecraft:stone_bricks")
                    sb.set_block(x, 64, z, "minecraft:stone_brick_slab[type=bottom]")
            else:
                top_y = 64 + hill
                if z >= -7 and abs(x) <= 21 and z <= 24:
                    top_y = 65  # Slightly raised castle terrace
                for y in range(58, top_y):
                    sb.set_block(x, y, z, "minecraft:stone" if y < top_y - 2 else "minecraft:dirt")
                sb.set_block(x, top_y, z, "minecraft:grass_block")

                # Decorative meadow flowers on flat grass
                if hill <= 3 and z < -19 and abs(x) > 5 and (_hash2(x, z) % 29 == 0):
                    flower = ["minecraft:poppy", "minecraft:dandelion", "minecraft:cornflower", "minecraft:oxeye_daisy"][
                        _hash2(x + 7, z) % 4
                    ]
                    sb.set_block(x, top_y + 1, z, flower)

    # 2. Arrival Green Warp Pipe Pad (0, 64, -34) & Return Pipe (-6, 65, -34)
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            if dx * dx + dz * dz <= 11:
                sb.set_block(dx, 64, -34 + dz, "minecraft:smooth_stone")
                if dx * dx + dz * dz >= 7:
                    sb.set_block(dx, 64, -34 + dz, "minecraft:stone_bricks")
    sb.set_block(0, 64, -34, "mario64_dimension:course_warp_pad")
    # Decorative arrival Green Warp Pipe just behind the pad
    sb.set_block(0, 65, -37, "mario64_dimension:green_warp_pipe")
    sb.set_block(0, 64, -37, "minecraft:stone_bricks")

    # Return Pipe Pedestal on the left
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            sb.set_block(-6 + dx, 64, -34 + dz, "minecraft:polished_andesite")
    sb.set_block(-6, 64, -34, "minecraft:gold_block")
    sb.set_block(-6, 65, -34, "mario64_dimension:return_warp_pipe")

    # 3. Curving Stone Path from Arrival Pad to Bridge
    for z in range(-31, -18):
        curve_x = int(round(math.sin((z + 31) * 0.24) * 2.2))
        for dx in range(-2, 3):
            px = curve_x + dx
            block = "minecraft:smooth_stone" if abs(dx) <= 1 else "minecraft:stone_bricks"
            sb.set_block(px, 64, z, block)
            sb.clear_block(px, 65, z)

    # 4. Arched Wooden Bridge crossing the Water Moat (X=-3..3, Z=-19..-7)
    for z in range(-19, -6):
        # Smooth arch height
        arch = 1 if (-16 <= z <= -10) else 0
        deck_y = 64 + arch
        # Clear space above bridge
        for x in range(-3, 4):
            sb.clear_box(x, deck_y + 1, z, x, deck_y + 6, z)
            sb.set_block(x, deck_y, z, "minecraft:oak_planks" if abs(x) <= 2 else "minecraft:stripped_oak_log")
            # Support piers into moat
            if z in (-16, -10) and abs(x) == 3:
                for py in range(58, deck_y):
                    sb.set_block(x, py, z, "minecraft:oak_log")
        # Bridge railings & lanterns
        sb.set_block(-3, deck_y + 1, z, "minecraft:oak_fence")
        sb.set_block(3, deck_y + 1, z, "minecraft:oak_fence")
        if z in (-19, -13, -7):
            sb.set_block(-3, deck_y + 1, z, "minecraft:stripped_oak_log")
            sb.set_block(3, deck_y + 1, z, "minecraft:stripped_oak_log")
            sb.set_block(-3, deck_y + 2, z, "minecraft:lantern")
            sb.set_block(3, deck_y + 2, z, "minecraft:lantern")

    # Bridge approach steps onto castle terrace
    for x in range(-3, 4):
        sb.set_block(x, 65, -7, "minecraft:stone_brick_stairs[facing=south,half=bottom]")
        sb.set_block(x, 65, -6, "minecraft:smooth_quartz")
        sb.set_block(x, 65, -5, "minecraft:smooth_quartz")

    # 5. East Moat Waterfall & Hidden Moat Secret Grotto (Star #6 at 22.5, 62.5, -13)
    # Build rocky mossy cliff face on east bank X=25..29, Z=-17..-9
    for z in range(-17, -8):
        for y in range(59, 71):
            for x in range(25, 30):
                if x == 25 and -15 <= z <= -11 and 60 <= y <= 65:
                    continue  # Grotto doorway behind waterfall
                sb.set_block(x, y, z, "minecraft:mossy_cobblestone" if (x + y + z) % 3 == 0 else "minecraft:stone")
    # Carve cozy secret grotto alcove at X=21..27, Y=61..65, Z=-15..-11
    sb.clear_box(21, 61, -15, 27, 65, -11)
    # Dry stone ledge floor inside grotto
    sb.fill(21, 60, -15, 27, 60, -11, "minecraft:stone_bricks")
    sb.fill(22, 61, -14, 24, 61, -12, "minecraft:smooth_quartz")
    sb.set_block(23, 61, -13, "minecraft:gold_block")
    sb.set_block(26, 64, -13, "minecraft:sea_lantern")
    # Waterfall curtain pouring down at X=20, Z=-14..-12 from Y=69 into moat
    for z in (-14, -13, -12):
        sb.fill(25, 69, z, 28, 70, z, "minecraft:water")
        for y in range(60, 70):
            sb.set_block(20, y, z, "minecraft:water")
    # Stepping stones along moat edge leading players toward the waterfall
    for sx, sz in ((8, -10), (12, -11), (16, -12), (18, -13)):
        sb.set_block(sx, 63, sz, "minecraft:mossy_stone_bricks")

    # 6. Peach's Castle Facade & Towers (Z = -4..23, X = -19..19)
    # Grand Main Castle Keep (X=-15..15, Y=66..81, Z=-4..20)
    # Outer white-stone walls
    sb.fill(-15, 66, -4, 15, 81, 20, "minecraft:smooth_quartz")
    # Hollow interior courtyard lobby shell so front vestibule is clean
    sb.clear_box(-13, 66, -2, 13, 79, 18)
    # Floor inside facade shell
    sb.fill(-14, 65, -4, 14, 65, 19, "mario64_dimension:checkered_castle_tile")
    # Stone trim plinth & warm terracotta accent bands
    for x in range(-15, 16):
        sb.set_block(x, 66, -4, "minecraft:stone_bricks")
        sb.set_block(x, 67, -4, "minecraft:quartz_bricks")
        sb.set_block(x, 73, -4, "minecraft:terracotta")
        sb.set_block(x, 80, -4, "minecraft:gold_block" if x % 2 == 0 else "minecraft:smooth_quartz")
    # Roof terrace & crenellated battlements at Y=82
    sb.fill(-15, 81, -4, 15, 81, 20, "minecraft:smooth_quartz")
    for x in range(-15, 16):
        for z in (-4, 20):
            if abs(x) % 2 == 1:
                sb.set_block(x, 82, z, "minecraft:smooth_quartz")
            else:
                sb.set_block(x, 82, z, "minecraft:quartz_slab[type=bottom]")
    for z in range(-4, 21):
        for x in (-15, 15):
            if abs(z) % 2 == 1:
                sb.set_block(x, 82, z, "minecraft:smooth_quartz")

    # Front projecting upper balcony platform (reachable via Triple Jump / Backflip!)
    sb.fill(-6, 73, -6, 6, 73, -4, "minecraft:smooth_quartz")
    for x in range(-6, 7):
        sb.set_block(x, 74, -6, "minecraft:quartz_slab[type=bottom]" if x % 2 == 0 else "minecraft:quartz_pillar")
    sb.set_block(-6, 75, -6, "minecraft:gold_block")
    sb.set_block(6, 75, -6, "minecraft:gold_block")

    # Side climbing ledges / stepped buttresses so players can wall-kick or triple-jump up!
    sb.fill(-10, 69, -5, -8, 69, -5, "minecraft:quartz_stairs[facing=south,half=top]")
    sb.fill(8, 69, -5, 10, 69, -5, "minecraft:quartz_stairs[facing=south,half=top]")

    # Front Corner Cylindrical Turrets at (-15, -3) and (15, -3)
    for tx in (-15, 15):
        place_cylinder(sb, tx, -3, 65, 85, 4.2, "minecraft:smooth_quartz", hollow=False)
        place_cylinder(sb, tx, -3, 73, 73, 4.4, "minecraft:terracotta", hollow=True)
        place_cylinder(sb, tx, -3, 85, 85, 4.5, "minecraft:gold_block", hollow=True)
        place_cone(sb, tx, -3, 86, 11, 4.7, "minecraft:red_concrete", "minecraft:red_terracotta")
        # Turret windows
        for wy in (70, 71, 77, 78):
            sb.set_block(tx, wy, -7, "minecraft:light_blue_stained_glass")

    # Rear Corner Turrets at (-14, 19) and (14, 19)
    for tx in (-14, 14):
        place_cylinder(sb, tx, 19, 65, 84, 3.8, "minecraft:smooth_quartz", hollow=False)
        place_cone(sb, tx, 19, 85, 10, 4.3, "minecraft:red_concrete", "minecraft:red_terracotta")

    # Grand Central Spire Tower (0, 6) rising high above Peach's Castle!
    place_cylinder(sb, 0, 6, 81, 95, 6.2, "minecraft:smooth_quartz", hollow=False)
    place_cylinder(sb, 0, 6, 88, 88, 6.4, "minecraft:terracotta", hollow=True)
    place_cylinder(sb, 0, 6, 95, 95, 6.5, "minecraft:gold_block", hollow=True)
    place_cone(sb, 0, 6, 96, 15, 6.8, "minecraft:red_concrete", "minecraft:red_terracotta")

    # Iconic Gold Roof Star Emblem mounted on the central spire front (X=-2..2, Y=90..94, Z=0)
    star_pixels = [
        (0, 94),
        (-1, 93), (0, 93), (1, 93),
        (-2, 92), (-1, 92), (0, 92), (1, 92), (2, 92),
        (-1, 91), (0, 91), (1, 91),
        (-2, 90), (2, 90),
    ]
    for sx, sy in star_pixels:
        sb.set_block(sx, sy, 0, "minecraft:gold_block")
    sb.set_block(0, 92, 0, "minecraft:glowstone")

    # Iconic Circular Peach Stained-Glass Window (X=-2..2, Y=76..80, Z=-4)
    # Recessed golden frame + custom mario64_dimension:peach_stained_glass mosaic!
    for dx in range(-3, 4):
        for dy in range(-3, 4):
            d2 = dx * dx + dy * dy
            wx = dx
            wy = 78 + dy
            if d2 <= 5:
                sb.set_block(wx, wy, -4, "mario64_dimension:peach_stained_glass")
                sb.set_block(wx, wy, -3, "minecraft:glowstone")
            elif d2 <= 10:
                sb.set_block(wx, wy, -4, "minecraft:gold_block")

    # Flanking Arched Castle Facade Windows
    for wx in (-9, 9):
        for wy in (68, 69, 70, 76, 77, 78):
            sb.set_block(wx, wy, -4, "minecraft:light_blue_stained_glass")
            sb.set_block(wx, wy, -3, "minecraft:sea_lantern")
        sb.set_block(wx, 71, -4, "minecraft:quartz_stairs[facing=south,half=top]")
        sb.set_block(wx, 79, -4, "minecraft:quartz_stairs[facing=south,half=top]")

    # Grand Front Castle Doorway (X=-2..2, Y=66..71, Z=-4..-1)
    sb.clear_box(-2, 66, -4, 2, 71, 2)
    # Ornate doorway arch frame
    for wy in range(66, 72):
        sb.set_block(-3, wy, -5, "minecraft:quartz_pillar")
        sb.set_block(3, wy, -5, "minecraft:quartz_pillar")
    for wx in range(-3, 4):
        sb.set_block(wx, 72, -5, "minecraft:gold_block")
    sb.set_block(-2, 71, -4, "minecraft:quartz_stairs[facing=west,half=top]")
    sb.set_block(2, 71, -4, "minecraft:quartz_stairs[facing=east,half=top]")
    # Warm red carpet leading into the foyer warp vestibule
    for z in range(-5, 3):
        for x in range(-2, 3):
            sb.set_block(x, 65, z, "minecraft:red_wool" if abs(x) <= 1 else "minecraft:gold_block")
    # Decorative Star Door panels flanking the entrance
    sb.set_block(-2, 66, -4, "mario64_dimension:star_door[facing=north]")
    sb.set_block(2, 66, -4, "mario64_dimension:star_door[facing=north]")
    # Glowing interior vestibule backdrop (walking past Z >= -1 warps to Grand Lobby!)
    sb.fill(-3, 66, 3, 3, 71, 3, "minecraft:glowstone")
    sb.fill(-3, 66, 2, 3, 71, 2, "minecraft:yellow_stained_glass")
    sb.fill(-3, 72, -4, 3, 72, 3, "minecraft:smooth_quartz")

    # 7. Blocky N64 Trees framing the Courtyard
    trees = [
        (-22, -26, 5),
        (22, -26, 6),
        (-13, -31, 4),
        (13, -31, 5),
        (-28, -14, 5),
        (-26, 4, 6),
        (26, 5, 5),
        (-20, -21, 4),
        (18, -22, 4),
    ]
    for tx, tz, th in trees:
        # Find ground top_y
        top_y = 64
        for y in range(80, 58, -1):
            blk = sb.get_block(tx, y, tz)
            if blk is not None and blk[0] == "minecraft:grass_block":
                top_y = y
                break
        place_n64_tree(sb, tx, top_y + 1, tz, height=th)

    # 8. Yellow ! Block bonus in Courtyard garden
    sb.set_block(10, 67, -25, "mario64_dimension:exclamation_block[red=false,active=true]")

    return sb


# ============================================================================
# ZONE 2: PEACH'S CASTLE GRAND LOBBY (centered around 0, 64, 240)
# ============================================================================
def build_lobby() -> StructureBuilder:
    sb = StructureBuilder()
    zc = 240

    # Hall interior X in [-15, 15], Z in [218, 259], Y in [64, 86]
    # 1. Floor (Y=63 subfloor + Y=64 Checkered Marble Floor)
    sb.fill(-17, 63, zc - 24, 17, 63, zc + 21, "minecraft:stone_bricks")
    for x in range(-16, 17):
        for z in range(zc - 23, zc + 20):
            if abs(x) == 16 or z in (zc - 23, zc + 19):
                sb.set_block(x, 64, z, "minecraft:smooth_quartz")
            else:
                sb.set_block(x, 64, z, "mario64_dimension:checkered_castle_tile")

    # 2. Glowing Sun Carpet Center (X=-3..3, Y=64, Z=236..242)
    for dx in range(-4, 5):
        for dz in range(-4, 5):
            d2 = dx * dx + dz * dz
            if d2 <= 10:
                sb.set_block(dx, 64, zc + dz, "mario64_dimension:sun_carpet")
            elif d2 <= 16:
                sb.set_block(dx, 64, zc + dz, "minecraft:gold_block")
    # Glowing sea lantern beneath center sun carpet for warm shimmer
    sb.set_block(0, 63, zc, "minecraft:sea_lantern")

    # 3. Perimeter Walls (bright warm castle marble + fresco sky panels)
    # South (front entry Z = 217) and North (back Z = 260)
    for x in range(-16, 17):
        for y in range(65, 86):
            for z in (zc - 23, zc + 20):
                if y == 65:
                    blk = "minecraft:quartz_bricks"
                elif y == 73:
                    blk = "minecraft:gold_block" if x % 2 == 0 else "minecraft:smooth_quartz"
                elif 75 <= y <= 82 and abs(x) % 6 not in (0, 1):
                    # Painted bright N64 blue sky & cloud wall fresco!
                    is_cloud = ((x + y * 3) % 11 in (0, 1, 2)) and (y in (77, 78, 80))
                    blk = "minecraft:white_concrete" if is_cloud else "minecraft:light_blue_concrete"
                else:
                    blk = "minecraft:smooth_quartz"
                sb.set_block(x, y, z, blk)

    # West (X=-16) and East (X=16) walls
    for z in range(zc - 23, zc + 21):
        for y in range(65, 86):
            for x in (-16, 16):
                if y == 65:
                    blk = "minecraft:quartz_bricks"
                elif y == 73:
                    blk = "minecraft:gold_block" if z % 2 == 0 else "minecraft:smooth_quartz"
                elif 75 <= y <= 82 and abs(z - zc) % 6 not in (0, 1):
                    is_cloud = ((z + y * 2) % 10 in (0, 1, 2)) and (y in (77, 78, 80))
                    blk = "minecraft:white_concrete" if is_cloud else "minecraft:light_blue_concrete"
                else:
                    blk = "minecraft:smooth_quartz"
                sb.set_block(x, y, z, blk)

    # Classical fluted pillars around the hall
    for px in (-15, -7, 7, 15):
        for pz in (zc - 22, zc - 10, zc + 10, zc + 19):
            if abs(px) == 7 and abs(pz - zc) == 10:
                continue  # Keep central sun-carpet sightline wide open!
            for y in range(65, 85):
                sb.set_block(px, y, pz, "minecraft:quartz_pillar")
            sb.set_block(px, 84, pz, "minecraft:gold_block")

    # 4. High Ceiling + Radiant Skylight Tower Shaft directly over Sun Carpet!
    for x in range(-16, 17):
        for z in range(zc - 23, zc + 21):
            d2 = x * x + (z - zc) ** 2
            if d2 <= 20:
                # Open skylight shaft rising up to a bright painted sky & sun dome!
                for y in range(85, 91):
                    if d2 >= 13:
                        sb.set_block(x, y, z, "minecraft:smooth_quartz" if y < 90 else "minecraft:gold_block")
                # Bright sunny sky cap at Y=91 with glowing sun core
                if d2 <= 4:
                    sb.set_block(x, 91, z, "minecraft:glowstone")
                else:
                    sb.set_block(x, 91, z, "minecraft:light_blue_stained_glass")
            else:
                is_beam = (x % 8 == 0) or ((z - zc) % 8 == 0)
                sb.set_block(x, 85, z, "minecraft:smooth_quartz" if is_beam else "minecraft:light_blue_concrete")
                sb.set_block(x, 86, z, "minecraft:smooth_quartz")
                if is_beam and ((x + z) % 8 == 0):
                    sb.set_block(x, 85, z, "minecraft:sea_lantern")

    # 5. Front Exit Door back to Courtyard (Z = 217)
    sb.clear_box(-2, 65, zc - 23, 2, 70, zc - 22)
    for y in range(65, 71):
        sb.set_block(-3, y, zc - 22, "minecraft:quartz_pillar")
        sb.set_block(3, y, zc - 22, "minecraft:quartz_pillar")
    for x in range(-3, 4):
        sb.set_block(x, 71, zc - 22, "minecraft:gold_block")
    # Exit Star Door panels & bright daylight portal behind
    sb.set_block(-2, 65, zc - 23, "mario64_dimension:star_door[facing=south]")
    sb.set_block(2, 65, zc - 23, "mario64_dimension:star_door[facing=south]")
    sb.fill(-2, 65, zc - 24, 2, 70, zc - 24, "minecraft:glowstone")
    # Red carpet runner from entry toward Sun Carpet
    for z in range(zc - 22, zc - 4):
        for x in range(-1, 2):
            sb.set_block(x, 64, z, "minecraft:red_wool")
        sb.set_block(-2, 64, z, "minecraft:gold_block")
        sb.set_block(2, 64, z, "minecraft:gold_block")

    # 6. Twin Red-Carpet Grand Staircases & Upper Mezzanine Balcony (Z = 247..259)
    # Upper Mezzanine Balcony deck at Y=72 (walkable surface Y=73)
    sb.fill(-15, 72, zc + 13, 15, 72, zc + 19, "minecraft:smooth_quartz")
    # Side balcony wings overlooking the hall
    sb.fill(-15, 72, zc - 10, -12, 72, zc + 13, "minecraft:smooth_quartz")
    sb.fill(12, 72, zc - 10, 15, 72, zc + 13, "minecraft:smooth_quartz")
    # Red carpet runner on mezzanine
    sb.fill(-13, 72, zc + 15, 13, 72, zc + 17, "minecraft:red_wool")
    # Balcony railings
    for x in range(-11, 12):
        if abs(x) not in (6, 7, 8, 9, 10):
            sb.set_block(x, 73, zc + 13, "minecraft:quartz_slab[type=bottom]" if x % 2 == 0 else "minecraft:quartz_pillar")
    for z in range(zc - 10, zc + 14):
        sb.set_block(-12, 73, z, "minecraft:quartz_slab[type=bottom]" if z % 2 == 0 else "minecraft:quartz_pillar")
        sb.set_block(12, 73, z, "minecraft:quartz_slab[type=bottom]" if z % 2 == 0 else "minecraft:quartz_pillar")

    # Twin symmetrical grand staircases climbing from Z=245 (Y=65) up to Z=252 (Y=72)
    for step in range(8):
        sy = 65 + step
        sz = zc + 5 + step
        for side in (-1, 1):
            for dx in range(6, 11):
                sx = side * dx
                # Solid underside
                for uy in range(65, sy):
                    sb.set_block(sx, uy, sz, "minecraft:smooth_quartz")
                if dx in (7, 8, 9):
                    sb.set_block(sx, sy, sz, "minecraft:red_nether_brick_stairs[facing=south,half=bottom]")
                else:
                    sb.set_block(sx, sy, sz, "minecraft:smooth_quartz_stairs[facing=south,half=bottom]")
                    sb.set_block(sx, sy + 1, sz, "minecraft:gold_block" if step in (0, 7) else "minecraft:quartz_slab[type=bottom]")

    # Upper Mezzanine Grand Star Door (center back Z=260, Y=73..77)
    sb.clear_box(-1, 73, zc + 19, 1, 77, zc + 20)
    for y in range(73, 78):
        sb.set_block(-2, y, zc + 19, "minecraft:gold_block")
        sb.set_block(2, y, zc + 19, "minecraft:gold_block")
    sb.fill(-2, 78, zc + 19, 2, 78, zc + 19, "minecraft:gold_block")
    sb.set_block(0, 73, zc + 19, "mario64_dimension:star_door[facing=north]")
    sb.set_block(-1, 73, zc + 19, "mario64_dimension:star_door[facing=north]")
    sb.set_block(1, 73, zc + 19, "mario64_dimension:star_door[facing=north]")
    sb.fill(-1, 73, zc + 20, 1, 77, zc + 20, "minecraft:dark_oak_planks")

    # Under-mezzanine decorative alcove & warm lighting
    for x in (-4, 0, 4):
        sb.set_block(x, 71, zc + 15, "minecraft:lantern[hanging=true]")

    # 7. LEFT ALCOVE: Giant Rippling Bob-omb Battlefield Painting Portal!
    # Recessed gallery chamber on West wall: X = -19..-15, Z = 235..245, Y = 64..73
    sb.clear_box(-19, 65, zc - 4, -15, 71, zc + 4)
    # Gallery floor & red carpet runner leading right up to the painting
    sb.fill(-19, 64, zc - 5, -15, 64, zc + 5, "minecraft:smooth_quartz")
    for x in range(-16, -4):
        for dz in (-1, 0, 1):
            sb.set_block(x, 64, zc + dz, "minecraft:red_wool")
    # Enclose the gallery back & sides
    sb.fill(-20, 64, zc - 5, -20, 72, zc + 5, "minecraft:light_blue_concrete")
    sb.fill(-19, 72, zc - 5, -16, 72, zc + 5, "minecraft:smooth_quartz")
    sb.fill(-19, 65, zc - 5, -16, 71, zc - 5, "minecraft:smooth_quartz")
    sb.fill(-19, 65, zc + 5, -16, 71, zc + 5, "minecraft:smooth_quartz")
    # Glowing aqua backdrop directly behind the painting so it shimmers!
    sb.fill(-19, 66, zc - 2, -19, 70, zc + 2, "minecraft:sea_lantern")
    # Gilded 7x7 outer museum picture frame at X = -17 (interior 5x5 opening at Z=238..242, Y=66..70)
    for dz in range(-3, 4):
        for y in range(65, 72):
            is_frame = (abs(dz) == 3) or (y in (65, 71))
            if is_frame:
                sb.set_block(-17, y, zc + dz, "minecraft:gold_block" if (dz + y) % 2 == 0 else "minecraft:yellow_terracotta")
            else:
                sb.clear_block(-17, y, zc + dz)
    # Center BlockEntity painting portal at (-17, 68, 240) facing EAST (+X into the Lobby!)
    # Our BlockEntityRenderer draws a giant undulating 5x5 liquid Bob-omb Battlefield canvas across this opening!
    sb.set_block(-17, 68, zc, "mario64_dimension:painting_bobomb_portal[facing=east]")

    # Flanking golden torches / lanterns beside the painting alcove
    sb.set_block(-15, 65, zc - 4, "minecraft:quartz_pillar")
    sb.set_block(-15, 66, zc - 4, "minecraft:lantern")
    sb.set_block(-15, 65, zc + 4, "minecraft:quartz_pillar")
    sb.set_block(-15, 66, zc + 4, "minecraft:lantern")

    # 8. RIGHT ALCOVE: Star-Locked Classic Castle Door (East wall X = 16, Z = 240)
    sb.clear_box(15, 65, zc - 2, 17, 70, zc + 2)
    for y in range(65, 71):
        sb.set_block(16, y, zc - 2, "minecraft:gold_block")
        sb.set_block(16, y, zc + 2, "minecraft:gold_block")
    sb.fill(16, 70, zc - 2, 16, 70, zc + 2, "minecraft:gold_block")
    sb.fill(17, 65, zc - 1, 17, 69, zc + 1, "minecraft:dark_oak_planks")
    sb.set_block(16, 65, zc, "mario64_dimension:star_door[facing=west]")
    sb.set_block(16, 65, zc - 1, "mario64_dimension:star_door[facing=west]")
    sb.set_block(16, 65, zc + 1, "mario64_dimension:star_door[facing=west]")
    for x in range(5, 16):
        sb.set_block(x, 64, zc, "minecraft:red_wool")

    return sb


# ============================================================================
# ZONE 3: COURSE 1: BOB-OMB BATTLEFIELD (centered around 0, 64, 600)
# ============================================================================
def build_bobomb_battlefield() -> StructureBuilder:
    sb = StructureBuilder()
    zc = 600

    # 1. Base Island Plateau (X in [-40, 40], Z in [556, 644])
    for x in range(-40, 41):
        for z in range(556, 645):
            # Clean rounded battlefield plateau silhouette
            norm = math.hypot(x / 41.5, (z - 600.0) / 45.0)
            if norm > 1.02:
                continue

            # Natural gentle terrain relief
            base_y = 64
            if z > 588:
                base_y = 65  # Upper central battlefield past the bridge
            # Sunken gully brook at Z = 584..589 (crossed by wooden bridge at X=-3..3)
            in_gully = (584 <= z <= 589) and (-14 <= x <= 20)
            if in_gully:
                sb.set_block(x, 59, z, "minecraft:stone")
                sb.set_block(x, 60, z, "minecraft:gravel")
                sb.set_block(x, 61, z, "minecraft:water")
                sb.set_block(x, 62, z, "minecraft:water")
                continue

            # Grassy hillside bluff on the East (X = 16..34, Z = 606..626)
            if 15 <= x <= 35 and 605 <= z <= 628:
                dx = max(0.0, 1.0 - abs(x - 24.0) / 11.0)
                dz = max(0.0, 1.0 - abs(z - 616.0) / 12.0)
                base_y = max(base_y, 65 + int(round(dx * dz * 8.5)))

            # Fill foundation down to Y=59
            for y in range(59, base_y):
                sb.set_block(x, y, z, "minecraft:stone" if y < base_y - 2 else "minecraft:dirt")
            sb.set_block(x, base_y, z, "minecraft:grass_block")

            # Scattered bright SM64 wildflowers on flat meadow
            if base_y <= 65 and z < 583 and abs(x) > 6 and (_hash2(x, z) % 31 == 0):
                flower = ["minecraft:poppy", "minecraft:dandelion", "minecraft:azure_bluet"][_hash2(x + 3, z) % 3]
                sb.set_block(x, base_y + 1, z, flower)

    # 2. Starting Stone Warp Pad (0, 64, 560) & Return Pipe (-5, 65, 560)
    for dx in range(-4, 5):
        for dz in range(-4, 5):
            d2 = dx * dx + dz * dz
            if d2 <= 16:
                sb.set_block(dx, 64, 560 + dz, "minecraft:stone_bricks" if d2 >= 10 else "minecraft:smooth_stone")
    sb.set_block(0, 64, 560, "mario64_dimension:course_warp_pad")
    sb.set_block(-5, 64, 560, "minecraft:gold_block")
    sb.set_block(-5, 65, 560, "mario64_dimension:return_warp_pipe")

    # Classic white meadow fences framing the starting zone
    for x in range(-24, -5):
        sb.set_block(x, 65, 558, "minecraft:birch_fence")
    for x in range(6, 25):
        sb.set_block(x, 65, 558, "minecraft:birch_fence")
    for z in range(558, 578):
        sb.set_block(-25, 65, z, "minecraft:birch_fence")
        sb.set_block(25, 65, z, "minecraft:birch_fence")

    # Dirt/stone path from starting pad to the bridge
    for z in range(564, 584):
        for dx in range(-2, 3):
            sb.set_block(dx, 64, z, "minecraft:dirt_path" if abs(dx) <= 1 else "minecraft:coarse_dirt")

    # Twin Classic Stone Ruin Pillars (Red Coin #1 hovers at -10, 71, 573!)
    for pz in (570, 576):
        sb.fill(-11, 65, pz - 1, -9, 69, pz + 1, "minecraft:stone_bricks")
        sb.set_block(-10, 70, pz, "minecraft:chiseled_stone_bricks")
    # Small stone arch linking the two pillars
    for z in range(571, 576):
        sb.set_block(-10, 69, z, "minecraft:stone_brick_slab[type=top]")

    # Yellow ! Block in starting meadow
    sb.set_block(8, 67, 568, "mario64_dimension:exclamation_block[red=false,active=true]")

    # 3. Wooden Bridge & Overhead Fence Gate (X=-3..3, Z=583..590)
    for z in range(583, 591):
        for x in range(-3, 4):
            sb.clear_box(x, 65, z, x, 70, z)
            sb.set_block(x, 64, z, "minecraft:oak_planks" if abs(x) <= 2 else "minecraft:stripped_oak_log")
        sb.set_block(-3, 65, z, "minecraft:oak_fence")
        sb.set_block(3, 65, z, "minecraft:oak_fence")
    # Iconic timber gate archway over the bridge (Red Coin #2 floats at 0, 68, 587!)
    for y in range(65, 70):
        sb.set_block(-3, y, 587, "minecraft:oak_log")
        sb.set_block(3, y, 587, "minecraft:oak_log")
    for x in range(-3, 4):
        sb.set_block(x, 70, 587, "minecraft:oak_log")
    sb.set_block(-3, 66, 583, "minecraft:lantern")
    sb.set_block(3, 66, 583, "minecraft:lantern")
    sb.set_block(-3, 66, 590, "minecraft:lantern")
    sb.set_block(3, 66, 590, "minecraft:lantern")

    # Central Red Coin Star Marker Pedestal at (0, 65, 594)
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if abs(dx) + abs(dz) <= 3:
                sb.set_block(dx, 65, 594 + dz, "minecraft:stone_bricks")
    sb.set_block(0, 65, 594, "minecraft:red_concrete")
    sb.set_block(0, 66, 594, "minecraft:gold_block")

    # 4. Chain Chomp's Yard & Wooden Stake (X=-29..-11, Z=586..604, Y=65)
    for x in range(-29, -10):
        for z in range(586, 605):
            sb.set_block(x, 65, z, "minecraft:coarse_dirt" if (x + z) % 2 == 0 else "minecraft:dirt")
            sb.clear_box(x, 66, z, x, 72, z)
    # Stone wall & iron-bar cage along the north/west edges of Chain Chomp's pen
    for x in range(-29, -10):
        sb.set_block(x, 66, 586, "minecraft:oak_fence")
        sb.set_block(x, 66, 604, "minecraft:cobblestone_wall")
        sb.set_block(x, 67, 604, "minecraft:iron_bars")
    for z in range(586, 605):
        sb.set_block(-29, 66, z, "minecraft:cobblestone_wall")
        sb.set_block(-29, 67, z, "minecraft:iron_bars")
        if z not in (593, 594, 595, 596):  # Open entrance into Chain Chomp's yard on east side
            sb.set_block(-11, 66, z, "minecraft:oak_fence")
    # Classic Iron-Barred Star Gate Alcove behind Chain Chomp (-29..-25, Z=593..597)
    sb.fill(-30, 65, 592, -26, 70, 598, "minecraft:stone_bricks")
    sb.clear_box(-29, 66, 593, -26, 69, 597)
    sb.fill(-29, 65, 593, -26, 65, 597, "minecraft:smooth_quartz")
    sb.set_block(-28, 65, 595, "minecraft:gold_block")
    for y in range(66, 70):
        for z in range(593, 598):
            sb.set_block(-26, y, z, "minecraft:iron_bars")

    # Chain Chomp's Wooden Stake right at (-20, 66..68, 595)
    # (Ground-pounding it 3 times drives it down and frees Chain Chomp + opens gate!)
    sb.set_block(-20, 65, 595, "minecraft:stripped_oak_log")
    sb.set_block(-20, 66, 595, "minecraft:stripped_oak_log")
    sb.set_block(-20, 67, 595, "minecraft:stripped_oak_log")
    sb.set_block(-20, 68, 595, "minecraft:oak_slab[type=bottom]")

    # 5. Recessed Launch Cannon Pit at (22, 64, 578)
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            d2 = dx * dx + dz * dz
            if d2 <= 9:
                sb.set_block(22 + dx, 64, 578 + dz, "minecraft:stone_bricks")
                if d2 <= 4:
                    sb.set_block(22 + dx, 64, 578 + dz, "minecraft:black_concrete")
                elif d2 >= 7:
                    sb.set_block(22 + dx, 65, 578 + dz, "minecraft:stone_brick_slab[type=bottom]")
    sb.set_block(22, 64, 578, "minecraft:gold_block")

    # 6. Floating Sky Island high overhead (center 31, 90, 605, radius 6.5)
    icx, iy, icz = 31, 90, 605
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            r = math.hypot(dx, dz)
            if r <= 6.6:
                sb.set_block(icx + dx, iy, icz + dz, "minecraft:grass_block")
                # Tapered rocky floating underside
                depth = int(round((1.0 - r / 7.2) * 5.5)) + 1
                for dy in range(1, depth + 1):
                    blk = "minecraft:dirt" if dy == 1 else "minecraft:stone"
                    sb.set_block(icx + dx, iy - dy, icz + dz, blk)
    # Stone landing pad & Star pedestal in center of Sky Island
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            sb.set_block(icx + dx, iy, icz + dz, "minecraft:smooth_quartz")
    sb.set_block(icx, iy, icz, "minecraft:gold_block")
    # Classic N64 Tree & Red ! Block on the Floating Sky Island
    place_n64_tree(sb, icx + 3, iy + 1, icz - 3, height=5)
    sb.set_block(icx - 3, iy + 3, icz - 2, "mario64_dimension:exclamation_block[red=true,active=true]")
    # Sky Island rim fences on back edge so cannon landings don't slide off!
    for dz in range(-3, 4):
        sb.set_block(icx + 6, iy + 1, icz + dz, "minecraft:oak_fence")
    for dx in range(-3, 4):
        sb.set_block(icx + dx, iy + 1, icz + 6, "minecraft:oak_fence")

    # 7. Wooden Slope + Seesaw Bridge (X = 11..17, Z = 590..611)
    # Stepped wooden slope rising from Y=65 at Z=591 up to Y=69 at Z=599
    for step in range(5):
        sy = 65 + step
        sz = 591 + step * 2
        for x in range(12, 17):
            sb.set_block(x, sy, sz, "minecraft:oak_stairs[facing=south,half=bottom]")
            sb.set_block(x, sy, sz + 1, "minecraft:oak_planks")
            for uy in range(65, sy):
                sb.set_block(x, uy, sz, "minecraft:oak_log" if x in (12, 16) else "minecraft:oak_planks")
                sb.set_block(x, uy, sz + 1, "minecraft:oak_log" if x in (12, 16) else "minecraft:oak_planks")
    # Elevated Seesaw Bridge spanning Z=601..611 at Y=69 (Red Coin #5 at 14, 71, 606!)
    for z in range(601, 612):
        for x in range(12, 17):
            # Slight authentic tilt on the seesaw planks
            tilt = 0 if z == 606 else (0 if z < 606 else 0)
            sb.set_block(x, 69 + tilt, z, "minecraft:spruce_planks" if x in (12, 16) else "minecraft:oak_planks")
    # Central fulcrum axle under seesaw at Z=606
    for y in range(65, 69):
        sb.set_block(12, y, 606, "minecraft:stone_bricks")
        sb.set_block(16, y, 606, "minecraft:stone_bricks")
    for x in range(12, 17):
        sb.set_block(x, 68, 606, "minecraft:stripped_spruce_log")
    # Steps up from seesaw onto the East grassy bluff (Red Coin #6 at 23, 74, 616!)
    for step in range(3):
        sb.fill(16 + step * 2, 69 + step, 611, 17 + step * 2, 69 + step, 614, "minecraft:oak_planks")

    # 8. Bob-omb Mountain + Spiraling Mountain Path + King Bob-omb Summit Arena!
    mcx, mcz = 0, 622
    base_y = 65
    summit_y = 96
    height = summit_y - base_y  # 31 blocks tall!

    # Sculpt the solid grassy mountain body
    for y in range(base_y, summit_y + 1):
        frac = (y - base_y) / float(height)
        radius = 21.5 * (1.0 - frac) + 10.5 * frac
        r_ceil = int(math.ceil(radius)) + 1
        for x in range(mcx - r_ceil, mcx + r_ceil + 1):
            for z in range(mcz - r_ceil, mcz + r_ceil + 1):
                d = math.hypot(x - mcx, z - mcz)
                if d <= radius:
                    # Grass shell on outer 1.4 blocks, dirt/stone inside
                    if y == summit_y:
                        blk = "minecraft:stone_bricks"
                    elif d >= radius - 1.35:
                        blk = "minecraft:grass_block" if (y % 4 != 0 or d >= radius - 0.8) else "minecraft:mossy_cobblestone"
                    elif d >= radius - 2.6:
                        blk = "minecraft:dirt"
                    else:
                        blk = "minecraft:stone"
                    sb.set_block(x, y, z, blk)

    # Carve & pave the smooth Spiraling Mountain Path!
    # Winds clockwise 1.25 full turns from West-South base (-18, 65, 608) up to Summit Gate (0, 96, 611)
    # Parameter t in [0, 1] -> angle from -2.25*pi/2 (SW) around W -> N -> E -> S -> Summit Front Gate (-pi/2)
    num_steps = 360
    start_angle = math.radians(-145.0)
    end_angle = math.radians(-145.0 + 455.0)  # +1.26 turns ending at -50° -> adjust so end is -90° (South/front!)
    end_angle = math.radians(270.0)  # 270 deg = -90 deg = South (0, mcz - r) facing the battlefield!
    start_angle = end_angle - math.radians(460.0)  # -190 deg -> starts at West-North/West ramp cleanly!

    for i in range(num_steps + 1):
        t = i / float(num_steps)
        angle = start_angle + t * (end_angle - start_angle)
        py = int(round(base_y + t * (summit_y - base_y)))
        frac = (py - base_y) / float(height)
        m_radius = 21.5 * (1.0 - frac) + 10.5 * frac
        # Center of path rides cleanly along the mountain shoulder (radius + 0.3)
        path_r = m_radius + 0.4
        px = mcx + math.cos(angle) * path_r
        pz = mcz + math.sin(angle) * path_r

        # Build a comfortable 4-block-wide paved ledge + clear 5 blocks of headroom above it!
        for dr in (-1.6, -0.8, 0.0, 0.8, 1.6):
            for da in (-0.04, 0.0, 0.04):
                rx = int(round(mcx + math.cos(angle + da) * (path_r + dr)))
                rz = int(round(mcz + math.sin(angle + da) * (path_r + dr)))
                # Paved spiral road surface
                road_blk = "minecraft:smooth_sandstone" if abs(dr) < 1.1 else "minecraft:stone_bricks"
                sb.set_block(rx, py, rz, road_blk)
                # Solid stone retaining wall support underneath the outer shoulder
                for sy in range(max(base_y, py - 4), py):
                    if sb.get_block(rx, sy, rz) is None:
                        sb.set_block(rx, sy, rz, "minecraft:stone_bricks" if sy == py - 1 else "minecraft:cobblestone")
                # Clear generous headroom so player never bonks their head climbing!
                for cy in range(py + 1, py + 5):
                    if cy < summit_y or (py >= summit_y - 2):
                        sb.clear_block(rx, cy, rz)

    # Clear entry ramp smoothly at the start of the spiral path so players walk right on from Y=65
    start_px = int(round(mcx + math.cos(start_angle) * 21.8))
    start_pz = int(round(mcz + math.sin(start_angle) * 21.8))
    sb.fill(start_px - 2, 65, start_pz - 3, start_px + 2, 65, start_pz + 3, "minecraft:smooth_sandstone")
    sb.clear_box(start_px - 2, 66, start_pz - 3, start_px + 2, 70, start_pz + 3)

    # Clear visible dirt/sandstone trail connecting central battlefield (0,65,598) to spiral ramp!
    for i in range(28):
        f = i / 27.0
        tx = int(round(-4 * (1 - f) + start_px * f))
        tz = int(round(599 * (1 - f) + (start_pz - 2) * f))
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if sb.get_block(tx + dx, 65, tz + dz) is not None and not (-29 <= tx + dx <= -11 and 586 <= tz + dz <= 604):
                    sb.set_block(tx + dx, 65, tz + dz, "minecraft:dirt_path")

    # Scenic Mid-Mountain Cliff Ledge right beside the spiral path for Red Coin #8 at (14, 81, 631)
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            sb.set_block(14 + dx, 80, 631 + dz, "minecraft:smooth_sandstone")
            sb.clear_box(14 + dx, 81, 631 + dz, 14 + dx, 85, 631 + dz)

    # 9. Mountain Base Shortcut Tunnel (X=-3..3, Z=601..616, Y=65..69) — Red Coin #7 at (0, 67, 610)!
    for z in range(601, 617):
        for x in range(-3, 4):
            sb.set_block(x, 65, z, "minecraft:stone_bricks")
            for y in range(66, 70):
                if abs(x) == 3 and y == 69:
                    sb.set_block(x, y, z, "minecraft:stone_bricks")
                elif abs(x) == 3:
                    sb.set_block(x, y, z, "minecraft:chiseled_stone_bricks" if z % 3 == 0 else "minecraft:stone_bricks")
                else:
                    sb.clear_block(x, y, z)
            sb.set_block(x, 70, z, "minecraft:stone_bricks")
        if z in (604, 610, 615):
            sb.set_block(0, 69, z, "minecraft:lantern[hanging=true]")
    # Tunnel back wall & secret glowing emblem
    sb.fill(-2, 66, 616, 2, 69, 616, "minecraft:stone_bricks")
    sb.set_block(0, 67, 616, "minecraft:gold_block")

    # 10. King Bob-omb's Circular Stone Summit Arena (center 0, 96, 622, radius 10.5)
    for x in range(mcx - 12, mcx + 13):
        for z in range(mcz - 12, mcz + 13):
            d = math.hypot(x - mcx, z - mcz)
            if d <= 10.8:
                # Clear full open sky above summit arena
                sb.clear_box(x, summit_y + 1, z, x, summit_y + 12, z)
                # Decorative checkered stone summit floor + royal red/gold center crest!
                if d <= 2.4:
                    blk = "minecraft:gold_block" if d <= 1.2 else "minecraft:red_concrete"
                elif d >= 9.6:
                    blk = "minecraft:chiseled_stone_bricks"
                else:
                    blk = "minecraft:stone_bricks" if (x + z) % 2 == 0 else "minecraft:polished_andesite"
                sb.set_block(x, summit_y, z, blk)

                # Low rim battlement parapet (leaving wide entry opening on South side X=-3..3, Z < mcz - 8!)
                if 9.7 <= d <= 10.8:
                    in_gateway = (-3 <= x <= 3) and (z < mcz - 7)
                    if not in_gateway:
                        if (x + z) % 2 == 0:
                            sb.set_block(x, summit_y + 1, z, "minecraft:stone_brick_wall")
                        else:
                            sb.set_block(x, summit_y + 1, z, "minecraft:stone_brick_slab[type=bottom]")

    # Royal Summit Gateway Pillars framing the spiral entrance into King Bob-omb's Arena
    for gx in (-4, 4):
        for gy in range(summit_y + 1, summit_y + 5):
            sb.set_block(gx, gy, mcz - 10, "minecraft:quartz_pillar")
        sb.set_block(gx, summit_y + 5, mcz - 10, "minecraft:gold_block")
        sb.set_block(gx, summit_y + 6, mcz - 10, "minecraft:lantern")

    # 11. Blocky N64 Trees & Yellow ! Block in Bob-omb Battlefield
    bb_trees = [
        (-18, 566, 5),
        (17, 565, 5),
        (-22, 578, 4),
        (28, 592, 5),
        (25, 622, 5),
        (-30, 612, 5),
    ]
    for tx, tz, th in bb_trees:
        top_y = 64
        for y in range(78, 60, -1):
            blk = sb.get_block(tx, y, tz)
            if blk is not None and blk[0] == "minecraft:grass_block":
                top_y = y
                break
        place_n64_tree(sb, tx, top_y + 1, tz, height=th)

    # Extra Yellow ! Block on hillside near seesaw
    sb.set_block(20, 74, 613, "mario64_dimension:exclamation_block[red=false,active=true]")

    return sb


def main() -> None:
    out_dir = SCRIPT_DIR.parent / "src" / "main" / "resources" / "data" / "mario64_dimension" / "structures"
    out_dir.mkdir(parents=True, exist_ok=True)

    zones = [
        ("courtyard", build_courtyard),
        ("lobby", build_lobby),
        ("bobomb_battlefield", build_bobomb_battlefield),
    ]

    layout: Dict[str, dict] = {}
    for name, builder_fn in zones:
        sb = builder_fn()
        out_path = out_dir / f"{name}.nbt"
        info = sb.write(str(out_path))
        # Round-trip sanity check with our NBT reader!
        _, parsed = read_nbt_file(str(out_path))
        assert parsed["size"] == info["size"], f"Size mismatch on {name}"
        assert len(parsed["blocks"]) == info["block_count"], f"Block count mismatch on {name}"
        layout[name] = {
            "template": f"mario64_dimension:{name}",
            "origin": info["origin"],
            "size": info["size"],
            "block_count": info["block_count"],
        }
        print(
            f"[SM64 Gen] {name}.nbt -> origin={info['origin']} size={info['size']} "
            f"blocks={info['block_count']:,} palette={len(parsed['palette'])}"
        )

    layout_path = out_dir / "layout.json"
    layout_path.write_text(json.dumps(layout, indent=2) + "\n", encoding="utf-8")
    print(f"[SM64 Gen] Wrote {layout_path}")


if __name__ == "__main__":
    main()
