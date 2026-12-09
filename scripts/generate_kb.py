#!/usr/bin/env python3
"""Deterministic Knowledge Base Generator for ScrubNub Synota's Suite (NeoForge 1.21.1).

Reads live repository files (pack.toml, mods/*.pw.toml, KubeJS stage/boss/compat scripts,
FTB Quests chapters, Shipping Bin trades, Bountiful decrees, worldgen/balance configs,
performance guide, and NF21 handoffs — explicitly EXCLUDING world_audit_1201_to_1211.md
and legacy 1.20.1 handoffs) and regenerates:

    docs/MODPACK_GUIDE_AND_VERITY_KB.md

Formatted with clean `#{1,3}` headings sized for Verity's hybrid RAG chunker
(`oracle-service/app/indexer.py`, max_chars=1500).

Usage:
    python3 scripts/generate_kb.py
    python3 scripts/generate_kb.py --out docs/MODPACK_GUIDE_AND_VERITY_KB.md
"""
from __future__ import annotations

import argparse
import json
import re
import sys
import tomllib
from collections import defaultdict
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent.parent
PACK_DIR = ROOT / "pack"
CONFIG_DIR = PACK_DIR / "config"
KUBEJS_DIR = PACK_DIR / "kubejs"
MODS_DIR = PACK_DIR / "mods"
COMPANION_DIR = ROOT / "companion-mod"
DOCS_DIR = ROOT / "docs"
HANDOFFS_DIR = DOCS_DIR / "handoffs"

COIN_VALUES: dict[str, tuple[int, str]] = {
    "lightmanscurrency:coin_copper": (1, "Copper Coin"),
    "lightmanscurrency:coin_iron": (100, "Silver Coin"),
    "lightmanscurrency:coin_gold": (10_000, "Gold Coin"),
    "lightmanscurrency:coin_emerald": (1_000_000, "Platinum Coin"),
}

KEY_DISPLAY_MAP: dict[str, str] = {
    "key.keyboard.right.bracket": "]",
    "key.keyboard.left.bracket": "[",
    "key.keyboard.left.alt": "Left Alt",
    "key.keyboard.right.alt": "Right Alt",
    "key.keyboard.left.control": "Left Ctrl",
    "key.keyboard.right.control": "Right Ctrl",
    "key.keyboard.left.shift": "Left Shift",
    "key.keyboard.right.shift": "Right Shift",
    "key.keyboard.caps.lock": "Caps Lock",
    "key.keyboard.scroll.lock": "Scroll Lock",
    "key.keyboard.pause": "Pause",
    "key.keyboard.grave.accent": "Grave (~)",
    "key.keyboard.apostrophe": "'",
    "key.keyboard.semicolon": ";",
    "key.keyboard.backslash": "\\",
    "key.keyboard.comma": ",",
    "key.keyboard.period": ".",
    "key.keyboard.equal": "=",
    "key.keyboard.minus": "-",
    "key.keyboard.left": "Left Arrow",
    "key.keyboard.right": "Right Arrow",
    "key.keyboard.up": "Up Arrow",
    "key.keyboard.down": "Down Arrow",
    "key.keyboard.home": "Home",
    "key.keyboard.end": "End",
    "key.keyboard.insert": "Insert",
    "key.keyboard.delete": "Delete",
    "key.keyboard.keypad.add": "Numpad +",
    "key.keyboard.keypad.subtract": "Numpad -",
    "key.keyboard.keypad.multiply": "Numpad *",
    "key.keyboard.keypad.divide": "Numpad /",
    "key.keyboard.keypad.decimal": "Numpad .",
    "key.keyboard.keypad.enter": "Numpad Enter",
    "key.mouse.middle": "Middle Click",
}

# Human-friendly labels for keybindings.txt actions (grouped cleanly for RAG chunks)
KEYBIND_GROUPS: list[tuple[str, list[tuple[str, str]]]] = [
    (
        "Progression, Quests, Skills & Verity AI",
        [
            ("key_key.synota_core.open_skills", "Open Synota Combat Mastery (Roguelike Skills)"),
            ("key_key.puffish_skills.open", "Open Pufferfish Life Skills Tree"),
            ("key_key.ftbquests.quests", "Open FTB Quests & Frontier Guild Market"),
            ("key_key.synota_oracle.talk_to_verity", "Talk to Verity (Push-to-Talk Voice)"),
            ("key_key.corpse.death_history", "Open Corpse Death History"),
            ("key_key.solonion.open_food_book", "Open Spice of Life Food Diversity Book"),
        ],
    ),
    (
        "Combat, Firearms, Magic & Boss Armor",
        [
            ("key_key.epicfight.dodge", "Epic Fight Dodge / Roll"),
            ("key_key.epicfight.lock_on", "Epic Fight Target Lock-On"),
            ("key_key.epicfight.skill_gui", "Epic Fight Skill Book GUI"),
            ("key_key.scguns.reload", "Scorched Guns Reload"),
            ("key_key.scguns.attachments", "Scorched Guns Attachments Bench GUI"),
            ("key_key.irons_spellbooks.spellbook_cast", "Iron's Spells Quick Cast"),
            ("key_key.irons_spellbooks.spell_wheel", "Iron's Spells Spell Wheel"),
            ("key_key.irons_spellbooks.spell_bar_modifier", "Iron's Spells Spell Bar Modifier"),
            ("key_key.ars_nouveau.open_book", "Ars Nouveau Open Spellbook"),
            ("key_key.ars_nouveau.selection_hud", "Ars Nouveau Spell Selection Wheel"),
            ("key_key.ars_nouveau.previous_slot", "Ars Nouveau Previous Spell Slot"),
            ("key_key.ars_nouveau.next_slot", "Ars Nouveau Next Spell Slot"),
            ("key_key.ars_nouveau.head_curio_hotkey", "Ars Nouveau Head Curio Hotkey"),
            ("key_key.cataclysm.ability", "Cataclysm Weapon / Boss Ability"),
            ("key_key.cataclysm.helmet_ability", "Cataclysm Helmet Ability"),
            ("key_key.cataclysm.chestplate_ability", "Cataclysm Chestplate Ability"),
            ("key_key.cataclysm.boots_ability", "Cataclysm Boots Ability"),
            ("key_key.relics.active_abilities_list", "Relics Active Abilities Wheel"),
            ("key_key.spellstoneAbility", "Enigmatic Legacy+ Spellstone Ability"),
            ("key_key.eternal_starlight.switch_crest", "Eternal Starlight Switch Crest"),
        ],
    ),
    (
        "Map, Co-op Voice, Inventory, Accessories & Economy",
        [
            ("key_key.ftbchunks.map", "FTB Chunks World Map"),
            ("key_key.ftbchunks.minimap.zoomIn", "FTB Chunks Minimap Zoom In"),
            ("key_key.ftbchunks.minimap.zoomOut", "FTB Chunks Minimap Zoom Out"),
            ("key_key.ftbchunks.waypoint_manager", "FTB Chunks Waypoint Manager"),
            ("key_key.ftbchunks.toggle_minimap", "FTB Chunks Toggle Minimap"),
            ("key_key.ftbchunks.add_waypoint", "FTB Chunks Quick Add Waypoint"),
            ("key_key.ftbchunks.claim_manager", "FTB Chunks Claim Manager"),
            ("key_key.push_to_talk", "Simple Voice Chat Push-to-Talk"),
            ("key_key.voice_chat", "Simple Voice Chat Menu"),
            ("key_key.mute_microphone", "Simple Voice Chat Mute Microphone"),
            ("key_key.pingwheel.ping_location", "Ping Wheel Ping Location"),
            ("key_key.curios.open.desc", "Open Curios Accessories GUI"),
            ("key_key.aether.open_accessories.desc", "Open Aether Accessories GUI"),
            ("key_key.aether.gravitite_jump_ability.desc", "Aether Gravitite Jump Ability"),
            ("key_key.aether.invisibility_toggle.desc", "Aether Invisibility Cloak Toggle"),
            ("key_key.sophisticatedbackpacks.open_backpack", "Open Equipped Backpack"),
            ("key_key.lightmanscurrency.open_wallet", "Open Coin Wallet"),
            ("key_key.lightmanscurrency.portable_atm", "Open Portable ATM"),
            ("key_key.lightmanscurrency.portable_terminal", "Open Portable Trading Terminal"),
            ("key_key.clientsort.op.sort", "Client Sort Inventory / Chest"),
        ],
    ),
    (
        "Tech Flagships, Storage, Visuals & Diagnostics",
        [
            ("key_key.oritech.augment_screen", "Oritech Cybernetic Augment Screen"),
            ("key_key.justdirethings.key.toggle_tool", "Just Dire Things Toggle Tool Ability"),
            ("key_key.justdirethings.key.toolUI", "Just Dire Things Tool Settings GUI"),
            ("key_key.modern_industrialization.toggle_3x3", "Modern Industrialization Toggle 3x3"),
            ("key_key.modern_industrialization.toggle_flight", "Modern Industrialization Toggle Flight"),
            ("key_key.evilcraft.exaltedCrafting", "EvilCraft Exalted Crafting"),
            ("key_key.silentgear.openItem", "Silent Gear Open Blueprint/Bag"),
            ("key_key.refinedstorage.clear_crafting_grid_matrix_to_network", "Refined Storage 2 Clear Crafting Grid"),
            ("key_key.refinedstorage_quartz_arsenal.open_wireless_crafting_grid", "RS2 Wireless Crafting Grid"),
            ("key_key.occultism.storage_remote", "Occultism Storage Remote"),
            ("key_key.mekanism.module_tweaker", "Mekanism Module Tweaker"),
            ("key_key.mekanism.mode", "Mekanism Tool Mode Switch"),
            ("key_key.mekanism.key_hud", "Mekanism MekaSuit HUD Toggle"),
            ("key_key.mekanism.key_boost", "Mekanism MekaSuit / Jetpack Boost"),
            ("key_iris.keybind.toggleShaders", "Iris Toggle Shaders"),
            ("key_iris.keybind.reload", "Iris Reload Shaders"),
            ("key_iris.keybind.shaderPackSelection", "Iris Shader Pack Selection"),
            ("key_key.cinematiczoom.zoom", "Cinematic Zoom"),
            ("key_key.moreoverlays.lightoverlay.desc", "More Overlays Mob Spawn Light Overlay"),
        ],
    ),
]


