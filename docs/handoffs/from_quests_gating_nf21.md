# Agent 2 Handoff — Quests, Bosses & Stage Gating (NeoForge 1.21.1)

- **Branch:** `nf21/quests-and-gating`
- **Target Platform:** Minecraft `1.21.1` · NeoForge `21.1.268` · Java 21
- **Status:** Complete & Verified (Wave 5 updated: `python3 scripts/validate_pack.py` PASSED, `node --check` 11/11 clean, full JAR audit **0 errors** across 11 JS scripts + 19 FTB Quests `.snbt` files / **550 quests** / **2,210 unique positive hex IDs**).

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

---

## 4. Wave 4B Addendum — World Audit Quest Guidance & Wave 4 Mod Integration

- **Baseline:** `neoforge-1.21.1` @ `9e1fde3`, verified directly against all **288 NeoForge 1.21.1 JARs** (including all 56 Wave 4A additions on `nf21/mod-integration` @ `87efc8f`).
- **Verification:** `python3 scripts/validate_pack.py` PASSED · `node --check` 11/11 clean · 288-JAR audit **0 errors** across 11 JS scripts + 19 `.snbt` files (**508 quests**, **2,041 globally unique positive 16-char uppercase hex IDs**, **0 overlaps**, **0 legacy NBT**, **0 unescaped `& `**, **141/141** Scorched Guns firearms covered).

### 4.1 Part A — World Audit Quest & Exploration Guidance
- **Continental Tectonic Travel (`2,500–5,000+` blocks):** Updated `side_boss_bestiary.snbt`, `side_starlight_and_bosses.snbt`, `tier_1_frontier.snbt`, `tier_2_sky_and_steel.snbt`, `tier_3_scorched_depths.snbt`, and `tier_4_void_mastery.snbt` so all 11 continental boss hunts (`Ancient Remnant / Cursed Pyramid`, `Maledictus / Frosted Prison`, `Scylla / Acropolis`, `Leviathan / Sunken City`, `Yeti`, `Sandworm`, `Infernal Dragon`, `Night Lich`, `Frostmaw`, `Umvuthi`, `Sculptor`) explicitly advise combining **Nature's Compass**, **Explorer's Compass**, and **Cataclysm Eyes**.
- **Expanded Biome Hints Applied:**
  - **Cataclysm Acropolis (Scylla):** Warm Oceans, Lukewarm Oceans, and **Lush Stacks**.
  - **Hexerei Dark Coven & Witch Huts:** Swamps, **Willow Swamps**, and **Weeping Witch Forests**.
  - **Cataclysm Soul Blacksmith / Burning Arena & Bosses' Rise Underworld Arena:** Vanilla & **Incendium** Nether biomes (`Quartz Flats`, `Weeping Valley`, `Withered Forest`).
  - **Ruined Citadel & Obsidilith:** **Nullscape** outer End biomes.
- **Sparser Wild Waystones (`chunksBetweenWildWaystones = 32` / 512 blocks):** Updated `side_homestead_and_utilities.snbt` and `tier_1_frontier.snbt` Waystones quests to emphasize village Waystones, crafting, and Frontier Market permits.
- **Disabled / Pruned References Removed:** Removed the `"Lush Mineshafts"` mention from `tier_1_frontier.snbt` (`Caverns & Chasms: Deep Silver & Spinel`); verified **0 references** to `caverns_and_chasms:mineshaft_lush`, `nyfsspiders`, or any dropped 1.20.1 mod across all JS scripts and `.snbt` chapters. Also fixed a Tier 4 Guardian manual label mismatch in `tier_4_void_mastery.snbt` (`Leviathan` → *True Berserk*, `Scylla` → *Charybdis*, matching `04c_bosses_tier4_5.js`).

