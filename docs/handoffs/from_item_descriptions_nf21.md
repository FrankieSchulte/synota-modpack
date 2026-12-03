# Handoff From Agent 7 (`Item Descriptions` Full-Pack Auditor — `nf21/item-descriptions`)

> **Target Platform:** Minecraft `1.21.1` · **NeoForge `21.1.268`** · **`Item Descriptions 2.8.0`** (`item_descriptions-2.8.0+1.21.1-neoforge.jar`)
> **Base Branch:** Rebased onto `neoforge-1.21.1` @ `7c64b67` (post-Wave 5A merge of Agents 4, 5 & 6)
> **Boundary Compliance:** Created ONLY **`pack/kubejs/assets/synota_item_descriptions/lang/en_us.json`** and **`docs/handoffs/from_item_descriptions_nf21.md`**. Did **not** modify `companion-mod/**`, `oracle-mod/**`, `pack/kubejs/server_scripts/**`, `pack/kubejs/client_scripts/**`, `pack/config/ftbquests/**`, `pack/config/puffish_skills/**`, `pack/config/defaultoptions/options.txt`, `pack/mods/**`, `pack/pack.toml`, or `pack/index.toml`. Did **not** run `./scripts/sync.sh`.

---

## 1. Delivery Path & Auto-Load Architecture (Zero `options.txt` Changes Needed)

- **Shipped File:** `pack/kubejs/assets/synota_item_descriptions/lang/en_us.json` (`20,244` keys, `2.27 MB`, strict UTF-8 JSON, sorted keys).
- **Why `pack/kubejs/assets/synota_item_descriptions/lang/en_us.json` instead of a manual zip in `pack/resourcepacks/`:**
  1. **Always Enabled Automatically:** KubeJS 2101.7 mounts `pack/kubejs/assets/` as an always-active client resource pack (`KubeJS Resource Pack`), so both fresh installs and existing Prism/CurseForge players receive all descriptions immediately without editing `options.txt` or toggling Resource Packs in-game.
  2. **Zero Shadowing / Zero Overlap:** Using dedicated namespace `synota_item_descriptions` merges cleanly into Minecraft's global `ClientLanguage` map (confirmed by Agent 5's `DescriptionKey.class` audit in `docs/handoffs/from_visuals_perf_nf21.md` §5.4) without shadowing `Item Descriptions`'s own `assets/item_descriptions/lang/en_us.json` (`1,572` built-in keys preserved untouched) or any existing `pack/kubejs/assets/*` directory.
  3. **Canonical `Item Descriptions 2.8.0` Keys Used:**
     - `lore.<namespace>.<path>` for items & blocks (avoids colliding with mod `.desc` keys)
     - `entity.<namespace>.<path>.description` for modded bosses & Verity (powers Jade tooltips & Spawn Eggs via `spawnEggsShowEntity = true`)
     - `enchantment.<namespace>.<path>.description` for modded enchantments genuinely lacking `.desc`/`.description`
  4. **Modifier Discipline:** Paired with Agent 5's `pack/config/item_descriptions.toml` (`displayAlways = false`, `displayWhenCtrlIsHeld = true`, `style.length = 42`), every description stays hidden until **`Ctrl`** is held and wraps cleanly into 2–3 compact lines (**max length: `108` chars**, `0` entries over `120` chars, `0` raw `§` formatting codes).

---

## 2. Full-Pack Census Summary (All 319 NeoForge 1.21.1 Mod JARs)

All **317** CurseForge/Modrinth `.pw.toml` mod JARs + **2** local Synota JARs (`synota_core-1.0.0.jar`, `synota_oracle-2.0.0.jar`) + `pack/kubejs/startup_scripts/00_synota_items.js` + `pack/kubejs/client_scripts/00_synota_tooltips.js` were audited with **0 read errors**.