def git_short_head() -> str:
    git_dir = ROOT / ".git"
    try:
        if git_dir.is_file():
            txt = git_dir.read_text(encoding="utf-8").strip()
            if txt.startswith("gitdir:"):
                git_dir = (ROOT / txt.split(":", 1)[1].strip()).resolve()
        head_file = git_dir / "HEAD"
        if head_file.is_file():
            head = head_file.read_text(encoding="utf-8").strip()
            if head.startswith("ref:"):
                ref = head.split(":", 1)[1].strip()
                ref_file = git_dir / ref
                if ref_file.is_file():
                    return ref_file.read_text(encoding="utf-8").strip()[:7]
                packed = git_dir / "packed-refs"
                if packed.is_file():
                    for pl in packed.read_text(encoding="utf-8").splitlines():
                        if pl.startswith("#") or " " not in pl:
                            continue
                        sha, rname = pl.split(" ", 1)
                        if rname.strip() == ref:
                            return sha.strip()[:7]
            elif len(head) >= 7:
                return head[:7]
    except Exception:
        pass
    return "unknown"


def fmt_key(raw: str) -> str:
    if not raw or raw == "key.keyboard.unknown":
        return "Unbound"
    mod = ""
    base = raw
    if ":" in raw and raw.rsplit(":", 1)[1] in ("CONTROL", "SHIFT", "ALT"):
        base, m = raw.rsplit(":", 1)
        mod = {"CONTROL": "Ctrl + ", "SHIFT": "Shift + ", "ALT": "Alt + "}[m]
    if base in KEY_DISPLAY_MAP:
        return mod + KEY_DISPLAY_MAP[base]
    if base.startswith("key.keyboard.keypad."):
        return mod + "Numpad " + base.split(".")[-1].upper()
    if base.startswith("key.keyboard."):
        tok = base[len("key.keyboard."):]
        if len(tok) == 1:
            return mod + tok.upper()
        if re.fullmatch(r"f\d+", tok):
            return mod + tok.upper()
        return mod + tok.replace(".", " ").title()
    return mod + base


def load_pack_meta() -> dict[str, Any]:
    pack_toml = tomllib.loads((PACK_DIR / "pack.toml").read_text(encoding="utf-8"))
    pw_files = sorted(MODS_DIR.glob("*.pw.toml"))
    local_jars = sorted(MODS_DIR.glob("*.jar"))
    mods: list[dict[str, str]] = []
    seen_fn: set[str] = set()
    client_count = 0
    both_count = 0
    server_count = 0
    for pw in pw_files:
        d = tomllib.loads(pw.read_text(encoding="utf-8"))
        fn = str(d.get("filename", ""))
        side = str(d.get("side", "both"))
        name = str(d.get("name", pw.stem))
        if fn and fn in seen_fn:
            continue
        if fn:
            seen_fn.add(fn)
        mods.append({"slug": pw.stem, "name": name, "filename": fn, "side": side})
        if side == "client":
            client_count += 1
        elif side == "server":
            server_count += 1
        else:
            both_count += 1
    for lj in local_jars:
        mods.append({"slug": lj.stem, "name": lj.stem, "filename": lj.name, "side": "both"})
        both_count += 1

    return {
        "name": pack_toml.get("name", "ScrubNub Synota's Suite"),
        "version": pack_toml.get("version", "1.0.0-nf21"),
        "mc": pack_toml.get("versions", {}).get("minecraft", "1.21.1"),
        "neoforge": pack_toml.get("versions", {}).get("neoforge", "21.1.268"),
        "total_manifests": len(pw_files) + len(local_jars),
        "unique_mods": len(mods),
        "both_count": both_count,
        "client_count": client_count,
        "server_count": server_count,
        "mods": mods,
    }


def load_keybindings() -> dict[str, str]:
    kb: dict[str, str] = {}
    p = CONFIG_DIR / "defaultoptions" / "keybindings.txt"
    if p.exists():
        for raw in p.read_text(encoding="utf-8", errors="ignore").splitlines():
            line = raw.strip()
            if not line or line.startswith("#") or ":" not in line:
                continue
            k, v = line.split(":", 1)
            kb[k] = v
    return kb


def load_stage_constants() -> dict[str, Any]:
    p = KUBEJS_DIR / "server_scripts" / "00_stage_constants.js"
    txt = p.read_text(encoding="utf-8", errors="ignore") if p.exists() else ""
    labels = dict(re.findall(r"^\s*([a-z0-9_]+):\s*'([^']+)'", txt, re.M))
    # Unescape JS \'
    labels = {k: v.replace("\\'", "'") for k, v in labels.items()}
    party_block = re.search(r"SYNOTA_PARTY_STAGES\s*=\s*\[([\s\S]*?)\]", txt)
    party_stages = re.findall(r"'([a-z0-9_]+)'", party_block.group(1)) if party_block else []
    return {"labels": labels, "party_stages": party_stages}


def load_quest_chapters() -> list[dict[str, Any]]:
    chapters: list[dict[str, Any]] = []
    qdir = CONFIG_DIR / "ftbquests" / "quests" / "chapters"
    for p in sorted(qdir.glob("*.snbt")):
        txt = p.read_text(encoding="utf-8", errors="ignore")
        tm = re.search(r'^\ttitle:\s*"([^"]+)"', txt, re.M)
        om = re.search(r"^\torder_index:\s*(\d+)", txt, re.M)
        title = (tm.group(1) if tm else p.stem).replace("\\\\&", "&").replace("\\&", "&")
        order = int(om.group(1)) if om else 99
        # Count quest objects inside quests: [ ... ]
        q_block = txt.split("\tquests: [", 1)[1] if "\tquests: [" in txt else ""
        qcount = len(re.findall(r"^\t\t\{\n", q_block, re.M))
        chapters.append({"file": p.name, "stem": p.stem, "title": title, "order": order, "quests": qcount})
    return chapters


