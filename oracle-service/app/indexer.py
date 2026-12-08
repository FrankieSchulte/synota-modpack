from __future__ import annotations

import json
import re
from dataclasses import dataclass
from pathlib import Path
from typing import Iterable

COIN_LABELS: dict[str, str] = {
    "lightmanscurrency:coin_copper": "Copper Coin",
    "lightmanscurrency:coin_iron": "Silver Coin",
    "lightmanscurrency:coin_gold": "Gold Coin",
    "lightmanscurrency:coin_emerald": "Platinum Coin",
}

CURATED_DOC_GLOBS: tuple[str, ...] = (
    "docs/MODPACK_GUIDE_AND_VERITY_KB.md",
    "docs/VERITY_SYSTEMS_MULTIBLOCKS_AND_COMPAT.md",
    "docs/PERFORMANCE_GUIDE.md",
    "docs/handoffs/from_mod_integration_nf21.md",
    "docs/handoffs/from_synota_core_nf21.md",
    "docs/handoffs/from_core_nf21.md",
    "docs/handoffs/from_quests_gating_nf21.md",
    "docs/handoffs/from_quests_nf21.md",
    "docs/handoffs/from_skills_economy_nf21.md",
    "docs/handoffs/from_visuals_perf_nf21.md",
    "docs/handoffs/from_oracle_nf21.md",
)

# Explicitly excluded internal/legacy documents that must NEVER enter player-facing RAG chunks.
# - `PROGRESSION_CONTRACT.md`, `stages_and_tiers.md`, `GEAR_TIER_BALANCE.md`, and `DESIGN_BLUEPRINT.md`
#   still carry legacy 1.20.1 Forge mod references (Tinkers, Thermal, Botania, Blood Magic, Terramity,
#   Deeper & Darker, Mario 64, Distant Horizons, Bliss Shaders) that would poison 1.21.1 retrieval.
# - `world_audit_1201_to_1211.md` and `wave*_qa_audit*` contain internal QA checklists.
# Curated player-facing 1.21.1 knowledge lives in `docs/MODPACK_GUIDE_AND_VERITY_KB.md`,
# `docs/VERITY_SYSTEMS_MULTIBLOCKS_AND_COMPAT.md`, `llm.py` / `OracleSystemPrompt.java`, and `from_*_nf21.md`.
EXCLUDED_DOC_NAMES: frozenset[str] = frozenset(
    {
        "progression_contract.md",
        "stages_and_tiers.md",
        "gear_tier_balance.md",
        "design_blueprint.md",
        "world_audit_1201_to_1211.md",
        "wave6_qa_audit.md",
        "from_mod_integration.md",
        "from_quests_gating.md",
        "from_skills_economy.md",
        "from_synota_core.md",
        "from_visuals_perf.md",
        "from_oracle.md",
        "from_mario64.md",
        "from_core.md",
        "from_quests.md",
        "from_integrator.md",
    }
)

_WAVE_AUDIT_NAME_RE = re.compile(r"wave\d+[_-].*audit", re.IGNORECASE)


def is_excluded_doc(path: Path) -> bool:
    """Return True if a doc file is an internal QA/world audit or legacy 1.20.1 handoff excluded from RAG."""
    name_lower = path.name.lower()
    if name_lower in EXCLUDED_DOC_NAMES:
        return True
    if "world_audit" in name_lower or "qa_audit" in name_lower:
        return True
    if _WAVE_AUDIT_NAME_RE.search(name_lower):
        return True
    return False

