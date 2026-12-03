# Wave 6 Static QA, Exploit & Full-Pack Coverage Audit (`neoforge-1.21.1`)

> **Generated deterministically by:** `python3 scripts/qa_audit.py`
> **Baseline Commit:** `neoforge-1.21.1` @ `0f69513` · Minecraft `1.21.1` · NeoForge `21.1.268`
> **JARs Audited:** **`336`** mod JARs (`449` modIds, `30,792` items, `19,140` blocks, `1,623` entities, `272` biomes, `545` structures, `11,830` loot tables)

---

## Executive Dashboard

| Audit Area | Status | Key Findings |
| :--- | :---: | :--- |
| **1. Weapons & Armor Coverage** | WARN | `694` weapons & `524` armor items scanned · `4` ungated weapons · `10` ungated armors · `0` melee items without Epic Fight JSON · `0` weapons missing BOTH `WeaponClassifier` & `08_perk_subcategory_tags.js` |
| **2. Economy, Dupe & Carry On** | PASS | Market anti-arbitrage: `88/88` `>= 2.5×` · Reliquary Alkahestry dupe recipes: `24` (**GUARDED in KubeJS**) · Carry On: `0` namespaces unblacklisted, `0` legacy `#forge:` tags, `0` stale 1.20.1 entries |
| **3. Structures, Mobs & Biomes** | PASS | `253` tagged structures, `253` exact banners (`0` missing) · `0` biomes missing `biome_tier_*` · `0` biomes missing `biome_fog.json` · `0` real `#forge:` remnants |
| **4. Loot Tables & Leaks** | PASS | `991` chest/vault tables · `0` standalone structure chest namespaces unmapped · `0` **un-sanitized (`sTier=0`)** early chest tables with raw T3–4 items (`52` already runtime-sanitized) · `0` uncovered boss |
| **5. Culinary `#synota:hearty_meals`** | PASS | `227` currently tagged · **`0`** real prepared meals/cheeses/pies/stews/drinks missing across `0` mods (`48` optional single-ingredient cooked foods · `165` raw/snacks excluded) |
| **6. Broken IDs & Keybinds** | WARN | **`0` CRITICAL hard broken IDs** (breaks tag load!) · `1` stale optional (`required:false`) dead biome IDs · `0` dropped 1.20.1 refs · `0` keybind conflicts (`65` bound / `203` entries) |

---

## 1. Weapon & Armor Tier / Balance / Epic Fight Coverage

- **Inventory:** `694` progression weapons (`450` melee), `524` armor items, `960` Epic Fight weapon JSONs loaded (JARs + KubeJS), `523` Epic Fight armor JSONs loaded.
- **Compendium Mod Gaps:** Weapon mods without Compendium cards: `None` · Armor mods without Compendium cards: `None`.

### 1.1 Progression Weapons Missing Explicit AStages Gate (`02*.js`) (4)
- **`irons_spellbooks` (4):** `fiery_dagger`, `illusioner_spell_book`, `obsidian_katana`, `stone_scythe`

### 1.2 Progression Armors Missing Explicit AStages Gate (`02*.js`) (10)
- **`cataclysm_spellbooks` (4):** `nameless_sorcerer_boots`, `nameless_sorcerer_chestplate`, `nameless_sorcerer_helmet`, `nameless_sorcerer_leggings`
- **`hexerei` (4):** `scrap_boots`, `scrap_chestplate`, `scrap_helmet`, `scrap_leggings`
- **`irons_spellbooks` (1):** `wizard_helmet_hat`
- **`mowziesmobs` (1):** `umvuthana_mask`

### 1.3 Progression Weapons Missing `#synota:tier_0..5` / `tier_1..5_locked` Tag (`synota_core`) (0)
- None — 100% covered.

### 1.4 Progression Armors Missing `#synota:tier_0..5` / `tier_1..5_locked` Tag (`synota_core`) (0)
- None — 100% covered.

### 1.5 Modded Melee Weapons Missing Epic Fight `capabilities/weapons/*.json` (0)
- None — 100% covered.

### 1.6 Weapons Missing `08_perk_subcategory_tags.js` / `WeaponClassifier` Classification (0)
- None — 100% covered.

---

## 2. Economy, Duplication & `Carry On` Exploit Audit

