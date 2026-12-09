#!/usr/bin/env python3
"""Automated 319-JAR Static QA, Exploit & Coverage Auditor for ScrubNub Synota's Suite (NeoForge 1.21.1).

Scans all installed NeoForge 1.21.1 mod JARs (from --mods-dir, .synota-local.json, or
dist/.nf21-jar-cache with optional parallel --fetch-missing) alongside pack/kubejs/,
pack/config/, pack/defaultconfigs/, and companion-mod/src/main/resources/, then emits a
deterministic, agent-grouped Markdown audit report.

Usage:
  python3 scripts/qa_audit.py [--mods-dir /path/to/mods] [--fetch-missing] [--out docs/handoffs/wave6_qa_audit.md]
"""

from __future__ import annotations

import argparse
import concurrent.futures
import fnmatch
import hashlib
import io
import json
import re
import shutil
import subprocess
import sys
import tempfile
import tomllib
import urllib.parse
import urllib.request
import zipfile
from collections import defaultdict
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent.parent
PACK_DIR = ROOT / "pack"
MODS_MANIFEST_DIR = PACK_DIR / "mods"
KUBEJS_DIR = PACK_DIR / "kubejs"
CONFIG_DIR = PACK_DIR / "config"
DEFAULTCONFIGS_DIR = PACK_DIR / "defaultconfigs"
COMPANION_RES_DIR = ROOT / "companion-mod" / "src" / "main" / "resources"
COMPANION_JAVA_DIR = ROOT / "companion-mod" / "src" / "main" / "java" / "com" / "synota" / "core"
LOCAL_CFG = ROOT / ".synota-local.json"
DEFAULT_CACHE_DIR = ROOT / "dist" / ".nf21-jar-cache"
MC_CLIENT_JAR_CANDIDATES = [
    Path.home() / ".gradle" / "caches" / "neoformruntime" / "artifacts" / "minecraft_1.21.1_client.jar",
    Path.home() / ".gradle" / "caches" / "neoformruntime" / "artifacts" / "minecraft_1.21.1_server.jar",
]
USER_AGENT = "SynotaQAAuditor/1.0 (+https://github.com/FrankieSchulte/synota-modpack)"

COIN_VALUES: dict[str, int] = {
    "lightmanscurrency:coin_copper": 1,
    "lightmanscurrency:coin_iron": 100,
    "lightmanscurrency:coin_gold": 10000,
    "lightmanscurrency:coin_emerald": 1000000,
}

# Dropped 1.20.1 mod namespaces that must never appear in 1.21.1 references
DROPPED_1201_NAMESPACES: frozenset[str] = frozenset(
    {
        "tconstruct",
        "mantle",
        "thermal",
        "cofh_core",
        "botania",
        "bloodmagic",
        "terramity",
        "skarrier_mobs",
        "aether_redux",
        "deeperdarker",
        "mario64_dimension",
        "retro64",
        "domesticationinnovation",
        "aetherdelight",
        "solapplepie",
        "refinedstorageaddons",
        "enigmaticlegacy",
        "sereneseasons",
        "fromthefog",
        "nyfsspiders",
        "visuality",
        "citadel",
        "auroras",
        "distanthorizons",
        "embeddium",
        "oculus",
    }
)

# Standard Minecraft 1.21.1 biomes (fallback if MC client JAR is absent)
VANILLA_1211_BIOMES: frozenset[str] = frozenset(
    {
        "minecraft:badlands", "minecraft:bamboo_jungle", "minecraft:basalt_deltas", "minecraft:beach",
        "minecraft:birch_forest", "minecraft:cherry_grove", "minecraft:cold_ocean", "minecraft:crimson_forest",
        "minecraft:dark_forest", "minecraft:deep_cold_ocean", "minecraft:deep_dark", "minecraft:deep_frozen_ocean",
        "minecraft:deep_lukewarm_ocean", "minecraft:deep_ocean", "minecraft:desert", "minecraft:dripstone_caves",
        "minecraft:end_barrens", "minecraft:end_highlands", "minecraft:end_midlands", "minecraft:eroded_badlands",
        "minecraft:flower_forest", "minecraft:forest", "minecraft:frozen_ocean", "minecraft:frozen_peaks",
        "minecraft:frozen_river", "minecraft:grove", "minecraft:ice_spikes", "minecraft:jagged_peaks",
        "minecraft:jungle", "minecraft:lukewarm_ocean", "minecraft:lush_caves", "minecraft:mangrove_swamp",
        "minecraft:meadow", "minecraft:mushroom_fields", "minecraft:nether_wastes", "minecraft:ocean",
        "minecraft:old_growth_birch_forest", "minecraft:old_growth_pine_taiga", "minecraft:old_growth_spruce_taiga",
        "minecraft:plains", "minecraft:river", "minecraft:savanna", "minecraft:savanna_plateau",
        "minecraft:small_end_islands", "minecraft:snowy_beach", "minecraft:snowy_plains", "minecraft:snowy_slopes",
        "minecraft:snowy_taiga", "minecraft:soul_sand_valley", "minecraft:sparse_jungle", "minecraft:stony_peaks",
        "minecraft:stony_shore", "minecraft:sunflower_plains", "minecraft:swamp", "minecraft:taiga",
        "minecraft:the_end", "minecraft:the_void", "minecraft:warm_ocean", "minecraft:warped_forest",
        "minecraft:windswept_forest", "minecraft:windswept_gravelly_hills", "minecraft:windswept_hills",
        "minecraft:windswept_savanna", "minecraft:wooded_badlands",
    }
)

# Namespaces whose combat weapons/armor are progression-relevant
COMBAT_MOD_NAMESPACES: frozenset[str] = frozenset(
    {
        "minecraft", "epicfight", "wom", "womplus", "simplyswords", "scguns", "cataclysm",
        "cataclysm_spellbooks", "irons_spellbooks", "ars_nouveau", "ars_elemental", "aether",
        "deep_aether", "aethersdelight", "aether_treasure_reforging", "eternal_starlight",
        "block_factorys_bosses", "bosses_of_mass_destruction", "mowziesmobs", "born_in_chaos_v1",
        "caverns_and_chasms", "mekanism", "mekanismtools", "oritech", "justdirethings",
        "modern_industrialization", "extended_industrialization", "enderio", "industrialforegoing", "silentgear", "naturesaura",
        "evilcraft", "malum", "occultism", "forbidden_arcanus", "hexerei", "enigmaticlegacyplus",
        "reliquary", "orbital_railgun", "farmersdelight", "mynethersdelight", "ends_delight",
    }
)

# Wave 4-5 + core tech/magic namespaces to audit for Carry On BlockEntity blacklisting
CARRYON_AUDIT_NAMESPACES: tuple[str, ...] = (
    "compactmachines",
    "powah",
    "functionalstorage",
    "apothic_enchanting",
    "tradingpost",
    "brewinandchewin",
    "easyanvils",
    "scguns",
    "irons_jewelry",
    "oritech",
    "modern_industrialization",
    "extended_industrialization",
    "productivemetalworks",
    "fluxnetworks",
    "ars_ocultas",
    "ars_additions",
    "reliquary",
    "enderio",
    "justdirethings",
    "naturesaura",
    "evilcraft",
    "malum",
    "occultism",
    "forbidden_arcanus",
)

CULINARY_MOD_NAMESPACES: frozenset[str] = frozenset(
    {
        "farmersdelight", "brewinandchewin", "aethersdelight", "mynethersdelight", "ends_delight",
        "naturalist", "eternal_starlight", "aether", "deep_aether", "caverns_and_chasms",
        "biomeswevegone", "hexerei", "evilcraft", "malum", "born_in_chaos_v1", "cataclysm",
        "enigmaticlegacyplus", "supplementaries", "ars_nouveau", "ars_elemental", "occultism",
        "forbidden_arcanus", "mowziesmobs", "minecraft",
    }
)


@dataclass
class JarIndex:
    jars_scanned: int = 0
    missing_jars: list[str] = field(default_factory=list)
    mod_ids: dict[str, tuple[str, str]] = field(default_factory=dict)  # modId -> (ver, jar)
    items: set[str] = field(default_factory=set)
    blocks: set[str] = field(default_factory=set)
    entities: set[str] = field(default_factory=set)
    biomes: set[str] = field(default_factory=set)
    structures: dict[str, dict[str, Any]] = field(default_factory=dict)  # id -> {biomes, source}
    structure_sets: dict[str, dict[str, Any]] = field(default_factory=dict)
    biome_tags: dict[str, dict[str, Any]] = field(default_factory=dict)  # tag_id -> {values, source, raw}
    biome_modifiers: dict[str, dict[str, Any]] = field(default_factory=dict)  # id -> {data, source, legacy_forge}
    item_tags: dict[str, set[str]] = field(default_factory=lambda: defaultdict(set))
    block_tags: dict[str, set[str]] = field(default_factory=lambda: defaultdict(set))
    loot_tables: dict[str, dict[str, Any]] = field(default_factory=dict)  # id -> {type, items, source, plural}
    ef_weapons: set[str] = field(default_factory=set)
    ef_armors: set[str] = field(default_factory=set)
    scguns_guns: set[str] = field(default_factory=set)
    reliquary_alkahestry: list[dict[str, Any]] = field(default_factory=list)
    recipes: list[dict[str, Any]] = field(default_factory=list)
    block_entities: dict[str, set[str]] = field(default_factory=lambda: defaultdict(set))  # ns -> {be_ids/blocks}
    lang_en: dict[str, str] = field(default_factory=dict)
    cooked_recipe_outputs: set[str] = field(default_factory=set)  # from cooking/fermenting/smoking/campfire recipes
    jar_item_models: set[str] = field(default_factory=set)
    jar_blockstates: set[str] = field(default_factory=set)


# ---------------------------------------------------------------------------
# JAR Resolution & Optional Parallel Caching
# ---------------------------------------------------------------------------

def parse_pw_toml(path: Path) -> dict[str, Any]:
    return tomllib.loads(path.read_text(encoding="utf-8"))


def candidate_urls_for_pw(meta: dict[str, Any]) -> list[str]:
    urls: list[str] = []
    dl = meta.get("download", {})
    if dl.get("url"):
        urls.append(str(dl["url"]))
    cf = meta.get("update", {}).get("curseforge", {})
    fid = cf.get("file-id")
    fn = meta.get("filename")
    if fid and fn:
        fid_int = int(fid)
        quoted = urllib.parse.quote(str(fn))
        urls.append(f"https://mediafilez.forgecdn.net/files/{fid_int // 1000}/{fid_int % 1000}/{quoted}")
        urls.append(f"https://edge.forgecdn.net/files/{fid_int // 1000}/{fid_int % 1000}/{quoted}")
    return urls


def file_hash(path: Path, algo: str) -> str:
    h = hashlib.new(algo.lower() if algo else "sha1")
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest().lower()


def download_pw_jar(meta: dict[str, Any], dest_dir: Path) -> tuple[str, Path | None, str]:
    fn = str(meta["filename"])
    dest = dest_dir / fn
    expected = str(meta.get("download", {}).get("hash", "")).lower()
    algo = str(meta.get("download", {}).get("hash-format", "sha1")).lower()
    if dest.is_file() and (not expected or file_hash(dest, algo) == expected):
        return fn, dest, "cached"

    urls = candidate_urls_for_pw(meta)
    last_err = "no URL"
    for url in urls:
        tmp_path: Path | None = None
        try:
            req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
            with urllib.request.urlopen(req, timeout=45) as resp:
                with tempfile.NamedTemporaryFile(dir=dest_dir, prefix=".qa_dl_", delete=False) as tmp:
                    tmp_path = Path(tmp.name)
                    shutil.copyfileobj(resp, tmp)
            if expected:
                actual = file_hash(tmp_path, algo)
                if actual != expected:
                    tmp_path.unlink(missing_ok=True)
                    last_err = f"hash mismatch from {url}"
                    continue
            shutil.move(str(tmp_path), str(dest))
            return fn, dest, "downloaded"
        except Exception as exc:
            if tmp_path:
                tmp_path.unlink(missing_ok=True)
            last_err = f"{url}: {exc}"
    return fn, None, last_err


def resolve_all_jars(mods_dir_arg: str | None, fetch_missing: bool) -> tuple[list[Path], list[str]]:
    search_dirs: list[Path] = []
    if mods_dir_arg:
        search_dirs.append(Path(mods_dir_arg).expanduser().resolve())
    if LOCAL_CFG.exists():
        try:
            inst = Path(json.loads(LOCAL_CFG.read_text(encoding="utf-8"))["curseforge_instance"])
            if (inst / "mods").is_dir():
                search_dirs.append(inst / "mods")
        except Exception:
            pass
    if DEFAULT_CACHE_DIR.is_dir():
        search_dirs.append(DEFAULT_CACHE_DIR)

    resolved: list[Path] = []
    seen_names: set[str] = set()
    to_fetch: list[dict[str, Any]] = []
    missing: list[str] = []

    # Local custom JARs directly in pack/mods/*.jar
    for lj in sorted(MODS_MANIFEST_DIR.glob("*.jar")):
        resolved.append(lj)
        seen_names.add(lj.name)

    # All tracked .pw.toml manifests
    for pw in sorted(MODS_MANIFEST_DIR.glob("*.pw.toml")):
        meta = parse_pw_toml(pw)
        fn = meta.get("filename")
        if not fn:
            continue
        found: Path | None = None
        for d in search_dirs:
            cand = d / fn
            if cand.is_file():
                found = cand
                break
        if found:
            if fn not in seen_names:
                resolved.append(found)
                seen_names.add(fn)
        elif fetch_missing:
            to_fetch.append(meta)
        else:
            missing.append(fn)

    if to_fetch:
        DEFAULT_CACHE_DIR.mkdir(parents=True, exist_ok=True)
        print(f"Fetching {len(to_fetch)} missing NeoForge 1.21.1 JAR(s) into {DEFAULT_CACHE_DIR.relative_to(ROOT)}...")
        with concurrent.futures.ThreadPoolExecutor(max_workers=16) as pool:
            for fn, path, status in pool.map(lambda m: download_pw_jar(m, DEFAULT_CACHE_DIR), to_fetch):
                if path is not None:
                    resolved.append(path)
                    seen_names.add(fn)
                else:
                    missing.append(f"{fn} ({status})")

    return sorted(resolved, key=lambda p: p.name.lower()), missing


# ---------------------------------------------------------------------------
# Single-Pass JAR & Vanilla Scanner
# ---------------------------------------------------------------------------

def extract_loot_items_from_json(data: Any) -> set[str]:
    found: set[str] = set()
    if isinstance(data, dict):
        if data.get("type") in ("minecraft:item", "item") and isinstance(data.get("name"), str):
            found.add(data["name"])
        for v in data.values():
            found |= extract_loot_items_from_json(v)
    elif isinstance(data, list):
        for el in data:
            found |= extract_loot_items_from_json(el)
    return found