QUEST_CHAPTER_GLOB = "pack/config/ftbquests/quests/chapters/*.snbt"
KUBEJS_GLOBS: tuple[str, ...] = (
    "pack/kubejs/startup_scripts/*.js",
    "pack/kubejs/server_scripts/*.js",
)
SHIPPING_TRADES_GLOBS: tuple[str, ...] = (
    "pack/kubejs/data/shippingbin/trades/*.json",
    "pack/kubejs/data/shippingbin/recipe/*.json",
    "pack/kubejs/data/shippingbin/recipes/*.json",
)
# MC 1.21.1 uses singular datapack directories (`recipe`, `loot_table`, `tags/item`, `tags/block`)
# while legacy 1.20.1 uses plural (`recipes`, `loot_tables`, `tags/items`, `tags/blocks`).
DATAPACK_RECIPE_GLOBS: tuple[str, ...] = (
    "pack/kubejs/data/*/recipe/**/*.json",
    "pack/kubejs/data/*/recipes/**/*.json",
)
DATAPACK_LOOT_TABLE_GLOBS: tuple[str, ...] = (
    "pack/kubejs/data/*/loot_table/**/*.json",
    "pack/kubejs/data/*/loot_tables/**/*.json",
)
DATAPACK_TAG_GLOBS: tuple[str, ...] = (
    "pack/kubejs/data/*/tags/item/**/*.json",
    "pack/kubejs/data/*/tags/block/**/*.json",
    "pack/kubejs/data/*/tags/items/**/*.json",
    "pack/kubejs/data/*/tags/blocks/**/*.json",
    "pack/kubejs/data/*/tags/worldgen/biome/**/*.json",
    "pack/kubejs/data/*/tags/worldgen/structure/**/*.json",
)
PUFFISH_SKILL_GLOB = "pack/config/puffish_skills/categories/*/definitions.json"


@dataclass(frozen=True)
class KnowledgeChunk:
    chunk_id: str
    source: str
    category: str
    title: str
    text: str


@dataclass(frozen=True)
class IndexBuildReport:
    chunks: list[KnowledgeChunk]
    file_count: int
    counts_by_category: dict[str, int]


def _rel_path(path: Path, root: Path) -> str:
    try:
        return path.relative_to(root).as_posix()
    except ValueError:
        return path.name


def _split_long_block(text: str, max_chars: int = 1500, overlap: int = 160) -> list[str]:
    clean = text.strip()
    if len(clean) <= max_chars:
        return [clean] if clean else []

    parts: list[str] = []
    lines = clean.splitlines()
    buf: list[str] = []
    buf_len = 0

    for line in lines:
        line_len = len(line) + 1
        if buf and buf_len + line_len > max_chars:
            chunk = "\n".join(buf).strip()
            if chunk:
                parts.append(chunk)
            # Keep a small trailing tail for context continuity
            tail_lines: list[str] = []
            tail_len = 0
            for prev in reversed(buf):
                if tail_len + len(prev) + 1 > overlap:
                    break
                tail_lines.append(prev)
                tail_len += len(prev) + 1
            buf = list(reversed(tail_lines))
            buf_len = sum(len(x) + 1 for x in buf)
        buf.append(line)
        buf_len += line_len

    if buf:
        chunk = "\n".join(buf).strip()
        if chunk:
            parts.append(chunk)
    return parts


def _index_markdown_file(path: Path, root: Path) -> list[KnowledgeChunk]:
    if is_excluded_doc(path):
        return []
    rel = _rel_path(path, root)
    raw = path.read_text(encoding="utf-8", errors="ignore")
    heading_re = re.compile(r"^(#{1,3})\s+(.+?)\s*$")

    sections: list[tuple[str, list[str]]] = []
    current_h1 = path.stem
    current_title = path.stem
    current_lines: list[str] = []

    for line in raw.splitlines():
        m = heading_re.match(line)
        if m:
            if current_lines:
                sections.append((current_title, current_lines))
                current_lines = []
            level = len(m.group(1))
            title_text = m.group(2).strip()
            if level == 1:
                current_h1 = title_text
                current_title = title_text
            else:
                current_title = f"{current_h1} > {title_text}"
        current_lines.append(line)

    if current_lines:
        sections.append((current_title, current_lines))

    chunks: list[KnowledgeChunk] = []
    for sec_idx, (title, lines) in enumerate(sections):
        body = "\n".join(lines).strip()
        if len(body) < 30:
            continue
        for sub_idx, part in enumerate(_split_long_block(body, max_chars=1550)):
            chunks.append(
                KnowledgeChunk(
                    chunk_id=f"doc:{rel}:{sec_idx}:{sub_idx}",
                    source=f"{rel} ({title.split(' > ')[-1][:60]})",
                    category="docs",
                    title=title,
                    text=f"[DOC {rel}] {title}\n{part}",
                )
            )
    return chunks


def _unescape_snbt_str(s: str) -> str:
    return (
        s.replace("\\\\&", "&")
        .replace("\\&", "&")
        .replace('\\"', '"')
        .replace("\\n", " ")
        .strip()
    )