### 4.2 Part B — Wave 4 AStages Gating, Starter Book Sweeps & Boss Audit
- **First-Join Starter Book Sweep (`01_welcome_and_stages.js`):** Added `'powah:book'` and `'irons_jewelry:jewelcrafting_guide'` to `SYNOTA_STARTER_SWEEP_IDS` (`patchouli:guide_book` already sweeps `apothic_attributes:apoth_chronicle` and `productivemetalworks:guide` / `sgearmetalworks` Patchouli books on first join only).
- **Tier 1 (`02_astages_gating.js`):**
  - Disguised Ores: `scguns:{,deepslate_}anthralite_ore`, `scguns:{,deepslate_}sulfur_ore`.
  - Soft-Loot Stations & Gear: `sgearmetalworks:*_cast`, `simplyswords:{iron,gold}_*` (all 15 archetypes + `sword_on_a_stick`), `scguns:{gun_bench,macerator,mechanical_press}` + 32 Tier 1 Antique/Copper/Scrap firearms + Scrap/Anthralite/Mask/Redcoat armor, `irons_jewelry:{jewelcrafting_station,ring,necklace}`, `functionalstorage` base drawers/controllers/tools/copper & utility upgrades, `torchmaster:{megatorch,dreadlamp,feral_flare_lantern}`, `apothic_enchanting:{apothic_enchanting_table,basic_bookshelf,stoneshelf,geode_shelf,melonshelf,filtering_shelf,sightshelf}`.
- **Tier 2 (`02b_gating_tier2.js`):**
  - `simplyswords:{diamond,runic}_*` + `simplyswords:runic_forge`, `scguns:{powered_macerator,powered_mechanical_press,basic_turret}` + 55 Iron/Wrecker/Treated Brass/Ocean firearms + Treated Brass/Cog Knight/Adrien armor, `powah:{energizing_orb,wrench}` + all `powah:*_{starter,basic,hardened}`, `reliquary` mid charms & utility gear (21 items), `ars_additions` (Warp Index/Nexus, Ender Source Jar, rituals, charms), `apothic_enchanting` Seashelf/Beeshelf/Treasure/Tomes, `functionalstorage:{gold_upgrade,diamond_upgrade,ender_drawer}`, and `notenoughtrials:{,ominous_}secret_key_{single,multiple}`.
- **Tier 3 (`02c_gating_tier3.js`):**
  - Disguised Ores: `scguns:nether_sulfur_ore`, `scguns:vehement_coal_ore`.
  - `simplyswords:netherite_*` + `netherfused_gem`/`runefused_gem` + 36 rare uniques, `scguns` Diamond Steel Armor + 42 Diamond Steel/Piglin/Deep Dark/heavy artillery firearms + `auto/shotgun/sniper_turret`, `cataclysm_spellbooks` Nether/Mid gear (`ignis_spell_book`, `monstrous_flamberge`, `the_combuster`, `bloom_stone/coral/amber_staff`, `hellfire_forge`, Ignis/Bloom Stone/Monstrous armor), `ars_ocultas:altar`, `fluxnetworks` core/plug/point/controller/storages, `compactmachines:{personal_shrinking_device,new_machine,wall,enlarging_module,shrinking_module}`, `powah:*_{blazing,niotic}` + Blazing/Niotic crystals, `apothic_enchanting` Hellshelf/Deepshelf/Sculkshelf/Library, `reliquary` high-tier charms & Alkahestry (18 items), `functionalstorage:netherite_upgrade`.
- **Tier 4 (`02d_gating_tier4_5.js`):**
  - `simplyswords` 22 Apex Awakened Uniques (`awakened_lichblade`, `mjolnir`, `caelestis`, `stars_edge`, `sunfire`, `harbinger`, `the_devourer`, `watcher_claymore`, etc.), `scguns` ExoSuit Armor/Cores/Blueprint + 16 End & Scorched Blueprint superweapons, `cataclysm_spellbooks` Guardian endgame spellbooks/staves/armors (`abyss_spell_book`, `codex_of_malice_spell_book`, `desert_spell_book`, `disc_driver`, `murasama_blade`, `void_staff`, Abyssal Warlock/Cursium Mage/Pharaoh/Engineer/Excelsius sets), `powah:*_{spirited,nitro}` + Spirited/Nitro crystals + `binding_card_dim`, `apothic_enchanting:{endshelf,infused_endshelf,pearl_endshelf,draconic_endshelf,ender_library}`.