### 2.1 Frontier Guild Market vs. Shipping Bin Anti-Arbitrage (`>= 2.5×`)
- Checked **`88`** Market buy trades against **`276`** Shipping Bin item rates → **`0` violations**.

### 2.2 Reliquary `Alkahestry Tome` Duplication & Charging Exploit Audit
- Found **`4` charging recipes** and **`24` duplication recipes** in `reliquary` JAR (`reliquary:alkahestry_crafting` removed in KubeJS: **`True`**).
- **PASS (GUARDED):** `event.remove({ type: 'reliquary:alkahestry_crafting' })` is active in KubeJS — all 24 Alkahestry Tome item-duplication recipes are disabled while preserving Reliquary charms, pedestals, staffs, Fortune Coin, and Alkahestry Altar.
- **Charging inputs (sample):** `minecraft:redstone_block` (+9 chg), `minecraft:glowstone` (+4 chg), `minecraft:redstone` (+1 chg), `minecraft:glowstone_dust` (+1 chg)

### 2.3 Other Recipe → Shipping Bin Conversion Outliers (`> 2.2×`)
- None detected among single-input recipes.

### 2.4 `Carry On` Blacklist Audit (`pack/config/carryon-common.toml`)
- **Legacy 1.20.1 `#forge:` tags in `forbiddenTiles` (0):** None *(Migrate to `#c:relocation_not_supported` / `#c:immovable` for NeoForge 1.21.1!)*
- **Stale dropped 1.20.1 entries (0):** None
- **Boss entities missing from `forbiddenEntities` (0):** None
- **`powah:*` status:** Already blacklisted (`powah:*` present in `carryon-common.toml`).
- **Stateful / Multiblock / Inventory Mod Namespaces Missing `Carry On` Tile Blacklists (0):**

---

## 3. Structure, Mob & Biome Spawn Mapping Audit (All 5 Dimensions)

- **Structures:** `545` total structures indexed · `253` in `#synota:tier_1..4` · `253` exact banners in `StructureDiscoveryHandler.java` (generic readable fallback present: `True`).
- **Biomes:** `272` total biomes across Overworld/Nether/End/Aether/Eternal Starlight · `0` missing from `biome_tier_0..4.json` · `0` missing from `pack/config/ambientfog/biome_fog.json`.

### 3.1 Major Structures Missing from `#synota:tier_1..4` & `StructureTierRegistry` (0)
- None — 100% covered.

### 3.2 `#synota:tier_1..4` Structures Missing an Exact Banner in `StructureDiscoveryHandler.java` (0)
- None — all tagged structures have exact curated banners.

### 3.3 Biomes Missing from `pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_0..4.json` (0)
- None — 100% covered.

### 3.4 Biomes Missing from `pack/config/ambientfog/biome_fog.json` (Overworld/Nether/Aether/Starlight) (0)
- None — 100% covered.