def _extract_braced_blocks(text: str, start_idx: int) -> list[str]:
    """Extract top-level `{ ... }` objects from an SNBT array starting after `[`."""
    blocks: list[str] = []
    depth = 0
    in_str = False
    escaped = False
    block_start = -1

    i = start_idx
    n = len(text)
    while i < n:
        ch = text[i]
        if in_str:
            if escaped:
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == '"':
                in_str = False
        else:
            if ch == '"':
                in_str = True
            elif ch == "{":
                if depth == 0:
                    block_start = i
                depth += 1
            elif ch == "}":
                depth -= 1
                if depth == 0 and block_start >= 0:
                    blocks.append(text[block_start : i + 1])
                    block_start = -1
            elif ch == "]" and depth == 0:
                break
        i += 1
    return blocks


def _extract_snbt_section(block: str, field_name: str) -> str:
    m = re.search(rf"\b{field_name}\s*:\s*\[", block)
    if not m:
        return ""
    sub_blocks = _extract_braced_blocks(block, m.end())
    return "\n".join(sub_blocks)


def _format_item_entry(item_id: str, count: int) -> str:
    coin = COIN_LABELS.get(item_id)
    if coin:
        plural = f"{coin}s" if count != 1 else coin
        return f"{count}x {plural} ({item_id})"
    return f"{count}x {item_id}" if count > 1 else item_id


def _parse_quest_items(section_text: str) -> list[str]:
    if not section_text:
        return []
    entries: list[str] = []
    for sub in _extract_braced_blocks(f"[{section_text}]", 1):
        stage_m = re.search(r'\bstage\s*:\s*"([^"]+)"', sub)
        if stage_m:
            entries.append(f"stage:{stage_m.group(1)}")
            continue
        # Match either `item: "mod:id"` or `item: { id: "mod:id", ... }`
        item_m = re.search(r'\bitem\s*:\s*"([^"]+)"', sub)
        if not item_m:
            item_m = re.search(r'\bitem\s*:\s*\{[^}]*?\bid\s*:\s*"([^"]+)"', sub, re.DOTALL)
        if item_m:
            count_m = re.search(r"\bcount\s*:\s*(\d+)", sub)
            count = int(count_m.group(1)) if count_m else 1
            entries.append(_format_item_entry(item_m.group(1), count))
            continue
        entity_m = re.search(r'\bentity\s*:\s*"([^"]+)"', sub)
        if entity_m:
            entries.append(f"kill:{entity_m.group(1)}")
            continue
        cmd_m = re.search(r'\bcommand\s*:\s*"([^"]+)"', sub)
        if cmd_m:
            entries.append(f"cmd:{_unescape_snbt_str(cmd_m.group(1))}")
    return entries


def _index_quest_chapter(path: Path, root: Path) -> list[KnowledgeChunk]:
    rel = _rel_path(path, root)
    raw = path.read_text(encoding="utf-8", errors="ignore")

    chap_title_m = re.search(r'\btitle\s*:\s*"([^"]+)"', raw[:600])
    chapter_title = _unescape_snbt_str(chap_title_m.group(1)) if chap_title_m else path.stem

    quests_m = re.search(r"\bquests\s*:\s*\[", raw)
    if not quests_m:
        return []

    quest_blocks = _extract_braced_blocks(raw, quests_m.end())
    chunks: list[KnowledgeChunk] = []

    for q_idx, qblock in enumerate(quest_blocks):
        # Title & subtitle from top of quest (before tasks/rewards)
        head = qblock.split("tasks:", 1)[0]
        title_m = re.search(r'\btitle\s*:\s*"([^"]+)"', head)
        subtitle_m = re.search(r'\bsubtitle\s*:\s*"([^"]+)"', head)
        icon_m = re.search(r'\bicon\s*:\s*"([^"]+)"', head)

        title = _unescape_snbt_str(title_m.group(1)) if title_m else f"Quest #{q_idx + 1}"
        subtitle = _unescape_snbt_str(subtitle_m.group(1)) if subtitle_m else ""
        icon = icon_m.group(1) if icon_m else ""

        desc_lines: list[str] = []
        desc_m = re.search(r"\bdescription\s*:\s*\[(.*?)\]", head, re.DOTALL)
        if desc_m:
            for str_m in re.finditer(r'"((?:[^"\\]|\\.)*)"', desc_m.group(1)):
                cleaned = _unescape_snbt_str(str_m.group(1))
                if cleaned:
                    desc_lines.append(cleaned)

        tasks = _parse_quest_items(_extract_snbt_section(qblock, "tasks"))
        rewards = _parse_quest_items(_extract_snbt_section(qblock, "rewards"))

        parts = [f"[QUEST CHAPTER: {chapter_title}] {title}"]
        if subtitle:
            parts.append(f"Subtitle: {subtitle}")
        if icon:
            parts.append(f"Icon: {icon}")
        if desc_lines:
            parts.append("Details: " + " ".join(desc_lines))
        if tasks:
            parts.append("Tasks / Cost: " + ", ".join(tasks))
        if rewards:
            parts.append("Rewards / Gives: " + ", ".join(rewards))

        chunk_text = "\n".join(parts)
        chunks.append(
            KnowledgeChunk(
                chunk_id=f"quest:{path.stem}:{q_idx}",
                source=f"{rel} ({title[:50]})",
                category="quests",
                title=f"{chapter_title} — {title}",
                text=chunk_text,
            )
        )
    return chunks