- **Not Enough Trials v6.4 Boss Audit (`04*.js`):** Verified directly against `NotEnoughTrials-1.21-v6.4-Neoforge.jar` that the mod contains **0 `.class` files and 0 custom entity types** — it is a pure datapack mod whose Boss Chambers spawn enhanced vanilla Trial Spawner encounters (awarding a Trident on standard or Heavy Core on Ominous) alongside secret vaults and `notenoughtrials:vertical_trial_chambers`. Accordingly, no redundant boss entries were added to `04b_bosses_tier2_3.js` (preserving zero coin overlap with Agent 3's `06_loot_balance.js` Trial Chamber/Vault/Breeze/Bogged hooks).

### 4.3 Part B — Wave 4 FTB Quests, Compendiums & Guild Handbook (+39 Total Quests)
- **Tier 1 (`tier_1_frontier.snbt`, +5):** *Reliquified Artifacts: Leveling Curios*, *Silent Gear Metalworks: Foundry Casts*, *Functional Storage & Torchmaster*, *Iron's Gems 'n Jewelry: Socketed Rings*, *Apothic Enchanting: Shelves & Stats*.
- **Tier 2 (`tier_2_sky_and_steel.snbt`, +3 & `side_starlight_and_bosses.snbt`, +1):** *Powah: Early Power & Energizing Orb*, *Combat Showcase: Simply Swords & Scorched Guns*, *Ars Additions: Warp Index & Charms*, and *Not Enough Trials: Vertical & Boss Chambers* (in `side_starlight_and_bosses.snbt`).
- **Tier 3 (`tier_3_scorched_depths.snbt`, +6):** *Flux Networks: Wireless Energy Grid*, *Compact Machines: Pocket Factory Rooms*, *Scorched Guns: Diamond Steel & Turrets*, *Ars Ocultas: Source-Powered Spirit Rituals*, *Cataclysm: Spellbooks — Nether Grimoires*, *Reliquary: Charms & Alkahestry*.
- **Tier 4 (`tier_4_void_mastery.snbt`, +4):** *Powah: Nitro Power & Dimensional Cells*, *Scorched Guns: ExoSuits & Endgame Artillery*, *Apothic Enchanting: Library of Alexandria*, *Cataclysm: Spellbooks — Guardian Mastery*.
- **Compendiums (+18 standalone cards, `default_hide_dependency_lines: true`, 0 dependencies):**
  - `side_armors_compendium.snbt`: **67** standalone cards (+8 Wave 4 highlights for `Scorched Guns`, `Iron's Gems 'n Jewelry`, and `Cataclysm: Spellbooks`).
  - `side_weapons_compendium.snbt`: **74** standalone cards (+10 Wave 4 highlights for `Simply Swords`, `Scorched Guns`, and `Cataclysm: Spellbooks`).
- **Guild Handbook (`guild_handbook.snbt`, +2):** *Co-op Comms: Ping Wheel & Voice Chat* and *Travel, Trading & Corpse Curios* (Horseman, Trading Post, and Corpse Curios protection — zero hardcoded keybinds).

### 4.4 Tag Sync Checklist for Agent 1 (`synota_core` Wave 4B)
- **`#synota:tier_1_ores`:** Add `scguns:anthralite_ore`, `scguns:deepslate_anthralite_ore`, `scguns:sulfur_ore`, `scguns:deepslate_sulfur_ore`.
- **`#synota:tier_3_ores`:** Add `scguns:nether_sulfur_ore`, `scguns:vehement_coal_ore`.
- **`#synota:tier_{1..4}_locked`:** Add representative held-item badges for `sgearmetalworks`, `simplyswords`, `scguns`, `irons_jewelry`, `functionalstorage`, `torchmaster`, `apothic_enchanting`, `powah`, `reliquary`, `ars_additions`, `ars_ocultas`, `notenoughtrials`, `cataclysm_spellbooks`, `fluxnetworks`, and `compactmachines` matching §4.2 above.

---

## 5. Wave 5 Addendum — Post-Wave-4 Market Sync, Brewin' and Chewin' & Handbook Polish

- **Baseline:** `neoforge-1.21.1` (MC `1.21.1` · NeoForge `21.1.268` · 317 CurseForge mods + 2 local mods).
- **Verification:** `python3 scripts/validate_pack.py` PASSED · `node --check` 11/11 clean · full audit **0 errors** across 11 JS scripts + 19 `.snbt` files (**550 quests**, **2,210 globally unique positive 16-char uppercase hex IDs**, **0 overlaps**, **0 unescaped `& `**, **0 legacy NBT**).

### 5.1 Post-Wave-4 Frontier Guild Market Sync (`from_skills_economy_nf21.md` §§5.3–5.4)
- **`frontier_guild_market.snbt`:**
  - Reduced `Permit: Waystone` (`20 Silver` → **`12 Silver`**) and added `Buy: Warp Stone` (**`25 Silver`**, Tier 1, `waystones:warp_stone`) at `(12.8, 0.0)`.
- **`market_materials_and_trackers.snbt` (+37 new cards, 10 tracker price reductions):**
  - Added `Tracker: Nature's Compass` (**`12 Silver`**, T1) and `Tracker: Explorer's Compass` (**`25 Silver`**, T2) at `(12.8, 0.0)` and `(14.4, 0.0)`.
  - Reduced Boss Tracker & Cataclysm Eye prices: `Void Lily` (`15 S` → **`12 S`**), `Night Lich Soul Star` (`50 S` → **`35 S`**), `Netherite Monstrosity` & `Ignis` (`6 G` → **`4 G`**), Tier 4 Cataclysm Eyes (`15 G` → **`8 G`**), and `Scylla Storm Eye` (`18 G` → **`10 G`**).
  - Added all **35 individual Wave 4 material trades** (expanding Agent 3's 32 §5.4 rows across 4 tier-grouped rows at `y: 12.6d..18.0d` covering `Iron's Gems 'n Jewelry`, `Scorched Guns`, `Powah`, `Apothic Enchanting`, and `Reliquary`, using `2 Gold` for `8x scguns:scorched_ingot` and aligning stage locks with `02*` so players never buy a locked item early).

### 5.2 Wave 5 Quests & Guild Handbook Updates (+4 Quests)
- **`side_culinary_and_ranching.snbt` (`(0.0, 2.4)`):** Added *Brewin' and Chewin': Kegs, Cheese & Brews* (`brewinandchewin:keg`, `tankard`, `flaxen_cheese_wheel`), introducing Keg temperature blocks, Hands-On Delight keg interaction, cheese aging, and tavern brews.
- **`tier_1_frontier.snbt` (`(13.2, 5.0)`):** Added optional Tier 1 Homestead spotlight *Homestead Craft: Tavern Kegs & Troughs* (`brewinandchewin:keg`, `animal_feeding_trough:feeding_trough`).
- **`guild_handbook.snbt` (`(4.4, 4.4)` & `(6.6, 4.4)`):** Completed the symmetric 4×3 Handbook grid with *Talk to Verity & Voice Stealth* (Verity Push-to-Talk via Options -> Controls -> Key Binds with auto proximity-mute, plus Voice Chat Interaction Sculk/Warden alerts) and *Homestead Comfort: Anvils & Campfires* (Easy Anvils no Too Expensive cap + persistent items, and Comfortable Campfires gentle Regeneration).

### 5.3 Wave 5 QoL AStages & Starter-Book Sanity Audit (`01*`, `02*.js`)
- Confirmed **0 references** to any of the 8 Wave 5 QoL mods (`brewinandchewin`, `easyanvils`, `voice_to_sculk`, `bettersafebed`, `universalbonemeal`, `animal_feeding_trough`, `noanimaltemptdelay`, `comfortable_campfires`) in `02*.js` — zero false locks.
- Confirmed against Agent 4 §8.5 that none of the 8 Wave 5 mods inject starter guidebooks on first join (`01_welcome_and_stages.js` unchanged and clean).

---

## 6. Wave 6 Addendum — Complete Weapon/Armor AStages Gating, Boss Audit & Compendium Sync

- **Baseline:** `neoforge-1.21.1` (post-Step 6A, MC `1.21.1` · NeoForge `21.1.268` · 317 CurseForge mods + 2 local mods).
- **Verification:** `python3 scripts/validate_pack.py` PASSED · `node --check` 10/10 clean · ES5 `var`-only 0 violations · 19 `.snbt` files (**559 quests**, **2,228 globally unique positive 16-char uppercase hex IDs**, **0 broken dependencies**, **0 Tier-N quest tasks gated above Tier N**, **0 unescaped `& `**, **0 legacy NBT**).

### 6.1 Closed Every Real Weapon, Armor & Machine AStages Gap (`02_astages_gating.js`–`02e_gear_tier_gating.js`)
- **Zero real ungated items remaining from `wave6_qa_audit.md` §§1.1–1.2:**
  - **Tier 1 (`02_astages_gating.js`, `02e_gear_tier_gating.js`):** Added `bronze_` & `copper_` to `simplyswords` dynamic collector; added `silentgear` 14 modular weapons (`sword`, `katana`, `machete`, `dagger`, `knife`, `spear`, `trident`, `mace`, `axe`, `hammer`, `prospector_hammer`, `bow`, `crossbow`, `slingshot`) + 4 modular armor pieces (`helmet`, `chestplate`, `leggings`, `boots`) while keeping `crude_knife`/`crude_hammer` in Tier 0; added `mowziesmobs` 10 real masks/geomancer pieces (`geomancer_beads/belt/sandals`, `sol_visage`, `umvuthana_mask_{bliss,faith,fear,fury,misery,rage}`), `caverns_and_chasms:{cowl,toolbelt}`, `born_in_chaos_v1:{birch_branches,icy_sweetness}`, `irons_spellbooks:{spell_book,wimpy_spell_book}`, `hexerei:warhammer`, `reliquary:witch_hat`, `ars_nouveau:alakarkinos_hat`, `modern_industrialization:iron_hammer`, `torchmaster:frozen_pearl`, plus reconciled `apothic_enchanting`, `ars_additions`, `reliquary`, `functionalstorage` (moved `crimson_*`/`warped_*` to T3), and `scguns` T1 (`basic_turret`, `iron_bayonet`, `flare_pistol`, `teslock_rifle`, `redcoat_{hat,coat,pants,boots}`, `ridgetop`).
  - **Tier 2 (`02b_gating_tier2.js`, `02e_gear_tier_gating.js`):** Added all **32** missing `ars_elemental` light (`_hood`, `_tunic`, `_pants`, `_shoes`) & heavy (`_helmet`, `_chestplate`, `_leggings_heavy`, `_boots_heavy`) armor pieces (48/48 complete); added `steel_` to `simplyswords` dynamic collector (and moved `simplyswords:runic_*` + `runic_forge` to T3); added `powah:dielectric_casing`, `deep_aether:{blade_of_luck,magnetic_staff}`, `modern_industrialization:{steel_hammer,diamond_hammer,rubber_helmet,rubber_boots}`, `naturesaura:light_staff`, `justdirethings:polymorphic_wand`, `born_in_chaos_v1:{soulbane,supreme_measure}`, `cataclysm:black_steel_targe`, `irons_spellbooks:{cursed_doll_spell_book,ice_spell_book,magehunter,twilight_gale}`, `wom:cursed_mask`, and reconciled `scguns` T2 (`polar_generator`, `lightning_battery`, `cryoniter`, `thermolith`, `anthralite_*` tools/armor/respirator, `diamond_bayonet`, `war_axe`, `cog_mace`, `adrien_helm`, `laser_musket`, `plasmabuss`), `reliquary` (`twilight_cloak`, `kraken_shell`, `rod_of_lyssa`), `ars_additions`, `apothic_enchanting`, and `functionalstorage` (`redstone_upgrade`).
  - **Tier 3 (`02c_gating_tier3.js`, `02e_gear_tier_gating.js`):** Added `runic_*` + `runic_forge` to `simplyswords` T3 collector and reconciled T3 uniques 1:1 with `synota_core`; added Treated Brass Blueprint firearms (18 guns), `netherite_bayonet`, `netherite_respirator`, and T3 blueprints (`diamond_steel`, `piglin`, `ocean`, `scorched`) to `scguns` T3; added `cataclysm_spellbooks` Pharaoh/Engineer armor + mid relics (`desert_spell_book`, `soul_brazier`, `engineers_power_glove`, `necklace_of_the_past`, `necklace_of_thoth`, `mechanical_brace`); added `powah:binding_card`, `ars_additions` T3 (`stabilized_warp_index`, `ender_source_jar`, `source_spawner`, `ritual_chunk_loading`, T3 charms), `functionalstorage` T3 (`ender_drawer`, `crimson_*`, `warped_*`, generator/obsidian upgrades), `apothic_enchanting` T3, and `reliquary` T3 (`fortune_coin`, `emperor_chalice`, `hero_medallion`, `interdiction_torch`, `wraith_node` — 100% aligned with `07_balance_hardening.js`); added `born_in_chaos_v1:nightmare_claw`, `cataclysm:monstrous_helm`, `block_factorys_bosses:dragon_skull`, `eternal_starlight:{energy_boomerang,glistering_morning_star,pungency_fruit_axe,rage_of_stars}`, `forbidden_arcanus:magic_wand`, `irons_spellbooks:{hellrazor,misery}`, `malum:{artificers_claw,edge_of_deliverance,sundering_anchor,unwinding_chaos,weight_of_worlds}`, `modern_industrialization:netherite_hammer`, `occultism:{iesnium_butcher_knife,true_sight_staff}`, and `wom:unholy_cursed_mask`.
  - **Tier 4 (`02d_gating_tier4_5.js`, `02e_gear_tier_gating.js`):** Added `osmium_` & `prometheum_` to `simplyswords` dynamic collector and aligned the 25 T4 apex uniques with `synota_core`; moved `reliquary:{alkahestry_tome,alkahestry_altar,rending_gale,destruction_catalyst,midas_touchstone}` and hardened `scguns` T4 weapons/modules (`rocket_rifle`, `pulsar`, `gauss_rifle`, `dozier_rl`, `cr4k_mining_laser`, `plasgun`, `sculk_resonator`, `super_shotgun`, `whizzbanger`, `deep_dark_blueprint`, `end_blueprint`, `jetpack_module`, `gas_mask_module`, `armor_plate`, `heavy_armor_plate`, `armor_pouches`, `heavy_armor_pouches`) into T4 so `02*` never preempts `07_balance_hardening.js`; added `cataclysm_spellbooks:excel_upgrade_{cooldown,mana,resistence}`, `apothic_enchanting:raven_enchanting_table`, `ars_additions:void_protection_charm`, `fluxnetworks:gargantuan_flux_storage`, `compactmachines:enlarging_module`, `cataclysm:azure_sea_shield`, `enigmaticlegacyplus:{astral_spear,evil_dagger}`, `irons_spellbooks:legendary_spell_book`, and `mekanism:hazmat_gown`.
- **Bytecode-verified phantom/unregistered IDs intentionally excluded (0 runtime warnings):** `cataclysm_spellbooks:nameless_sorcerer_*`, `hexerei:scrap_*`, `irons_spellbooks:{illusioner_spell_book,obsidian_katana,stone_scythe,fiery_dagger,wizard_helmet_hat}`, `mowziesmobs:umvuthana_mask` (armor material only; all 6 variant items are gated), `scguns:exo_suit_bench`, `simplyswords:{magic_estoc,twilight}`.

### 6.2 Starter Book Sweep & Boss Hook Audit (`01_welcome_and_stages.js`, `04*.js`)
- **`01_welcome_and_stages.js`:** Expanded `SYNOTA_STARTER_SWEEP_IDS` with 6 verified mod guidebooks (`irons_spellbooks:chronicle`, `industrialforegoing:book_manual`, `malum:encyclopedia_arcana`, `eternal_starlight:book`, `productivebees:guide_book`, `productivemetalworks:book`).
- **`04b_bosses_tier2_3.js`:** Bytecode-verified `eternal_starlight:solar_creeper` as a full multi-phase Eternal Starlight boss (`SolarCreeper.class`, dedicated boss bar & entity loot table, member of `#c:bosses`) and wired it as a Tier 3 Side Boss (`4 Gold` + Boss Triumph Banner, zero overlap with `05_compat_wave9_mods.js` or `06_loot_balance.js`), bringing `#c:bosses` coin coverage to **100%**.

### 6.3 Compendiums & Tier Chapter Alignment (`pack/config/ftbquests/**`)
- **`side_armors_compendium.snbt` (71 standalone cards) & `side_weapons_compendium.snbt` (79 standalone cards):** Added curated cards for all 8 unrepresented combat mods flagged in `wave6_qa_audit.md` §1 (`bosses_of_mass_destruction`, `hexerei`, `occultism`, `reliquary` weapons; `enigmaticlegacyplus`, `occultism`, `reliquary`, `silentgear` armor) and updated Tier 1–4 `simplyswords`, `scguns`, and `cataclysm_spellbooks` Compendium cards to match the finalized Wave 6 tier gates. Kept `default_hide_dependency_lines: true` and 0 dependencies.
- **`tier_2_sky_and_steel.snbt` & `tier_3_scorched_depths.snbt`:** Updated *Combat Showcase* (`12578E60C40FA927`, icon `simplyswords:runic_forge` → `simplyswords:diamond_claymore`), *Ars Additions* (`70F283C7C3163D53`, task `ars_additions:ender_source_jar` → `ars_additions:warp_nexus`), and *Reliquary* (`71A5D05A0F94CF9A`, task `reliquary:alkahestry_tome` → `reliquary:ender_staff`) so zero Tier N quests ask for an item gated at Tier > N.

### 6.4 Follow-Up Tag Sync Notes for Agent 1 (`companion-mod/.../data/synota/tags/item/tier_{1..4}_locked.json`)
- **Add newly gated real items from `wave6_qa_audit.md` §§1.3–1.4** to match `02*`:
  - **T1:** `silentgear` 14 weapons + 4 armor pieces, `mowziesmobs` 10 masks/geomancer pieces (exclude phantom `umvuthana_mask`), `caverns_and_chasms:{cowl,toolbelt}`, `born_in_chaos_v1:{birch_branches,icy_sweetness}`, `irons_spellbooks:{spell_book,wimpy_spell_book}`, `hexerei:warhammer`, `ars_nouveau:alakarkinos_hat`, `modern_industrialization:iron_hammer`, `scguns:flare_pistol`, `scguns:{redcoat_hat,redcoat_coat,redcoat_pants,redcoat_boots,ridgetop}` (note `redcoat_boots` was accidentally in T2 in `synota_core`).
  - **T2:** All 32 `ars_elemental` light & heavy armor pieces, `deep_aether:{blade_of_luck,magnetic_staff}`, `modern_industrialization:{steel_hammer,diamond_hammer,rubber_helmet,rubber_boots}`, `naturesaura:light_staff`, `justdirethings:polymorphic_wand`, `born_in_chaos_v1:{soulbane,supreme_measure}`, `cataclysm:black_steel_targe`, `irons_spellbooks:{cursed_doll_spell_book,ice_spell_book,magehunter,twilight_gale}`, `wom:cursed_mask`, `scguns:{cog_mace,adrien_helm,anthralite_respirator}`.
  - **T3:** `born_in_chaos_v1:nightmare_claw`, `cataclysm:monstrous_helm`, `block_factorys_bosses:dragon_skull`, `eternal_starlight:{energy_boomerang,glistering_morning_star,pungency_fruit_axe,rage_of_stars}`, `forbidden_arcanus:magic_wand`, `irons_spellbooks:{hellrazor,misery}`, `malum:{artificers_claw,edge_of_deliverance,sundering_anchor,unwinding_chaos,weight_of_worlds}`, `modern_industrialization:netherite_hammer`, `occultism:{iesnium_butcher_knife,true_sight_staff}`, `scguns:netherite_respirator`, `wom:unholy_cursed_mask`.
  - **T4:** `cataclysm:azure_sea_shield`, `enigmaticlegacyplus:{astral_spear,evil_dagger}`, `irons_spellbooks:legendary_spell_book`, `mekanism:hazmat_gown`.
- **Reconcile remaining tier-tag deltas to match `02*` + `07_balance_hardening.js`:**
  - Bump `reliquary:{fortune_coin,emperor_chalice,hero_medallion,interdiction_torch,angelheart_vial,angelic_feather,phoenix_down}` → **T3** and `reliquary:{alkahestry_tome,alkahestry_altar,rending_gale,destruction_catalyst,midas_touchstone}` → **T4**.
  - Bump `scguns:{auto_turret,shotgun_turret,sniper_turret}` → **T3** and `scguns:{exo_suit_core,exo_suit_helmet,exo_suit_chestplate,exo_suit_leggings,exo_suit_boots,jetpack_module,gas_mask_module,armor_plate,heavy_armor_plate,armor_pouches,heavy_armor_pouches,cr4k_mining_laser,dozier_rl,gauss_rifle,plasgun,pulsar,rocket_rifle,sculk_resonator}` → **T4** (and remove unregistered `scguns:exo_suit_bench`).
  - Bump `simplyswords:{decaying_relic,dormant_relic,righteous_relic,tainted_relic}` → **T3**; move `torchmaster:{megatorch,dreadlamp}` & `functionalstorage:storage_controller` → **T1** (matches Tier 1 Questbook tasks).