| Audit Bucket | Count | Policy / Handling |
| :--- | ---: | :--- |
| **Total Mod JARs Scanned** | **319** | 317 `.pw.toml` + `synota_core` + `synota_oracle` (including nested `jarjar`/`jars`) |
| **Built-In `Item Descriptions 2.8.0` Keys (Preserved)** | **1,572** | `866` vanilla `lore.minecraft.*`, `350` `tag.*` fallbacks, `157` vanilla entities, `44` vanilla enchantments, `40` vanilla effects — **100% preserved untouched** |
| **Modded Items & Blocks Scanned (3-seg lang keys)** | **21,809** | Across `130` modded namespaces (excluding `minecraft:*`, internal lang templates, and `_desc`/`_description` suffix keys) |
| **Intentionally Yielded — Native Mod Tooltips** | **1,495** | Mods already providing hover tooltips (`.tooltip`, `.desc`, `.info`, `.help`, `.description_0`, `.text.0`, `tooltip.enigmaticlegacy.*`, `relics.description.*`, `description.mekanism.*`, `tooltip.oritech.*`, `scguns.desc.*`, `tooltip.hexerei.*`, etc.) |
| **Intentionally Yielded — `00_synota_tooltips.js` (Non-Synota)** | **8** | `rsinfinitybooster:{infinity,dimension}_card`, `orbital_railgun:orbital_railgun`, `enigmaticlegacyplus:cursed_ring`, `modern_industrialization:forge_hammer`, `powah:{uraninite,thermo_generator_nitro,reactor_nitro}` |
| **Intentionally Yielded — Native Mod Enchantments & Effects** | **471** | `124` modded enchantments & `347` modded status effects already ship `.desc`/`.description` in their JARs |
| **Skipped — Internal / Debug / Advancement-Icon Dummy Keys** | **60** | `*_icon`, `creative_tab_icon`, `debug`, `invalid_jewelry`, `boss_doorway_*`, technical fire/light blocks |
| **Deferred Edge Cases (Pending User Sign-Off)** | **39** | Ambiguous `enigmaticlegacyplus` relics/charms/hearts/scrolls (see §4 below) |
| **Authored — Tier A Hand-Curated (Items & Blocks)** | **813** | All 23 `synota:` items + `synota_oracle:verity_orb` + every Tier 1–5 workstation, multiblock controller, boss trophy, summoning catalyst, portal activator, and key utility across 35+ flagship mods |
| **Authored — Tier A Hand-Curated (Bosses & Verity Entities)** | **34** | All 33 modded `#c:bosses` entities + `synota_oracle:verity` (`entity.<ns>.<id>.description`) |
| **Authored — Tier A Hand-Curated (Missing Enchantments)** | **3** | `ars_additions:spellweave`, `enigmaticlegacyplus:redemption_blessing`, `forbidden_arcanus:soul_looting` |
| **Authored — Tier B Clean Family Templates** | **19,394** | Natural-language, mod- & tier-aware templates across building, material-chain, culinary, tech, magic, and dimension families |
| **Total Entries Shipped in `en_us.json`** | **20,244** | **`850` Tier A curated + `19,394` Tier B templates** |

---

## 3. Top Namespaces Breakdown