def _index_kubejs_file(path: Path, root: Path) -> list[KnowledgeChunk]:
    rel = _rel_path(path, root)
    raw = path.read_text(encoding="utf-8", errors="ignore")
    lines = raw.splitlines()

    # Split on top-level section comments (e.g., `// 1. ...` or `// ===...` or blank line + `//`)
    sections: list[tuple[str, list[str]]] = []
    current_label = path.name
    current_buf: list[str] = []

    for idx, line in enumerate(lines):
        stripped = line.strip()
        is_section_comment = (
            stripped.startswith("//")
            and not line.startswith("  ")
            and (idx == 0 or not lines[idx - 1].strip() or re.match(r"^//\s*\d+\.", stripped))
        )
        if is_section_comment and len("\n".join(current_buf)) >= 350:
            sections.append((current_label, current_buf))
            current_buf = []
            label_clean = stripped.lstrip("/= -").strip()
            current_label = label_clean[:70] if label_clean else path.name
        elif is_section_comment and not current_buf:
            label_clean = stripped.lstrip("/= -").strip()
            if label_clean:
                current_label = label_clean[:70]
        current_buf.append(line)

    if current_buf:
        sections.append((current_label, current_buf))

    chunks: list[KnowledgeChunk] = []
    for s_idx, (label, buf) in enumerate(sections):
        body = "\n".join(buf).strip()
        if len(body) < 30:
            continue
        for sub_idx, part in enumerate(_split_long_block(body, max_chars=1550)):
            chunks.append(
                KnowledgeChunk(
                    chunk_id=f"kubejs:{path.stem}:{s_idx}:{sub_idx}",
                    source=f"{rel} ({label[:50]})",
                    category="kubejs",
                    title=f"{path.name}: {label}",
                    text=f"[KUBEJS {rel}] {label}\n{part}",
                )
            )
    return chunks


def _index_shipping_bin_trades(root: Path) -> tuple[list[KnowledgeChunk], int]:
    trade_files = _iter_existing(root, SHIPPING_TRADES_GLOBS)
    if not trade_files:
        return [], 0

    grouped: dict[str, list[str]] = {}
    parsed_count = 0
    for tf in trade_files:
        try:
            data = json.loads(tf.read_text(encoding="utf-8"))
        except Exception:
            continue
        if not isinstance(data, dict):
            continue
        inp = data.get("input") or {}
        if not isinstance(inp, dict):
            continue
        ing = inp.get("ingredient") or inp
        if isinstance(ing, dict):
            item_id = ing.get("item") or (f"#{ing['tag']}" if "tag" in ing else "unknown")
        elif isinstance(ing, str):
            item_id = ing
        else:
            item_id = "unknown"
        in_count = int(inp.get("count", 1))

        out = data.get("output") or data.get("result") or {}
        if not isinstance(out, dict):
            continue
        # 1.21.1 uses `id`, legacy 1.20.1 uses `item`
        out_id = str(out.get("id") or out.get("item") or "unknown")
        if out_id == "unknown" and item_id == "unknown":
            continue
        out_count = int(out.get("count", 1))
        payout = _format_item_entry(out_id, out_count)
        parsed_count += 1

        stem = tf.stem
        if stem.startswith("tier1_"):
            bucket = "Tier 1 Shipping Bin Trades"
        elif stem.startswith("tier2_"):
            bucket = "Tier 2 Shipping Bin Trades"
        elif stem.startswith("tier3_"):
            bucket = "Tier 3 Shipping Bin Trades"
        elif stem.startswith("tier4_"):
            bucket = "Tier 4 Shipping Bin Trades"
        elif stem.startswith("tier5_"):
            bucket = "Tier 5 Shipping Bin Trades"
        else:
            bucket = "Base / Tier 0 Shipping Bin Trades"

        line = f"- {stem}: Sell {in_count}x {item_id} -> {payout}"
        grouped.setdefault(bucket, []).append(line)

    chunks: list[KnowledgeChunk] = []
    for bucket, lines in sorted(grouped.items()):
        # Pack ~14 trades per chunk so BM25 stays sharp on individual item names
        batch_size = 14
        for b_idx in range(0, len(lines), batch_size):
            batch = lines[b_idx : b_idx + batch_size]
            chunks.append(
                KnowledgeChunk(
                    chunk_id=f"shipping:{bucket}:{b_idx}",
                    source=f"pack/kubejs/data/shippingbin/ ({bucket})",
                    category="shippingbin",
                    title=bucket,
                    text=f"[SHIPPING BIN ECONOMY] {bucket}\n" + "\n".join(batch),
                )
            )
    return chunks, parsed_count


