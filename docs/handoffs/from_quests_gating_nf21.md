# Agent 2 Handoff — Quests, Bosses & Stage Gating (NeoForge 1.21.1)

- **Branch:** `nf21/quests-and-gating`
- **Target Platform:** Minecraft `1.21.1` · NeoForge `21.1.268` · Java 21
- **Status:** Complete & Verified (`python3 scripts/validate_pack.py` PASSED, `node --check` 11/11 clean, 230-JAR audit 0 errors & 0 warnings across 11 JS scripts + 19 FTB Quests `.snbt` files / 469 quests / 1,905 unique hex IDs).

---

## 1. KubeJS 2101.7, AStages 2.5.3-1.21.1 & LootJS 3.7 Migration Summary

All 11 owned scripts strictly adhere to ES5 `var`-only Rhino discipline (zero `const`/`let`, zero `net.minecraftforge.*`, zero legacy 1.20.1 NBT `{skill:...}`):

- **`pack/kubejs/startup_scripts/00_synota_items.js`**:
  - Preserved all 23 canonical `synota:` item IDs (0 new items added, 0 removed).
  - Updated tooltips to reference 1.21.1 flagship mods (`Productive Metalworks`, `Silent Gear`, `Oritech`, `Just Dire Things`, `Modern Industrialization`, `Nature's Aura`, `EvilCraft`, `Refined Storage 2`, `Mekanism 10.7`) and put `.maxStackSize(...)` ahead of `BuilderBase`/`ItemBehaviorFunctions` chains cleanly.
- **`pack/kubejs/server_scripts/00_stage_constants.js` & `01_welcome_and_stages.js`**:
  - Preserved all 24 canonical stage IDs (`docs/stages_and_tiers.md`), FTB Teams party-wide sync, offline login catch-up, idempotent personal Curios charm slots (`curios_slot_t1`/`t2`/`t4`), Roguelike Combat Mastery (`synota:perk_reroll_token`, `skill_tome_minor`, `skill_tome_major`), and HUD bridge commands (`/synota sync`, `/synota banner`, `/synota toast`).
  - Updated `NBT.compoundTag()` for team persistentData, `item.shrink(1)` for right-click consumption, and updated `SYNOTA_STARTER_SWEEP_IDS` to 1.21.1 verified starter books (`patchouli:guide_book`, `guideme:guide`, `ars_nouveau:worn_notebook`, `enigmaticlegacyplus:{the_acknowledgment,enigmatic_amulet,cursed_ring}`, `aether:book_of_lore`, `hexerei:book_of_shadows`, `evilcraft:origins_of_darkness`, `modern_industrialization:guidebook`, `silentgear:guide_book`, `solonion:food_book`).