def load_shipping_bin() -> dict[str, Any]:
    trades_dir = KUBEJS_DIR / "data" / "shippingbin" / "trades"
    trades: list[dict[str, Any]] = []
    for p in sorted(trades_dir.glob("*.json")):
        d = json.loads(p.read_text(encoding="utf-8"))
        out = d.get("output", {})
        out_id = out.get("id") or out.get("item")
        if out_id not in COIN_VALUES:
            continue
        coin_val, coin_label = COIN_VALUES[out_id]
        out_cnt = int(out.get("count", 1))
        in_cnt = max(1, int(d.get("input", {}).get("count", 1)))
        item_id = d.get("input", {}).get("ingredient", {}).get("item", "")
        if not item_id:
            continue
        trades.append(
            {
                "file": p.name,
                "item": item_id,
                "in_cnt": in_cnt,
                "out_cnt": out_cnt,
                "coin_id": out_id,
                "coin_label": coin_label,
                "total_copper": coin_val * out_cnt,
                "unit_copper": (coin_val * out_cnt) / in_cnt,
            }
        )
    by_coin: dict[str, int] = defaultdict(int)
    for t in trades:
        by_coin[t["coin_label"]] += 1
    by_item = {t["item"]: t for t in trades}
    return {"total": len(trades), "by_coin": dict(by_coin), "by_item": by_item, "trades": trades}


def load_worldgen_and_balance() -> dict[str, Any]:
    tectonic = json.loads((CONFIG_DIR / "tectonic.json").read_text(encoding="utf-8"))
    tb = tomllib.loads((CONFIG_DIR / "terrablender.toml").read_text(encoding="utf-8"))
    bwg = json.loads((CONFIG_DIR / "biomeswevegone" / "world_generation.json").read_text(encoding="utf-8"))
    ws = tomllib.loads((CONFIG_DIR / "waystones-common.toml").read_text(encoding="utf-8"))
    scguns = tomllib.loads((CONFIG_DIR / "scguns-common.toml").read_text(encoding="utf-8"))
    fog = json.loads((CONFIG_DIR / "ambientfog" / "biome_fog.json").read_text(encoding="utf-8"))

    # Powah JSON5 quick extraction (thermo nitro & reactor nitro)
    powah_txt = (CONFIG_DIR / "powah.json5").read_text(encoding="utf-8")
    thermo_blk = re.search(r"thermo_generators\s*:\s*\{[\s\S]*?nitro\s*:\s*(\d+)", powah_txt)
    reactor_blk = re.search(r"reactors\s*:\s*\{[\s\S]*?nitro\s*:\s*(\d+)", powah_txt)

    biome_tiers: dict[int, int] = {}
    for t in range(5):
        bp = KUBEJS_DIR / "data" / "synota" / "tags" / "worldgen" / "biome" / f"biome_tier_{t}.json"
        if bp.exists():
            biome_tiers[t] = len(json.loads(bp.read_text(encoding="utf-8")).get("values", []))

    struct_tiers: dict[int, int] = {}
    for t in range(1, 5):
        sp = COMPANION_DIR / "src" / "main" / "resources" / "data" / "synota" / "tags" / "worldgen" / "structure" / f"tier_{t}.json"
        if sp.exists():
            struct_tiers[t] = len(json.loads(sp.read_text(encoding="utf-8")).get("values", []))

    disc_java = (COMPANION_DIR / "src" / "main" / "java" / "com" / "synota" / "core" / "progression" / "StructureDiscoveryHandler.java").read_text(encoding="utf-8")
    banner_count = len(re.findall(r'EXACT_LANDMARKS\.put\s*\(', disc_java))

    hm_path = KUBEJS_DIR / "data" / "synota" / "tags" / "item" / "hearty_meals.json"
    hearty_meals_count = len(json.loads(hm_path.read_text(encoding="utf-8")).get("values", [])) if hm_path.exists() else 0

    decree_dir = KUBEJS_DIR / "data" / "bountiful" / "bounty_decrees" / "bountiful"
    decrees = sorted(p.stem for p in decree_dir.glob("*.json")) if decree_dir.exists() else []

    desc_path = KUBEJS_DIR / "assets" / "synota_item_descriptions" / "lang" / "en_us.json"
    item_desc_count = len(json.loads(desc_path.read_text(encoding="utf-8"))) if desc_path.exists() else 0

    boss_anti = (KUBEJS_DIR / "server_scripts" / "05_compat_boss_anti_cheese.js").read_text(encoding="utf-8", errors="ignore")
    boss_count = len(set(re.findall(r"['\"]([a-z0-9_]+:[a-z0-9_]+)['\"]", boss_anti.split("BOSS_IDS", 1)[1].split("]", 1)[0]))) if "BOSS_IDS" in boss_anti else 33

    disabled_bwg = [k for k, v in sorted(bwg.get("biomes", {}).items()) if v is False]

    return {
        "tectonic": tectonic,
        "terrablender": tb,
        "disabled_bwg": disabled_bwg,
        "waystones_chunks": ws.get("worldGen", {}).get("chunksBetweenWildWaystones", 32),
        "scguns_grief": scguns.get("common", {}).get("gameplay", {}).get("griefing", {}),
        "scguns_raids": scguns.get("common", {}).get("raids", {}),
        "fog_biomes": len(fog.get("biomes", {})),
        "powah_thermo_nitro": int(thermo_blk.group(1)) if thermo_blk else 1400,
        "powah_reactor_nitro": int(reactor_blk.group(1)) if reactor_blk else 64000,
        "biome_tiers": biome_tiers,
        "struct_tiers": struct_tiers,
        "banner_count": banner_count,
        "hearty_meals_count": hearty_meals_count,
        "decrees": decrees,
        "item_desc_count": item_desc_count,
        "boss_count": boss_count,
    }