def _extract_ingredient_label(obj: object) -> str:
    if isinstance(obj, str):
        return obj
    if isinstance(obj, dict):
        if "item" in obj:
            return str(obj["item"])
        if "tag" in obj:
            return f"#{obj['tag']}"
        if "id" in obj:
            return str(obj["id"])
    if isinstance(obj, list) and obj:
        first = _extract_ingredient_label(obj[0])
        return f"{first} (+{len(obj) - 1} alt)" if len(obj) > 1 else first
    return ""


def _summarize_datapack_recipe(path: Path, data: dict) -> str | None:
    rtype = str(data.get("type") or "unknown")
    result = data.get("result") or data.get("output")
    out_id = ""
    out_count = 1
    if isinstance(result, str):
        out_id = result
    elif isinstance(result, dict):
        # MC 1.21.1 uses `result.id`, 1.20.1 uses `result.item`
        out_id = str(result.get("id") or result.get("item") or "")
        out_count = int(result.get("count", 1))
    elif isinstance(result, list) and result and isinstance(result[0], dict):
        out_id = str(result[0].get("id") or result[0].get("item") or "")
        out_count = int(result[0].get("count", 1))

    ingredients: list[str] = []
    if isinstance(data.get("key"), dict):
        for val in data["key"].values():
            lbl = _extract_ingredient_label(val)
            if lbl and lbl not in ingredients:
                ingredients.append(lbl)
    if isinstance(data.get("ingredients"), list):
        for val in data["ingredients"]:
            lbl = _extract_ingredient_label(val)
            if lbl:
                ingredients.append(lbl)
    if "ingredient" in data:
        lbl = _extract_ingredient_label(data["ingredient"])
        if lbl:
            ingredients.append(lbl)
    for field in ("base", "addition", "template"):
        if field in data:
            lbl = _extract_ingredient_label(data[field])
            if lbl:
                ingredients.append(lbl)

    if not out_id and not ingredients:
        return None
    out_str = f"{out_count}x {out_id}" if out_id else path.stem
    ing_str = ", ".join(ingredients[:8]) if ingredients else "see recipe json"
    return f"- {path.stem} ({rtype}): {ing_str} -> {out_str}"


def _index_datapack_recipes(root: Path) -> tuple[list[KnowledgeChunk], int]:
    recipe_files = [
        p
        for p in _iter_existing(root, DATAPACK_RECIPE_GLOBS)
        if "data/shippingbin/" not in p.as_posix()
    ]
    if not recipe_files:
        return [], 0

    grouped: dict[str, list[str]] = {}
    parsed = 0
    for rf in recipe_files:
        try:
            data = json.loads(rf.read_text(encoding="utf-8"))
        except Exception:
            continue
        if not isinstance(data, dict):
            continue
        line = _summarize_datapack_recipe(rf, data)
        if not line:
            continue
        parsed += 1
        rel_parts = _rel_path(rf, root).split("/")
        ns = rel_parts[3] if len(rel_parts) > 3 else "datapack"
        grouped.setdefault(ns, []).append(line)

    chunks: list[KnowledgeChunk] = []
    for ns, lines in sorted(grouped.items()):
        batch_size = 14
        for b_idx in range(0, len(lines), batch_size):
            batch = lines[b_idx : b_idx + batch_size]
            chunks.append(
                KnowledgeChunk(
                    chunk_id=f"datapack:recipe:{ns}:{b_idx}",
                    source=f"pack/kubejs/data/{ns}/recipe/ (Datapack Recipes)",
                    category="datapack",
                    title=f"Datapack Recipes ({ns})",
                    text=f"[DATAPACK RECIPES: {ns}]\n" + "\n".join(batch),
                )
            )
    return chunks, parsed