- **`pack/kubejs/server_scripts/02_astages_gating.js`, `02b_gating_tier2.js`, `02c_gating_tier3.js`, `02d_gating_tier4_5.js`, `02e_gear_tier_gating.js`**:
  - Replaced removed `net.minecraftforge.registries.ForgeRegistries` with KubeJS 2101.7 native `Item.getTypeList()` (`List<String>`).
  - Removed all dropped 1.20.1 mods (`tconstruct`, `thermal`, `botania`, `bloodmagic`, `terramity`, `skarrier_mobs`, `aether_redux`, `deeperdarker`, `mario64_dimension`, `domesticationinnovation`, `aetherdelight`, `solapplepie`, `refinedstorageaddons`, old `enigmaticlegacy`).
  - Added complete disguised-ore, dimension, station, and soft-loot armor/weapon tier gating for all active 1.21.1 mods:
    - **Dimensions:** `aether:the_aether` (T2), `minecraft:the_nether` (T3), `eternal_starlight:starlight` (T3), `minecraft:the_end` (T4).
    - **Tier 1:** `minecraft:iron_ore`, `mekanism:{tin,lead}_ore`, `modern_industrialization:{tin,lead}_ore`, `caverns_and_chasms:{tin,silver,spinel}_ore`, `occultism:silver_ore(_deepslate)`, `productivemetalworks:*_foundry_controller`/casting stations, `silentgear` stations, `justdirethings:gooblock_tier1` & Ferricore gear, `caverns_and_chasms:silver_*`, `born_in_chaos_v1` T1 gear, `hexerei` Witch/Druid/Orc sets.
    - **Tier 2:** `minecraft:{diamond,emerald}_ore`, `oritech:nickel_ore`, `modern_industrialization:{nickel,bauxite,antimony}_ore`, `silentgear:bort_ore`, `aether:{ambrosium,zanite,gravitite}_ore`, `deep_aether:skyjade_ore`, `aethersdelight:arkenium_ore`, `born_in_chaos_v1:infected_diamond_ore`, `minecraft:mace`, Oritech early/mid multiblocks, Just Dire Things T2 Blazegold, Modern Industrialization Steam Age, Nature's Aura Infused Iron & Sky, Aether/Deep Aether/Aether's Delight/Aether: Treasure Reforging, Caverns & Chasms Sanguine, Born in Chaos Dark Metal, Bosses' Rise T2 gauntlets/blades.
    - **Tier 3:** `minecraft:ancient_debris`, `silentgear:crimson_iron_ore`, `caverns_and_chasms:soul_silver_ore`, `occultism:iesnium_ore`, `malum` ores, `forbidden_arcanus` ores (`arcane_crystal_ore`, `stella_arcanum`), `evilcraft:dark_ore(_deepslate)`, `oritech:deepslate_platinum_ore`, `modern_industrialization:{tungsten,monazite}_ore`, `irons_spellbooks:mithril_ore`, Refined Storage 2 core + `refinedstorage_quartz_arsenal:wireless_crafting_grid`, Ender IO 8 unified `enderio:conduit` + machines, Industrial Foregoing T3, Oritech Atomic Forge/Laser/Electric Mace, Just Dire Things T3 Celestigem, Modern Industrialization LV/MV (`basic_machine_hull`, `electric_blast_furnace`, Diesel Jetpack), EvilCraft T3, Occultism, Malum (`refined_soulstone`), Forbidden & Arcanus (`obsidiansteel_ingot`), Enigmatic Legacy+ T3 curios, Eternal Starlight T3 armor/weapons, Bosses' Rise Kraken/Ashlord gear, Born in Chaos Nightmare Mantle.
    - **Tier 4:** `mekanism:{osmium,uranium,fluorite}_ore`, `oritech:{deepslate_uranium,endstone_platinum}_ore`, `silentgear:azure_silver_ore`, `modern_industrialization:{uranium,platinum,titanium,iridium}_ore`, `enigmaticlegacyplus:etherium_ore`, Mekanism 10.7 + Generators + Tools, RS2 Autocrafting (`refinedstorage:autocrafter`, `autocrafter_manager`, `extrastorage:*_crafter`, `cabletiers:*_autocrafter`), Oritech Reactors/Exo/Jetpacks/Promethium, Just Dire Things Eclipse Alloy/Time Wand/Portal Guns, Modern Industrialization HV/EV (`highly_advanced_machine_hull`, `electric_quarry`), EvilCraft Bowl of Promises Tier 3 & Mace of Destruction, Nature's Aura Depth gear, Eternal Starlight Aethersent & Unrealium, Bosses' Rise Helvar Knight gear, Cataclysm T4 Guardians, and `orbital_railgun:orbital_railgun`.
    - **Tier 5:** `modern_industrialization:quantum_{machine_hull,machine_casing,sword,upgrade,helmet,chestplate,leggings,boots}`.
- **`pack/kubejs/server_scripts/04_loot_and_bosses.js`, `04b_bosses_tier2_3.js`, `04c_bosses_tier4_5.js`**:
  - Migrated to **LootJS 3.7**: `LootJS.modifiers` (`event.addTableModifier(LootType.CHEST).removeLoot('epicfight:skillbook')`) and `LootJS.lootTables` (`event.getEntityTable(entity)` with one `table.createPool(...)` per guaranteed drop so Trophy + Coins + Skillbook always drop together 100% of the time).
  - Migrated every skillbook drop to 1.21.1 Data Component format `Item.of('epicfight:skillbook[epicfight:skill="..."]')`.
  - **Coordinated with Agent 4's `05_compat_wave9_mods.js` (ZERO duplicate skillbooks):** `block_factorys_bosses:{yeti,sandworm,kraken,infernal_dragon,underworld_knight}`, `eternal_starlight:{the_gatekeeper,starlight_golem,lunar_monstrosity}`, and `cataclysm:scylla` receive coins (and `void_guardian_trophy` on Scylla) in `04b`/`04c` without re-adding their WoM skillbooks.
  - Preserved `synota:convergence_catalyst` right-click → `/synota convergence` ritual hook cleanly.

---

## 2. FTB Quests 2101.1.39 `.snbt` Migration Summary (19 Files · 469 Quests)

- Converted ALL legacy `Count: 1b, tag: {...}` blocks across the questbook to NeoForge 1.21.1 Data Components:
  - **FTB Filter System (`tier_0_homestead.snbt`):** `{ id: "ftbfiltersystem:smart_filter", count: 1, components: { "ftbfiltersystem:filter": "ftbfiltersystem:item_tag(synota:hearty_meals)" } }`
  - **Epic Fight Skillbooks (`market_combat_manuals.snbt`, 32 manuals):** `{ id: "epicfight:skillbook", count: 1, components: { "epicfight:skill": "<skill_id>" } }`
  - **Bountiful 8 Decrees (`frontier_guild_market.snbt`, 4 decrees):** `{ id: "bountiful:decree", count: 1, components: { "bountiful:decree_data": { ids: ["frontier_<tier>"], rank: 0 } } }`