def scan_zip_recursive(zf: zipfile.ZipFile, source_name: str, idx: JarIndex, is_vanilla: bool = False) -> None:
    names = zf.namelist()
    name_set = set(names)

    # 1. Mod metadata
    if not is_vanilla:
        manifest_ver = "0.0.0"
        if "META-INF/MANIFEST.MF" in name_set:
            mf = zf.read("META-INF/MANIFEST.MF").decode("utf-8", errors="ignore")
            m = re.search(r"^Implementation-Version:\s*(.+)$", mf, re.MULTILINE)
            if m:
                manifest_ver = m.group(1).strip()

        toml_path = (
            "META-INF/neoforge.mods.toml"
            if "META-INF/neoforge.mods.toml" in name_set
            else ("META-INF/mods.toml" if "META-INF/mods.toml" in name_set else None)
        )
        if toml_path:
            raw = zf.read(toml_path).decode("utf-8", errors="ignore")
            try:
                parsed = tomllib.loads(raw)
                for mod in parsed.get("mods", []):
                    mid = mod.get("modId")
                    ver = str(mod.get("version", manifest_ver))
                    if ver == "${file.jarVersion}":
                        ver = manifest_ver
                    if mid:
                        idx.mod_ids[mid] = (ver, source_name)
            except Exception:
                for m in re.finditer(r'modId\s*=\s*"([^"]+)"', raw):
                    idx.mod_ids.setdefault(m.group(1), (manifest_ver, source_name))
        elif "fabric.mod.json" in name_set:
            try:
                fm = json.loads(zf.read("fabric.mod.json").decode("utf-8", errors="ignore"))
                if fm.get("id"):
                    idx.mod_ids[str(fm["id"])] = (str(fm.get("version", manifest_ver)), source_name)
            except Exception:
                pass

    # 2. Scan assets & data files
    for n in names:
        if n.endswith("/"):
            continue

        # Nested JARs
        if (n.startswith("META-INF/jarjar/") or n.startswith("META-INF/jars/")) and n.endswith(".jar"):
            try:
                with zipfile.ZipFile(io.BytesIO(zf.read(n))) as inner:
                    scan_zip_recursive(inner, f"{source_name}!{Path(n).name}", idx, is_vanilla=False)
            except Exception:
                pass
            continue

        # Assets: item models, blockstates, en_us lang
        _phantom_asset_items = {
            "simplyswords:magic_estoc",
            "simplyswords:twilight",
            "simplyswords:dreadtide",
            "irons_spellbooks:wizard_helmet_hat",
            "irons_spellbooks:fiery_dagger",
            "irons_spellbooks:illusioner_spell_book",
            "irons_spellbooks:improved_blood_staff",
            "irons_spellbooks:obsidian_katana",
            "irons_spellbooks:spell_book",
            "irons_spellbooks:stone_scythe",
            "irons_spellbooks:tarnished_crown",
            "deep_aether:magnetic_staff",
            "mowziesmobs:umvuthana_mask",
            "cataclysm_spellbooks:nameless_sorcerer_helmet",
            "cataclysm_spellbooks:nameless_sorcerer_chestplate",
            "cataclysm_spellbooks:nameless_sorcerer_leggings",
            "cataclysm_spellbooks:nameless_sorcerer_boots",
            "hexerei:druid_helmet",
            "hexerei:druid_chestplate",
            "hexerei:druid_leggings",
            "hexerei:druid_boots",
            "hexerei:orc_helmet",
            "hexerei:orc_chestplate",
            "hexerei:orc_leggings",
            "hexerei:orc_boots",
            "hexerei:scrap_helmet",
            "hexerei:scrap_chestplate",
            "hexerei:scrap_leggings",
            "hexerei:scrap_boots",
        }
        if n.startswith("assets/"):
            parts = n.split("/")
            if len(parts) >= 4:
                ns = parts[1]
                if parts[2] == "models" and parts[3] == "item" and n.endswith(".json"):
                    rel = "/".join(parts[4:])[:-5]
                    if "/" not in rel:
                        rid = f"{ns}:{rel}"
                        if rid not in _phantom_asset_items:
                            idx.items.add(rid)
                            idx.jar_item_models.add(rid)
                elif parts[2] == "blockstates" and n.endswith(".json"):
                    rel = "/".join(parts[3:])[:-5]
                    if "/" not in rel:
                        rid = f"{ns}:{rel}"
                        idx.blocks.add(rid)
                        idx.jar_blockstates.add(rid)
                elif parts[2] == "lang" and parts[3] == "en_us.json":
                    try:
                        lang = json.loads(zf.read(n).decode("utf-8", errors="ignore"))
                        if isinstance(lang, dict):
                            for k, v in lang.items():
                                if not isinstance(k, str) or not isinstance(v, str):
                                    continue
                                idx.lang_en.setdefault(k, v)
                                segs = k.split(".")
                                if len(segs) == 3:
                                    kind, lns, lpath = segs
                                    if not re.fullmatch(r"[a-z0-9_.-]+", lns) or not re.fullmatch(r"[a-z0-9_./-]+", lpath):
                                        continue
                                    rid = f"{lns}:{lpath}"
                                    if kind == "item":
                                        if rid not in _phantom_asset_items:
                                            idx.items.add(rid)
                                        if lpath.endswith("_spawn_egg"):
                                            idx.entities.add(f"{lns}:{lpath[:-10]}")
                                    elif kind == "block":
                                        idx.blocks.add(rid)
                                        if rid not in _phantom_asset_items:
                                            idx.items.add(rid)
                                    elif kind == "entity":
                                        idx.entities.add(rid)
                    except Exception:
                        pass
            continue

        # Normalize active built-in datapack paths (e.g. packs/wom_override/data/...)
        data_subpath: str | None = None
        if n.startswith("data/"):
            data_subpath = n
        elif n.startswith("packs/") and "/data/" in n:
            pack_seg = n.split("/data/", 1)[0].lower()
            # Skip optional compat packs for mods not in our pack
            if not any(
                skip in pack_seg
                for skip in (
                    "aether_redux", "ancient_aether", "beyond_parity", "protect_your_moa",
                    "imm_ptl", "gobber", "mythicmetals", "betterend", "betternether",
                )
            ):
                data_subpath = "data/" + n.split("/data/", 1)[1]

        # Data files
        if data_subpath and data_subpath.endswith(".json"):
            parts = data_subpath.split("/")
            if len(parts) < 4:
                continue
            ns = parts[1]
            cat = parts[2]

            # Worldgen: structure, structure_set, biome
            if cat == "worldgen" and len(parts) >= 5:
                sub = parts[3]
                rel = "/".join(parts[4:])[:-5]
                rid = f"{ns}:{rel}"
                if sub == "structure":
                    try:
                        d = json.loads(zf.read(n).decode("utf-8", errors="ignore"))
                        idx.structures[rid] = {"biomes": d.get("biomes"), "source": source_name, "type": d.get("type", "")}
                    except Exception:
                        idx.structures[rid] = {"biomes": None, "source": source_name, "type": ""}
                elif sub == "structure_set":
                    try:
                        d = json.loads(zf.read(n).decode("utf-8", errors="ignore"))
                        idx.structure_sets[rid] = {"data": d, "source": source_name}
                    except Exception:
                        pass
                elif sub == "biome":
                    idx.biomes.add(rid)
                continue

            # Biome modifiers (neoforge or legacy forge)
            if cat in ("neoforge", "forge") and len(parts) >= 5 and parts[3] == "biome_modifier":
                rel = "/".join(parts[4:])[:-5]
                rid = f"{ns}:{rel}"
                try:
                    d = json.loads(zf.read(n).decode("utf-8", errors="ignore"))
                    idx.biome_modifiers[rid] = {"data": d, "source": source_name, "legacy_forge": (cat == "forge")}
                except Exception:
                    pass
                continue

            # Tags
            if cat == "tags" and len(parts) >= 5:
                sub = parts[3]
                if sub == "worldgen" and len(parts) >= 6 and parts[4] == "biome":
                    rel = "/".join(parts[5:])[:-5]
                    tid = f"{ns}:{rel}"
                    try:
                        raw_txt = zf.read(n).decode("utf-8", errors="ignore")
                        d = json.loads(raw_txt)
                        vals = d.get("values", [])
                        if tid in idx.biome_tags and not d.get("replace", False):
                            idx.biome_tags[tid]["values"].extend(vals)
                        else:
                            idx.biome_tags[tid] = {"values": list(vals), "source": source_name, "raw": raw_txt}
                    except Exception:
                        pass
                elif sub in ("item", "items"):
                    rel = "/".join(parts[4:])[:-5]
                    tid = f"{ns}:{rel}"
                    try:
                        d = json.loads(zf.read(n).decode("utf-8", errors="ignore"))
                        for v in d.get("values", []):
                            vid = v.get("id", "") if isinstance(v, dict) else str(v)
                            if vid:
                                idx.item_tags[tid].add(vid)
                                if not vid.startswith("#") and ":" in vid:
                                    idx.items.add(vid)
                    except Exception:
                        pass
                elif sub in ("block", "blocks"):
                    rel = "/".join(parts[4:])[:-5]
                    tid = f"{ns}:{rel}"
                    try:
                        d = json.loads(zf.read(n).decode("utf-8", errors="ignore"))
                        for v in d.get("values", []):
                            vid = v.get("id", "") if isinstance(v, dict) else str(v)
                            if vid:
                                idx.block_tags[tid].add(vid)
                                if not vid.startswith("#") and ":" in vid:
                                    idx.blocks.add(vid)
                    except Exception:
                        pass
                continue

            # Loot tables (singular loot_table + flag plural loot_tables)
            if cat in ("loot_table", "loot_tables") and len(parts) >= 4:
                rel = "/".join(parts[3:])[:-5]
                lt_id = f"{ns}:{rel}"
                if rel.startswith("blocks/"):
                    idx.blocks.add(f"{ns}:{rel[7:]}")
                elif rel.startswith("entities/"):
                    ent_rel = rel[9:]
                    if "/" not in ent_rel:
                        idx.entities.add(f"{ns}:{ent_rel}")
                try:
                    d = json.loads(zf.read(n).decode("utf-8", errors="ignore"))
                    ltype = str(d.get("type", ""))
                    loot_items = extract_loot_items_from_json(d)
                    idx.loot_tables[lt_id] = {
                        "type": ltype,
                        "items": loot_items,
                        "source": source_name,
                        "plural": (cat == "loot_tables"),
                    }
                except Exception:
                    pass
                continue

            # Epic Fight capabilities
            if cat == "capabilities" and len(parts) >= 5:
                sub = parts[3]
                rel = "/".join(parts[4:])[:-5]
                if sub == "weapons":
                    idx.ef_weapons.add(f"{ns}:{rel}")
                elif sub == "armors":
                    idx.ef_armors.add(f"{ns}:{rel}")
                continue

            # Scorched Guns gun definitions
            if ns == "scguns" and cat == "guns" and len(parts) == 4:
                gun_name = parts[3][:-5]
                idx.scguns_guns.add(f"scguns:{gun_name}")
                idx.items.add(f"scguns:{gun_name}")
                continue

            # Recipes (Alkahestry, culinary cooking/fermenting, crafting/processing)
            if cat in ("recipe", "recipes") and len(parts) >= 4:
                rel = "/".join(parts[3:])[:-5]
                rid = f"{ns}:{rel}"
                try:
                    d = json.loads(zf.read(n).decode("utf-8", errors="ignore"))
                    rtype = str(d.get("type", ""))
                    # Extract result item(s)
                    res_items: list[tuple[str, int]] = []
                    res = d.get("result")
                    if isinstance(res, dict):
                        out_id = res.get("id") or res.get("item")
                        if isinstance(out_id, str):
                            res_items.append((out_id, int(res.get("count", 1))))
                            idx.items.add(out_id)
                    elif isinstance(res, str):
                        res_items.append((res, int(d.get("count", 1))))
                        idx.items.add(res)
                    for r2 in d.get("results", []) if isinstance(d.get("results"), list) else []:
                        if isinstance(r2, dict):
                            oid = r2.get("id") or r2.get("item")
                            if isinstance(oid, str):
                                res_items.append((oid, int(r2.get("count", 1))))
                                idx.items.add(oid)
                    out_obj = d.get("output")
                    if isinstance(out_obj, dict):
                        oid = out_obj.get("id") or out_obj.get("item")
                        if isinstance(oid, str):
                            res_items.append((oid, int(out_obj.get("count", 1))))
                            idx.items.add(oid)

                    if ns == "reliquary" and ("alkahestry" in rel or "alkahestry" in rtype):
                        idx.reliquary_alkahestry.append({"id": rid, "type": rtype, "data": d, "source": source_name})

                    if any(
                        tok in rtype
                        for tok in (
                            "farmersdelight:cooking",
                            "brewinandchewin:fermenting",
                            "brewinandchewin:keg_pouring",
                            "smoking",
                            "campfire_cooking",
                        )
                    ):
                        for oid, _ in res_items:
                            idx.cooked_recipe_outputs.add(oid)

                    # Store simple 1-input or crafting recipes for economy loop checks
                    if res_items and not is_vanilla:
                        idx.recipes.append({"id": rid, "type": rtype, "results": res_items, "data": d})
                except Exception:
                    pass
                continue

        # BlockEntity class scanning for Carry On audit
        if not is_vanilla and n.endswith(".class") and "$" not in n:
            low = n.lower()
            if ("blockentity" in low or "tileentity" in low or "/tile/" in low or "/be/" in low) and any(
                ns_tok in low
                for ns_tok in (
                    "compactmachines", "powah", "functionalstorage", "apothic", "tradingpost",
                    "brewinandchewin", "easyanvils", "scguns", "irons_jewelry", "oritech",
                    "modern_industrialization", "extended_industrialization", "productivemetalworks", "fluxnetworks",
                    "ars_ocultas", "ars_additions", "reliquary", "enderio", "justdirethings",
                    "naturesaura", "evilcraft", "malum", "occultism", "forbidden_arcanus",
                )
            ):
                cls_name = Path(n).stem
                for target_ns in CARRYON_AUDIT_NAMESPACES:
                    if target_ns.replace("_", "") in low.replace("_", ""):
                        idx.block_entities[target_ns].add(cls_name)
                        break


def scan_repo_overrides(idx: JarIndex) -> None:
    """Layer pack/kubejs/data & startup_scripts overrides on top of JAR index."""
    # Custom synota: items
    startup_js = KUBEJS_DIR / "startup_scripts" / "00_synota_items.js"
    if startup_js.exists():
        for m in re.finditer(r"event\.create\s*\(\s*['\"](synota:[a-z0-9_]+)['\"]", startup_js.read_text(encoding="utf-8")):
            idx.items.add(m.group(1))

    # KubeJS datapack overrides
    kdata = KUBEJS_DIR / "data"
    if kdata.exists():
        for p in sorted(kdata.rglob("*.json")):
            rel_parts = p.relative_to(kdata).parts
            if len(rel_parts) < 3:
                continue
            ns, cat = rel_parts[0], rel_parts[1]
            if cat == "capabilities" and len(rel_parts) >= 4:
                sub = rel_parts[2]
                item_rel = "/".join(rel_parts[3:])[:-5]
                if sub == "weapons":
                    idx.ef_weapons.add(f"{ns}:{item_rel}")
                elif sub == "armors":
                    idx.ef_armors.add(f"{ns}:{item_rel}")
            elif cat == "worldgen" and len(rel_parts) >= 4:
                sub = rel_parts[2]
                item_rel = "/".join(rel_parts[3:])[:-5]
                try:
                    d = json.loads(p.read_text(encoding="utf-8"))
                    if sub == "structure":
                        idx.structures[f"{ns}:{item_rel}"] = {
                            "biomes": d.get("biomes"),
                            "source": f"kubejs/{p.relative_to(kdata).as_posix()}",
                            "type": d.get("type", ""),
                        }
                    elif sub == "structure_set":
                        idx.structure_sets[f"{ns}:{item_rel}"] = {
                            "data": d,
                            "source": f"kubejs/{p.relative_to(kdata).as_posix()}",
                        }
                except Exception:
                    pass
            elif cat == "tags" and len(rel_parts) >= 5 and rel_parts[2] == "worldgen" and rel_parts[3] == "biome":
                rel = "/".join(rel_parts[4:])[:-5]
                tid = f"{ns}:{rel}"
                try:
                    raw_txt = p.read_text(encoding="utf-8")
                    d = json.loads(raw_txt)
                    vals = d.get("values", [])
                    if tid in idx.biome_tags and not d.get("replace", False):
                        idx.biome_tags[tid]["values"].extend(vals)
                        idx.biome_tags[tid]["source"] += f" + kubejs"
                    else:
                        idx.biome_tags[tid] = {"values": list(vals), "source": "kubejs", "raw": raw_txt}
                except Exception:
                    pass
            elif cat in ("neoforge", "forge") and len(rel_parts) >= 4 and rel_parts[2] == "biome_modifier":
                rel = "/".join(rel_parts[3:])[:-5]
                try:
                    d = json.loads(p.read_text(encoding="utf-8"))
                    idx.biome_modifiers[f"{ns}:{rel}"] = {
                        "data": d,
                        "source": "kubejs",
                        "legacy_forge": (cat == "forge"),
                    }
                except Exception:
                    pass


# ---------------------------------------------------------------------------
# Audit Section 1 — Weapon & Armor Tier / Balance / Epic Fight Coverage
# ---------------------------------------------------------------------------

def load_synota_item_tag(path: Path) -> set[str]:
    out: set[str] = set()
    if not path.exists():
        return out
    d = json.loads(path.read_text(encoding="utf-8"))
    for v in d.get("values", []):
        vid = v.get("id", "") if isinstance(v, dict) else str(v)
        if vid and not vid.startswith("#"):
            out.add(vid)
    return out