def _index_datapack_loot_tables(root: Path) -> tuple[list[KnowledgeChunk], int]:
    loot_files = _iter_existing(root, DATAPACK_LOOT_TABLE_GLOBS)
    if not loot_files:
        return [], 0

    grouped: dict[str, list[str]] = {}
    parsed = 0
    for lf in loot_files:
        try:
            data = json.loads(lf.read_text(encoding="utf-8"))
        except Exception:
            continue
        if not isinstance(data, dict):
            continue
        entries: list[str] = []
        for pool in data.get("pools") or []:
            if not isinstance(pool, dict):
                continue
            for entry in pool.get("entries") or []:
                if isinstance(entry, dict):
                    name = entry.get("name")
                    if name and str(name) not in entries:
                        entries.append(str(name))
        if not entries:
            continue
        parsed += 1
        rel = _rel_path(lf, root)
        rel_parts = rel.split("/")
        ns = rel_parts[3] if len(rel_parts) > 3 else "datapack"
        subpath = "/".join(rel_parts[5:])[:-5] if len(rel_parts) > 5 else lf.stem
        preview = ", ".join(entries[:12]) + (f" (+{len(entries) - 12} more)" if len(entries) > 12 else "")
        grouped.setdefault(ns, []).append(f"- {ns}:{subpath} drops: {preview}")

    chunks: list[KnowledgeChunk] = []
    for ns, lines in sorted(grouped.items()):
        batch_size = 12
        for b_idx in range(0, len(lines), batch_size):
            batch = lines[b_idx : b_idx + batch_size]
            chunks.append(
                KnowledgeChunk(
                    chunk_id=f"datapack:loot_table:{ns}:{b_idx}",
                    source=f"pack/kubejs/data/{ns}/loot_table/ (Loot Tables)",
                    category="datapack",
                    title=f"Datapack Loot Tables ({ns})",
                    text=f"[DATAPACK LOOT TABLES: {ns}]\n" + "\n".join(batch),
                )
            )
    return chunks, parsed


def _index_datapack_tags(root: Path) -> tuple[list[KnowledgeChunk], int]:
    tag_files = _iter_existing(root, DATAPACK_TAG_GLOBS)
    if not tag_files:
        return [], 0

    chunks: list[KnowledgeChunk] = []
    parsed = 0
    for tf in tag_files:
        try:
            data = json.loads(tf.read_text(encoding="utf-8"))
        except Exception:
            continue
        if not isinstance(data, dict):
            continue
        raw_vals = data.get("values")
        if not isinstance(raw_vals, list) or not raw_vals:
            continue
        values: list[str] = []
        for entry in raw_vals:
            if isinstance(entry, str):
                values.append(entry)
            elif isinstance(entry, dict) and entry.get("id"):
                values.append(str(entry["id"]))
        if not values:
            continue
        parsed += 1
        rel = _rel_path(tf, root)
        rel_parts = rel.split("/")
        ns = rel_parts[3] if len(rel_parts) > 3 else "datapack"
        tag_kind = rel_parts[5] if len(rel_parts) > 5 else "item"
        tag_path = "/".join(rel_parts[6:])[:-5] if len(rel_parts) > 6 else tf.stem
        tag_id = f"#{ns}:{tag_path}"
        body = f"[DATAPACK TAG {tag_kind}] {tag_id}\nValues ({len(values)}): " + ", ".join(values)
        for sub_idx, part in enumerate(_split_long_block(body, max_chars=1500)):
            chunks.append(
                KnowledgeChunk(
                    chunk_id=f"datapack:tag:{ns}:{tag_kind}:{tag_path}:{sub_idx}",
                    source=f"{rel} ({tag_id})",
                    category="datapack",
                    title=f"Tag {tag_id} ({tag_kind})",
                    text=part,
                )
            )
    return chunks, parsed