- Replaced dropped `side_terramity_and_skarrier.snbt` with **`side_starlight_and_bosses.snbt`** (`order_index: 3`, covering Trial Chambers, Born in Chaos, Bosses' Rise T2–T4, and Eternal Starlight T3–T4).
- Removed `Secret Realm: The Mushroom Kingdom` (`mario64_dimension`) from `tier_5_magitech_convergence.snbt` and aligned Tier 5 `Convergence Catalyst` & `Apex Path A` with Modern Industrialization Quantum + Realm Apex Titans (`underworld_knight`, `lunar_monstrosity`, `fire_boss`).
- Rebuilt `side_armors_compendium.snbt` (59 standalone cards) and `side_weapons_compendium.snbt` (64 standalone cards) with `default_hide_dependency_lines: true`, 0 dependencies, 6 `1.45d` diamond Tier headers at `x: -2.0d`, and 100% 230-JAR-verified 1.21.1 items.
- Preserved all Wave 8–10 quest additions (`perk_reroll_token` rewards, Caverns & Chasms Spinel, Bosses' Rise bounties, Eternal Starlight chain, Guild Handbook).

---

## 3. Handoff Checklists for Other Agents

### For Agent 1 (`synota_core` Companion Mod)
`companion-mod/src/main/resources/data/synota/tags/block/tier_{1..4}_ores.json` and `tags/item/tier_{1..5}_locked.json` still reference legacy 1.20.1 `thermal:*`, `tconstruct:*`, `botania:*`, `bloodmagic:*`, `terramity:*`, and `skarrier_mobs:*` IDs. Please sync your HUD badge tags to match Agent 2's live 1.21.1 AStages rules:
- **`#synota:tier_1_ores`**: `minecraft:{,deepslate_}iron_ore`, `mekanism:{,deepslate_}{tin,lead}_ore`, `modern_industrialization:{,deepslate_}{tin,lead}_ore`, `caverns_and_chasms:{,deepslate_}{tin,silver,spinel}_ore`, `occultism:silver_ore`, `occultism:silver_ore_deepslate`.
- **`#synota:tier_2_ores`**: `minecraft:{,deepslate_}{diamond,emerald}_ore`, `oritech:{,deepslate_}nickel_ore`, `modern_industrialization:{,deepslate_}{nickel,bauxite,antimony}_ore`, `silentgear:{,deepslate_}bort_ore`, `aether:{ambrosium,zanite,gravitite}_ore`, `deep_aether:skyjade_ore`, `aethersdelight:arkenium_ore`, `born_in_chaos_v1:infected_{,deepslate_}diamond_ore`.
- **`#synota:tier_3_ores`**: `minecraft:ancient_debris`, `silentgear:{,blackstone_}crimson_iron_ore`, `caverns_and_chasms:soul_silver_ore`, `occultism:iesnium_ore`, `malum:{soulstone_ore,deepslate_soulstone_ore,brilliant_stone,brilliant_deepslate,cthonic_gold_ore,blazing_quartz_ore,natural_quartz_ore,deepslate_quartz_ore}`, `forbidden_arcanus:{arcane_crystal_ore,deepslate_arcane_crystal_ore,stella_arcanum}`, `evilcraft:{dark_ore,dark_ore_deepslate}`, `oritech:deepslate_platinum_ore`, `modern_industrialization:{,deepslate_}{tungsten,monazite}_ore`, `irons_spellbooks:{,deepslate_}mithril_ore`.
- **`#synota:tier_4_ores`**: `mekanism:{,deepslate_}{osmium,uranium,fluorite}_ore`, `oritech:{deepslate_uranium_ore,endstone_platinum_ore}`, `silentgear:azure_silver_ore`, `modern_industrialization:{,deepslate_}uranium_ore`, `modern_industrialization:{platinum,titanium,iridium}_ore`, `enigmaticlegacyplus:etherium_ore`.
- **`#synota:tier_{1..5}_locked`**: Remove dropped mod entries and add key held-item badges for `productivemetalworks`, `silentgear`, `justdirethings`, `oritech`, `modern_industrialization`, `naturesaura`, `evilcraft`, `enigmaticlegacyplus`, `aethersdelight`, `aether_treasure_reforging`, `eternal_starlight`, `block_factorys_bosses`, `born_in_chaos_v1`, `caverns_and_chasms`, `orbital_railgun:orbital_railgun`, and `minecraft:mace` (Tier 2).
- **`#synota:soulbound`**: All 23 `synota:` items remain unchanged (no ID renames).

### For Agent 3 (`skills-and-economy`)
All coin prices and Tier brackets in the Frontier Guild Market were preserved 1:1. Please align Shipping Bin sell values and Bountiful pools with these 24 Market updates:
- **`frontier_guild_market.snbt`**:
  - Tier II Expedition Feast (`20 Silver` for x4): `aetherdelight:quail_stew` → **`aethersdelight:flying_beef_stew`**.
  - Bountiful Decree component format verified against Bountiful 8.0.0-beta.2 bytecode: `bountiful:decree_data` → `{ ids: ["frontier_sky_and_steel" | "frontier_scorched_depths" | "frontier_void_mastery" | "frontier_convergence"], rank: 0 }`.
- **`market_materials_and_trackers.snbt`** (23 dropped cross-branch material trades replaced at exact tier prices):

| Tier | Price | Old 1.20.1 Item | New Verified 1.21.1 Item |
|---|---|---|---|
| T1 | 6 Silver | `thermal:bronze_ingot` (x8) | `mekanism:ingot_bronze` (x8) |
| T1 | 5 Silver | `tconstruct:seared_bricks` (x32) | `productivemetalworks:black_fire_bricks` (x32) |
| T2 | 35 Silver | `thermal:invar_ingot` (x8) | `oritech:biosteel_ingot` (x8) |
| T2 | 40 Silver | `thermal:electrum_ingot` (x8) | `oritech:electrum_ingot` (x8) |
| T2 | 45 Silver | `thermal:signalum_ingot` (x4) | `justdirethings:ferricore_ingot` (x4) |
| T2 | 50 Silver | `thermal:lumium_ingot` (x4) | `justdirethings:blazegold_ingot` (x4) |
| T2 | 1 Gold | `thermal:machine_frame` (x1) | `modern_industrialization:bronze_machine_casing` (x1) |
| T2 | 35 Silver | `botania:manasteel_ingot` (x8) | `naturesaura:infused_iron` (x8) |
| T2 | 45 Silver | `botania:mana_pearl` (x4) | `naturesaura:calling_spirit` (x4) |
| T2 | 60 Silver | `botania:mana_diamond` (x4) | `naturesaura:token_joy` (x2) |
| T2 | 2 Gold | `botania:terrasteel_ingot` (x2) | `naturesaura:sky_ingot` (x4) |
| T3 | 2 Gold | `thermal:enderium_ingot` (x4) | `oritech:processing_unit` (x2) |
| T3 | 1 Gold | `tconstruct:cobalt_ingot` (x8) | `silentgear:crimson_iron_ingot` (x8) |
| T3 | 2 Gold | `terramity:hellspec_alloy` (x2) | `justdirethings:celestigem` (x4) |
| T3 | 2 Gold | `skarrier_mobs:deep_alloy_ingot` (x4) | `eternal_starlight:golem_steel_ingot` (x4) |
| T3 | 2 Gold | `botania:elementium_ingot` (x4) | `evilcraft:dark_power_gem` (x4) |
| T4 | 12 Gold | `botania:life_essence` (x4) | `naturesaura:depth_ingot` (x4) |
| T4 | 16 Gold | `botania:gaia_ingot` (x1) | `evilcraft:bowl_of_promises_tier3` (x1) |
| T4 | 16 Gold | `terramity:void_alloy` (x2) | `oritech:prometheum_ingot` (x2) |
| T4 | 16 Gold | `terramity:exodium_superalloy` (x1) | `justdirethings:eclipsealloy_ingot` (x2) |
| T4 | 30 Gold | `skarrier_mobs:ascendant_ingot` (x2) | `modern_industrialization:digital_circuit` (x2) |
| T5 | 1 Platinum | `terramity:black_matter` (x2) | `modern_industrialization:quantum_circuit` (x1) |
| T5 | 1 Platinum | `terramity:antiprism` (x1) | `eternal_starlight:aethersent_ingot` (x4) |

### For Agent 5 (`art-audio-ux`)
- Zero new `synota:` item IDs were created — all 23 existing item textures/models under `assets/synota/` remain 1:1 unchanged (`guild_charter`, `guild_initiation_seal`, `perk_reroll_token`, `skill_tome_minor`, `skill_tome_major`, `guild_catchup_t1..t4`, `tech_proof_t1..t4`, `magic_proof_t1..t4`, `frontier_boss_trophy`, `sun_spirit_trophy`, `nether_lord_trophy`, `void_guardian_trophy`, `apex_guild_trophy`, `convergence_catalyst`).
- If any lang key tooltips mention `Tinkers` or `Botania`, align them with `Productive Metalworks` & `Nature's Aura`.