def audit_weapons_and_armor(idx: JarIndex) -> dict[str, Any]:
    # Gather weapon & armor candidates across progression namespaces
    weapon_tags = {
        "minecraft:swords", "minecraft:axes", "c:tools/melee_weapon", "c:tools/ranged_weapon",
        "c:tools/bow", "c:tools/crossbow", "c:tools/spear", "c:weapons", "simplyswords:swords",
        "simplyswords:uniques", "simplyswords:lootable_uniques",
    }
    armor_tags = {
        "minecraft:head_armor", "minecraft:chest_armor", "minecraft:leg_armor", "minecraft:foot_armor",
        "c:armors", "c:armors/helmets", "c:armors/chestplates", "c:armors/leggings", "c:armors/boots",
    }

    tagged_weapons: set[str] = set()
    for t in weapon_tags:
        for v in idx.item_tags.get(t, set()):
            if not v.startswith("#"):
                tagged_weapons.add(v)
    tagged_armors: set[str] = set()
    for t in armor_tags:
        for v in idx.item_tags.get(t, set()):
            if not v.startswith("#"):
                tagged_armors.add(v)

    weapon_kw = re.compile(
        r"(?:^|_)(?:sword|greatsword|longsword|claymore|katana|tachi|rapier|sabre|saber|cutlass|scimitar|"
        r"dagger|knife|sai|twinblade|glaive|halberd|spear|lance|pike|trident|scythe|hammer|warhammer|maul|"
        r"mace|greataxe|battleaxe|waraxe|chakram|flamberge|estoc|blade|staff|scepter|wand|spell_book|"
        r"bow|crossbow|gun|rifle|pistol|shotgun|blunderbuss|cannon|launcher|railgun|gauntlet|claw|claws)$"
    )
    armor_kw = re.compile(
        r"(?:^|_)(?:helmet|chestplate|leggings|boots|hood|robe|robes|hat|mask|crown|pauldrons|greaves|"
        r"bodyarmor|pants|skirt|tunic|cap|coif|cuirass|visor|goggles|shoes)$"
    )
    skip_non_gear = re.compile(
        r"(?:spawn_egg|ore|ingot|nugget|block|blueprint|template|pattern|cast|_part$|_head$|_blade$|"
        r"_handle$|_grip$|_binding$|_coating$|_lining$|_tip$|_fletching$|_bowstring$|_casing$|_plates$|"
        r"plush|statue|banner|trophy|music_disc|crate|stand|module|upgrade|dust|scroll|potion|arrow|"
        r"bolt|round|shell|ammo|bullet|cartridge|food|pie|stew|soup|cake|salad|seed|sapling|plank|slab|"
        r"stair|fence|door|sign|brick|wool|glass|dye|raw_|_remnant|_tablet|_forge|_gem|guide_book|icon|"
        r"creative|debug|dev_|_wall|_pipe|_cable|_wire|_tank|_coil|_cell|_core|_lens|_crystal|_shard|"
        r"_fragment|_essence|trim_smithing|horse_armor|wolf_armor|enchanted_book|spell_book_slot|"
        r"_column_cap$|blood_wand_cap$|powdery_cannon$|powder_cannon$|handheld_mace$|fake_wudjets_staff|"
        r"shattered_sword_no_blade$|_hoe$|_shovel$|_pickaxe$)"
    )
    # Bare model templates / non-registered compat entries
    skip_exact_non_gear = {
        "epicfight:dagger", "epicfight:greatsword", "epicfight:longsword", "epicfight:spear",
        "epicfight:tachi", "epicfight:glove", "wom:claw", "bosses_of_mass_destruction:spear",
        "block_factorys_bosses:dagger", "reliquary:infernal_claw",
        "modern_industrialization:aluminum_blade", "modern_industrialization:bronze_blade",
        "modern_industrialization:copper_blade", "modern_industrialization:invar_rotary_blade",
        "modern_industrialization:stainless_steel_blade", "modern_industrialization:tin_blade",
        "modern_industrialization:titanium_blade",
        "born_in_chaos_v1:monster_flesh", "born_in_chaos_v1:smoked_monster_flesh",
        # Phantom tag-only entry in deep_aether/data/aether/tags/item/treated_as_aether_item.json (no registered item/model/lang)
        "deep_aether:magnetic_staff",
        # Non-existent cosmetic decoration IDs in Extended Industrialization 1.21.1 (removed in 72d590d)
        "extended_industrialization:nyano_helmet",
        "extended_industrialization:nyano_quantum_helmet",
    }

    weapons: set[str] = set(idx.scguns_guns)
    armors: set[str] = set()
    for item in idx.items:
        ns, path = item.split(":", 1)
        if ns not in COMBAT_MOD_NAMESPACES:
            continue
        # Skip uninstalled-mod compat subpaths inside simplyswords (e.g. gobber_compat/..., mythicmetals_compat/...)
        if "/" in path:
            continue
        if item in skip_exact_non_gear or skip_non_gear.search(path):
            continue
        # Require a real en_us lang entry for epicfight/wom/simplyswords so bare model templates & uninstalled compat recipes are excluded
        if ns in ("epicfight", "wom", "simplyswords") and f"item.{ns}.{path}" not in idx.lang_en:
            continue
        if item in tagged_weapons or weapon_kw.search(path):
            weapons.add(item)
        elif item in tagged_armors or armor_kw.search(path):
            armors.add(item)

    # Also ensure known melee/ranged items in EF capabilities from combat namespaces count
    for w in idx.ef_weapons:
        if "/" in w.split(":", 1)[1]:
            continue
        if w.split(":")[0] in COMBAT_MOD_NAMESPACES and w in idx.items and w not in skip_exact_non_gear and not skip_non_gear.search(w.split(":", 1)[1]):
            if w.split(":")[0] in ("epicfight", "wom") and f"item.{w.split(':')[0]}.{w.split(':')[1]}" not in idx.lang_en:
                continue
            weapons.add(w)

    # Read AStages gating scripts (02*.js + 05_compat*.js + 07_balance_hardening.js)
    gating_text = ""
    for p in sorted((KUBEJS_DIR / "server_scripts").glob("*.js")):
        if p.name.startswith(("02", "05_compat", "07_balance")):
            gating_text += "\n" + p.read_text(encoding="utf-8", errors="ignore")
    gated_exact = set(re.findall(r"['\"]([a-z0-9_]+:[a-z0-9_/]+)['\"]", gating_text))
    # Also detect mod-wide AStages restrictions (addRestrictionForMod)
    gated_mods = set(re.findall(r"addRestrictionForMod\s*\([^,]+,\s*[^,]+,\s*['\"]([a-z0-9_]+)['\"]", gating_text))

    # Evaluate dynamic synotaCollectModItemIds(...) predicates in 02*.js accurately!
    def matches_dynamic_02_gate(item_id: str) -> bool:
        ns, p = item_id.split(":", 1)
        if ns == "mekanismtools":
            if p in ("iron_paxel", "diamond_paxel", "netherite_paxel", "gold_paxel"):
                return True
            if p.startswith(("lapis_lazuli_", "bronze_", "steel_", "osmium_", "refined_obsidian_", "refined_glowstone_")):
                return True
        elif ns == "simplyswords":
            if "/" not in p and p.startswith(("iron_", "gold_", "diamond_", "runic_", "netherite_")):
                return True
            if p == "sword_on_a_stick":
                return True
        elif ns == "mekanism":
            if p.startswith("mekasuit_") or p in ("jetpack", "jetpack_armored", "free_runners", "free_runners_armored", "hdpe_elytra"):
                return True
        return False

    # Read #synota:tier_0..5 and tier_1..5_locked tags
    synota_tag_dir = COMPANION_RES_DIR / "data" / "synota" / "tags" / "item"
    synota_tier_items: set[str] = set()
    synota_locked_items: set[str] = set()
    for t in range(6):
        synota_tier_items |= load_synota_item_tag(synota_tag_dir / f"tier_{t}.json")
    for t in range(1, 6):
        synota_locked_items |= load_synota_item_tag(synota_tag_dir / f"tier_{t}_locked.json")
    synota_all_tagged = synota_tier_items | synota_locked_items

    # Read Compendiums (supports split Melee / Ranged / Magic weapons chapters)
    w_comp_txt = "\n".join(
        p.read_text(encoding="utf-8", errors="ignore")
        for p in sorted((CONFIG_DIR / "ftbquests" / "quests" / "chapters").glob("side_weapons_*.snbt"))
    )
    a_comp_txt = (CONFIG_DIR / "ftbquests" / "quests" / "chapters" / "side_armors_compendium.snbt").read_text(encoding="utf-8", errors="ignore")
    w_comp_ids = set(re.findall(r'"([a-z0-9_]+:[a-z0-9_/]+)"', w_comp_txt))
    a_comp_ids = set(re.findall(r'"([a-z0-9_]+:[a-z0-9_/]+)"', a_comp_txt))

    # Read BOTH 08_perk_subcategory_tags.js AND WeaponClassifier.java for exact perk coverage
    perk_js = (KUBEJS_DIR / "server_scripts" / "08_perk_subcategory_tags.js").read_text(encoding="utf-8", errors="ignore")
    wc_java = (COMPANION_JAVA_DIR / "skills" / "WeaponClassifier.java").read_text(encoding="utf-8", errors="ignore")
    perk_exact = set(re.findall(r"['\"]([a-z0-9_]+:[a-z0-9_]+)['\"]", perk_js))
    perk_scguns = set(re.findall(r"\b([a-z0-9_]+):\s*true", perk_js))
    wc_tokens = set(re.findall(r'(?:path|p)\.contains\s*\(\s*"([^"]+)"\s*\)', wc_java))
    wc_tokens |= set(re.findall(r'(?:path|p)\.endsWith\s*\(\s*"([^"]+)"\s*\)', wc_java))
    wc_tokens |= set(re.findall(r'(?:path|p)\.equals\s*\(\s*"([^"]+)"\s*\)', wc_java))

    # Tier 0 / starter items intentionally ungated
    tier0_prefixes = ("minecraft:wooden_", "minecraft:stone_", "minecraft:leather_", "minecraft:turtle_",
                      "epicfight:wooden_", "epicfight:stone_", "epicfight:stray_", "wom:wooden_", "wom:stone_",
                      "farmersdelight:flint_", "mekanismtools:stone_", "mekanismtools:wood_",
                      "forbidden_arcanus:wooden_", "forbidden_arcanus:stone_", "mowziesmobs:spear",
                      "mowziesmobs:blowgun", "simplyswords:wooden_", "simplyswords:stone_",
                      "caverns_and_chasms:copper_", "caverns_and_chasms:exposed_copper_",
                      "caverns_and_chasms:weathered_copper_", "caverns_and_chasms:oxidized_copper_",
                      "caverns_and_chasms:waxed_")
    tier0_exact = {"minecraft:bow", "minecraft:crossbow", "minecraft:shield", "hexerei:mushroom_witch_hat",
                   "simplyswords:sword_on_a_stick", "epicfight:bokken", "aether:green_candy_cane_sword",
                   "silentgear:crude_knife", "silentgear:crude_hammer"}

    def is_tier0(item_id: str) -> bool:
        return item_id in tier0_exact or item_id.startswith(tier0_prefixes)

    # Check AStages coverage (accounting for dynamic pattern gates in 02*.js)
    mat_tokens_02e = set(re.findall(r"['\"]([a-z0-9_]+_)['\"]", (KUBEJS_DIR / "server_scripts" / "02e_gear_tier_gating.js").read_text(encoding="utf-8", errors="ignore")))

    def is_gated(item_id: str) -> bool:
        if is_tier0(item_id):
            return True
        ns, p = item_id.split(":", 1)
        if item_id in gated_exact or ns in gated_mods or matches_dynamic_02_gate(item_id):
            return True
        if any(p.startswith(tok) for tok in mat_tokens_02e):
            return True
        return False

    # Check Epic Fight melee weapon capability coverage (exclude guns, bows, wands, spellbooks, staves, shields)
    non_ef_melee_kw = re.compile(
        r"(?:bow|crossbow|gun|rifle|pistol|shotgun|blunderbuss|cannon|launcher|railgun|spell_book|"
        r"wand|staff|scepter|rod|dart_shooter|blowgun|slingshot|mining_laser|chainsaw|flamethrower|"
        r"drill|shield|targe|bulwark|aegis|boomerang|portable_laser)$"
    )
    melee_weapons = {w for w in weapons if w not in idx.scguns_guns and not non_ef_melee_kw.search(w.split(":", 1)[1])}

    missing_gate_weapons = sorted(w for w in weapons if not is_gated(w))
    missing_gate_armors = sorted(a for a in armors if not is_gated(a))
    missing_synota_tag_weapons = sorted(w for w in weapons if not is_tier0(w) and w not in synota_all_tagged)
    missing_synota_tag_armors = sorted(a for a in armors if not is_tier0(a) and a not in synota_all_tagged)
    missing_ef_melee = sorted(w for w in melee_weapons if w not in idx.ef_weapons and w.split(":")[0] not in ("minecraft", "epicfight", "wom", "womplus"))

    # Check weapons missing BOTH WeaponClassifier.java AND 08_perk_subcategory_tags.js
    perk_kw_re = re.compile(
        r"(?:spear|lance|halberd|glaive|pike|trident|scythe|polearm|bardiche|naginata|partisan|javelin|"
        r"greatsword|claymore|greataxe|battleaxe|warhammer|hammer|maul|mace|club|colossal|broadaxe|paxel|chainsaw|greatblade|"
        r"dagger|knife|katana|tachi|rapier|saber|sabre|cutlass|scimitar|wakizashi|kunai|sai|claw|claws|twinblade|longsword|sword|blade|axe|"
        r"bow|crossbow|dart_shooter|blowgun|gun|rifle|pistol|shotgun|cannon|launcher|railgun|laser|blaster|shield|buckler)"
    )
    missing_perk_weapons = []
    for w in sorted(weapons):
        ns, p = w.split(":", 1)
        if p.endswith(("staff", "wand", "scepter", "spell_book")):
            continue
        # WeaponClassifier.isScorchedGun() reflects top.ribs.scguns.item.GunItem -> covers all scguns firearms
        if w in idx.scguns_guns:
            continue
        if w in perk_exact or (ns == "scguns" and p in perk_scguns) or (ns == "simplyswords" and p in perk_scguns):
            continue
        if perk_kw_re.search(p) or any(tok in p for tok in wc_tokens):
            continue
        missing_perk_weapons.append(w)

    # Mod-level compendium coverage (which combat mods have 0 representation in weapons/armors compendium)
    w_mods_present = {x.split(":")[0] for x in weapons}
    w_mods_in_comp = {x.split(":")[0] for x in w_comp_ids}
    a_mods_present = {x.split(":")[0] for x in armors}
    a_mods_in_comp = {x.split(":")[0] for x in a_comp_ids}

    return {
        "total_weapons": len(weapons),
        "total_armors": len(armors),
        "total_melee": len(melee_weapons),
        "ef_weapon_caps_loaded": len(idx.ef_weapons),
        "ef_armor_caps_loaded": len(idx.ef_armors),
        "missing_gate_weapons": missing_gate_weapons,
        "missing_gate_armors": missing_gate_armors,
        "missing_synota_tag_weapons": missing_synota_tag_weapons,
        "missing_synota_tag_armors": missing_synota_tag_armors,
        "missing_ef_melee": missing_ef_melee,
        "missing_perk_weapons": missing_perk_weapons,
        "weapon_mods_missing_compendium": sorted(w_mods_present - w_mods_in_comp - {"farmersdelight", "mynethersdelight", "ends_delight", "aethersdelight", "aether_treasure_reforging", "womplus"}),
        "armor_mods_missing_compendium": sorted(a_mods_present - a_mods_in_comp - {"aether_treasure_reforging", "womplus", "farmersdelight"}),
    }


# ---------------------------------------------------------------------------
# Audit Section 2 — Economy, Duplication & Carry On Exploit Audit
# ---------------------------------------------------------------------------