### 3.1 Top 15 Namespaces Authored (`en_us.json`)
| Namespace | Entries Written | Primary Coverage |
| :--- | ---: | :--- |
| `chipped` | 6,973 | Workshop-specific decorative variants (Mason, Carpenter's, Glassblower's, Botanist's, Loom, Tinkering) |
| `eternal_starlight` | 1,072 | Tier 3 portals, Seeking Eye, Orb of Prophecy, boss catalysts, alloys, flora, stonework |
| `biomeswevegone` | 1,050 | Regional timber, natural stone/soil, wild flora, and foraged Spice of Life foods |
| `modern_industrialization` | 918 | Tier 2 Steam → Tier 3 LV/MV → Tier 4 HV/EV → Tier 5 Quantum machines, hulls, circuits, full material chains |
| `caverns_and_chasms` | 751 | Atoning/Dismantling tables, Bejeweled Anvil, gauges, subterranean metals & stonework |
| `malum` | 566 | Spirit Altar/Crucible, Weeping Well, Totem Rites, Scythes, Spirits, Runewood/Soulwood |
| `scguns` | 451 | Ammo, attachments, ExoSuit gear, blueprints, benches (176 firearms yielded to native `scguns.desc.*`) |
| `deep_aether` | 440 | Combiner, Afterburner, Brass Key, Totems, Sky biomes & masonry |
| `dustydecorations` | 386 | Tavern, study, pantry, and lighting prop blocks |
| `productivebees` | 364 | Bee spawn eggs, combs, hives, upgrades, treats, apiary utilities |
| `enderio` | 333 | Tier 3 machines, Obelisks, Capacitors, Staffs, Grinding Balls, Fused Quartz, Conduits |
| `supplementaries` | 295 | Handcrafted decor, redstone gadgets, and utility blocks |
| `mekanism` | 293 | Tier 4–5 circuits, alloys, factories, cables/pipes/tanks, QIO drives, ore intermediates (75 machines yielded to native `description.mekanism.*`) |
| `oritech` | 285 | Tier 2–4 multiblocks, Machine Cores 1–7, Augment Stations, alloys, Jetpack/Exo (44 items yielded to native `tooltip.oritech.*`) |
| `ars_nouveau` | 284 | Tier 1–4 spellbooks, Apparatus, Imbuement, Sourcelinks, Relays, Storage Lectern (60 glyphs/rituals yielded) |

### 3.2 Top 15 Namespaces Intentionally Yielded to Native Mod Tooltips
`scguns` (`176`), `enigmaticlegacyplus` (`107`), `born_in_chaos_v1` (`84`), `mekanism` (`75`), `reliquary` (`68`), `evilcraft` (`66`), `ars_nouveau` (`60`), `occultism` (`58`), `sophisticatedbackpacks` (`54`), `simplyswords` (`53`), `sophisticatedstorage` (`53`), `cataclysm` (`50`), `artifacts` (`48` via `reliquified_artifacts`), `oritech` (`44`), `refinedstorage` (`42` via native `.help`).

---

## 4. Edge-Case Items & Decisions Flagged for User Sign-Off

1. **`enigmaticlegacyplus` — 39 Ambiguous Relics/Charms/Hearts/Scrolls (Conservatively Deferred):**
   - `Enigmatic Legacy+` maps many hover tooltips to non-1:1 camelCase keys under `tooltip.enigmaticlegacy.*` (e.g., `berserk_emblem` → `Emblem of Bloodstained Valor`, `soul_compass` → `Wayfinder of the Damned`, `storage_crystal` → `Extradimensional Vessel`). Several (`ascension_amulet`, `etherium_{helmet,chestplate,leggings,boots}`) are also balance-disabled in `05_compat_enigmatic_legacy.js`.
   - **Action Taken:** Authored descriptions ONLY for the `15` clean crafting/food materials (`astral_dust`, `etherium_ingot/ore/nugget/block`, `evil_ingot/essence`, `blank_scroll`, `cosmic_cake`, `divine_fruit_pie`, etc.) and **deferred all `39` ambiguous items** so we never create double walls of text.
   - **Sign-Off Question:** Would you like to keep these `39` yielded to `Enigmatic Legacy+`'s rich native tooltips (recommended), or add short Synota tier notes to specific active ones (e.g., `iron_ring`, `spellstone_table`, `raw_etherium`, `starlight_ingot`)?

2. **`aether` & `deep_aether` — 583 Book of Lore Entries (`lore.item.*` / `lore.block.*`):**
   - Aether and Deep Aether define `583` long-form Book of Lore entries under `lore.item.aether.*` / `lore.block.deep_aether.*`. Those only appear inside the Book of Lore GUI — **NOT** on item hover tooltips and **NOT** read by `Item Descriptions 2.8.0` (which reads `lore.<ns>.<path>`).
   - **Action Taken:** Authored concise 1-sentence `lore.aether.*` / `lore.deep_aether.*` descriptions (`<= 108` chars) so holding `Ctrl` works cleanly in JEI/inventories without duplicating the multi-paragraph Book of Lore text.
   - **Sign-Off Question:** Keep our concise `Ctrl`-lore on Aether/Deep Aether items (recommended), or yield them so players must use the in-game Book of Lore?

3. **`apothic_enchanting` Bookshelves (`34` blocks):**
   - Apothic bookshelves display numeric Eterna/Quanta/Arcana stat lines on hover, but no prose summary of their tier or special effect (e.g., `treasure_shelf`, `beeshelf`, `melonshelf`, `sightshelf`).
   - **Action Taken:** Added concise 1-line `Ctrl`-lore explaining each shelf's tier and special mechanic without repeating numeric stats.

4. **`synota:*` (23 Items) & `synota_oracle:verity_orb`:**
   - These items carry brief hover tooltips from `00_synota_items.js`, `00_synota_tooltips.js`, and `VerityOrbItem.java`. Because `Item Descriptions` is configured to expand **only when holding `Ctrl`**, we wrote harmonized 1-line progression notes for the `23` `synota:` items and `verity_orb` (while yielding completely on the `8` non-`synota:` items in `00_synota_tooltips.js`).
   - **Sign-Off Question:** If you'd prefer `synota:*` items to hide the `[Hold Ctrl for Description]` hint completely (since their hover tooltips are already self-explanatory), we can strip those `24` keys in one line.

---

## 5. Validation Verification

- **Strict JSON Integrity Check:** `20,244` keys parsed cleanly via Python `json.loads` with `object_pairs_hook` duplicate detection → **`0` duplicate keys**, **`0` trailing commas**, **`0` unescaped quotes**, **`0` `§` codes**, **`0` unresolved placeholders**, max string length **`108` chars**.
- **Pack Validator (`python3 scripts/validate_pack.py`):**
  ```text
  Checked pack: 317 CurseForge mods + 2 local mod(s) tracked, 24 canonical stage IDs registered.
  Validation PASSED!
  ```
- **Integrator Merge Note:** After merging `nf21/item-descriptions` into `neoforge-1.21.1`, run `(cd pack && /Users/frankieschulte/go/bin/packwiz refresh)` so `pack/index.toml` indexes `kubejs/assets/synota_item_descriptions/lang/en_us.json`. No `options.txt` changes or manual resourcepack toggling required.