def categorize_mods(mods: list[dict[str, str]]) -> dict[str, list[str]]:
    rules: list[tuple[str, tuple[str, ...]]] = [
        (
            "Synota Custom Core & Verity Oracle",
            ("synota_core", "synota_oracle"),
        ),
        (
            "Tech, Industrial Automation, Power & Storage",
            (
                "mekanism", "oritech", "modern-industrialization", "extended-industrialization", "tesseract",
                "just-dire-things", "powah", "toms-storage",
                "ender-io", "industrial-foregoing", "refined-storage", "extradisks",
                "extrastorage", "rsinfinitybooster", "cable-tiers", "quartz-arsenal",
                "functional-storage", "flux-networks", "compact-machines", "productive-metalworks",
                "silent-gear", "sgearmetalworks", "laserio", "hostile-neural-networks",
                "productivebees", "sophisticated-backpacks", "sophisticated-storage", "trashslot",
            ),
        ),
        (
            "Magic, Alchemy, Relics & Enchanting",
            (
                "ars-nouveau", "ars-elemental", "ars-additions", "ars-ocultas", "irons-spells",
                "irons-gems", "cataclysm-spellbooks", "hexerei", "natures-aura", "evilcraft",
                "occultism", "malum", "forbidden-arcanus", "reliquary", "relics", "artifacts",
                "reliquified", "enigmatic-legacy", "apothic-enchanting", "easymagic", "easyanvils",
                "enchantment-descriptions", "curios", "accessories",
            ),
        ),
        (
            "Combat, Bosses, Weapons & RPG Skills",
            (
                "epic-fight", "weapons-of-miracles", "womplus", "ef-extended", "efweaponscompat",
                "simply-swords", "scorched-guns", "orbital-railgun", "cataclysm", "mowzies-mobs",
                "bosses-of-mass-destruction", "block-factorys-bosses", "born-in-chaos",
                "puffish-skills", "pufferfish", "astages", "ftb-quests", "bountiful",
                "lightmans-currency", "shipping-bin", "wares", "loot-beams", "not-enough-trials",
            ),
        ),
        (
            "Dimensions, Worldgen, Biomes & Structures",
            (
                "aether", "deep-aether", "eternal-starlight", "tectonic", "terralith", "incendium",
                "nullscape", "oh-the-biomes", "geophilic", "terraphilic", "terrablender",
                "lithostitched", "dungeons-and-taverns", "when-dungeons-arise", "explorify",
                "structory", "valhelsia-structures", "towers-of-the-wild", "yungs", "ctov",
                "caverns-and-chasms", "naturalist", "streams-reflowing", "waystones", "lootr",
                "explorers-compass", "hybrid-aquatic", "hybrid-api", "tide", "small-ships", "smallships",
            ),
        ),
        (
            "Culinary, Farming & Homestead QoL",
            (
                "farmers-delight", "brewin-and-chewin", "aethers-delight", "my-nethers-delight",
                "ends-delight", "hands-on-delight", "crabbers-delight", "oceans-delight", "beachparty",
                "spice-of-life", "sol-onion", "carry-on",
                "supplementaries", "framedblocks", "chipped", "dusty-decorations", "trading-post",
                "universal-bone-meal", "visual-workbench", "corpse", "simple-voice-chat",
                "voice-chat", "ping-wheel", "ftb-chunks", "ftb-teams",
                "akashic-tome", "reap-mod", "cleardespawn", "neruina", "notenoughrecipebook",
            ),
        ),
        (
            "Rendering, Shaders, Voxy LODs, Audio & Performance",
            (
                "sodium", "iris", "roxy", "voxy", "lithium", "c2me", "scalablelux", "modernfix",
                "ferritecore", "alltheleaks", "servercore", "chunky", "chunk-sending", "packet-fixer",
                "fastsuite", "fastworkbench", "fastfurnace", "alternate-current", "let-me-despawn",
                "clumps", "spark", "moreculling", "immediatelyfast", "entityculling", "badoptimizations",
                "dynamic-fps", "lambdynamiclights", "atmospherics", "celestia", "particular",
                "subtle-effects", "cave-dust", "make-bubbles-pop", "explosive-enhancement",
                "weather-glass", "ambient-sounds", "sound-physics", "presence-footsteps", "cool-rain",
                "item-descriptions", "equipment-compare", "legendary-tooltips", "invmove", "blur",
                "entity-texture-features", "entity-model-features", "status-effect-bars",
                "fancymenu", "tips", "ding", "catalogue", "better-advancements", "screenshot-viewer",
                "seamless", "yungs-menu-tweaks", "bad-wither-no-cookie",
            ),
        ),
    ]
    buckets: dict[str, list[str]] = {label: [] for label, _ in rules}
    for m in mods:
        slug_l = m["slug"].lower()
        name_l = m["name"].lower()
        # Check Culinary before Dimensions so aethers-delight stays in Culinary, not Dimensions!
        ordered_rules = [rules[0], rules[1], rules[2], rules[3], rules[5], rules[4], rules[6]]
        for label, keys in ordered_rules:
            if any(k in slug_l or k in name_l for k in keys):
                buckets[label].append(m["name"])
                break
    return {k: sorted(set(v)) for k, v in buckets.items()}