def audit_economy_and_carryon(idx: JarIndex) -> dict[str, Any]:
    # 1. Load Shipping Bin rates
    bin_prices: dict[str, tuple[float, str, int]] = {}  # item -> (copper/unit, file, batch_in)
    for p in sorted((KUBEJS_DIR / "data" / "shippingbin" / "trades").glob("*.json")):
        d = json.loads(p.read_text(encoding="utf-8"))
        out = d.get("output", {})
        out_id = out.get("id") or out.get("item")
        if out_id not in COIN_VALUES:
            continue
        out_c = COIN_VALUES[out_id] * int(out.get("count", 1))
        in_cnt = max(1, int(d.get("input", {}).get("count", 1)))
        item_id = d.get("input", {}).get("ingredient", {}).get("item")
        if item_id:
            rate = out_c / in_cnt
            if item_id not in bin_prices or rate > bin_prices[item_id][0]:
                bin_prices[item_id] = (rate, p.name, in_cnt)

    # 2. Market vs Shipping Bin anti-arbitrage (>= 2.5x)
    market_violations: list[dict[str, Any]] = []
    market_checked = 0
    market_buy_prices: dict[str, float] = {}  # item -> cheapest copper/unit in Market
    for snbt_name in ("frontier_guild_market.snbt", "market_materials_and_trackers.snbt"):
        snbt_path = CONFIG_DIR / "ftbquests" / "quests" / "chapters" / snbt_name
        if not snbt_path.exists():
            continue
        text = snbt_path.read_text(encoding="utf-8")
        for q in re.split(r"\n\t\t\{\n", text)[1:]:
            if "tasks:" not in q or "rewards:" not in q:
                continue
            title_m = re.search(r'title:\s*"([^"]+)"', q)
            title = title_m.group(1) if title_m else "(untitled)"
            tasks_part, rew_part = q.split("rewards:", 1)
            cost = 0
            for tm in re.finditer(r"\{\s*[\s\S]*?\n\t\t\t\t\}", tasks_part):
                cm = re.search(r'(?:item|id):\s*"(lightmanscurrency:coin_[a-z]+)"', tm.group(0))
                if cm:
                    cnt_m = re.search(r"count:\s*(\d+)L?", tm.group(0))
                    cost += (int(cnt_m.group(1)) if cnt_m else 1) * COIN_VALUES[cm.group(1)]
            if not cost:
                continue
            for rm in re.finditer(r"\{\s*[\s\S]*?\n\t\t\t\t\}", rew_part):
                im = re.search(r'(?:item|id):\s*"([a-z0-9_]+:[a-z0-9_/]+)"', rm.group(0))
                if not im or im.group(1).startswith("lightmanscurrency:coin_"):
                    continue
                rid = im.group(1)
                cnt_m = re.search(r"count:\s*(\d+)L?", rm.group(0))
                rcnt = int(cnt_m.group(1)) if cnt_m else 1
                unit_buy = cost / max(1, rcnt)
                if rid not in market_buy_prices or unit_buy < market_buy_prices[rid]:
                    market_buy_prices[rid] = unit_buy
                if rid in bin_prices:
                    market_checked += 1
                    sell_val = bin_prices[rid][0] * rcnt
                    ratio = cost / sell_val if sell_val > 0 else 999.0
                    if ratio < 2.5:
                        market_violations.append(
                            {"file": snbt_name, "title": title, "item": rid, "qty": rcnt, "buy_c": cost, "sell_c": sell_val, "ratio": ratio}
                        )

    # 3. Reliquary Alkahestry Tome charging & crafting duplication audit
    alkahestry_charges: list[dict[str, Any]] = []
    alkahestry_dupes: list[dict[str, Any]] = []
    for rec in idx.reliquary_alkahestry:
        d = rec["data"]
        rtype = rec["type"]
        if "charging" in rtype or "charge" in rec["id"]:
            ing = d.get("ingredient", {})
            item = ing.get("item") or ing.get("tag", "?")
            charge = int(d.get("charge", 0))
            alkahestry_charges.append({"id": rec["id"], "item": item, "charge": charge, "bin_copper": bin_prices.get(item, (0.0, "", 1))[0]})
        elif "crafting" in rtype or "crafting" in rec["id"]:
            ing = d.get("ingredient", {})
            item = ing.get("item") or ing.get("tag", "?")
            charge = int(d.get("charge", 0))
            res_cnt = int(d.get("result_count", 2))
            net_gain = max(1, res_cnt - 1)  # 1 consumed + tome -> res_cnt produced
            sell_gain = bin_prices.get(item, (0.0, "", 1))[0] * net_gain
            alkahestry_dupes.append(
                {
                    "id": rec["id"],
                    "item": item,
                    "charge": charge,
                    "result_count": res_cnt,
                    "net_gain": net_gain,
                    "sell_gain_c": sell_gain,
                    "bin_file": bin_prices.get(item, (0.0, "", 1))[1],
                }
            )

    # Cheapest copper-per-charge using redstone/glowstone (typically redstone = 1 charge, glowstone = 4 charges,
    # both easily farmable / cheap -> ~2-5 Copper per charge!)
    alkahestry_exploits = [
        x for x in alkahestry_dupes if x["sell_gain_c"] > 0 or any(k in x["item"] for k in ("diamond", "emerald", "gold", "nether_star", "ancient_debris", "netherite", "lapis", "iron", "copper", "obsidian"))
    ]

    # Check if Reliquary Alkahestry Tome duplication recipes are actively removed in KubeJS
    kubejs_all = "\n".join(p.read_text(encoding="utf-8", errors="ignore") for p in sorted((KUBEJS_DIR / "server_scripts").glob("*.js")))
    alkahestry_guarded_in_kubejs = bool(
        re.search(r"event\.remove\s*\(\s*\{\s*type\s*:\s*['\"]reliquary:alkahestry_crafting['\"]", kubejs_all)
    )
    if alkahestry_guarded_in_kubejs:
        alkahestry_exploits = []

    # 4. General single-input crafting/processing arbitrage scan (e.g. 1 ingot -> 9 nuggets or block <-> ingots or crushing/smelting)
    recipe_arbitrage: list[dict[str, Any]] = []
    for rec in idx.recipes:
        d = rec["data"]
        # Check simple single-ingredient recipes where input & output are both in bin_prices
        ing_item = None
        ing_cnt = 1
        if isinstance(d.get("ingredient"), dict) and isinstance(d["ingredient"].get("item"), str):
            ing_item = d["ingredient"]["item"]
        elif isinstance(d.get("ingredients"), list) and len(d["ingredients"]) == 1 and isinstance(d["ingredients"][0], dict) and isinstance(d["ingredients"][0].get("item"), str):
            ing_item = d["ingredients"][0]["item"]
        if not ing_item or ing_item not in bin_prices:
            continue
        in_val = bin_prices[ing_item][0] * ing_cnt
        for out_id, out_cnt in rec["results"]:
            if out_id == ing_item or out_id not in bin_prices:
                continue
            out_val = bin_prices[out_id][0] * out_cnt
            # Flag if converting 1 item yields > 2.2x shipping bin value (e.g. accidental cut-cheese or nugget loop)
            if in_val > 0 and out_val > in_val * 2.2:
                recipe_arbitrage.append(
                    {"recipe": rec["id"], "type": rec["type"], "in": ing_item, "in_c": in_val, "out": f"{out_cnt}x {out_id}", "out_c": out_val, "mult": out_val / in_val}
                )

    # 5. Carry On Exploit & Stale Config Audit
    carryon_path = CONFIG_DIR / "carryon-common.toml"
    carryon_data = tomllib.loads(carryon_path.read_text(encoding="utf-8")) if carryon_path.exists() else {}
    bl = carryon_data.get("blacklist", {})
    forbidden_tiles: list[str] = list(bl.get("forbiddenTiles", []))
    forbidden_entities: list[str] = list(bl.get("forbiddenEntities", []))

    def tile_blacklisted(block_id: str) -> bool:
        for pat in forbidden_tiles:
            if pat.startswith("#"):
                continue
            if fnmatch.fnmatch(block_id, pat):
                return True
        return False

    carryon_legacy_tags = [t for t in forbidden_tiles if t.startswith("#forge:")]
    carryon_stale_entries = [
        e for e in (forbidden_tiles + forbidden_entities)
        if not e.startswith("#") and e.split(":")[0] in DROPPED_1201_NAMESPACES
    ]

    # Identify stateful/multiblock/inventory blocks across CARRYON_AUDIT_NAMESPACES not covered by Carry On blacklist
    stateful_kw = re.compile(
        r"(?:controller|machine|reactor|generator|furnator|magmator|solar|thermo|energizing|ender_cell|ender_gate|"
        r"transmitter|drawer|cabinet|storage|compacting|table|anvil|keg|cask|altar|station|bench|press|macerator|"
        r"turret|foundry|drain|tank|basin|plug|point|pedestal|library|shelf|bookshelf|extractor|infuser|smelter|"
        r"mill|binder|spawner|crusher|assembler|centrifuge|pulverizer|forge|laser|quarry|boiler|coke_oven|"
        r"hull|hatch|trading_post|trough|shrine|cauldron|brazier|crucible|well|collector|breaker|placer|clicker)"
    )
    non_be_decor = re.compile(r"(?:_pressure_plate$|^additions/|pedestals/)")
    carryon_missing_by_ns: dict[str, list[str]] = defaultdict(list)
    for ns in CARRYON_AUDIT_NAMESPACES:
        if any(p == f"{ns}:*" for p in forbidden_tiles):
            continue
        ns_blocks = sorted(
            b for b in idx.blocks
            if b.startswith(f"{ns}:")
            and stateful_kw.search(b.split(":", 1)[1])
            and not non_be_decor.search(b.split(":", 1)[1])
        )
        uncovered = [b for b in ns_blocks if not tile_blacklisted(b)]
        if uncovered:
            carryon_missing_by_ns[ns] = uncovered
    # Note: Easy Anvils attaches persistent item-slot BlockEntity NBT to vanilla anvils!
    easyanvils_unprotected = not all(
        tile_blacklisted(a) for a in ("minecraft:anvil", "minecraft:chipped_anvil", "minecraft:damaged_anvil")
    )

    # Check Boss entities missing from Carry On forbiddenEntities
    boss_tag_entities: set[str] = set()
    boss_compat = KUBEJS_DIR / "server_scripts" / "05_compat_boss_anti_cheese.js"
    if boss_compat.exists():
        boss_tag_entities = set(re.findall(r"['\"]([a-z0-9_]+:[a-z0-9_]+)['\"]", boss_compat.read_text(encoding="utf-8", errors="ignore")))
    missing_carryon_bosses = []
    for ent in sorted(boss_tag_entities):
        if ent.split(":")[0] in ("c", "forge", "minecraft", "synota", "enderio", "industrialforegoing", "justdirethings", "ars_nouveau", "evilcraft"):
            continue
        if not any(fnmatch.fnmatch(ent, pat) for pat in forbidden_entities):
            missing_carryon_bosses.append(ent)

    return {
        "shipping_bin_trades": len(bin_prices),
        "market_checked": market_checked,
        "market_violations": market_violations,
        "alkahestry_charges": sorted(alkahestry_charges, key=lambda x: -x["charge"]),
        "alkahestry_dupes": sorted(alkahestry_dupes, key=lambda x: (-x["sell_gain_c"], x["item"])),
        "alkahestry_exploits": sorted(alkahestry_exploits, key=lambda x: (-x["sell_gain_c"], x["item"])),
        "alkahestry_guarded_in_kubejs": alkahestry_guarded_in_kubejs,
        "recipe_arbitrage": sorted(recipe_arbitrage, key=lambda x: -x["mult"])[:40],
        "carryon_legacy_tags": carryon_legacy_tags,
        "carryon_stale_entries": sorted(set(carryon_stale_entries)),
        "carryon_missing_by_ns": dict(carryon_missing_by_ns),
        "carryon_be_classes": {k: sorted(v) for k, v in sorted(idx.block_entities.items()) if k in carryon_missing_by_ns},
        "easyanvils_unprotected": easyanvils_unprotected,
        "missing_carryon_bosses": missing_carryon_bosses,
    }


# ---------------------------------------------------------------------------
# Audit Section 3 — Structure, Mob & Biome Spawn Mapping (All 5 Dimensions)
# ---------------------------------------------------------------------------

def audit_structures_mobs_biomes(idx: JarIndex) -> dict[str, Any]:
    # 1. Structure coverage: #synota:tier_1..4 + StructureTierRegistry.java + StructureDiscoveryHandler.java
    struct_tag_dir = COMPANION_RES_DIR / "data" / "synota" / "tags" / "worldgen" / "structure"
    tagged_structures: dict[str, int] = {}
    for t in range(1, 5):
        p = struct_tag_dir / f"tier_{t}.json"
        if p.exists():
            d = json.loads(p.read_text(encoding="utf-8"))
            for v in d.get("values", []):
                vid = v.get("id", "") if isinstance(v, dict) else str(v)
                if vid:
                    tagged_structures[vid] = t

    str_reg_txt = (COMPANION_JAVA_DIR / "progression" / "StructureTierRegistry.java").read_text(encoding="utf-8", errors="ignore")
    reg_structures = set(re.findall(r'"([a-z0-9_]+:[a-z0-9_/-]+)"', str_reg_txt))

    disc_txt = (COMPANION_JAVA_DIR / "progression" / "StructureDiscoveryHandler.java").read_text(encoding="utf-8", errors="ignore")
    disc_structures = set(re.findall(r'EXACT_LANDMARKS\.put\s*\(\s*"([a-z0-9_]+:[a-z0-9_/-]+)"', disc_txt))
    # Also check prefix/namespace fallback rules in StructureDiscoveryHandler
    has_namespace_fallback = "rawNamespace" in disc_txt or "formatReadableName" in disc_txt

    # Filter out pure villages / bridges / cosmetic micro-props / uninstalled-mod compat structures
    minor_struct_re = re.compile(
        r"(?:village|bridge|road|well|campsite|guide_post|sign|ruined_portal|shipwreck|buried_treasure|"
        r"igloo|desert_pyramid|jungle_pyramid|swamp_hut|pillager_outpost|trail_ruins|ocean_ruin|fossil|"
        r"mineshaft|nether_fossil|lush_arch|arch|hay_bale|scarecrow|fountain|statue|shrine_small|tent|"
        r"large_aercloud|ironwood_gour_plateau|large_cold_lake|sharpened_rock)"
    )
    uninstalled_compat_structs = {
        "totw_modded:everbright", "totw_modded:everdawn", "totw_modded:glacio", "totw_modded:mars",
        "totw_modded:mercury", "totw_modded:moon", "totw_modded:ratlantis", "totw_modded:tw_canopy",
        "totw_modded:tw_mangrove", "totw_modded:venus",
    }

    all_structures = sorted(idx.structures.keys())
    untagged_major_structures = []
    untagged_all_structures = []
    missing_banner_major = []
    for sid in all_structures:
        if sid in uninstalled_compat_structs:
            continue
        in_tier = (sid in tagged_structures) or (sid in reg_structures)
        if not in_tier:
            untagged_all_structures.append(sid)
            if not minor_struct_re.search(sid.split(":", 1)[1]):
                untagged_major_structures.append(sid)
        # Every structure in #synota:tier_1..4 should ideally have a clean banner or intentional exclusion
        if sid in tagged_structures and sid not in disc_structures:
            missing_banner_major.append((sid, tagged_structures[sid]))

    # 2. Biome coverage across all 5 dimensions (biome_tier_0..4.json + ambientfog/biome_fog.json)
    biome_tier_map: dict[str, int] = {}
    for t in range(5):
        p = KUBEJS_DIR / "data" / "synota" / "tags" / "worldgen" / "biome" / f"biome_tier_{t}.json"
        if p.exists():
            d = json.loads(p.read_text(encoding="utf-8"))
            for v in d.get("values", []):
                vid = v.get("id", "") if isinstance(v, dict) else str(v)
                if vid and not vid.startswith("#"):
                    biome_tier_map[vid] = t

    fog_path = CONFIG_DIR / "ambientfog" / "biome_fog.json"
    fog_biomes: set[str] = set()
    if fog_path.exists():
        fog_data = json.loads(fog_path.read_text(encoding="utf-8"))
        fog_biomes = set(fog_data.get("biomes", {}).keys())

    # Active worldgen biomes across the 5 dimensions (exclude technical/placeholder non-worldgen biomes)
    technical_non_worldgen_biomes = {
        "minecraft:the_void",
        "blueprint:original_source_marker",
        "terrablender:deferred_placeholder",
        "ars_nouveau:jar",
    }
    all_biomes = sorted(b for b in (idx.biomes | VANILLA_1211_BIOMES) if b not in technical_non_worldgen_biomes)
    missing_biome_tier = sorted(b for b in all_biomes if b not in biome_tier_map)
    missing_biome_fog = sorted(
        b for b in all_biomes
        if b not in fog_biomes and not b.startswith(("compactmachines:", "minecraft:the_end", "minecraft:end_", "minecraft:small_end", "nullscape:"))
    )

    # 3. Vanilla-only biome tags & REAL leftover #forge:* references (excluding harmless paired optional #forge:+#c:)
    forge_tag_remnants: list[tuple[str, str]] = []
    paired_optional_forge_count = 0
    vanilla_only_structure_tags: list[tuple[str, list[str]]] = []
    for sid, info in sorted(idx.structures.items()):
        ns = sid.split(":", 1)[0]
        if ns in ("minecraft", "terralith", "incendium", "nullscape", "aether", "deep_aether", "eternal_starlight", "biomeswevegone", "tectonic"):
            continue
        bref = info.get("biomes")
        if isinstance(bref, str):
            if bref.startswith("#forge:"):
                forge_tag_remnants.append((sid, bref))
            elif bref.startswith("#"):
                tid = bref[1:]
                tinfo = idx.biome_tags.get(tid)
                if tinfo:
                    raw_vals = tinfo["values"]
                    vals = [v.get("id", "") if isinstance(v, dict) else str(v) for v in raw_vals]
                    has_c_sibling = any(v.startswith("#c:") for v in vals)
                    for rv in raw_vals:
                        vid = rv.get("id", "") if isinstance(rv, dict) else str(rv)
                        is_opt = isinstance(rv, dict) and rv.get("required") is False
                        if vid.startswith("#forge:"):
                            if is_opt and has_c_sibling:
                                paired_optional_forge_count += 1
                            else:
                                forge_tag_remnants.append((f"tag #{tid} ({sid})", vid))
                    # Check if ALL values are literal minecraft: biomes (no #c:, no #minecraft:is_*, no modded biomes)
                    if vals and all(v.startswith("minecraft:") for v in vals) and not any(v.startswith("#") for v in vals):
                        vanilla_only_structure_tags.append((f"{sid} -> #{tid}", vals[:8]))
            elif bref.startswith("minecraft:"):
                vanilla_only_structure_tags.append((sid, [bref]))

    # Also check ALL biome tags directly for unpaired #forge: entries (like nova_structures:collections/icy)
    for tid, tinfo in sorted(idx.biome_tags.items()):
        raw_vals = tinfo["values"]
        vals = [v.get("id", "") if isinstance(v, dict) else str(v) for v in raw_vals]
        has_c_sibling = any(v.startswith("#c:") for v in vals)
        for rv in raw_vals:
            vid = rv.get("id", "") if isinstance(rv, dict) else str(rv)
            is_opt = isinstance(rv, dict) and rv.get("required") is False
            if vid.startswith("#forge:") and not (is_opt and has_c_sibling):
                forge_tag_remnants.append((f"biome tag #{tid} ({tinfo['source']})", vid))

    vanilla_only_mob_spawns: list[tuple[str, str, list[str]]] = []
    legacy_forge_modifiers: list[tuple[str, str]] = []
    for mid, minfo in sorted(idx.biome_modifiers.items()):
        d = minfo["data"]
        if minfo.get("legacy_forge"):
            legacy_forge_modifiers.append((mid, minfo["source"]))
        bval = d.get("biomes")
        raw_str = json.dumps(d)
        if ("#forge:" in raw_str or '"forge:' in raw_str) and not minfo.get("legacy_forge"):
            forge_tag_remnants.append((f"biome_modifier {mid} ({minfo['source']})", "contains #forge:/forge:"))
        if str(d.get("type", "")).endswith("add_spawns"):
            spawners = d.get("spawners", [])
            if isinstance(spawners, dict):
                spawners = [spawners]
            mobs = [str(s.get("type", "?")) for s in spawners if isinstance(s, dict)]
            if isinstance(bval, str) and bval.startswith("minecraft:"):
                vanilla_only_mob_spawns.append((mid, bval, mobs))
            elif isinstance(bval, list) and bval and all(isinstance(x, str) and x.startswith("minecraft:") for x in bval):
                vanilla_only_mob_spawns.append((mid, ", ".join(bval[:6]), mobs))
            elif isinstance(bval, str) and bval.startswith("#"):
                tid = bval[1:]
                tinfo = idx.biome_tags.get(tid)
                if tinfo:
                    vals = [v.get("id", "") if isinstance(v, dict) else str(v) for v in tinfo["values"]]
                    if vals and all(v.startswith("minecraft:") for v in vals):
                        vanilla_only_mob_spawns.append((mid, f"#{tid} ({', '.join(vals[:5])})", mobs))

    # Also check KubeJS biome tags directly for #forge:
    for p in sorted((KUBEJS_DIR / "data").rglob("tags/worldgen/biome/**/*.json")):
        txt = p.read_text(encoding="utf-8", errors="ignore")
        if "#forge:" in txt:
            forge_tag_remnants.append((str(p.relative_to(ROOT)), "#forge: in KubeJS biome tag"))

    return {
        "total_structures": len(all_structures),
        "tagged_structures": len(tagged_structures),
        "discovery_banners": len(disc_structures),
        "has_namespace_fallback": has_namespace_fallback,
        "untagged_major_structures": untagged_major_structures,
        "untagged_all_count": len(untagged_all_structures),
        "missing_banner_tagged": sorted(missing_banner_major),
        "total_biomes": len(all_biomes),
        "missing_biome_tier": missing_biome_tier,
        "missing_biome_fog": missing_biome_fog,
        "forge_tag_remnants": sorted(set(forge_tag_remnants)),
        "paired_optional_forge_count": paired_optional_forge_count,
        "legacy_forge_modifiers": legacy_forge_modifiers,
        "vanilla_only_structure_tags": vanilla_only_structure_tags,
        "vanilla_only_mob_spawns": vanilla_only_mob_spawns,
    }


# ---------------------------------------------------------------------------
# Audit Section 4 — Structure & Mob Loot Table Audit
# ---------------------------------------------------------------------------