### 3.5 Real `#forge:` Biome Tag / Legacy `forge/biome_modifier` Remnants (0)
- *(Excluded `102` harmless cross-loader optional `"required": false` `#forge:` entries in YUNG's/upstream mods that already ship a matching `#c:` sibling.)*
- None — 100% migrated to `#c:*` / `neoforge/biome_modifier`.

### 3.6 Modded Structures Restricted Solely to Explicit Vanilla `minecraft:*` Biomes (0)
- None — all modded structures include tags or modded biome coverage.

### 3.7 Modded Mob Spawns Restricted Solely to Explicit Vanilla `minecraft:*` Biomes (0)
- None.

---

## 4. Structure & Mob Loot Table Audit

- **Total Loot Tables Indexed:** `11,830` (`991` chest/vault tables).
- **Chest Namespaces Mapped in `06_loot_balance.js`:** `aether`, `ars_additions`, `artifacts`, `betterdeserttemples`, `betterdungeons`, `betterfortresses`, `betterjungletemples`, `betterstrongholds`, `biomeswevegone`, `block_factorys_bosses`, `bosses_of_mass_destruction`, `cataclysm`, `caverns_and_chasms`, `deep_aether`, `dungeons_arise`, `dungeons_arise_seven_seas`, `eternal_starlight`, `explorify`, `hexerei`, `incendium`, `irons_spellbooks`, `minecraft`, `nova_structures`, `scguns`, `structory`, `structory_towers`, `supplementaries`, `terralith`, `totw_modded`, `valhelsia_structures`, `yungsextras`.
- **Canonical `#c:bosses` Missing Coin Coverage (`04*` + `06*`):** None — 100% covered!

### 4.1 Standalone Modded Structure Chest Namespaces Not Mapped in `synotaGetStructureLootTier` (0)
- None — all standalone structure chest namespaces are mapped.
- *Pure loot-injection / addon / trade namespaces (excluded above — inject into host chests):* `cataclysm_spellbooks` (2), `enderio` (2), `enigmaticlegacyplus` (14), `farmersdelight` (14), `forbidden_arcanus` (7), `irons_jewelry` (11), `lootr` (3), `mynethersdelight` (2), `silentgear` (5), `sophisticatedbackpacks` (9), `wares` (35)

### 4.2 Un-Sanitized (`sTier == 0`) Early Structure Chest Tables Containing Raw Tier 3–4 Items (0)
- *(Note: `52` additional mapped T1/T2 tables — e.g. `dungeons_arise:kisegi_sanctuary`, `caverns_and_chasms:vault`, `hexerei:*_coffer`, `minecraft:trial_chambers/*` — ARE already scrubbed at runtime by `synotaSanitizeWave14StructureLoot` because `synotaGetStructureLootTier` returns `1` or `2`. The tables below return `0`, so the sanitizer currently SKIPS them!)*
- None detected.

### 4.3 Upstream JARs Containing Legacy Plural `data/*/loot_tables/` (9 files — Info)
- Namespaces shipping plural `loot_tables/` (ignored by MC 1.21.1 unless also under `loot_table/`): `ars_nouveau` (2), `explorify` (3), `titanium` (4)

---

## 5. 100% Culinary `#synota:hearty_meals` Audit

- **Currently Tagged in `pack/kubejs/data/synota/tags/item/hearty_meals.json`:** **`227`** entries.
- **Missing Prepared Meals / Cheeses / Pies / Stews / Jams / Fermented Drinks (MUST ADD):** **`0`** items across `0` mods.
- **Optional Simple Single-Ingredient Cooked Meats / Fish / Produce:** `48` items across `10` mods (`165` raw crops, utensils, feast blocks & snacks cleanly excluded).

### 5.1 Prepared Meals, Pies, Stews, Sandwiches, Jams & Fermented Drinks Missing from `#synota:hearty_meals`

### 5.2 Optional Single-Ingredient Cooked Modded Meats / Fish / Roasted Produce
- **`aethersdelight` (4):** `aethersdelight:cooked_moa`, `aethersdelight:cooked_moa_cuts`, `aethersdelight:cooked_parsnip`, `aethersdelight:cooked_wing`
- **`biomeswevegone` (3):** `biomeswevegone:cooked_oddion_bulb`, `biomeswevegone:cooked_white_puffball_cap`, `biomeswevegone:cooked_yucca_fruit`
- **`born_in_chaos_v1` (4):** `born_in_chaos_v1:fried_maggot`, `born_in_chaos_v1:smoked_fish`, `born_in_chaos_v1:smoked_flesh`, `born_in_chaos_v1:smoked_monster_flesh`
- **`deep_aether` (2):** `deep_aether:cooked_aerglow_fish`, `deep_aether:cooked_quail`
- **`ends_delight` (5):** `ends_delight:dried_endermite_meat`, `ends_delight:roasted_dragon_meat`, `ends_delight:roasted_dragon_meat_cuts`, `ends_delight:roasted_shulker_meat`, `ends_delight:roasted_shulker_meat_slice`
- **`eternal_starlight` (8):** `eternal_starlight:aurora_deer_steak`, `eternal_starlight:cooked_luminaris`, `eternal_starlight:cooked_luminofish`, `eternal_starlight:cooked_ratlin_meat`, `eternal_starlight:cooked_rookfish`, `eternal_starlight:cooked_shadow_snail_meat`, `eternal_starlight:grilled_coniceras_tentacles`, `eternal_starlight:roasted_forgotten_nocturnal_millet`
- **`farmersdelight` (7):** `farmersdelight:cooked_bacon`, `farmersdelight:cooked_chicken_cuts`, `farmersdelight:cooked_cod_slice`, `farmersdelight:cooked_mutton_chops`, `farmersdelight:cooked_salmon_slice`, `farmersdelight:fried_egg`, `farmersdelight:smoked_ham`
- **`irons_spellbooks` (1):** `irons_spellbooks:cooked_ice_spider_egg`
- **`mynethersdelight` (1):** `mynethersdelight:cooked_loin`
- **`naturalist` (13):** `naturalist:cooked_anglerfish`, `naturalist:cooked_bass`, `naturalist:cooked_blobfish`, `naturalist:cooked_bushmeat`, `naturalist:cooked_catfish`, `naturalist:cooked_clam_meat`, `naturalist:cooked_crab_meat`, `naturalist:cooked_duck`, `naturalist:cooked_egg`, `naturalist:cooked_lizard_tail`, `naturalist:cooked_mammoth_meat`, `naturalist:cooked_piranha`, `naturalist:cooked_venison`

---

## 6. Zero Broken IDs & Keybind Integrity Check

### 6.1 Dropped 1.20.1 Mod References (0)
- **PASS:** Zero references to dropped 1.20.1 mods across `pack/kubejs/**`, `pack/config/ftbquests/**`, and `companion-mod/src/main/resources/**`.

### 6.2A CRITICAL — Hard (Non-Optional) Broken Registry IDs (0)
- **PASS:** Zero hard broken item, block, entity, biome, or structure IDs!

### 6.2B WARN — Stale Optional (`required: false`) Dead Biome IDs (1)
- *(These entries use `"required": false`, so they do NOT break tag loading, but they reference removed Tectonic 2.x `tectonic:*` biomes — Tectonic `3.0.28` ships 0 custom biomes — or renamed Terralith IDs like `terralith:skylands` → `skylands_{spring,summer,autumn,winter}`, `terralith:mountain_steppe` → `steppe`, `terralith:cave/crystal_caves` / `ice_caves`.)*
- **`pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_1.json` (1):** `terralith:cave/desert_caves`

### 6.3 Keybind Integrity Check (`pack/config/defaultoptions/keybindings.txt`)
- Total entries: `203` · Bound (non-unknown): `65` · Actionable gameplay conflicts: **`0`**.
- **PASS:** Zero actionable gameplay keybinding conflicts!

### 6.4 Mod Manifest Integrity (`pack/mods/*.pw.toml`)
- **PASS:** Zero duplicate `.pw.toml` destination filenames.

---

## 7. Remaining Actionable Items Grouped by Agent

### Agent 1 — `synota_core` (`nf21/synota-core`)
- **PASS — 100% resolved:** All `253` structures tiered & bannered (`0` missing), all weapons/armors tagged (`#synota:tier_0..5`), and `0` unclassified perk weapons.

### Agent 2 — Quests, Bosses & Gating (`nf21/quests-and-gating`)
- **AStages Gear Gating:** `4` weapons (§1.1) and `10` armors (§1.2) not explicitly matched in `02*.js`.

### Agent 3 — Skill Tree, Economy & Loot (`nf21/skills-and-economy`)
- **PASS — 100% core items resolved:** `0` hard broken tag IDs, `100%` `#synota:hearty_meals` (`227` meals), `0` unmapped biomes, `0` unmapped standalone chest namespaces, and `0` un-sanitized early T3–4 chest leaks (`1` optional `required:false` dead biome ID remaining in §6.2B).

### Agent 4 — Mod Integration & Cross-Mod Polish (`nf21/mod-integration`)
- **PASS — 100% resolved:** Reliquary Alkahestry Tome duplication disabled (`05_compat_reliquary.js`), `carryon-common.toml` hardened (`0` unblacklisted namespaces / `#forge:` / stale entries / missing bosses), `100%` Epic Fight melee capabilities covered, `0` vanilla-only structure/mob biome traps, `0` `#forge:` biome remnants, and `0` keybind conflicts.

### Agent 5 — Visual Overhaul & Performance (`nf21/visuals-and-perf`)
- **PASS — 100% resolved:** All active biomes across Overworld, Nether, Aether/Deep Aether, and Eternal Starlight have curated ATMOSPHERICS `biome_fog.json` entries (`0` missing) and `0` duplicate `.pw.toml` manifests.

### Agent 6 — `synota_oracle` / Verity (`nf21/synota-oracle`)
- Run `python3 -m unittest oracle-service/tests/test_oracle_service.py -v` and trigger `POST /v1/reindex` on `LXC 133:8787` after deploying the refreshed `docs/MODPACK_GUIDE_AND_VERITY_KB.md`.