def _index_puffish_skills(root: Path) -> tuple[list[KnowledgeChunk], int]:
    files = _iter_existing(root, (PUFFISH_SKILL_GLOB,))
    if not files:
        return [], 0
    chunks: list[KnowledgeChunk] = []
    parsed = 0
    for df in files:
        try:
            defs = json.loads(df.read_text(encoding="utf-8"))
        except Exception:
            continue
        if not isinstance(defs, dict):
            continue
        cat_dir = df.parent
        cat_name = cat_dir.name
        cat_title = cat_name.title()
        cat_desc = ""
        cat_meta = cat_dir / "category.json"
        if cat_meta.is_file():
            try:
                cm = json.loads(cat_meta.read_text(encoding="utf-8"))
                cat_title = str(cm.get("title") or cat_title)
                cat_desc = str(cm.get("description") or "")
            except Exception:
                pass
        lines = [f"[PUFFERFISH LIFE SKILL TREE] {cat_title} ({cat_name})"]
        if cat_desc:
            lines.append(cat_desc)
        for node_id, node in defs.items():
            if not isinstance(node, dict):
                continue
            ntitle = str(node.get("title") or node_id)
            ndesc = str(node.get("description") or "").strip()
            lines.append(f"- {ntitle} ({node_id}): {ndesc}")
        body = "\n".join(lines)
        rel = _rel_path(df, root)
        parsed += 1
        for sub_idx, part in enumerate(_split_long_block(body, max_chars=1600)):
            chunks.append(
                KnowledgeChunk(
                    chunk_id=f"skills:puffish:{cat_name}:{sub_idx}",
                    source=f"{rel} ({cat_title})",
                    category="docs",
                    title=f"Life Skill Tree: {cat_title}",
                    text=part,
                )
            )
    return chunks, parsed


def _iter_existing(root: Path, globs: Iterable[str]) -> list[Path]:
    seen: set[Path] = set()
    result: list[Path] = []
    for pattern in globs:
        for p in sorted(root.glob(pattern)):
            if p.is_file() and p not in seen:
                seen.add(p)
                result.append(p)
    return result


def build_knowledge_chunks(pack_root: Path) -> IndexBuildReport:
    chunks: list[KnowledgeChunk] = []
    counts_by_category: dict[str, int] = {
        "docs": 0,
        "quests": 0,
        "kubejs": 0,
        "shippingbin": 0,
        "datapack": 0,
    }
    file_count = 0

    for doc_path in _iter_existing(pack_root, CURATED_DOC_GLOBS):
        if is_excluded_doc(doc_path):
            continue
        doc_chunks = _index_markdown_file(doc_path, pack_root)
        chunks.extend(doc_chunks)
        counts_by_category["docs"] += len(doc_chunks)
        file_count += 1

    for quest_path in _iter_existing(pack_root, (QUEST_CHAPTER_GLOB,)):
        q_chunks = _index_quest_chapter(quest_path, pack_root)
        chunks.extend(q_chunks)
        counts_by_category["quests"] += len(q_chunks)
        file_count += 1

    for js_path in _iter_existing(pack_root, KUBEJS_GLOBS):
        js_chunks = _index_kubejs_file(js_path, pack_root)
        chunks.extend(js_chunks)
        counts_by_category["kubejs"] += len(js_chunks)
        file_count += 1

    ship_chunks, ship_files = _index_shipping_bin_trades(pack_root)
    chunks.extend(ship_chunks)
    counts_by_category["shippingbin"] += len(ship_chunks)
    file_count += ship_files

    for dp_chunks, dp_files in (
        _index_datapack_recipes(pack_root),
        _index_datapack_loot_tables(pack_root),
        _index_datapack_tags(pack_root),
    ):
        chunks.extend(dp_chunks)
        counts_by_category["datapack"] += len(dp_chunks)
        file_count += dp_files

    skill_chunks, skill_files = _index_puffish_skills(pack_root)
    chunks.extend(skill_chunks)
    counts_by_category["docs"] += len(skill_chunks)
    file_count += skill_files

    return IndexBuildReport(
        chunks=chunks,
        file_count=file_count,
        counts_by_category=counts_by_category,
    )