def audit_loot_tables(idx: JarIndex) -> dict[str, Any]:
    loot_js = (KUBEJS_DIR / "server_scripts" / "06_loot_balance.js").read_text(encoding="utf-8", errors="ignore")
    boss_js = ""
    for fn in ("04_loot_and_bosses.js", "04b_bosses_tier2_3.js", "04c_bosses_tier4_5.js", "05_compat_wave9_mods.js"):
        p = KUBEJS_DIR / "server_scripts" / fn
        if p.exists():
            boss_js += "\n" + p.read_text(encoding="utf-8", errors="ignore")

    # Namespaces explicitly handled in synotaGetStructureLootTier() in 06_loot_balance.js
    handled_chest_ns = set(re.findall(r"ns\s*===\s*['\"]([a-z0-9_]+)['\"]", loot_js))
    handled_explicit_tables = set(re.findall(r"['\"]([a-z0-9_]+:(?:chests|spawners|entities)/[a-z0-9_/-]+)['\"]", loot_js))
    handled_entities = set(re.findall(r"['\"]([a-z0-9_]+:[a-z0-9_]+)['\"]", loot_js + "\n" + boss_js))

    # Tier 3-4 high-value leak items to flag in Tier 0-1 structure chests
    t34_leak_items = {
        "minecraft:netherite_ingot", "minecraft:netherite_scrap", "minecraft:ancient_debris",
        "minecraft:netherite_sword", "minecraft:netherite_chestplate", "minecraft:netherite_helmet",
        "minecraft:netherite_leggings", "minecraft:netherite_boots", "minecraft:elytra",
        "minecraft:totem_of_undying", "minecraft:nether_star", "minecraft:heavy_core",
        "minecraft:mace", "minecraft:enchanted_golden_apple", "minecraft:diamond_block",
        "minecraft:emerald_block", "minecraft:gold_block",
    }

    # Exact Python mirror of synotaGetStructureLootTier(tableId) from 06_loot_balance.js
    def get_live_loot_tier(tid: str) -> int:
        if ":" not in tid:
            return 0
        ns, path = tid.split(":", 1)
        if ns == "minecraft":
            if path == "chests/end_city_treasure":
                return 4
            if path.startswith(("chests/bastion_", "chests/ancient_city", "chests/nether_fortress/")) or path == "chests/nether_bridge":
                return 3
            if path.startswith(("chests/trial_chambers/", "pots/trial_chambers/", "chests/illager_mansion/", "chests/stronghold_", "chests/shater")) or path in ("chests/woodland_mansion", "chests/chest_level_3", "chests/firewell_d"):
                return 2
            if path.startswith(("chests/shipwreck_", "chests/underwater_ruin_")) or path in (
                "chests/abandoned_mineshaft", "chests/simple_dungeon", "chests/desert_pyramid",
                "chests/jungle_temple", "chests/ruined_portal", "chests/buried_treasure",
                "chests/pillager_outpost", "chests/igloo_chest", "chests/chest_level_1", "chests/chest_level_2",
            ):
                return 1
            return 0
        if ns == "cataclysm":
            if path in ("chests/acropolis_treasure", "chests/desert_treasure", "chests/frosted_prison_treasure"):
                return 4
            return 2 if path.startswith("chests/") else 0
        if ns == "eternal_starlight":
            return 3 if path.startswith("chests/") else 0
        if ns in ("aether", "deep_aether"):
            return 2 if path.startswith("chests/") else 0
        if ns == "incendium":
            return 3
        if ns == "betterfortresses":
            return 3 if path.startswith("chests/") else 0
        if ns == "betterstrongholds":
            return 2 if path.startswith("chests/") else 0
        if ns == "betterdungeons":
            if path.startswith("small_nether_dungeon/"):
                return 3
            return 1 if "chests/" in path else 0
        if ns in ("betterdeserttemples", "betterjungletemples", "artifacts", "biomeswevegone"):
            return 1 if path.startswith("chests/") else 0
        if ns == "yungsextras":
            return 1 if path.startswith(("desert/", "chests/")) else 0
        if ns == "supplementaries":
            return 1 if path.startswith(("loot/galleon/", "chests/")) else 0
        if ns == "bosses_of_mass_destruction":
            if path == "chests/obsidilith":
                return 4
            if path == "chests/gauntlet":
                return 3
            return 2 if path.startswith("chests/") else 0
        if ns == "irons_spellbooks":
            if path.startswith(("chests/citadel/", "chests/battleground/")):
                return 3
            if path.startswith(("chests/catacombs/", "chests/evoker_fort", "chests/pyromancer_tower", "chests/mountain_tower", "chests/impaled_icebreaker")):
                return 2
            return 1 if path.startswith("chests/") else 0
        if ns == "terralith":
            if path.startswith("spire/"):
                return 2
            if path == "desert_outpost" or path.startswith(("village/", "ruin/", "underground/", "chests/")):
                return 1
            return 0
        if ns == "block_factorys_bosses":
            if path.startswith("chests/underworld_arena"):
                return 4
            if path.startswith("chests/dragon_tower"):
                return 3
            return 0
        if ns in ("beachparty", "crabbersdelight"):
            return 1 if path.startswith("chests/") else 0
        if ns == "tide":
            if not path.startswith("chests/crates/"):
                return 0
            if "end" in path or "purpur" in path:
                return 4
            if any(k in path for k in ("nether", "obsidian", "crimson", "warped")):
                return 3
            if "deep" in path or "ocean" in path:
                return 2
            return 1
        if ns == "hexerei":
            if path in ("chests/dark_coven_coffer", "chests/nature_coven_coffer"):
                return 2
            return 1 if path.startswith("chests/") else 0
        if ns == "scguns":
            if path in ("chests/trench_supply", "chests/village_gunsmith"):
                return 1
            if path.startswith(("chests/asgharian_", "chests/cog_chamber_", "chests/osgood_lab_")):
                return 2
            return 0
        if ns == "ars_additions":
            if path == "chests/nexus_tower":
                return 2
            if path in ("chests/arcane_library", "chests/ruined_portal"):
                return 1
            return 0
        if ns == "caverns_and_chasms":
            if path == "chests/vault":
                return 2
            if path in ("chests/simple_dungeon", "chests/abandoned_mineshaft"):
                return 1
            return 0
        if ns == "nova_structures":
            if path.startswith(("chests/end_", "pots/end_", "spawners/end_")):
                return 4
            if path.startswith(("chests/nether_", "chests/piglin_", "chests/hamlet/")):
                return 3
            if path.startswith(("chests/lone_citadel/", "spawners/lone_citadel/", "chests/trident_trial_monument/", "spawners/trident_trial_monument/", "chests/creeping_crypt/", "chests/illager_hideout")) or path in ("chests/shrine/combat_treasure_4", "chests/shrine/combat_treasure_5"):
                return 2
            return 1 if path.startswith("chests/") else 0
        if ns == "totw_modded":
            return 1
        if ns == "structory":
            return 2 if path.startswith(("harvest/manor2/", "harvest/old_manor/", "ruin/taiga/", "library/high")) else 1
        if ns == "structory_towers":
            if "end_tower" in path:
                return 4
            if any(k in path for k in ("crimson_", "warped_", "sword_portal")):
                return 3
            if any(k in path for k in ("farm_", "forager_", "nomad_", "small_firetower_", "taiga_")):
                return 1
            return 2
        if ns == "dungeons_arise":
            if not path.startswith("chests/"):
                return 0
            if path.startswith("chests/aviary/"):
                return 4
            if path.startswith(("chests/bandit_towers/", "chests/ceryneian_hind/", "chests/coliseum/", "chests/foundry/", "chests/heavenly_rider/", "chests/heavenly_challenger/", "chests/heavenly_conqueror/", "chests/keep_kayra/", "chests/mechanical_nest/", "chests/mining_system/", "chests/monastery/", "chests/mushroom_mines/", "chests/plague_asylum/", "chests/scorched_mines/", "chests/shiraz_palace/", "chests/typhon/", "chests/mines_treasure_big")):
                return 3
            if path.startswith(("chests/fishing_hut/", "chests/wishing_well/", "chests/small_prairie_house/", "chests/merchant_campsite/", "chests/small_blimp/", "chests/greenwood_pub/", "chests/jungle_tree_house/", "chests/mines_treasure_small")):
                return 1
            return 2
        if ns == "dungeons_arise_seven_seas":
            if not path.startswith("chests/"):
                return 0
            if path.startswith("chests/unicorn_galleon/"):
                return 3
            if path.startswith("chests/small_yacht/"):
                return 1
            return 2
        if ns == "explorify":
            if "end_shipwreck" in path:
                return 4
            if "black_spiral" in path:
                return 3
            if any(k in path for k in ("dark_forest_settlement", "mausoleum", "pyramid", "watchtower", "settlement")):
                return 2
            return 1
        if ns == "valhelsia_structures":
            if not path.startswith(("chests/", "treasure/")):
                return 0
            if path.startswith(("chests/castle", "chests/deep_spawner_room", "chests/forge", "chests/spawner_dungeon", "chests/witch_hut", "chests/treasure")):
                return 2
            return 1
        return 0

    # Pure loot-injection / addon namespaces (do NOT spawn standalone chests on their own)
    injection_only_ns = {
        "farmersdelight", "mynethersdelight", "silentgear", "sophisticatedbackpacks",
        "enigmaticlegacyplus", "forbidden_arcanus", "irons_jewelry", "wares", "lootr",
        "enderio", "cataclysm_spellbooks",
    }

    chest_tables_by_ns: dict[str, list[str]] = defaultdict(list)
    uncovered_structure_chest_ns: dict[str, list[str]] = defaultdict(list)
    uncovered_injection_ns: dict[str, list[str]] = defaultdict(list)
    plural_loot_tables: list[tuple[str, str]] = []
    unsanitized_t34_leaks: list[tuple[str, list[str]]] = []
    runtime_sanitized_t34_tables: list[tuple[str, int, list[str]]] = []

    for lt_id, info in sorted(idx.loot_tables.items()):
        ns, path = lt_id.split(":", 1)
        if info.get("plural") and ns != "minecraft":
            plural_loot_tables.append((lt_id, info["source"]))
        if path.startswith(("chests/", "chest/", "vault")) or info.get("type") in ("minecraft:chest", "minecraft:vault"):
            chest_tables_by_ns[ns].append(lt_id)
            if ns not in handled_chest_ns and lt_id not in handled_explicit_tables and ns not in ("minecraft", "ctov", "repurposed_structures"):
                if ns in injection_only_ns or path.startswith(("inject/", "modifiers/", "agreement/")) or "additional_" in path:
                    uncovered_injection_ns[ns].append(lt_id)
                else:
                    uncovered_structure_chest_ns[ns].append(lt_id)
            # Check for raw Tier 3-4 leak items in chest tables (excluding obvious T3-T4 dimensions/bosses)
            if ns not in ("cataclysm", "incendium", "nullscape", "eternal_starlight", "bosses_of_mass_destruction", "block_factorys_bosses", "lootr") and not any(
                k in path for k in ("end_city", "bastion", "fortress", "ancient_city", "nether", "void", "hell", "ominous", "heavenly", "foundry", "shiraz", "keep_kayra", "monastery", "mechanical_nest")
            ):
                leaks = sorted(info["items"] & t34_leak_items)
                if leaks:
                    live_tier = get_live_loot_tier(lt_id)
                    if live_tier in (1, 2):
                        runtime_sanitized_t34_tables.append((lt_id, live_tier, leaks))
                    elif live_tier == 0:
                        unsanitized_t34_leaks.append((lt_id, leaks))

    # Check boss entities from #c:bosses (05_compat_boss_anti_cheese.js) against 04*/06* coin coverage
    boss_compat = KUBEJS_DIR / "server_scripts" / "05_compat_boss_anti_cheese.js"
    canonical_bosses = set()
    if boss_compat.exists():
        for m in re.finditer(r"['\"]([a-z0-9_]+:[a-z0-9_]+)['\"]", boss_compat.read_text(encoding="utf-8", errors="ignore")):
            eid = m.group(1)
            if eid in idx.entities:
                canonical_bosses.add(eid)
    uncovered_bosses = sorted(b for b in canonical_bosses if b not in handled_entities)

    return {
        "total_loot_tables": len(idx.loot_tables),
        "total_chest_tables": sum(len(v) for v in chest_tables_by_ns.values()),
        "handled_chest_namespaces": sorted(handled_chest_ns),
        "uncovered_chest_ns": {k: v for k, v in sorted(uncovered_structure_chest_ns.items())},
        "uncovered_injection_ns": {k: v for k, v in sorted(uncovered_injection_ns.items())},
        "plural_loot_tables": plural_loot_tables[:40],
        "plural_loot_table_count": len(plural_loot_tables),
        "potential_t34_leaks": unsanitized_t34_leaks,
        "runtime_sanitized_t34_tables": runtime_sanitized_t34_tables,
        "uncovered_bosses": uncovered_bosses,
    }


# ---------------------------------------------------------------------------
# Audit Section 5 — 100% Culinary #synota:hearty_meals Audit
# ---------------------------------------------------------------------------

def audit_hearty_meals(idx: JarIndex) -> dict[str, Any]:
    hm_path = KUBEJS_DIR / "data" / "synota" / "tags" / "item" / "hearty_meals.json"
    current_hm: set[str] = set()
    if hm_path.exists():
        d = json.loads(hm_path.read_text(encoding="utf-8"))
        for v in d.get("values", []):
            vid = v.get("id", "") if isinstance(v, dict) else str(v)
            if vid and not vid.startswith("#"):
                current_hm.add(vid)

    # Gather all known food/drink items from tags + cooking/fermenting recipes + culinary namespaces
    food_tag_items: set[str] = set()
    for tid, vals in idx.item_tags.items():
        tl = tid.lower()
        if any(k in tl for k in ("food", "drink", "meal", "feast", "cheese", "pie", "soup", "stew", "sandwich", "tea", "wine", "beer", "brew", "cider", "jelly", "jam")):
            for v in vals:
                if not v.startswith("#") and ":" in v:
                    food_tag_items.add(v)

    # Word-boundary keywords for REAL prepared meals, cheeses, pies, stews, soups, sandwiches, desserts & fermented drinks
    prepared_meal_kw = re.compile(
        r"(?:^|_)(?:stew|soup|pasta|noodle|noodles|salad|sandwich|burger|hotdog|chilidog|wrap|roll|rolls|"
        r"pie|cake|cheesecake|tart|muffin|pudding|omelet|omelette|fondue|lasagna|pizza_slice|quiche_slice|"
        r"pierogi|dumpling|ratatouille|curry|stroganoff|skewer|barbecue|cheese_wedge|cider|tea|ale|beer|"
        r"mead|wine|vodka|rum|stout|grog|kombucha|nog|bloody_mary|grenadine|pale_jane|salty_folly|dross|"
        r"juice|soda|ice_cream|marmalade|jam|jelly|fudge|kimchi|kippers|pickled_pickles|tartar|"
        r"plate_of|bowl_of|broth|chowder|risotto|paella|burrito|taco|ramen|pho|sushi|onigiri|bento|"
        r"pancake|waffle|cookie|brownie|donut|doughnut|cupcake|pastry|croissant|strudel|cobbler|crumble|"
        r"sorbet|sundae|smoothie|milkshake|hot_cocoa|candied|caramel|lollipop|toffee|jerky|sausage|"
        r"bacon_and_eggs|ham_and|steak_and|fish_and|rice_with|mushroom_rice|fried_rice|cooked_rice|"
        r"nether_burger|fries|kebab|shawarma|meatball|cutlet|schnitzel|goulash|casserole|frittata|"
        r"quesadilla|empanada|gyoza|bao|dim_sum|tempura|teriyaki|bibimbap|porridge|oatmeal|granola|"
        r"parfait|tiramisu|creme|flan|custard|trifle|mousse|macaron|scone|biscuit|pretzel|bagel|brioche|"
        r"focaccia|flatbread|naan|tortilla|cornbread|garlic_bread|toast|toasts|bread_loaf|sourdough|"
        r"gingerbread|takoyaki|hot_wings|hot_cream|scotch_eggs|deviled_egg|tear_popsicle|roasted_sausage|"
        r"twisted_ghasta|roast_ear|crisp|stuffed_potato|tomato_sauce|chorus_sauce|cabbage_rolls|"
        r"baked_potato|pumpkin_pie|suspicious_stew|primordial_soup|bat_soup|forbidden_juice|"
        r"smoked_dragon_leg|smoked_bratwurst_sausage|fried_dragon_egg|eternal_steak)(?:$|_)"
    )
    # Simple single-ingredient cooked meats / fish / roasted produce (optional tier — report separately!)
    simple_cooked_kw = re.compile(
        r"(?:^(?:cooked|roasted|fried|smoked|grilled|dried)_|_steak$|_chop$|_chops$|_drumstick$)"
    )
    # Strictly exclude non-edible blocks, pots, feast blocks, tools, terracotta, debug items, raw bases/doughs
    exclude_non_meal = re.compile(
        r"(?:_crate$|_bag$|_sack$|_block$|_pot$|_wheel$|_bale$|_stove$|_furnace$|_keg$|_cask$|_knife$|"
        r"_cutting_board|_cabinet$|_shelf$|_basket$|_pan$|_skillet$|empty_|_seed$|_seeds$|_sapling$|"
        r"_log$|_wood$|_plank|_slab$|_stair|_fence$|_door$|_trapdoor$|_sign$|_boat$|_chest$|_bucket$|"
        r"_spawn_egg$|_terracotta$|_leaves$|^raw_|^unripe_|_dough$|_mixture$|_base$|_cutter|"
        r"flour$|batter$|butter$|salt$|oil$|vinegar$|yeast$|milk_bottle$|water_bottle$|cocoa_beans$|"
        r"^cocoa$|^bowl$|^azalea$|^ghast_tear$|^voidstone$|algaleaves|^debug_|^dog_food$|^horse_feed$|"
        r"^animal_feed$|^rotten_|^spoiled_|^poisonous_|spider_eye|bone$|skull|trophy|coin|token|key|"
        r"scroll|book|guide|recipe|sword|axe|pickaxe|shovel|hoe|helmet|chestplate|leggings|boots|ring|"
        r"amulet|charm|candle|lantern|lamp|torch|banner|carpet|rug|curtain|table|chair|stool|coaster|"
        r"tankard$|_ingot$|_nugget$|_ore$|_dust$|_gem$|_crystal$|_dye$|paint|ink|potion|splash_|"
        r"lingering_|tipped_|firework|music_disc|painting|honeycomb|beeswax|propolis|comb$|treat$|"
        r"cage$|vial$|flask$|beaker$|bottle_of_|potted_|wild_|_crop$|_bush$|_vine$|_flower$|_petals$|"
        r"_stem$|pie_crust|cocoa_powder|tea_leaves|tea_leaf|coffee_beans|straw|canvas|rope|tatami|"
        r"compost|mulch|rich_soil|safety_net|baobab_fruit$|glow_goop$|lunaris_cactus_gel$|"
        r"dried_chorus_flower$|dried_kelp$|drumstick$|_disc$|^mutton_chops$)"
    )
    # Placeable whole feast blocks / fluid forms whose edible slices/wedges/plates are already tagged
    exclude_exact_non_edible = {
        "brewinandchewin:pizza", "brewinandchewin:quiche",
        "brewinandchewin:flaxen_cheese", "brewinandchewin:scarlet_cheese",
        "mynethersdelight:stuffed_hoglin", "mynethersdelight:striderloaf",
        "mynethersdelight:cold_striderloaf", "mynethersdelight:ghasta",
        "minecraft:cake",  # placeable block (cake_slice is the edible handheld item)
        "farmersdelight:pumpkin_pie", "minecraft:pumpkin_pie",  # vanilla/placeable pie; slices are edible
    }

    extended_culinary_ns = CULINARY_MOD_NAMESPACES | {"dustydecorations", "irons_spellbooks", "relics", "artifacts"}
    candidate_edibles: set[str] = set()
    for item in idx.items:
        ns, path = item.split(":", 1)
        if ns not in extended_culinary_ns:
            continue
        if item in exclude_exact_non_edible or exclude_non_meal.search(path):
            continue
        if item in food_tag_items or item in idx.cooked_recipe_outputs or (ns in CULINARY_MOD_NAMESPACES and prepared_meal_kw.search(path)):
            candidate_edibles.add(item)

    missing_real_meals: dict[str, list[str]] = defaultdict(list)
    missing_simple_cooked: dict[str, list[str]] = defaultdict(list)
    raw_or_snack_excluded: dict[str, list[str]] = defaultdict(list)

    for item in sorted(candidate_edibles):
        if item in current_hm:
            continue
        ns, path = item.split(":", 1)
        # Require strong evidence for non-food-centric mods (must be in a food tag or cooking/fermenting recipe)
        if ns not in ("farmersdelight", "brewinandchewin", "aethersdelight", "mynethersdelight", "ends_delight"):
            if item not in food_tag_items and item not in idx.cooked_recipe_outputs:
                if not re.search(r"(?:^|_)(?:pie|stew|soup|cake|cookie|sandwich|burger|salad|pancake|porridge|skewer|jam|jelly|juice|gingerbread)(?:$|_)", path):
                    continue

        if prepared_meal_kw.search(path):
            missing_real_meals[ns].append(item)
        elif simple_cooked_kw.search(path) and (item in food_tag_items or item in idx.cooked_recipe_outputs):
            if ns == "minecraft":
                raw_or_snack_excluded[ns].append(item)
            else:
                missing_simple_cooked[ns].append(item)
        else:
            raw_or_snack_excluded[ns].append(item)

    return {
        "current_count": len(current_hm),
        "missing_real_meals": {k: sorted(v) for k, v in sorted(missing_real_meals.items()) if v},
        "missing_real_meals_total": sum(len(v) for v in missing_real_meals.values()),
        "missing_simple_cooked": {k: sorted(v) for k, v in sorted(missing_simple_cooked.items()) if v},
        "missing_simple_cooked_total": sum(len(v) for v in missing_simple_cooked.values()),
        "raw_snacks_excluded_total": sum(len(v) for v in raw_or_snack_excluded.values()),
    }