def generate_markdown() -> str:
    head = git_short_head()
    pack = load_pack_meta()
    kb = load_keybindings()
    stages = load_stage_constants()
    chapters = load_quest_chapters()
    sbin = load_shipping_bin()
    wb = load_worldgen_and_balance()
    mod_cats = categorize_mods(pack["mods"])

    mainline_chapters = sorted([c for c in chapters if c["stem"].startswith("tier_")], key=lambda x: x["order"])
    market_chapters = sorted([c for c in chapters if c["stem"].startswith(("frontier_guild_market", "market_"))], key=lambda x: x["order"])
    side_chapters = sorted([c for c in chapters if c["stem"].startswith(("guild_handbook", "side_"))], key=lambda x: x["stem"])
    total_quests = sum(c["quests"] for c in chapters)

    tect_b = wb["tectonic"].get("biomes", {})
    tect_c = wb["tectonic"].get("continents", {})
    tect_g = wb["tectonic"].get("global_terrain", {})
    tb_gen = wb["terrablender"].get("generation_settings", {})

    lines: list[str] = []
    w = lines.append

    # Header (crisp, live metadata for players & Verity RAG)
    w(f"# {pack['name']} — Complete Player Guide & Verity Knowledge Base")
    w("")
    w(f"> **Auto-Generated by:** `python3 scripts/generate_kb.py` *(re-run cleanly after content/config updates; never hand-edit)*")
    w(f"> **Pack Version:** `{pack['version']}` · **Minecraft:** `{pack['mc']}` · **NeoForge:** `{pack['neoforge']}` · **Java:** `21`")
    w(f"> **Repo Commit:** `neoforge-1.21.1` @ `{head}` · **Active Mod Stack:** `{pack['unique_mods']}` unique mods (`{pack['both_count']}` gameplay/server-synced + `{pack['client_count']}` client-only visuals/QoL)")
    w("")
    w("---")
    w("")

    # Section 1 — Pack Identity & Platform Architecture
    w("## 1. Pack Identity, Platform Rules & Core Pillars")
    w("")
    w("### 1.1 Overview & Design Vision")
    w(f"{pack['name']} (**Synota 2.0**, Minecraft `{pack['mc']}` / NeoForge `{pack['neoforge']}`) is a co-op RPG adventure, exploration, and dual-lane Tech + Magic progression modpack built around **6 structured Team Tiers (Tier 0 → Tier 5)**.")
    w("- **Shared Party World Tiers:** Every player in an FTB Teams party shares World Tier unlocks (`tier_0_homestead` through `tier_5_convergence`) and Boss kills automatically (`synota_core` + `AStages`).")
    w("- **Personal Tech & Magic Specialization:** Players individually specialize down **Tech (`tech_t1` → `tech_t4`)**, **Magic (`magic_t1` → `magic_t4`)**, or hybrid Magitech lanes while still playing together seamlessly.")
    w("- **Soft-Loot Gear Philosophy:** Finding high-tier loot in dungeons or from teammates is always exciting — you can pick it up, inspect its stats, and stash it in chests, but **equipping, attacking, or crafting** with it requires reaching its required World Tier.")
    w("- **Zero Kinetic / Channel Bloat:** Synota 2.0 is built natively around NeoForge 1.21.1's high-FPS industrial and arcane stack (**Productive Metalworks, Silent Gear, Powah!, Oritech, Just Dire Things, Modern Industrialization, Ender IO 8, Industrial Foregoing, Refined Storage 2, Functional Storage, Compact Machines, Mekanism 10.7** + **Ars Nouveau/Elemental/Additions/Ocultas, Iron's Spells + Jewelry, Cataclysm: Spellbooks, Hexerei, Nature's Aura, EvilCraft, Occultism, Malum, Forbidden & Arcanus, Reliquary, Enigmatic Legacy+**) — intentionally omitting rotational Create contraptions and channel-based AE2.")
    w("")

    w("### 1.2 Essential First-5-Minutes Quickstart")
    w("1. Press **`N`** to open **FTB Quests**, read the **Frontier Guild Handbook**, and follow **Tier 0: Primitive Homestead**.")
    w("2. Press **`M`** for the **FTB Chunks World Map**, **`Numpad .`** to drop a waypoint, and **`Numpad Enter`** for **FTB Chunks** land claiming and chunk-loading (the FTB Chunks minimap is active in the top-right corner).")
    w("3. Press **`K`** for **Synota Combat Mastery** (roguelike 3-choice perks every level across Melee, Ranged, Magic, and Defense) and **`P`** for **Pufferfish Life Skills** (13-level specialization trees: Mining & Metallurgy, Farming & Homestead, and Exploration & Pathfinding).")
    w("4. Hold **`]`** (Right Bracket) to speak directly to **Verity**, your in-game AI companion (or type `/ask <question>` / `Verity, ...` in chat — Verity reads your exact biome, looked-at block/boss, and progression stage!).")
    w("5. Hold **`Ctrl`** over any item to read concise **Item Descriptions** (`" + f"{wb['item_desc_count']:,}" + "` custom curated tooltips!) and hold **`Shift`** to compare equipment side-by-side (`Equipment Compare`).")
    w("")

    # Section 2 — Curated Zero-Conflict Default Keybindings
    w("## 2. Curated Zero-Conflict Default Keybindings")
    w("")
    w("Fresh installs receive all curated bindings automatically via **Default Options** (`pack/config/defaultoptions/keybindings.txt`). Existing local instances can refresh bindings with `./scripts/sync.sh --apply-keybinds`.")
    w("")
    for grp_name, entries in KEYBIND_GROUPS:
        w(f"### 2.{KEYBIND_GROUPS.index((grp_name, entries)) + 1} {grp_name}")
        w("")
        w("| Action | Default Key |")
        w("| :--- | :---: |")
        for k_id, label in entries:
            val = kb.get(k_id, "key.keyboard.unknown")
            if val != "key.keyboard.unknown":
                w(f"| {label} | `{fmt_key(val)}` |")
        w("")
    w("- **Tooltip & Modifier Hotkeys:** Hold **`Ctrl`** = Item Descriptions tooltip · Hold **`Shift`** = Equipment Compare side-by-side preview · **`R`** / **`U`** inside JEI = Recipe / Uses (GUI-only, zero conflict with Scorched Guns Reload `R`, Attachments `Page Down`, Ping Wheel `U`, or Shaders Toggle `F8`).")
    w("")

    # Section 3 — Tiers 0-5 Roadmap & Dual-Lane Tech/Magic Progression
    w("## 3. Tiers 0–5 Progression Roadmap & Dual-Lane Architecture")
    w("")
    w("### 3.1 Canonical Stages (`00_stage_constants.js`)")
    w("- **Party-Shared World Tiers:** " + ", ".join(f"`{s}` ({stages['labels'].get(s, s)})" for s in stages["party_stages"] if s.startswith("tier_")) + ".")
    w("- **Party-Shared Boss Flags:** " + ", ".join(f"`{s}`" for s in stages["party_stages"] if s.startswith("boss_")) + ".")
    w("- **Personal Tech Stages:** `tech_t1_foundry` → `tech_t2_industrial` → `tech_t3_logistics` → `tech_t4_quantum`.")
    w("- **Personal Magic Stages:** `magic_t1_initiate` → `magic_t2_botanical` → `magic_t3_occult` → `magic_t4_archmage`.")
    w("- **Curios Slot Unlocks:** `curios_slot_t1`, `curios_slot_t2`, `curios_slot_t4` (+1 accessory slot per milestone).")
    w("")

    w("### 3.2 Tier 0 & Tier 1 — Homestead, Forges & Frontier Awakening")
    w("- **Tier 0 (`tier_0_homestead`):** Wood/Stone/Flint/Copper starter tools, Vanilla Bows/Crossbows/Shields, Farmer's Delight cooking pot/skillet, Sophisticated Backpacks (basic), Shipping Bin, Bountiful Board, Diorama Map, Waystones, Functional Storage basic drawers, and Apothic Enchanting basic shelves.")
    w("- **Tier 1 (`tier_1_frontier`) Unlock:** Complete Tier 0 homestead milestones.")
    w("  - **Tech I (`tech_t1_foundry`):** **Productive Metalworks** smeltery foundry (`*_foundry_controller`, casting table/basin), **Silent Gear + Silent Gear Metalworks** custom alloy tools/casts, **Just Dire Things** Tier 1 Primogel Goo (`gooblock_tier1`), **Scorched Guns** Tier 1 workbench/flintlocks/scrap firearms, and **Mekanism Tools** (Bronze/Lapis/Iron Paxel).")
    w("  - **Magic I (`magic_t1_initiate`):** **Ars Nouveau** Apprentice Spellbook & Imbuement Chamber, **Iron's Spells 'n Spellbooks** Scroll Forge & Iron/Copper Spellbooks, **Iron's Gems 'n Jewelry** Jewelcrafting Station, **Hexerei** Mixing Cauldron & Dipper, and **Simply Swords** Iron/Gold weaponry.")
    w("  - **Tier 1 Boss Gate → Tier 2:** Defeat any Frontier Guardian (**Ferrous Wroughtnaut**, **Void Blossom**, **Umvuthi**, or **Frostmaw**) to earn **`synota:frontier_boss_trophy`** + **`boss_t1_frontier_slain`** and unlock **`tier_2_sky_and_steel`** + `+1 Curios Slot` (`curios_slot_t1`). (Note: Dead King is a Tier 3 boss.)")
    w("")

    w("### 3.3 Tier 2 — Sky & Steel (The Aether, Deep Aether & Early Industrialization)")
    w("- **Dimension Unlock:** **The Aether** & **Deep Aether** (Glowstone + Water Bucket portal) + Vanilla **Trial Chambers** & **Not Enough Trials**.")
    w("- **Tech II (`tech_t2_industrial`):** **Oritech** Tier 1–2 multiblocks & Biosteel, **Modern Industrialization** Bronze/Steel Steam Age (`forge_hammer`, steam boilers/macerators/compressors), **Just Dire Things** Ferricore & Blazegold (`gooblock_tier2`), **Powah!** Starter/Basic/Hardened generators & Energizing Orb, **Compact Machines** personal pocket rooms, **Scorched Guns** brass/clockwork firearms (`cog_chambers`, `osgood_lab`), **Simply Swords** Diamond & Runic weapons, and **Mekanism Tools** Steel/Diamond Paxel.")
    w("- **Magic II (`magic_t2_botanical`):** **Nature's Aura** (`infused_iron`, `sky_ingot`, Natural Altar), **Ars Elemental** (elemental foci, bangles, spell armor), **Ars Additions** (Arcane Library, Nexus Tower), **Brewin' and Chewin'** Keg fermenting & aged cheeses, **Reliquified Artifacts** & **Relics** leveling, and **`synota:magic_proof_t2`** (crafted with `naturesaura:infused_iron` + `naturesaura:sky_ingot` + Ars Nouveau source materials).")
    w("- **Tier 2 Boss Gate → Tier 3:** Conquer the Aether Gold Dungeon (**`aether:sun_spirit`**) for **`synota:sun_spirit_trophy`** + **`boss_t2_sun_spirit_slain`** to unseal the **Nether Portal** and unlock **Tier 3: Scorched Depths** (`tier_3_scorched_depths`)!")
    w("")

    w("### 3.4 Tier 3 — Scorched Depths (Incendium Nether, Eternal Starlight & Mid-Tier Networks)")
    w("- **Dimension Unlocks:** **The Nether** (overhauled by **Incendium** + **YUNG's Better Nether Fortresses**) and **Eternal Starlight** (portal built with Starlight ruins / Seeking Eye).")
    w("- **Tech III (`tech_t3_logistics`):** **Ender IO 8** (Alloy Smelter, SAG Mill, Conduits — note: Ender IO machines require a Capacitor installed!), **Refined Storage 2** (+ Quartz Arsenal wireless grid, Cable Tiers, Extra Disks/Storage, RS Infinity Booster), **Industrial Foregoing** (Latex, Dissolution Chamber, Mob Crusher, Laser Drill), **Hostile Neural Networks** (Simulation Chamber & Loot Fabricator), **LaserIO**, **Flux Networks** wireless FE, **Powah!** Blazing/Niotic, **Modern Industrialization** LV/MV Electric Age, **Oritech** Energite/Fluxite/Prometheum, **Just Dire Things** Celestigem (`gooblock_tier3`), and **Simply Swords** Netherite + Unique boss blades.")
    w("- **Magic III (`magic_t3_occult`):** **Occultism** (Spirit Fire, Pentacles, Djinn/Marid miners, Dimensional Storage Matrix), **Malum** (Spirit Altar, Soul Stained Steel, Runewood/Soulwood rites), **Iron's Spells** Gold/Diamond Spellbooks & Cataclysm: Spellbooks mid-tier staves, **Reliquary** charms/pedestals, and **Enigmatic Legacy+** (`enigmaticlegacyplus:cursed_ring` & Spellstones).")
    w("- **Tier 3 Boss Gate → Tier 4:** Slay **Ignis** (Burning Arena) or **Netherite Monstrosity** (Soul Blacksmith) for **`synota:nether_lord_trophy`** + **`boss_t3_nether_lord_slain`** AND complete Tech III (`tech_t3_logistics`) or Magic III (`magic_t3_occult`) Proof to unseal **The End** (`tier_4_void_mastery`). (Note: Tier 3 does not award a Curios slot — slots unlock at T1→T2, T2→T3, and T4→T5.)")
    w("")

    w("### 3.5 Tier 4 & Tier 5 — Void Mastery & Magitech Convergence")
    w("- **Tier 4 (`tier_4_void_mastery`) — The End (`Nullscape` + `YUNG's Better End Island`) & Apex Citadels:**")
    w("  - **Tech IV (`tech_t4_quantum`):** **Mekanism 10.7** (`mekanism:steel_casing` bridged via `enderio:dark_steel_ingot` + `oritech:prometheum_ingot`, `mekanism:alloy_atomic`, Fission/Fusion Reactors, Polonium/Plutonium, QIO, MekaSuit), **Powah!** Spirited/Nitro, **Modern Industrialization** HV/EV/Nuclear, **Oritech** Particle Accelerator & Atomic Forge, **Just Dire Things** Eclipse Alloy (`gooblock_tier4`), **Productive Bees** endgame alloy bees, and **Orbital Railgun**.")
    w("  - **Magic IV (`magic_t4_archmage`):** **EvilCraft** (Blood Infuser, `evilcraft:bowl_of_promises_tier3`, Exalted Crafting), **Forbidden & Arcanus** (Hephaestus Forge Tiers 1–5, Draco Arcanus, Eternal Stella), **Nature's Aura** (`naturesaura:depth_ingot`), **Ars Elemental** (`ars_elemental:mark_of_mastery`), **Cataclysm: Spellbooks** apex boss spells, and **`synota:magic_proof_t4`** (combining `evilcraft:bowl_of_promises_tier3`, `ars_elemental:mark_of_mastery`, and `naturesaura:depth_ingot`).")
    w("  - **Tier 4 Boss Gate → Tier 5:** Conquer 2+ Tier 4 Cataclysm Guardians (**Ender Guardian**, **The Harbinger**, **The Leviathan**, **Ancient Remnant**, **Maledictus**, or **Scylla**) for `2x` **`synota:void_guardian_trophy`** + **`boss_t4_guardians_slain`** AND Tech IV or Magic IV Proof to unlock Tier 5 + `+1 Curios Slot` (`curios_slot_t4`).")
    w("- **Tier 5 (`tier_5_convergence`) — Magitech Convergence Endgame:**")
    w("  - Craft **`synota:convergence_catalyst`** by fusing **`synota:tech_proof_t4`** + **`synota:magic_proof_t4`** with Antimatter (`mekanism:pellet_antimatter`), Quantum components (`modern_industrialization:quantum_*`), and Apex Arcane artifacts to unlock Creative-adjacent apex gear (`modern_industrialization:quantum_sword`, RS2 Infinite/Dimension Cards, Orbital Railgun, MekaSuit Endgame).")
    w("")

    # Section 4 — FTB Quests Directory
    w("## 4. FTB Quests & Compendium Directory")
    w("")
    w(f"Press **`N`** to open FTB Quests — **`{len(chapters)}` chapters** totaling **`{total_quests}` quests** across Mainline Progression, Side Guides, Gear Compendiums, and the 3-chapter Frontier Guild Market:")
    w("")
    w("| Category | Chapter Title | Quest Count |")
    w("| :--- | :--- | :---: |")
    for c in mainline_chapters:
        w(f"| Mainline Progression | {c['title']} (`{c['file']}`) | `{c['quests']}` |")
    for c in side_chapters:
        w(f"| Handbook / Side / Compendium | {c['title']} (`{c['file']}`) | `{c['quests']}` |")
    for c in market_chapters:
        w(f"| Frontier Guild Market | {c['title']} (`{c['file']}`) | `{c['quests']}` |")
    w("")

    # Section 5 — Worldgen, All 5 Dimensions, Biomes & Structures
    w("## 5. Worldgen, All 5 Dimensions, Biomes & Structures")
    w("")
    w("### 5.1 Continental Climate Scale & Overworld Generation")
    w(f"- **Tectonic (`pack/config/tectonic.json`):** `temperature_scale: {tect_b.get('temperature_scale', 0.25)}`, `vegetation_scale: {tect_b.get('vegetation_scale', 0.25)}`, `continents_scale: {tect_c.get('continents_scale', 0.18)}`, `ocean_offset: {tect_c.get('ocean_offset', -0.55)}`, `max_y: {tect_g.get('max_y', 640)}`, `vertical_scale: {tect_g.get('vertical_scale', 1.5)}`, underground rivers & river lanterns enabled. Broad climate belts prevent deserts from touching glaciers and create sweeping Voxy vistas.")
    w(f"- **TerraBlender (`pack/config/terrablender.toml`):** `overworld_region_size = {tb_gen.get('overworld_region_size', 5)}` (expanded from 3 so **Terralith** + **Oh The Biomes We've Gone** regions form cohesive mountain chains and valleys rather than small patchwork squares).")
    w(f"- **OTBWG Disabled Biomes:** {', '.join(f'`{b}`' for b in wb['disabled_bwg']) or 'None'} (disabled to preserve grounded fantasy aesthetics).")
    w(f"- **Waystones Spacing:** `chunksBetweenWildWaystones = {wb['waystones_chunks']}` (`{int(wb['waystones_chunks']) * 16}` blocks minimum between wild Waystones).")
    w("- **Geophilic + Terraphilic + Streams Reflowing:** Adds natural boulders, fallen logs, wildflowers, and flowing river channels across Overworld terrain.")
    w("")

    w("### 5.2 All 5 Dimensions & Biome Tier Scaling")
    bt = wb["biome_tiers"]
    w("Hostile mob HP/damage scaling, Tier 0 natural hostile spawn blocking, dungeon chest coin tiers, and Biome Discovery Banners read authoritatively from `#synota:biome_tier_0..4`:")
    w(f"- **Tier 0 — Safe Homestead (`{bt.get(0, 0)}` biomes, ZERO natural hostile spawns):** Temperate plains, forests, meadows, rivers, beaches, cherry groves, OTBWG pastoral biomes including **Allium Shrubland / Allium Fields** (`biomeswevegone:allium_shrubland`), **Hybrid Aquatic** coastal coral reefs/seagrass/tide pools, and **Compact Machines** pocket rooms.")
    w(f"- **Tier 1 — The Frontier (`{bt.get(1, 0)}` biomes):** Deserts, taigas, swamps, badlands, jungles, dark forests, dripstone caves, deep oceans (`deep_ocean`, `deep_lukewarm_ocean`, `hybrid_aquatic:deep_coral_reef`), Ars Elemental Archwood, Hexerei Willow Swamp.")
    w(f"- **Tier 2 — Sky & High Peaks (`{bt.get(2, 0)}` biomes):** **The Aether** & **Deep Aether**, jagged/frozen/stony peaks, Terralith Skylands, Glacial/Thermal Caves, and **Hybrid Aquatic** Abyssal Trenches & Sulfuric Caves (`hybrid_aquatic:whale_fall`).")
    w(f"- **Tier 3 — Scorched Depths & Starlight (`{bt.get(3, 0)}` biomes):** **The Nether** (**Incendium**), **Eternal Starlight** (all 23 starlight biomes), plus Overworld **Deep Dark**, Volcanic Crater/Peaks, Caldera, Mantle Caves, and EvilCraft Degraded Wastes.")
    w(f"- **Tier 4 — The Outer Void (`{bt.get(4, 0)}` biomes):** **The End** (**Nullscape** Crystal Peaks, Shadowlands, Void Barrens, End Highlands/Midlands).")
    w("")

    w("### 5.3 Structure Tiers, Valheim-Style Discovery Banners & Boss Anti-Cheese")
    st = wb["struct_tiers"]
    w(f"- **Tagged Adventure Structures (`#synota:tier_1..4`):** Tier 1 (`{st.get(1, 0)}`), Tier 2 (`{st.get(2, 0)}`), Tier 3 (`{st.get(3, 0)}`), Tier 4 (`{st.get(4, 0)}`) — paired with **`{wb['banner_count']}` curated Valheim-style Discovery Banners** in `StructureDiscoveryHandler.java` (Aether/Deep Aether dungeons, Cataclysm citadels including Sunken Acropolis in Warm/Lukewarm Oceans & OTBWG Lush Stacks, Iron's Spells Catacombs/Citadel, Scorched Guns Vaults, Mowzie's/BoMD/Bosses' Rise lairs, Eternal Starlight Cursed Garden & Golem Forge, Incendium Fortresses, Vanilla 1.21 Trial Chambers & Not Enough Trials Vertical Chambers).")
    w(f"- **Boss Anti-Cheese (`05_compat_boss_anti_cheese.js`):** All **`{wb['boss_count']}` canonical `#c:bosses`** entities are immune to Mob Imprisonment Tools, Soul Vials, Ars Containment Jars, Carry On pickup, Mob Grinding/Crusher cheese, and hostile capture devices.")
    w("")

    # Section 6 — Economy, Shipping Bin, Bountiful & Skills
    w("## 6. Economy, Shipping Bin, Bountiful & Skill Systems")
    w("")
    w("### 6.1 Terraria 100:1 Coin Standard & Frontier Guild Market")
    w("- **Lightman's Currency 100:1 Ladder:** `100 Copper Coin` (`coin_copper`) = `1 Silver Coin` (`coin_iron`) · `100 Silver` = `1 Gold Coin` (`coin_gold`) · `100 Gold` = `1 Platinum Coin` (`coin_emerald`).")
    w("- **Zero-Arbitrage Law (`>= 2.5×`):** Every item purchasable in the **Frontier Guild Market** (`N` → Market chapters) costs at least **2.5×** its Shipping Bin payout so players can never loop-buy and resell for infinite coins.")
    w("- **Market Chapters:** Essentials & Decrees (Bountiful decrees, Waystones, utility kits), Combat Manuals (Epic Fight skill books), and Materials & Trackers (boss locators, progression catalysts, convenience supplies).")
    w("")

    w("### 6.2 Shipping Bin (`" + str(sbin["total"]) + "` Live Trades) & Bountiful Decrees")
    coin_summary = ", ".join(f"{k}: `{v}` trades" for k, v in sorted(sbin["by_coin"].items()))
    w(f"- **Live Shipping Bin Trades:** **`{sbin['total']}`** trades ({coin_summary}) covering crops, Farmer's Delight/Brewin' & Chewin' culinary meals, ranching drops, minerals, monster drops, and Tier 2–5 industrial/arcane exports.")
    # Explicit sample lookups (also guarantees Verity RAG exact price matches)
    samples = [
        ("oritech:biosteel_ingot", "Tier 2 Tech"),
        ("mekanism:pellet_polonium", "Tier 4 Tech"),
        ("mekanism:pellet_antimatter", "Tier 5 Endgame"),
        ("minecraft:wheat", "Tier 0 Farming"),
        ("minecraft:diamond", "Tier 2 Mining"),
    ]
    w("- **Notable Shipping Bin Reference Payouts:**")
    for iid, label in samples:
        t = sbin["by_item"].get(iid)
        if t:
            w(f"  - `{iid}` ({label}): `{t['in_cnt']}x` → **`{t['out_cnt']}x {t['coin_label']}`** (`{t['unit_copper']:.1f} C`/unit)")
    w(f"- **Bountiful Decrees (`{len(wb['decrees'])}` tiered decrees):** " + ", ".join(f"`{d}`" for d in wb["decrees"]) + " — scaling objectives and coin/token rewards from Tier 1 Frontier through Tier 5 Convergence.")
    w("")

    w("### 6.3 Combat Mastery (`K`), Pufferfish Life Skills (`P`) & Culinary Diversity")
    w("- **Synota Combat Mastery (`K`):** Level up **Melee** (Heavy / Fast & Fists / Long Reach), **Ranged** (Archery / Firearms / Thrown), **Magic** (Offense / Healing / Summoning / Support), and **Defense** (Shield / Armor) by fighting. Each level presents a roguelike 3-choice perk draft strongly weighted toward your currently held weapon/spell class, plus `synota:perk_reroll_token` rerolls from dungeon chests and bosses.")
    w("- **Pufferfish Life Skills (`P`):** 3 specialization trees capped at **13 levels** (out of 19 nodes) — **Mining & Metallurgy** (non-Silk-Touch ore mining, smelting & alloys), **Farming & Homestead** (mature crops without Silk Touch, fishing, breeding & hearty meals incl. Ocean Bundle), and **Exploration & Pathfinding** (new Biomes, Landmarks, first-time Lootr chests, Small Ships sailing & travel).")
    w(f"- **Hearty Meals & Spice of Life (`#synota:hearty_meals`):** Currently **`{wb['hearty_meals_count']}`** prepared meals, stews, pies, cheeses, and Brewin' & Chewin' fermented drinks award Culinary XP and Spice of Life: Onion max-heart bonuses. Pair with **Hands-On Delight** for physical chopping/cooking interactions.")
    w("")

    # Section 7 — Combat Balance, Scorched Guns, Powah & Death Stakes
    w("## 7. Combat Balance, Firearms, Energy Scaling & Death Stakes")
    w("")
    w("### 7.1 Epic Fight, Simply Swords & Scorched Guns Balance")
    grief = wb["scguns_grief"]
    raids = wb["scguns_raids"]
    w("- **Souls-Like Melee:** **Epic Fight 21.17** + **Weapons of Miracles** + **WoM+** + **Simply Swords Epicfied Reforged** + **EF Weapons Compat** provide dodge (`Left Alt`), target lock-on (`G`), weapon innate skills, and custom movesets across vanilla and modded melee weapons.")
    w(f"- **Scorched Guns Co-op & Claim-Safe Config (`scguns-common.toml`):** Explosive block griefing = `{grief.get('enableBlockRemovalOnExplosions', False)}`, glass breaking = `{grief.get('enableGlassBreaking', False)}`, fire spread = `{grief.get('setFireToBlocks', False)}`, beam mining = `{grief.get('enableBeamMining', False)}`. Nightly gun raids = `{raids.get('raidsEnabled', True)}` (`nightlyRaidChance = {raids.get('nightlyRaidChance', 0.03)}`, minimum `{raids.get('minDaysBetweenRaids', 7)}` days between raids). Firearms follow strict tier DPS curves alongside bows and spells.")
    w("- **Item Rarities, Loot Beams & Tooltips:** `synota_core` aligns item `DataComponents.RARITY` (`COMMON` white = everyday blocks/clutter with no beam; `UNCOMMON` yellow = T1–2 gear, Silver Coins, Seals; `RARE` aqua = T2–3 Boss Gear, Relics/Artifacts, Gold Coins, Reroll Tokens; `EPIC` magenta = T4–5 Apex Gear, Cataclysm/Quantum, Trophies, Platinum Coins) driving **Loot Beams Refork** and **Legendary Tooltips** automatically.")
    w("")

    w("### 7.2 Powah! Energy Scaling & Corpse Death Stakes")
    w(f"- **Powah! Balance (`powah.json5`):** Passive Thermo Generators are capped at **`{wb['powah_thermo_nitro']:,} FE/t`** (Nitro) and multiblock Uraninite Reactors at **`{wb['powah_reactor_nitro']:,} FE/t`** (Nitro), keeping Powah a great mid-tier outpost/wireless companion without overshadowing **Oritech**, **Modern Industrialization**, or **Mekanism Fission/Fusion** reactors.")
    w("- **Corpse & Death Recovery (`F7`):** Dying leaves a safe, persistent **Corpse** containing your items (never burns or despawns) with death coordinates viewable via `F7`. Late-game Soulbound/Aether Accessories options provide further recovery safety without removing combat stakes.")
    w("")

    # Section 8 — Visuals, Performance Presets, Co-op QoL & Verity AI
    w("## 8. Visuals, Voxy LODs, Performance Presets, Co-op QoL & Verity AI")
    w("")
    w("### 8.1 Sodium 0.8 + Iris + Voxy & Automatic Hardware Presets")
    w("- **Synota Graphics Presets (`Options → Video Settings → Synota`):** Auto-detects GPU, OpenGL `4.5+/4.6`, CPU threads, and JVM heap on first launch to choose **Low**, **Medium**, or **High**:")
    w("  - **High (RTX 3070+/3090, 8–10 GB RAM):** Vanilla render `10` (`160` blocks), **Photon Shader v1.4** (native Voxy), **Voxy** `sectionRenderDistance = 32` (`1,024` blocks; RTX 3090 handles `48–64` easily!).")
    w("  - **Medium (RTX 2060–3060 / RX 6600, 8 GB RAM):** Vanilla render `8–10`, **Solas Shader V3.9** (native Voxy), Voxy `sectionRenderDistance = 24` (`768` blocks).")
    w("  - **Low (iGPU / 6 GB RAM / macOS OpenGL 4.1):** Shaders OFF (or **MakeUp - Ultra Fast**), ATMOSPHERICS fog + Story Mode Clouds ON (`" + f"{wb['fog_biomes']}" + "` curated biome fog presets), Voxy `16` (or cleanly disabled on pre-GL 4.5). Toggle shaders with **`F8`**, select shader pack with **`F10`**.")
    w("- **Java 21 Generational ZGC Flags:** `-XX:+UseZGC -XX:+ZGenerational -XX:+AlwaysPreTouch -XX:+DisableExplicitGC` (allocate `8–10 GB` on gaming PCs, `6–8 GB` on friend PCs, `10 GB` on a `12 GB` dedicated server).")
    w("- **Deduplicated 4-Mod Particle Stack:** **Particular Reforged** + **Subtle Effects** (Particle Culling enabled) + **Cave Dust Rethinking** + **Make Bubbles Pop** + **Weather Glass** + **Explosive Enhancement: Reforged** — tuned with zero duplicate particle overlap.")
    w("")

    w("### 8.2 Co-op Communication, Audio & Client QoL")
    w("- **Simple Voice Chat (`Caps Lock` PTT, `Pause` Menu, `UDP 24454`):** Built-in proximity voice chat with **Voice Chat Interaction** (speaking near Wardens/Sculk Sensors alerts Sculk!) and **Sound Physics Remastered** cave reverb.")
    w("- **Ping Wheel (`U`):** Ping chests, ores, bosses, or waypoints in 3D for teammates.")
    w("- **Inventory & Tooltip Polish:** **InvMove** (walk while in chests/menus, safely blacklisted on all search/typing screens), **Client Sort** (`Middle Click`), **Mouse Tweaks**, **TrashSlot**, **Easy Anvils** (items stay inside anvils + cheap name tags), **Universal Bone Meal**, **Visual Workbench**, **Item Descriptions** (`Ctrl`, `" + f"{wb['item_desc_count']:,}" + "` curated keys), **Equipment Compare** (`Shift`), **Food Effect Tooltips**, **Attack Through Grass**, and **Beautified Chat**.")
    w("")

    w("### 8.3 Verity AI Companion (`synota_oracle`)")
    w("- **How to Ask Verity:** Hold **`]`** (Push-to-Talk voice), type **`/ask <question>`**, or start a chat message with **`Verity, ...`**.")
    w("- **Live Context & Diagnostics:** Verity inspects your current dimension, biome, world tier, personal tech/magic stages, held item, looked-at block/machine (including Ender IO missing capacitors, unpowered machines, or sealed progression gates), and targeted boss to give exact, pack-accurate answers grounded in live recipes, quests, and Shipping Bin payouts.")
    w("")

    # Section 9 — Categorized Live Mod Roster Summary
    w("## 9. Categorized Live Mod Roster Highlights")
    w("")
    w(f"Active NeoForge `{pack['neoforge']}` / MC `{pack['mc']}` pack contains **`{pack['unique_mods']}` unique mods** (`{pack['both_count']}` gameplay/synced, `{pack['client_count']}` client-only). Highlighted pillars by category:")
    w("")
    for cat, names in mod_cats.items():
        if not names:
            continue
        w(f"### 9.{list(mod_cats.keys()).index(cat) + 1} {cat} ({len(names)})")
        w(", ".join(names) + ".")
        w("")

    # Section 10 — Quick Player FAQ
    w("## 10. Frequently Asked Questions (FAQ)")
    w("")
    w("### 10.1 Why is my Nether Portal or End Portal sealed?")
    w("- **Nether Portal (`Tier 3: Scorched Depths` / `tier_3_scorched_depths`):** Requires defeating the **Aether Sun Spirit** (`aether:sun_spirit`) in the Aether Gold Dungeon to earn `synota:sun_spirit_trophy` and `boss_t2_sun_spirit_slain`.")
    w("- **End Portal (`tier_4_void_mastery`):** Requires defeating **Ignis** or **Netherite Monstrosity** for `synota:nether_lord_trophy` (`boss_t3_nether_lord_slain`) PLUS completing Tech III (`tech_t3_logistics`) or Magic III (`magic_t3_occult`) Proof.")
    w("")

    w("### 10.2 Why can't I equip or attack with a weapon/armor piece I found?")
    w("- Synota uses **Soft-Loot Gear Locking** (`AStages` + `synota_core`): you can pick up, view, and store higher-tier loot in chests immediately, but equipping or attacking with it unlocks once your party reaches the item's required World Tier shown on its tooltip.")
    w("")

    w("### 10.3 Why isn't my Ender IO machine running, or how do I craft Mekanism Steel Casing?")
    w("- **Ender IO 8:** Every Ender IO machine (Alloy Smelter, SAG Mill, Slice'N'Splice, etc.) requires a **Capacitor** (`enderio:basic_capacitor` or higher) placed in its bottom-left capacitor slot before it can draw FE or process items.")
    w("- **Mekanism Steel Casing (Tier 4 Bridge):** Crafted by combining `enderio:dark_steel_ingot` + `oritech:prometheum_ingot` (bridging Tier 2–3 Tech lanes cleanly into Tier 4 Mekanism).")
    w("")

    w("### 10.4 How do I get Voxy distant mountain LODs on our multiplayer server?")
    w("- Voxy caches voxel LODs client-side as you explore, OR after the server pre-generates dimensions with **Chunky**, import the server's shared region snapshot (or `.voxy/saves/<server_id>/` folder) once via `/voxy import zip <path>` (see `docs/PERFORMANCE_GUIDE.md` §3).")
    w("")

    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description="Deterministically regenerate docs/MODPACK_GUIDE_AND_VERITY_KB.md from live repo files.")
    parser.add_argument("--out", default=str(DOCS_DIR / "MODPACK_GUIDE_AND_VERITY_KB.md"), help="Output Markdown path")
    args = parser.parse_args()

    md = generate_markdown()
    raw_out = Path(args.out)
    out_path = raw_out.resolve() if raw_out.is_absolute() else (ROOT / raw_out).resolve()
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(md, encoding="utf-8")
    try:
        disp = out_path.relative_to(ROOT)
    except ValueError:
        disp = out_path
    print(f"Generated Verity Knowledge Base -> {disp} ({len(md):,} bytes, {len(md.splitlines())} lines)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