# ---------------------------------------------------------------------------
# Audit Section 6 — Zero Broken IDs & Keybind Integrity Check
# ---------------------------------------------------------------------------

def audit_ids_and_keybinds(idx: JarIndex) -> dict[str, Any]:
    known_mods = set(idx.mod_ids.keys()) | {"minecraft", "neoforge", "c", "forge", "synota", "synota_core", "synota_oracle"}
    known_all_items_blocks = idx.items | idx.blocks
    known_all_biomes = idx.biomes | VANILLA_1211_BIOMES
    known_all_structures = set(idx.structures.keys())

    # Scan files for IDs (distinguish CRITICAL hard refs vs WARN optional required:false refs)
    broken_hard_ids: list[tuple[str, str, str]] = []  # (file, id, reason)
    broken_opt_ids: list[tuple[str, str, str]] = []   # (file, id, reason)
    dropped_refs: list[tuple[str, str]] = []

    def check_id(rel_file: str, rid: str, kind: str, optional: bool = False) -> None:
        if rid.startswith("#") or "*" in rid or ("/" in rid and kind in ("item", "entity")):
            return
        ns, path = rid.split(":", 1)
        if ns in DROPPED_1201_NAMESPACES:
            dropped_refs.append((rel_file, rid))
            return
        if ns not in known_mods:
            return  # Ignore non-registry strings like URLs, colors, sound/effect/attribute/advancement/stat namespaces
        bucket = broken_opt_ids if optional else broken_hard_ids
        if kind == "biome":
            if rid not in known_all_biomes:
                bucket.append((rel_file, rid, "unknown biome"))
        elif kind == "structure":
            if rid not in known_all_structures:
                bucket.append((rel_file, rid, "unknown structure"))
        elif kind == "item":
            if rid not in known_all_items_blocks:
                bucket.append((rel_file, rid, "unknown item/block"))

    # 1. Check companion-mod datapack tags (exact item/block/structure IDs!)
    for p in sorted((COMPANION_RES_DIR / "data" / "synota" / "tags").rglob("*.json")):
        rel = p.relative_to(ROOT).as_posix()
        kind = "structure" if "worldgen/structure" in rel else "item"
        try:
            d = json.loads(p.read_text(encoding="utf-8"))
            for v in d.get("values", []):
                is_opt = isinstance(v, dict) and v.get("required") is False
                vid = v.get("id", "") if isinstance(v, dict) else str(v)
                if vid and ":" in vid and not vid.startswith("#"):
                    check_id(rel, vid, kind, optional=is_opt)
        except Exception:
            pass

    # 2. Check KubeJS datapack tags (biome & item/block tags) + shippingbin + bountiful
    for p in sorted((KUBEJS_DIR / "data").rglob("*.json")):
        rel = p.relative_to(ROOT).as_posix()
        try:
            d = json.loads(p.read_text(encoding="utf-8"))
        except Exception:
            continue
        if "/tags/worldgen/biome/" in rel:
            for v in d.get("values", []):
                is_opt = isinstance(v, dict) and v.get("required") is False
                vid = v.get("id", "") if isinstance(v, dict) else str(v)
                if vid and ":" in vid and not vid.startswith("#"):
                    check_id(rel, vid, "biome", optional=is_opt)
        elif "/tags/item/" in rel or "/tags/block/" in rel:
            for v in d.get("values", []):
                is_opt = isinstance(v, dict) and v.get("required") is False
                vid = v.get("id", "") if isinstance(v, dict) else str(v)
                if vid and ":" in vid and not vid.startswith("#"):
                    check_id(rel, vid, "item", optional=is_opt)
        elif "/shippingbin/trades/" in rel:
            ing = d.get("input", {}).get("ingredient", {}).get("item")
            out = d.get("output", {}).get("id") or d.get("output", {}).get("item")
            if isinstance(ing, str) and ":" in ing:
                check_id(rel, ing, "item")
            if isinstance(out, str) and ":" in out:
                check_id(rel, out, "item")
        elif "/bountiful/bounty_pools/" in rel:
            for entry in d.get("content", {}).values() if isinstance(d.get("content"), dict) else []:
                if not isinstance(entry, dict):
                    continue
                etype = entry.get("type", "")
                content = entry.get("content", "")
                if isinstance(content, str) and ":" in content and not content.startswith("#"):
                    if etype == "item":
                        check_id(rel, content, "item")
                    elif etype == "entity" and content not in idx.entities:
                        broken_hard_ids.append((rel, content, "unknown entity"))

    # 3. Check FTB Quests SNBT item IDs
    for p in sorted((CONFIG_DIR / "ftbquests" / "quests" / "chapters").glob("*.snbt")):
        rel = p.relative_to(ROOT).as_posix()
        txt = p.read_text(encoding="utf-8", errors="ignore")
        for m in re.finditer(r'(?:item|icon):\s*"([a-z0-9_]+:[a-z0-9_]+)"', txt):
            check_id(rel, m.group(1), "item")
        for m in re.finditer(r'item:\s*\{[^}]*\bid:\s*"([a-z0-9_]+:[a-z0-9_]+)"', txt):
            check_id(rel, m.group(1), "item")
        for m in re.finditer(r'entity:\s*"([a-z0-9_]+:[a-z0-9_]+)"', txt):
            eid = m.group(1)
            if eid.split(":")[0] in DROPPED_1201_NAMESPACES:
                dropped_refs.append((rel, eid))
            elif eid not in idx.entities:
                broken_hard_ids.append((rel, eid, "unknown entity"))

    # 4. Check KubeJS scripts for any dropped 1.20.1 mod references (ignoring comments)
    for p in sorted(KUBEJS_DIR.rglob("*.js")):
        rel = p.relative_to(ROOT).as_posix()
        for lineno, line in enumerate(p.read_text(encoding="utf-8", errors="ignore").splitlines(), start=1):
            code = line.split("//", 1)[0]
            for m in re.finditer(r"['\"]([a-z0-9_]+):([a-z0-9_/]+)['\"]", code):
                ns = m.group(1)
                if ns in DROPPED_1201_NAMESPACES:
                    dropped_refs.append((f"{rel}:{lineno}", f"{ns}:{m.group(2)}"))

    # 5. Keybind Conflict Integrity Check (pack/config/defaultoptions/keybindings.txt)
    kb_path = CONFIG_DIR / "defaultoptions" / "keybindings.txt"
    key_to_actions: dict[str, list[str]] = defaultdict(list)
    kb_total = 0
    kb_bound = 0
    # Context-isolated keys that legitimately share a physical key (GUI-only, movement, mount, modifier-contextual)
    gui_or_context_exempt = {
        "key_key.jei.showRecipe", "key_key.jei.showUses", "key_key.jei.bookmark", "key_key.jei.cheatOneItem",
        "key_key.jei.cheatItemStack", "key_key.jei.toggleOverlay", "key_key.jei.focusSearch",
        "key_key.jei.previousPage", "key_key.jei.nextPage", "key_key.jei.copy.recipe.id",
        "key_key.jei.toggleCheatMode", "key_key.jei.toggleEditMode", "key_key.jei.toggleHideIngredient",
        "key_key.jei.toggleWildcardHideIngredient", "key_key.jei.previousCategory", "key_key.jei.nextCategory",
        "key_key.jei.showRecipe2", "key_key.jei.showUses2", "key_key.jei.recipeBack",
        "key_key.jei.previousSearch", "key_key.jei.nextSearch", "key_key.jei.clearSearchBar",
        "key_key.jei.closeRecipeGui", "key_key.jei.toggleCheatModeConfigButton",
        "key_key.saveToolbarActivator", "key_key.loadToolbarActivator",
        "key_key.spectatorOutlines", "key_key.smoothCamera", "key_key.fullscreen",
        "key_key.screenshot", "key_key.togglePerspective", "key_key.advancements",
        "key_key.chat", "key_key.command", "key_key.playerlist", "key_key.socialInteractions",
        "key_key.swapOffhand", "key_key.drop", "key_key.inventory", "key_key.sprint", "key_key.sneak",
        "key_key.jump", "key_key.forward", "key_key.back", "key_key.left", "key_key.right",
        "key_key.attack", "key_key.use", "key_key.pickItem",
        "key_equipmentcompare.key.showTooltips",
        "key_key.trashslot.delete", "key_key.trashslot.delete_all", "key_key.trashslot.toggle",
        "key_key.trashslot.toggle_lock",
        "key_key.mousetweaks.wheelSearchOrder",
        "key_key.epicfight.dodge", "key_key.epicfight.weapon_innate_skill", "key_key.epicfight.mover_skill",
        "key_key.epicfight.switch_mode",
        "key_key.hotbar.1", "key_key.hotbar.2", "key_key.hotbar.3", "key_key.hotbar.4",
        "key_key.hotbar.5", "key_key.hotbar.6", "key_key.hotbar.7", "key_key.hotbar.8", "key_key.hotbar.9",
        "key_key.ftbchunks.minimap.zoomIn", "key_key.ftbchunks.minimap.zoomOut",
        "key_key.hexerei.broomFlyUp", "key_key.hexerei.broomFlyDown", "key_key.hexerei.broomDismount",
        "key_key.hexerei.broomActivate",
        "key_key.aether.open_accessories.desc",
        "key_key.curios.open.desc",
        "key_key.refinedstorage.clear_crafting_grid_matrix_to_network",
        "key_key.refinedstorage.clear_crafting_grid_matrix_to_inventory",
    }
    if kb_path.exists():
        for raw_line in kb_path.read_text(encoding="utf-8", errors="ignore").splitlines():
            line = raw_line.strip()
            if not line or line.startswith("#") or ":" not in line:
                continue
            action, binding = line.split(":", 1)
            kb_total += 1
            if binding in ("key.keyboard.unknown", "") or binding.endswith(":NONE"):
                continue
            kb_bound += 1
            key_to_actions[binding].append(action)

    raw_collisions = {k: v for k, v in sorted(key_to_actions.items()) if len(v) > 1}
    actionable_collisions: dict[str, list[str]] = {}
    for k, actions in raw_collisions.items():
        non_exempt = [a for a in actions if a not in gui_or_context_exempt and not a.startswith(("key_key.jei.", "key_key.hotbar.", "key_key.mekanism."))]
        if len(non_exempt) > 1:
            actionable_collisions[k] = actions

    # 6. Duplicate .pw.toml filename check (two manifests targeting the exact same JAR filename)
    pw_by_fn: dict[str, list[str]] = defaultdict(list)
    for pw in sorted(MODS_MANIFEST_DIR.glob("*.pw.toml")):
        try:
            fn = str(parse_pw_toml(pw).get("filename", ""))
            if fn:
                pw_by_fn[fn].append(pw.name)
        except Exception:
            pass
    duplicate_pw_manifests = {fn: names for fn, names in sorted(pw_by_fn.items()) if len(names) > 1}

    return {
        "broken_hard_ids": sorted(set(broken_hard_ids)),
        "broken_opt_ids": sorted(set(broken_opt_ids)),
        "broken_ids": sorted(set(broken_hard_ids) | set(broken_opt_ids)),
        "dropped_refs": sorted(set(dropped_refs)),
        "duplicate_pw_manifests": duplicate_pw_manifests,
        "kb_total": kb_total,
        "kb_bound": kb_bound,
        "raw_keybind_collisions": raw_collisions,
        "actionable_keybind_collisions": actionable_collisions,
    }


# ---------------------------------------------------------------------------
# Report Formatter (Markdown, Grouped by Section + Agent 1-6 Action Checklist)
# ---------------------------------------------------------------------------

def git_short_head() -> str:
    # Read .git/HEAD directly first so sandboxed runs never invoke xcode-select/git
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
    try:
        return subprocess.check_output(
            ["git", "rev-parse", "--short", "HEAD"], cwd=ROOT, text=True, stderr=subprocess.DEVNULL
        ).strip()
    except Exception:
        return "unknown"


def render_report(
    idx: JarIndex,
    s1: dict[str, Any],
    s2: dict[str, Any],
    s3: dict[str, Any],
    s4: dict[str, Any],
    s5: dict[str, Any],
    s6: dict[str, Any],
) -> str:
    head = git_short_head()
    lines: list[str] = []
    w = lines.append

    w("# Wave 6 Static QA, Exploit & Full-Pack Coverage Audit (`neoforge-1.21.1`)")
    w("")
    w(f"> **Generated deterministically by:** `python3 scripts/qa_audit.py`")
    w(f"> **Baseline Commit:** `neoforge-1.21.1` @ `{head}` · Minecraft `1.21.1` · NeoForge `21.1.268`")
    w(f"> **JARs Audited:** **`{idx.jars_scanned}`** mod JARs (`{len(idx.mod_ids)}` modIds, `{len(idx.items):,}` items, `{len(idx.blocks):,}` blocks, `{len(idx.entities):,}` entities, `{s3['total_biomes']}` biomes, `{s3['total_structures']}` structures, `{s4['total_loot_tables']:,}` loot tables)")
    if idx.missing_jars:
        w(f"> **WARNING — Missing JARs ({len(idx.missing_jars)}):** {', '.join(idx.missing_jars[:10])}")
    w("")
    w("---")
    w("")

    # Executive Summary Table
    w("## Executive Dashboard")
    w("")
    w("| Audit Area | Status | Key Findings |")
    w("| :--- | :---: | :--- |")
    w(f"| **1. Weapons & Armor Coverage** | {'WARN' if (s1['missing_gate_weapons'] or s1['missing_gate_armors'] or s1['missing_ef_melee']) else 'PASS'} | `{s1['total_weapons']}` weapons & `{s1['total_armors']}` armor items scanned · `{len(s1['missing_gate_weapons'])}` ungated weapons · `{len(s1['missing_gate_armors'])}` ungated armors · `{len(s1['missing_ef_melee'])}` melee items without Epic Fight JSON · `{len(s1['missing_perk_weapons'])}` weapons missing BOTH `WeaponClassifier` & `08_perk_subcategory_tags.js` |")
    alka_summary = "**GUARDED in KubeJS**" if s2["alkahestry_guarded_in_kubejs"] else f"{len(s2['alkahestry_exploits'])} high-value, **unguarded**"
    w(f"| **2. Economy, Dupe & Carry On** | {'CRITICAL' if (s2['market_violations'] or s2['alkahestry_exploits'] or s2['carryon_missing_by_ns'] or s2.get('easyanvils_unprotected')) else 'PASS'} | Market anti-arbitrage: `{s2['market_checked'] - len(s2['market_violations'])}/{s2['market_checked']}` `>= 2.5×` · Reliquary Alkahestry dupe recipes: `{len(s2['alkahestry_dupes'])}` ({alka_summary}) · Carry On: `{len(s2['carryon_missing_by_ns'])}` namespaces unblacklisted, `{len(s2['carryon_legacy_tags'])}` legacy `#forge:` tags, `{len(s2['carryon_stale_entries'])}` stale 1.20.1 entries |")
    w(f"| **3. Structures, Mobs & Biomes** | {'WARN' if (s3['missing_biome_tier'] or s3['forge_tag_remnants'] or s3['legacy_forge_modifiers'] or s3['vanilla_only_structure_tags']) else 'PASS'} | `{s3['tagged_structures']}` tagged structures, `{s3['discovery_banners']}` exact banners (`{len(s3['missing_banner_tagged'])}` missing) · `{len(s3['missing_biome_tier'])}` biomes missing `biome_tier_*` · `{len(s3['missing_biome_fog'])}` biomes missing `biome_fog.json` · `{len(s3['forge_tag_remnants']) + len(s3['legacy_forge_modifiers'])}` real `#forge:` remnants |")
    w(f"| **4. Loot Tables & Leaks** | {'WARN' if (s4['uncovered_chest_ns'] or s4['potential_t34_leaks'] or s4['uncovered_bosses']) else 'PASS'} | `{s4['total_chest_tables']}` chest/vault tables · `{len(s4['uncovered_chest_ns'])}` standalone structure chest namespaces unmapped · `{len(s4['potential_t34_leaks'])}` **un-sanitized (`sTier=0`)** early chest tables with raw T3–4 items (`{len(s4['runtime_sanitized_t34_tables'])}` already runtime-sanitized) · `{len(s4['uncovered_bosses'])}` uncovered boss |")
    w(f"| **5. Culinary `#synota:hearty_meals`** | {'WARN' if s5['missing_real_meals_total'] else 'PASS'} | `{s5['current_count']}` currently tagged · **`{s5['missing_real_meals_total']}`** real prepared meals/cheeses/pies/stews/drinks missing across `{len(s5['missing_real_meals'])}` mods (`{s5['missing_simple_cooked_total']}` optional single-ingredient cooked foods · `{s5['raw_snacks_excluded_total']}` raw/snacks excluded) |")
    w(f"| **6. Broken IDs & Keybinds** | {'CRITICAL' if (s6['broken_hard_ids'] or s6['dropped_refs'] or s6['actionable_keybind_collisions']) else 'WARN' if s6['broken_opt_ids'] else 'PASS'} | **`{len(s6['broken_hard_ids'])}` CRITICAL hard broken IDs** (breaks tag load!) · `{len(s6['broken_opt_ids'])}` stale optional (`required:false`) dead biome IDs · `{len(s6['dropped_refs'])}` dropped 1.20.1 refs · `{len(s6['actionable_keybind_collisions'])}` keybind conflicts (`{s6['kb_bound']}` bound / `{s6['kb_total']}` entries) |")
    w("")
    w("---")
    w("")

    # Section 1
    w("## 1. Weapon & Armor Tier / Balance / Epic Fight Coverage")
    w("")
    w(f"- **Inventory:** `{s1['total_weapons']}` progression weapons (`{s1['total_melee']}` melee), `{s1['total_armors']}` armor items, `{s1['ef_weapon_caps_loaded']}` Epic Fight weapon JSONs loaded (JARs + KubeJS), `{s1['ef_armor_caps_loaded']}` Epic Fight armor JSONs loaded.")
    w(f"- **Compendium Mod Gaps:** Weapon mods without Compendium cards: `{', '.join(s1['weapon_mods_missing_compendium']) or 'None'}` · Armor mods without Compendium cards: `{', '.join(s1['armor_mods_missing_compendium']) or 'None'}`.")
    w("")

    def emit_grouped_list(title: str, items: list[str], limit_per_ns: int = 25) -> None:
        w(f"### {title} ({len(items)})")
        if not items:
            w("- None — 100% covered.")
            w("")
            return
        by_ns: dict[str, list[str]] = defaultdict(list)
        for it in items:
            by_ns[it.split(":", 1)[0]].append(it.split(":", 1)[1])
        for ns, paths in sorted(by_ns.items()):
            shown = ", ".join(f"`{p}`" for p in paths[:limit_per_ns])
            extra = f" *(+{len(paths) - limit_per_ns} more)*" if len(paths) > limit_per_ns else ""
            w(f"- **`{ns}` ({len(paths)}):** {shown}{extra}")
        w("")

    emit_grouped_list("1.1 Progression Weapons Missing Explicit AStages Gate (`02*.js`)", s1["missing_gate_weapons"], 20)
    emit_grouped_list("1.2 Progression Armors Missing Explicit AStages Gate (`02*.js`)", s1["missing_gate_armors"], 20)
    emit_grouped_list("1.3 Progression Weapons Missing `#synota:tier_0..5` / `tier_1..5_locked` Tag (`synota_core`)", s1["missing_synota_tag_weapons"], 18)
    emit_grouped_list("1.4 Progression Armors Missing `#synota:tier_0..5` / `tier_1..5_locked` Tag (`synota_core`)", s1["missing_synota_tag_armors"], 18)
    emit_grouped_list("1.5 Modded Melee Weapons Missing Epic Fight `capabilities/weapons/*.json`", s1["missing_ef_melee"], 20)
    emit_grouped_list("1.6 Weapons Missing `08_perk_subcategory_tags.js` / `WeaponClassifier` Classification", s1["missing_perk_weapons"], 20)

    w("---")
    w("")

    # Section 2
    w("## 2. Economy, Duplication & `Carry On` Exploit Audit")
    w("")
    w(f"### 2.1 Frontier Guild Market vs. Shipping Bin Anti-Arbitrage (`>= 2.5×`)")
    w(f"- Checked **`{s2['market_checked']}`** Market buy trades against **`{s2['shipping_bin_trades']}`** Shipping Bin item rates → **`{len(s2['market_violations'])}` violations**.")
    for v in s2["market_violations"]:
        w(f"  - **[CRITICAL {v['ratio']:.2f}×]** `{v['file']}` — `{v['title']}` (`{v['qty']}x {v['item']}`): buy `{v['buy_c']} C` vs bin sell `{v['sell_c']:.0f} C`")
    w("")

    w(f"### 2.2 Reliquary `Alkahestry Tome` Duplication & Charging Exploit Audit")
    w(f"- Found **`{len(s2['alkahestry_charges'])}` charging recipes** and **`{len(s2['alkahestry_dupes'])}` duplication recipes** in `reliquary` JAR (`reliquary:alkahestry_crafting` removed in KubeJS: **`{s2['alkahestry_guarded_in_kubejs']}`**).")
    if s2["alkahestry_guarded_in_kubejs"]:
        w("- **PASS (GUARDED):** `event.remove({ type: 'reliquary:alkahestry_crafting' })` is active in KubeJS — all 24 Alkahestry Tome item-duplication recipes are disabled while preserving Reliquary charms, pedestals, staffs, Fortune Coin, and Alkahestry Altar.")
    else:
        w("- **CRITICAL EXPLOIT RISK:** Even though `reliquary:alkahestry_tome` is gated to Tier 3/4, stock Alkahestry crafting recipes duplicate Diamonds, Emeralds, Gold, Nether Stars, Lapis, Iron, Obsidian, etc. using cheap Redstone (`1` charge) / Glowstone (`4` charges). Unless `reliquary:alkahestry_crafting` recipes are removed or disabled in KubeJS, players can convert Redstone/Glowstone into infinite Shipping Bin Gold/Platinum!")
    if s2["alkahestry_charges"]:
        w("- **Charging inputs (sample):** " + ", ".join(f"`{c['item']}` (+{c['charge']} chg)" for c in s2["alkahestry_charges"][:10]))
    if s2["alkahestry_exploits"]:
        w("- **High-value / sellable Alkahestry duplication recipes:**")
        w("")
        w("  | Recipe ID | Duplicated Item | Charge Cost | Net Gain | Bin Payout per Craft |")
        w("  | :--- | :--- | :---: | :---: | :---: |")
        for ex in s2["alkahestry_exploits"][:25]:
            payout = f"`{ex['sell_gain_c']:.0f} C` (`{ex['bin_file']}`)" if ex["sell_gain_c"] > 0 else "Progression material"
            w(f"  | `{ex['id']}` | `{ex['item']}` | `{ex['charge']}` | `+{ex['net_gain']}` | {payout} |")
    w("")

    w(f"### 2.3 Other Recipe → Shipping Bin Conversion Outliers (`> 2.2×`)")
    if not s2["recipe_arbitrage"]:
        w("- None detected among single-input recipes.")
    else:
        for ra in s2["recipe_arbitrage"][:20]:
            w(f"- **[{ra['mult']:.1f}×]** `{ra['recipe']}` (`{ra['type']}`): `1x {ra['in']}` (`{ra['in_c']:.0f} C`) → `{ra['out']}` (`{ra['out_c']:.0f} C`)")
    w("")

    w(f"### 2.4 `Carry On` Blacklist Audit (`pack/config/carryon-common.toml`)")
    w(f"- **Legacy 1.20.1 `#forge:` tags in `forbiddenTiles` ({len(s2['carryon_legacy_tags'])}):** " + (", ".join(f"`{t}`" for t in s2["carryon_legacy_tags"]) or "None") + " *(Migrate to `#c:relocation_not_supported` / `#c:immovable` for NeoForge 1.21.1!)*")
    w(f"- **Stale dropped 1.20.1 entries ({len(s2['carryon_stale_entries'])}):** " + (", ".join(f"`{e}`" for e in s2["carryon_stale_entries"]) or "None"))
    w(f"- **Boss entities missing from `forbiddenEntities` ({len(s2['missing_carryon_bosses'])}):** " + (", ".join(f"`{b}`" for b in s2["missing_carryon_bosses"]) or "None"))
    w("- **`powah:*` status:** Already blacklisted (`powah:*` present in `carryon-common.toml`).")
    if s2.get("easyanvils_unprotected"):
        w("- **`easyanvils` (Stateful Vanilla Anvils):** `minecraft:anvil`, `minecraft:chipped_anvil`, `minecraft:damaged_anvil` are NOT blacklisted in `forbiddenTiles` — Easy Anvils attaches persistent item-slot BlockEntity inventory to vanilla anvils (blacklist all 3 to prevent NBT dupe/item-drop exploits!).")
    w(f"- **Stateful / Multiblock / Inventory Mod Namespaces Missing `Carry On` Tile Blacklists ({len(s2['carryon_missing_by_ns'])}):**")
    for ns, blocks in sorted(s2["carryon_missing_by_ns"].items()):
        be_cls = s2["carryon_be_classes"].get(ns, [])
        be_note = f" · BE classes: {', '.join(be_cls[:6])}" if be_cls else ""
        sample = ", ".join(f"`{b.split(':', 1)[1]}`" for b in blocks[:10])
        extra = f" *(+{len(blocks) - 10} more)*" if len(blocks) > 10 else ""
        w(f"  - **`{ns}:*` recommended** ({len(blocks)} stateful blocks{be_note}): {sample}{extra}")
    w("")
    w("---")
    w("")

    # Section 3
    w("## 3. Structure, Mob & Biome Spawn Mapping Audit (All 5 Dimensions)")
    w("")
    w(f"- **Structures:** `{s3['total_structures']}` total structures indexed · `{s3['tagged_structures']}` in `#synota:tier_1..4` · `{s3['discovery_banners']}` exact banners in `StructureDiscoveryHandler.java` (generic readable fallback present: `{s3['has_namespace_fallback']}`).")
    w(f"- **Biomes:** `{s3['total_biomes']}` total biomes across Overworld/Nether/End/Aether/Eternal Starlight · `{len(s3['missing_biome_tier'])}` missing from `biome_tier_0..4.json` · `{len(s3['missing_biome_fog'])}` missing from `pack/config/ambientfog/biome_fog.json`.")
    w("")

    emit_grouped_list("3.1 Major Structures Missing from `#synota:tier_1..4` & `StructureTierRegistry`", s3["untagged_major_structures"], 20)

    w(f"### 3.2 `#synota:tier_1..4` Structures Missing an Exact Banner in `StructureDiscoveryHandler.java` ({len(s3['missing_banner_tagged'])})")
    if not s3["missing_banner_tagged"]:
        w("- None — all tagged structures have exact curated banners.")
    else:
        for sid, tier in s3["missing_banner_tagged"]:
            w(f"- `Tier {tier}` — `{sid}`")
    w("")

    emit_grouped_list("3.3 Biomes Missing from `pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_0..4.json`", s3["missing_biome_tier"], 30)
    emit_grouped_list("3.4 Biomes Missing from `pack/config/ambientfog/biome_fog.json` (Overworld/Nether/Aether/Starlight)", s3["missing_biome_fog"], 25)

    w(f"### 3.5 Real `#forge:` Biome Tag / Legacy `forge/biome_modifier` Remnants ({len(s3['forge_tag_remnants']) + len(s3['legacy_forge_modifiers'])})")
    w(f"- *(Excluded `{s3['paired_optional_forge_count']}` harmless cross-loader optional `\"required\": false` `#forge:` entries in YUNG's/upstream mods that already ship a matching `#c:` sibling.)*")
    if not s3["forge_tag_remnants"] and not s3["legacy_forge_modifiers"]:
        w("- None — 100% migrated to `#c:*` / `neoforge/biome_modifier`.")
    else:
        for src, ref in s3["forge_tag_remnants"][:30]:
            w(f"- **`#forge:` remnant (no `#c:` sibling or required):** `{src}` → `{ref}`")
        for mid, src in s3["legacy_forge_modifiers"][:20]:
            w(f"- **Legacy `forge/biome_modifier` (ignored by NeoForge 1.21.1):** `{mid}` (in `{src}`)")
    w("")

    w(f"### 3.6 Modded Structures Restricted Solely to Explicit Vanilla `minecraft:*` Biomes ({len(s3['vanilla_only_structure_tags'])})")
    if not s3["vanilla_only_structure_tags"]:
        w("- None — all modded structures include tags or modded biome coverage.")
    else:
        for sdesc, bvals in s3["vanilla_only_structure_tags"][:35]:
            w(f"- `{sdesc}` → {', '.join(f'`{b}`' for b in bvals)}")
    w("")

    w(f"### 3.7 Modded Mob Spawns Restricted Solely to Explicit Vanilla `minecraft:*` Biomes ({len(s3['vanilla_only_mob_spawns'])})")
    if not s3["vanilla_only_mob_spawns"]:
        w("- None.")
    else:
        for mid, bdesc, mobs in s3["vanilla_only_mob_spawns"][:35]:
            w(f"- `{mid}` ({', '.join(f'`{m}`' for m in mobs[:4])}) → `{bdesc}`")
    w("")
    w("---")
    w("")

    # Section 4
    w("## 4. Structure & Mob Loot Table Audit")
    w("")
    w(f"- **Total Loot Tables Indexed:** `{s4['total_loot_tables']:,}` (`{s4['total_chest_tables']}` chest/vault tables).")
    w(f"- **Chest Namespaces Mapped in `06_loot_balance.js`:** {', '.join(f'`{n}`' for n in s4['handled_chest_namespaces'])}.")
    w(f"- **Canonical `#c:bosses` Missing Coin Coverage (`04*` + `06*`):** {', '.join(f'`{b}`' for b in s4['uncovered_bosses']) or 'None — 100% covered!'}")
    w("")

    w(f"### 4.1 Standalone Modded Structure Chest Namespaces Not Mapped in `synotaGetStructureLootTier` ({len(s4['uncovered_chest_ns'])})")
    if not s4["uncovered_chest_ns"]:
        w("- None — all standalone structure chest namespaces are mapped.")
    else:
        for ns, tables in s4["uncovered_chest_ns"].items():
            sample = ", ".join(f"`{t.split(':', 1)[1]}`" for t in tables[:8])
            extra = f" *(+{len(tables) - 8} more)*" if len(tables) > 8 else ""
            w(f"- **`{ns}` ({len(tables)} tables):** {sample}{extra}")
    if s4.get("uncovered_injection_ns"):
        inj_summary = ", ".join(f"`{k}` ({len(v)})" for k, v in s4["uncovered_injection_ns"].items())
        w(f"- *Pure loot-injection / addon / trade namespaces (excluded above — inject into host chests):* {inj_summary}")
    w("")

    w(f"### 4.2 Un-Sanitized (`sTier == 0`) Early Structure Chest Tables Containing Raw Tier 3–4 Items ({len(s4['potential_t34_leaks'])})")
    w(f"- *(Note: `{len(s4['runtime_sanitized_t34_tables'])}` additional mapped T1/T2 tables — e.g. `dungeons_arise:kisegi_sanctuary`, `caverns_and_chasms:vault`, `hexerei:*_coffer`, `minecraft:trial_chambers/*` — ARE already scrubbed at runtime by `synotaSanitizeWave14StructureLoot` because `synotaGetStructureLootTier` returns `1` or `2`. The tables below return `0`, so the sanitizer currently SKIPS them!)*")
    if not s4["potential_t34_leaks"]:
        w("- None detected.")
    else:
        for lt_id, leaks in s4["potential_t34_leaks"][:50]:
            w(f"- **`{lt_id}`** → {', '.join(f'`{x}`' for x in leaks)}")
    w("")

    if s4["plural_loot_table_count"] > 0:
        w(f"### 4.3 Upstream JARs Containing Legacy Plural `data/*/loot_tables/` ({s4['plural_loot_table_count']} files — Info)")
        ns_counts: dict[str, int] = defaultdict(int)
        for lt_id, _ in s4["plural_loot_tables"]:
            ns_counts[lt_id.split(":")[0]] += 1
        w("- Namespaces shipping plural `loot_tables/` (ignored by MC 1.21.1 unless also under `loot_table/`): " + ", ".join(f"`{k}` ({v})" for k, v in sorted(ns_counts.items())))
        w("")
    w("---")
    w("")

    # Section 5
    w("## 5. 100% Culinary `#synota:hearty_meals` Audit")
    w("")
    w(f"- **Currently Tagged in `pack/kubejs/data/synota/tags/item/hearty_meals.json`:** **`{s5['current_count']}`** entries.")
    w(f"- **Missing Prepared Meals / Cheeses / Pies / Stews / Jams / Fermented Drinks (MUST ADD):** **`{s5['missing_real_meals_total']}`** items across `{len(s5['missing_real_meals'])}` mods.")
    w(f"- **Optional Simple Single-Ingredient Cooked Meats / Fish / Produce:** `{s5['missing_simple_cooked_total']}` items across `{len(s5['missing_simple_cooked'])}` mods (`{s5['raw_snacks_excluded_total']}` raw crops, utensils, feast blocks & snacks cleanly excluded).")
    w("")
    w("### 5.1 Prepared Meals, Pies, Stews, Sandwiches, Jams & Fermented Drinks Missing from `#synota:hearty_meals`")
    for ns, items in s5["missing_real_meals"].items():
        w(f"- **`{ns}` ({len(items)}):** " + ", ".join(f"`{it}`" for it in items))
    w("")
    if s5.get("missing_simple_cooked"):
        w("### 5.2 Optional Single-Ingredient Cooked Modded Meats / Fish / Roasted Produce")
        for ns, items in s5["missing_simple_cooked"].items():
            w(f"- **`{ns}` ({len(items)}):** " + ", ".join(f"`{it}`" for it in items))
        w("")
    w("---")
    w("")

    # Section 6
    w("## 6. Zero Broken IDs & Keybind Integrity Check")
    w("")
    w(f"### 6.1 Dropped 1.20.1 Mod References ({len(s6['dropped_refs'])})")
    if not s6["dropped_refs"]:
        w("- **PASS:** Zero references to dropped 1.20.1 mods across `pack/kubejs/**`, `pack/config/ftbquests/**`, and `companion-mod/src/main/resources/**`.")
    else:
        for fp, rid in s6["dropped_refs"][:50]:
            w(f"- **[HIGH]** `{fp}` → `{rid}`")
    w("")

    w(f"### 6.2A CRITICAL — Hard (Non-Optional) Broken Registry IDs ({len(s6['broken_hard_ids'])})")
    if not s6["broken_hard_ids"]:
        w("- **PASS:** Zero hard broken item, block, entity, biome, or structure IDs!")
    else:
        w("- **IMPACT:** Hard (bare-string) unknown IDs inside a Minecraft/NeoForge tag JSON cause **the entire tag to fail loading at boot**!")
        by_file_hard: dict[str, list[tuple[str, str]]] = defaultdict(list)
        for fp, rid, reason in s6["broken_hard_ids"]:
            by_file_hard[fp].append((rid, reason))
        for fp, entries in sorted(by_file_hard.items()):
            sample = ", ".join(f"`{r}` ({rsn})" for r, rsn in entries[:15])
            w(f"- **[CRITICAL] `{fp}` ({len(entries)}):** {sample}")
    w("")

    w(f"### 6.2B WARN — Stale Optional (`required: false`) Dead Biome IDs ({len(s6['broken_opt_ids'])})")
    if not s6["broken_opt_ids"]:
        w("- **PASS:** Zero stale optional registry IDs.")
    else:
        w("- *(These entries use `\"required\": false`, so they do NOT break tag loading, but they reference removed Tectonic 2.x `tectonic:*` biomes — Tectonic `3.0.28` ships 0 custom biomes — or renamed Terralith IDs like `terralith:skylands` → `skylands_{spring,summer,autumn,winter}`, `terralith:mountain_steppe` → `steppe`, `terralith:cave/crystal_caves` / `ice_caves`.)*")
        by_file_opt: dict[str, list[tuple[str, str]]] = defaultdict(list)
        for fp, rid, reason in s6["broken_opt_ids"]:
            by_file_opt[fp].append((rid, reason))
        for fp, entries in sorted(by_file_opt.items()):
            sample = ", ".join(f"`{r}`" for r, _ in entries[:12])
            extra = f" *(+{len(entries) - 12} more)*" if len(entries) > 12 else ""
            w(f"- **`{fp}` ({len(entries)}):** {sample}{extra}")
    w("")

    w(f"### 6.3 Keybind Integrity Check (`pack/config/defaultoptions/keybindings.txt`)")
    w(f"- Total entries: `{s6['kb_total']}` · Bound (non-unknown): `{s6['kb_bound']}` · Actionable gameplay conflicts: **`{len(s6['actionable_keybind_collisions'])}`**.")
    if not s6["actionable_keybind_collisions"]:
        w("- **PASS:** Zero actionable gameplay keybinding conflicts!")
    else:
        for key, acts in s6["actionable_keybind_collisions"].items():
            w(f"- **[CONFLICT] `{key}`:** " + ", ".join(f"`{a}`" for a in acts))
    w("")

    w(f"### 6.4 Mod Manifest Integrity (`pack/mods/*.pw.toml`)")
    dups = s6.get("duplicate_pw_manifests", {})
    if not dups:
        w("- **PASS:** Zero duplicate `.pw.toml` destination filenames.")
    else:
        for fn, names in dups.items():
            w(f"- **[HIGH] Duplicate `.pw.toml` target filename `{fn}`:** {', '.join(f'`{n}`' for n in names)} *(Remove duplicate manifest and run `packwiz refresh`!)*")
    w("")
    w("---")
    w("")

    # Section 7 — Remaining Actionable Items Grouped by Agent 1–6
    w("## 7. Remaining Actionable Items Grouped by Agent")
    w("")
    w("### Agent 1 — `synota_core` (`nf21/synota-core`)")
    if not (s3["missing_banner_tagged"] or s3["untagged_major_structures"] or s1["missing_synota_tag_weapons"] or s1["missing_synota_tag_armors"] or s1["missing_perk_weapons"]):
        w(f"- **PASS — 100% resolved:** All `{s3['tagged_structures']}` structures tiered & bannered (`0` missing), all weapons/armors tagged (`#synota:tier_0..5`), and `0` unclassified perk weapons.")
    else:
        if s3["missing_banner_tagged"] or s3["untagged_major_structures"]:
            w(f"- **Structure Banners & Tiers:** `{len(s3['missing_banner_tagged'])}` missing banners (§3.2) · `{len(s3['untagged_major_structures'])}` untagged major structures (§3.1).")
        if s1["missing_synota_tag_weapons"] or s1["missing_synota_tag_armors"]:
            w(f"- **Gear Lock / Tier Tags:** `{len(s1['missing_synota_tag_weapons'])}` weapons (§1.3) · `{len(s1['missing_synota_tag_armors'])}` armors (§1.4) missing from `#synota:tier_0..5` / `tier_1..5_locked`.")
        if s1["missing_perk_weapons"]:
            w(f"- **`WeaponClassifier.java` Gaps:** `{len(s1['missing_perk_weapons'])}` unclassified weapons (§1.6).")
    w("")

    w("### Agent 2 — Quests, Bosses & Gating (`nf21/quests-and-gating`)")
    if not (s1["missing_gate_weapons"] or s1["missing_gate_armors"] or s4["uncovered_bosses"] or s2["market_violations"]):
        w("- **PASS — 100% resolved:** All progression weapons/armors gated, all bosses covered, Compendiums synced, and Market `>= 2.5×` verified.")
    else:
        if s1["missing_gate_weapons"] or s1["missing_gate_armors"]:
            w(f"- **AStages Gear Gating:** `{len(s1['missing_gate_weapons'])}` weapons (§1.1) and `{len(s1['missing_gate_armors'])}` armors (§1.2) not explicitly matched in `02*.js`.")
        if s4["uncovered_bosses"]:
            w(f"- **Boss Coverage:** `{len(s4['uncovered_bosses'])}` uncovered canonical boss(es): {', '.join(f'`{b}`' for b in s4['uncovered_bosses'])}.")
        if s2["market_violations"]:
            w(f"- **Market Anti-Arbitrage:** Fix `{len(s2['market_violations'])}` Market trades below `2.5×` (§2.1).")
    w("")

    w("### Agent 3 — Skill Tree, Economy & Loot (`nf21/skills-and-economy`)")
    if not (s6["broken_hard_ids"] or s5["missing_real_meals_total"] or s3["missing_biome_tier"] or s4["uncovered_chest_ns"] or s4["potential_t34_leaks"] or s2["recipe_arbitrage"]):
        opt_note = f" (`{len(s6['broken_opt_ids'])}` optional `required:false` dead biome ID remaining in §6.2B)" if s6["broken_opt_ids"] else ""
        w(f"- **PASS — 100% core items resolved:** `0` hard broken tag IDs, `100%` `#synota:hearty_meals` (`{s5['current_count']}` meals), `0` unmapped biomes, `0` unmapped standalone chest namespaces, and `0` un-sanitized early T3–4 chest leaks{opt_note}.")
    else:
        if s6["broken_hard_ids"]:
            w(f"- **[CRITICAL] Fix Broken Hard Tag IDs (§6.2A — `{len(s6['broken_hard_ids'])}`):** Resolve bare unknown IDs breaking tag load.")
        if s5["missing_real_meals_total"]:
            w(f"- **100% `#synota:hearty_meals` Coverage:** Add `{s5['missing_real_meals_total']}` missing prepared meals (§5.1) to `hearty_meals.json`.")
        if s3["missing_biome_tier"]:
            w(f"- **Biome Tier Coverage:** Map `{len(s3['missing_biome_tier'])}` unmapped biomes (§3.3) into `biome_tier_0..4.json`.")
        if s4["uncovered_chest_ns"] or s4["potential_t34_leaks"]:
            w(f"- **Loot Table Tier Mapping & Leak Sanitization (`06_loot_balance.js`):** `{len(s4['uncovered_chest_ns'])}` uncovered namespaces (§4.1) · `{len(s4['potential_t34_leaks'])}` un-sanitized (`sTier=0`) chest tables (§4.2).")
        if s2["recipe_arbitrage"]:
            w(f"- **Recipe Arbitrage Review:** Check `{len(s2['recipe_arbitrage'])}` single-input recipe conversions > `2.2×` bin payout (§2.3).")
    w("")

    w("### Agent 4 — Mod Integration & Cross-Mod Polish (`nf21/mod-integration`)")
    a4_issues = bool(
        s2["alkahestry_exploits"] or s2["carryon_legacy_tags"] or s2["carryon_stale_entries"]
        or s2["missing_carryon_bosses"] or s2["carryon_missing_by_ns"] or s2.get("easyanvils_unprotected")
        or s1["missing_ef_melee"] or s3["vanilla_only_structure_tags"] or s3["vanilla_only_mob_spawns"]
        or s3["forge_tag_remnants"] or s3["legacy_forge_modifiers"] or s6["actionable_keybind_collisions"]
    )
    if not a4_issues:
        w("- **PASS — 100% resolved:** Reliquary Alkahestry Tome duplication disabled (`05_compat_reliquary.js`), `carryon-common.toml` hardened (`0` unblacklisted namespaces / `#forge:` / stale entries / missing bosses), `100%` Epic Fight melee capabilities covered, `0` vanilla-only structure/mob biome traps, `0` `#forge:` biome remnants, and `0` keybind conflicts.")
    else:
        if s2["alkahestry_exploits"]:
            w(f"- **[CRITICAL] `Reliquary` Alkahestry Tome Exploit Guard:** Remove `reliquary:alkahestry_crafting` duplication recipes (`{len(s2['alkahestry_exploits'])}` live, §2.2).")
        if s2["carryon_legacy_tags"] or s2["carryon_stale_entries"] or s2["missing_carryon_bosses"] or s2["carryon_missing_by_ns"] or s2.get("easyanvils_unprotected"):
            w(f"- **[CRITICAL] `Carry On` Hardening:** `{len(s2['carryon_legacy_tags'])}` `#forge:` tags · `{len(s2['carryon_stale_entries'])}` stale entries · `{len(s2['missing_carryon_bosses'])}` bosses · `{len(s2['carryon_missing_by_ns'])}` namespaces (§2.4).")
        if s1["missing_ef_melee"]:
            w(f"- **Epic Fight Melee Capabilities:** `{len(s1['missing_ef_melee'])}` melee items missing `capabilities/weapons/*.json` (§1.5).")
        if s3["vanilla_only_structure_tags"] or s3["vanilla_only_mob_spawns"] or s3["forge_tag_remnants"] or s3["legacy_forge_modifiers"]:
            w(f"- **Biome Tag Expansions:** `{len(s3['vanilla_only_structure_tags'])}` vanilla-only structures (§3.6) · `{len(s3['vanilla_only_mob_spawns'])}` vanilla-only mob spawns (§3.7) · `{len(s3['forge_tag_remnants']) + len(s3['legacy_forge_modifiers'])}` `#forge:` remnants (§3.5).")
        if s6["actionable_keybind_collisions"]:
            w(f"- **Keybind Conflicts:** `{len(s6['actionable_keybind_collisions'])}` collisions (§6.3).")
    w("")

    w("### Agent 5 — Visual Overhaul & Performance (`nf21/visuals-and-perf`)")
    if not (s3["missing_biome_fog"] or s6.get("duplicate_pw_manifests")):
        w("- **PASS — 100% resolved:** All active biomes across Overworld, Nether, Aether/Deep Aether, and Eternal Starlight have curated ATMOSPHERICS `biome_fog.json` entries (`0` missing) and `0` duplicate `.pw.toml` manifests.")
    else:
        if s3["missing_biome_fog"]:
            w(f"- **ATMOSPHERICS `biome_fog.json` Coverage:** Add tuned fog presets for `{len(s3['missing_biome_fog'])}` missing biomes (§3.4).")
        if s6.get("duplicate_pw_manifests"):
            dup_desc = ", ".join(f"`{fn}` ({' + '.join(names)})" for fn, names in s6["duplicate_pw_manifests"].items())
            w(f"- **[HIGH] Duplicate `.pw.toml` Manifest Cleanup (§6.4):** Deduplicate {dup_desc}.")
    w("")

    w("### Agent 6 — `synota_oracle` / Verity (`nf21/synota-oracle`)")
    w("- Run `python3 -m unittest oracle-service/tests/test_oracle_service.py -v` and trigger `POST /v1/reindex` on `LXC 133:8787` after deploying the refreshed `docs/MODPACK_GUIDE_AND_VERITY_KB.md`.")
    w("")

    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description="319-JAR static QA, exploit, and coverage auditor for Synota NF21.")
    parser.add_argument("--mods-dir", default=None, help="Directory containing installed NeoForge 1.21.1 mod JARs")
    parser.add_argument("--fetch-missing", action="store_true", help="Download any missing .pw.toml JARs into dist/.nf21-jar-cache/")
    parser.add_argument("--no-fetch", action="store_true", help="Never download missing JARs even if local cache is incomplete")
    parser.add_argument("--out", default=str(ROOT / "docs" / "handoffs" / "wave6_qa_audit.md"), help="Output Markdown report path")
    args = parser.parse_args()

    auto_fetch = args.fetch_missing or (not args.no_fetch)
    jars, missing = resolve_all_jars(args.mods_dir, fetch_missing=auto_fetch)
    idx = JarIndex(jars_scanned=len(jars), missing_jars=missing)

    # Scan vanilla MC 1.21.1 client JAR if cached by Gradle (gives 100% exact vanilla items/blocks/entities/biomes/structures)
    for mc_jar in MC_CLIENT_JAR_CANDIDATES:
        if mc_jar.is_file():
            with zipfile.ZipFile(mc_jar) as zf:
                scan_zip_recursive(zf, mc_jar.name, idx, is_vanilla=True)
            break

    print(f"Scanning {len(jars)} NeoForge 1.21.1 mod JARs (including nested jarjars)...")
    for jar in jars:
        try:
            with zipfile.ZipFile(jar) as zf:
                scan_zip_recursive(zf, jar.name, idx, is_vanilla=False)
        except Exception as exc:
            idx.missing_jars.append(f"{jar.name} (corrupt/unreadable: {exc})")

    scan_repo_overrides(idx)
    print(
        f"Indexed: {len(idx.mod_ids)} modIds, {len(idx.items):,} items, {len(idx.blocks):,} blocks, "
        f"{len(idx.entities):,} entities, {len(idx.biomes)} modded biomes, {len(idx.structures)} structures, "
        f"{len(idx.loot_tables):,} loot tables."
    )

    s1 = audit_weapons_and_armor(idx)
    s2 = audit_economy_and_carryon(idx)
    s3 = audit_structures_mobs_biomes(idx)
    s4 = audit_loot_tables(idx)
    s5 = audit_hearty_meals(idx)
    s6 = audit_ids_and_keybinds(idx)

    report = render_report(idx, s1, s2, s3, s4, s5, s6)
    raw_out = Path(args.out)
    out_path = raw_out.resolve() if raw_out.is_absolute() else (ROOT / raw_out).resolve()
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(report, encoding="utf-8")
    try:
        display_out = out_path.relative_to(ROOT)
    except ValueError:
        display_out = out_path
    print(f"Wrote Wave 6 QA audit report -> {display_out} ({len(report):,} bytes)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
