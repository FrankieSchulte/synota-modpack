# Wave 6 Static QA, Exploit & Full-Pack Coverage Audit (`neoforge-1.21.1`)

> **Generated deterministically by:** `python3 scripts/qa_audit.py`
> **Baseline Commit:** `neoforge-1.21.1` @ `0611ae8` · Minecraft `1.21.1` · NeoForge `21.1.268`
> **JARs Audited:** **`318`** mod JARs (`431` modIds, `30,791` items, `19,140` blocks, `1,623` entities, `272` biomes, `545` structures, `11,830` loot tables)

---

## Executive Dashboard

| Audit Area | Status | Key Findings |
| :--- | :---: | :--- |
| **1. Weapons & Armor Coverage** | WARN | `739` weapons & `524` armor items scanned · `110` ungated weapons · `74` ungated armors · `282` melee items without Epic Fight JSON · `28` weapons missing BOTH `WeaponClassifier` & `08_perk_subcategory_tags.js` |
| **2. Economy, Dupe & Carry On** | CRITICAL | Market anti-arbitrage: `88/88` `>= 2.5×` · Reliquary Alkahestry dupe recipes: `24` (`8` high-value, **unguarded**) · Carry On: `19` Wave 4–5/tech namespaces unblacklisted (+ `easyanvils` vanilla anvil NBT), `2` legacy `#forge:` tags, `12` stale 1.20.1 entries |
| **3. Structures, Mobs & Biomes** | WARN | `68` tagged structures, `68` exact banners (`2` missing) · `6` biomes missing `biome_tier_*` · `45` biomes missing `biome_fog.json` · `1` real `#forge:` remnants |
| **4. Loot Tables & Leaks** | WARN | `991` chest/vault tables · `15` standalone structure chest namespaces unmapped · `43` **un-sanitized (`sTier=0`)** early chest tables with raw T3–4 items (`19` already runtime-sanitized) · `1` uncovered boss |
| **5. Culinary `#synota:hearty_meals`** | WARN | `147` currently tagged · **`80`** real prepared meals/cheeses/pies/stews/drinks missing across `18` mods (`48` optional single-ingredient cooked foods · `165` raw/snacks excluded) |
| **6. Broken IDs & Keybinds** | CRITICAL | **`2` CRITICAL hard broken IDs** (breaks tag load!) · `52` stale optional (`required:false`) dead biome IDs · `0` dropped 1.20.1 refs · `0` keybind conflicts (`65` bound / `203` entries) |

---

## 1. Weapon & Armor Tier / Balance / Epic Fight Coverage

- **Inventory:** `739` progression weapons (`495` melee), `524` armor items, `723` Epic Fight weapon JSONs loaded (JARs + KubeJS), `27` Epic Fight armor JSONs loaded.
- **Compendium Mod Gaps:** Weapon mods without Compendium cards: `bosses_of_mass_destruction, hexerei, occultism, reliquary` · Armor mods without Compendium cards: `enigmaticlegacyplus, occultism, reliquary, silentgear`.

### 1.1 Progression Weapons Missing Explicit AStages Gate (`02*.js`) (110)
- **`born_in_chaos_v1` (5):** `birch_branches`, `icy_sweetness`, `nightmare_claw`, `soulbane`, `supreme_measure`
- **`cataclysm` (2):** `azure_sea_shield`, `black_steel_targe`
- **`deep_aether` (2):** `blade_of_luck`, `magnetic_staff`
- **`enigmaticlegacyplus` (2):** `astral_spear`, `evil_dagger`
- **`eternal_starlight` (4):** `energy_boomerang`, `glistering_morning_star`, `pungency_fruit_axe`, `rage_of_stars`
- **`forbidden_arcanus` (1):** `magic_wand`
- **`hexerei` (1):** `warhammer`
- **`irons_spellbooks` (13):** `cursed_doll_spell_book`, `fiery_dagger`, `hellrazor`, `ice_spell_book`, `illusioner_spell_book`, `legendary_spell_book`, `magehunter`, `misery`, `obsidian_katana`, `spell_book`, `stone_scythe`, `twilight_gale`, `wimpy_spell_book`
- **`justdirethings` (1):** `polymorphic_wand`
- **`malum` (5):** `artificers_claw`, `edge_of_deliverance`, `sundering_anchor`, `unwinding_chaos`, `weight_of_worlds`
- **`modern_industrialization` (4):** `diamond_hammer`, `iron_hammer`, `netherite_hammer`, `steel_hammer`
- **`naturesaura` (1):** `light_staff`
- **`occultism` (2):** `iesnium_butcher_knife`, `true_sight_staff`
- **`scguns` (6):** `anthralite_axe`, `anthralite_hammer`, `anthralite_knife`, `anthralite_sword`, `cog_mace`, `flare_pistol`
- **`silentgear` (14):** `axe`, `bow`, `crossbow`, `dagger`, `hammer`, `katana`, `knife`, `mace`, `machete`, `prospector_hammer`, `slingshot`, `spear`, `sword`, `trident`
- **`simplyswords` (47):** `bronze_chakram`, `bronze_cutlass`, `bronze_glaive`, `bronze_greataxe`, `bronze_halberd`, `bronze_katana`, `bronze_longsword`, `bronze_sai`, `bronze_scythe`, `bronze_spear`, `bronze_twinblade`, `copper_longsword`, `magic_estoc`, `osmium_chakram`, `osmium_cutlass`, `osmium_glaive`, `osmium_greataxe`, `osmium_halberd`, `osmium_katana`, `osmium_longsword` *(+27 more)*

### 1.2 Progression Armors Missing Explicit AStages Gate (`02*.js`) (74)
- **`ars_elemental` (32):** `air_boots_heavy`, `air_chestplate`, `air_helmet`, `air_hood`, `air_leggings_heavy`, `air_pants`, `air_shoes`, `air_tunic`, `aqua_boots_heavy`, `aqua_chestplate`, `aqua_helmet`, `aqua_hood`, `aqua_leggings_heavy`, `aqua_pants`, `aqua_shoes`, `aqua_tunic`, `earth_boots_heavy`, `earth_chestplate`, `earth_helmet`, `earth_hood` *(+12 more)*
- **`ars_nouveau` (1):** `alakarkinos_hat`
- **`block_factorys_bosses` (1):** `dragon_skull`
- **`cataclysm` (1):** `monstrous_helm`
- **`cataclysm_spellbooks` (4):** `nameless_sorcerer_boots`, `nameless_sorcerer_chestplate`, `nameless_sorcerer_helmet`, `nameless_sorcerer_leggings`
- **`caverns_and_chasms` (2):** `cowl`, `toolbelt`
- **`hexerei` (4):** `scrap_boots`, `scrap_chestplate`, `scrap_helmet`, `scrap_leggings`
- **`irons_spellbooks` (1):** `wizard_helmet_hat`
- **`mekanism` (1):** `hazmat_gown`
- **`modern_industrialization` (2):** `rubber_boots`, `rubber_helmet`
- **`mowziesmobs` (11):** `geomancer_beads`, `geomancer_belt`, `geomancer_sandals`, `sol_visage`, `umvuthana_mask`, `umvuthana_mask_bliss`, `umvuthana_mask_faith`, `umvuthana_mask_fear`, `umvuthana_mask_fury`, `umvuthana_mask_misery`, `umvuthana_mask_rage`
- **`reliquary` (1):** `witch_hat`
- **`scguns` (7):** `adrien_helm`, `anthralite_respirator`, `netherite_respirator`, `redcoat_coat`, `redcoat_hat`, `redcoat_pants`, `ridgetop`
- **`silentgear` (4):** `boots`, `chestplate`, `helmet`, `leggings`
- **`wom` (2):** `cursed_mask`, `unholy_cursed_mask`

### 1.3 Progression Weapons Missing `#synota:tier_0..5` / `tier_1..5_locked` Tag (`synota_core`) (61)
- **`born_in_chaos_v1` (5):** `birch_branches`, `icy_sweetness`, `nightmare_claw`, `soulbane`, `supreme_measure`
- **`cataclysm` (2):** `azure_sea_shield`, `black_steel_targe`
- **`deep_aether` (2):** `blade_of_luck`, `magnetic_staff`
- **`enigmaticlegacyplus` (2):** `astral_spear`, `evil_dagger`
- **`eternal_starlight` (4):** `energy_boomerang`, `glistering_morning_star`, `pungency_fruit_axe`, `rage_of_stars`
- **`forbidden_arcanus` (1):** `magic_wand`
- **`hexerei` (1):** `warhammer`
- **`irons_spellbooks` (13):** `cursed_doll_spell_book`, `fiery_dagger`, `hellrazor`, `ice_spell_book`, `illusioner_spell_book`, `legendary_spell_book`, `magehunter`, `misery`, `obsidian_katana`, `spell_book`, `stone_scythe`, `twilight_gale`, `wimpy_spell_book`
- **`justdirethings` (1):** `polymorphic_wand`
- **`malum` (5):** `artificers_claw`, `edge_of_deliverance`, `sundering_anchor`, `unwinding_chaos`, `weight_of_worlds`
- **`modern_industrialization` (4):** `diamond_hammer`, `iron_hammer`, `netherite_hammer`, `steel_hammer`
- **`naturesaura` (1):** `light_staff`
- **`occultism` (2):** `iesnium_butcher_knife`, `true_sight_staff`
- **`scguns` (2):** `cog_mace`, `flare_pistol`
- **`silentgear` (14):** `axe`, `bow`, `crossbow`, `dagger`, `hammer`, `katana`, `knife`, `mace`, `machete`, `prospector_hammer`, `slingshot`, `spear`, `sword`, `trident`
- **`simplyswords` (2):** `magic_estoc`, `twilight`

### 1.4 Progression Armors Missing `#synota:tier_0..5` / `tier_1..5_locked` Tag (`synota_core`) (69)
- **`ars_elemental` (32):** `air_boots_heavy`, `air_chestplate`, `air_helmet`, `air_hood`, `air_leggings_heavy`, `air_pants`, `air_shoes`, `air_tunic`, `aqua_boots_heavy`, `aqua_chestplate`, `aqua_helmet`, `aqua_hood`, `aqua_leggings_heavy`, `aqua_pants`, `aqua_shoes`, `aqua_tunic`, `earth_boots_heavy`, `earth_chestplate` *(+14 more)*
- **`ars_nouveau` (1):** `alakarkinos_hat`
- **`block_factorys_bosses` (1):** `dragon_skull`
- **`cataclysm` (1):** `monstrous_helm`
- **`caverns_and_chasms` (2):** `cowl`, `toolbelt`
- **`hexerei` (4):** `scrap_boots`, `scrap_chestplate`, `scrap_helmet`, `scrap_leggings`
- **`irons_spellbooks` (1):** `wizard_helmet_hat`
- **`mekanism` (1):** `hazmat_gown`
- **`modern_industrialization` (2):** `rubber_boots`, `rubber_helmet`
- **`mowziesmobs` (11):** `geomancer_beads`, `geomancer_belt`, `geomancer_sandals`, `sol_visage`, `umvuthana_mask`, `umvuthana_mask_bliss`, `umvuthana_mask_faith`, `umvuthana_mask_fear`, `umvuthana_mask_fury`, `umvuthana_mask_misery`, `umvuthana_mask_rage`
- **`scguns` (7):** `adrien_helm`, `anthralite_respirator`, `netherite_respirator`, `redcoat_coat`, `redcoat_hat`, `redcoat_pants`, `ridgetop`
- **`silentgear` (4):** `boots`, `chestplate`, `helmet`, `leggings`
- **`wom` (2):** `cursed_mask`, `unholy_cursed_mask`

### 1.5 Modded Melee Weapons Missing Epic Fight `capabilities/weapons/*.json` (282)
- **`aether` (18):** `candy_cane_sword`, `flaming_sword`, `gravitite_axe`, `gravitite_sword`, `green_candy_cane_sword`, `hammer_of_kingbdogz`, `holy_sword`, `holystone_axe`, `holystone_sword`, `lightning_knife`, `lightning_sword`, `pig_slayer`, `skyroot_axe`, `skyroot_sword`, `valkyrie_axe`, `valkyrie_lance`, `zanite_axe`, `zanite_sword`
- **`aethersdelight` (4):** `arkenium_knife`, `gravitite_knife`, `holystone_knife`, `zanite_knife`
- **`ars_nouveau` (2):** `enchanters_gauntlet`, `enchanters_sword`
- **`block_factorys_bosses` (7):** `ice_gauntlet`, `knight_sword`, `kraken_trident`, `large_sword`, `pirate_saber`, `sandworm_gauntlet`, `warrior_sword`
- **`born_in_chaos_v1` (16):** `birch_branches`, `carrot_sword`, `dark_ritual_dagger`, `great_reaper_axe`, `icy_sweetness`, `intoxicating_dagger`, `nightmare_claw`, `nut_hammer`, `sharpened_dark_metal_sword`, `spider_bite_sword`, `spiritual_sword`, `stop_hammer`, `supreme_measure`, `sweet_axe`, `sweet_sword`, `wood_splitter_axe`
- **`bosses_of_mass_destruction` (1):** `earthdive_spear`
- **`cataclysm` (2):** `astrape`, `brontes`
- **`cataclysm_spellbooks` (1):** `monstrous_flamberge`
- **`caverns_and_chasms` (12):** `copper_sword`, `exposed_copper_sword`, `necromium_axe`, `necromium_sword`, `oxidized_copper_sword`, `silver_axe`, `silver_sword`, `waxed_copper_sword`, `waxed_exposed_copper_sword`, `waxed_oxidized_copper_sword`, `waxed_weathered_copper_sword`, `weathered_copper_sword`
- **`deep_aether` (6):** `blade_of_luck`, `skyjade_axe`, `skyjade_sword`, `storm_sword`, `stratus_axe`, `stratus_sword`
- **`enderio` (1):** `dark_steel_sword`
- **`ends_delight` (3):** `dragon_tooth_knife`, `end_stone_knife`, `purpur_knife`
- **`enigmaticlegacyplus` (11):** `annihilating_sword`, `astral_spear`, `ender_slayer`, `etherium_hammer`, `etherium_scythe`, `etherium_sword`, `evil_dagger`, `execution_axe`, `ichor_spear`, `infernal_spear`, `spellstone_sword`
- **`eternal_starlight` (40):** `amaramber_axe`, `amaramber_sword`, `bow_of_blood`, `crescent_spear`, `crystal_greatsword`, `dagger_of_hunger`, `deepsilver_axe`, `deepsilver_sword`, `energy_sword`, `flowglaze_axe`, `flowglaze_scythe`, `flowglaze_sword`, `glacite_axe`, `glacite_scythe`, `glacite_sword`, `glistering_greatsword`, `glistering_morning_star`, `glistering_sword`, `golem_steel_greatsword`, `malarite_axe` *(+20 more)*
- **`evilcraft` (4):** `mace_of_destruction`, `mace_of_distortion`, `spikey_claws`, `vein_sword`
- **`farmersdelight` (5):** `diamond_knife`, `flint_knife`, `golden_knife`, `iron_knife`, `netherite_knife`
- **`forbidden_arcanus` (1):** `draco_arcanus_sword`
- **`hexerei` (1):** `warhammer`
- **`industrialforegoing` (2):** `infinity_hammer`, `infinity_trident`
- **`irons_spellbooks` (11):** `decrepit_scythe`, `fiery_dagger`, `hellrazor`, `keeper_flamberge`, `legionnaire_flamberge`, `magehunter`, `misery`, `obsidian_katana`, `spellbreaker`, `stone_scythe`, `twilight_gale`
- **`justdirethings` (10):** `blazegold_axe`, `blazegold_sword`, `bow_blazegold`, `bow_eclipsealloy`, `celestigem_axe`, `celestigem_paxel`, `celestigem_sword`, `eclipsealloy_axe`, `eclipsealloy_paxel`, `eclipsealloy_sword`
- **`malum` (13):** `artificers_claw`, `crude_scythe`, `edge_of_deliverance`, `soul_of_a_scythe`, `soul_stained_steel_axe`, `soul_stained_steel_knife`, `soul_stained_steel_scythe`, `soul_stained_steel_sword`, `spellweaving_axe`, `sundering_anchor`, `tyrving`, `unwinding_chaos`, `weight_of_worlds`
- **`mekanismtools` (24):** `bronze_axe`, `bronze_paxel`, `bronze_sword`, `diamond_paxel`, `gold_paxel`, `iron_paxel`, `lapis_lazuli_axe`, `lapis_lazuli_paxel`, `lapis_lazuli_sword`, `netherite_paxel`, `osmium_axe`, `osmium_paxel`, `osmium_sword`, `refined_glowstone_axe`, `refined_glowstone_paxel`, `refined_glowstone_sword`, `refined_obsidian_axe`, `refined_obsidian_paxel`, `refined_obsidian_sword`, `steel_axe` *(+4 more)*
- **`modern_industrialization` (6):** `diamond_hammer`, `forge_hammer`, `iron_hammer`, `netherite_hammer`, `quantum_sword`, `steel_hammer`
- **`mowziesmobs` (4):** `earthrend_gauntlet`, `naga_fang_dagger`, `spear`, `wrought_axe`
- **`naturesaura` (6):** `depth_axe`, `depth_sword`, `infused_iron_axe`, `infused_iron_sword`, `sky_axe`, `sky_sword`
- **`occultism` (2):** `butcher_knife`, `iesnium_butcher_knife`
- **`oritech` (2):** `electric_mace`, `promethium_axe`
- **`reliquary` (3):** `infernal_claws`, `magicbane`, `mercy_cross`
- **`scguns` (5):** `anthralite_axe`, `anthralite_hammer`, `anthralite_knife`, `anthralite_sword`, `cog_mace`
- **`silentgear` (13):** `axe`, `crude_hammer`, `crude_knife`, `dagger`, `hammer`, `katana`, `knife`, `mace`, `machete`, `prospector_hammer`, `spear`, `sword`, `trident`
- **`simplyswords` (46):** `bronze_chakram`, `bronze_cutlass`, `bronze_glaive`, `bronze_greataxe`, `bronze_halberd`, `bronze_katana`, `bronze_longsword`, `bronze_sai`, `bronze_scythe`, `bronze_spear`, `bronze_twinblade`, `copper_longsword`, `ionbound_stormscale`, `osmium_chakram`, `osmium_cutlass`, `osmium_glaive`, `osmium_greataxe`, `osmium_halberd`, `osmium_katana`, `osmium_longsword` *(+26 more)*

### 1.6 Weapons Missing `08_perk_subcategory_tags.js` / `WeaponClassifier` Classification (28)
- **`aether` (1):** `pig_slayer`
- **`born_in_chaos_v1` (4):** `birch_branches`, `icy_sweetness`, `soulbane`, `supreme_measure`
- **`cataclysm` (4):** `black_steel_targe`, `khopesh`, `meat_shredder`, `wrath_of_the_desert`
- **`enigmaticlegacyplus` (1):** `ender_slayer`
- **`epicfight` (1):** `bokken`
- **`eternal_starlight` (2):** `glistering_morning_star`, `rage_of_stars`
- **`irons_spellbooks` (5):** `hellrazor`, `magehunter`, `misery`, `spellbreaker`, `twilight_gale`
- **`malum` (4):** `edge_of_deliverance`, `sundering_anchor`, `unwinding_chaos`, `weight_of_worlds`
- **`reliquary` (1):** `mercy_cross`
- **`simplyswords` (4):** `decaying_relic`, `dormant_relic`, `righteous_relic`, `tainted_relic`
- **`wom` (1):** `blackstar`

---

## 2. Economy, Duplication & `Carry On` Exploit Audit

### 2.1 Frontier Guild Market vs. Shipping Bin Anti-Arbitrage (`>= 2.5×`)
- Checked **`88`** Market buy trades against **`276`** Shipping Bin item rates → **`0` violations**.

### 2.2 Reliquary `Alkahestry Tome` Duplication & Charging Exploit Audit
- Found **`4` charging recipes** and **`24` duplication recipes** in `reliquary` JAR (`alkahestry_tome` referenced in KubeJS: `True`).
- **CRITICAL EXPLOIT RISK:** Even though `reliquary:alkahestry_tome` is gated to Tier 3/4, stock Alkahestry crafting recipes duplicate Diamonds, Emeralds, Gold, Nether Stars, Lapis, Iron, Obsidian, etc. using cheap Redstone (`1` charge) / Glowstone (`4` charges). Unless `reliquary:alkahestry_crafting` recipes are removed or disabled in `pack/kubejs/server_scripts/05_compat_wave4_additions.js` (or `reliquary-server.toml`), players can convert Redstone/Glowstone into infinite Shipping Bin Gold/Platinum!
- **Charging inputs (sample):** `minecraft:redstone_block` (+9 chg), `minecraft:glowstone` (+4 chg), `minecraft:redstone` (+1 chg), `minecraft:glowstone_dust` (+1 chg)
- **High-value / sellable Alkahestry duplication recipes:**

  | Recipe ID | Duplicated Item | Charge Cost | Net Gain | Bin Payout per Craft |
  | :--- | :--- | :---: | :---: | :---: |
  | `reliquary:alkahestry/crafting/diamond` | `c:gems/diamond` | `64` | `+1` | Progression material |
  | `reliquary:alkahestry/crafting/emerald` | `c:gems/emerald` | `32` | `+1` | Progression material |
  | `reliquary:alkahestry/crafting/lapis_lazuli` | `c:gems/lapis` | `4` | `+1` | Progression material |
  | `reliquary:alkahestry/crafting/copper_ingot` | `c:ingots/copper` | `8` | `+4` | Progression material |
  | `reliquary:alkahestry/crafting/gold_ingot` | `c:ingots/gold` | `32` | `+1` | Progression material |
  | `reliquary:alkahestry/crafting/iron_ingot` | `c:ingots/iron` | `32` | `+1` | Progression material |
  | `reliquary:alkahestry/crafting/nether_star` | `c:nether_stars` | `256` | `+1` | Progression material |
  | `reliquary:alkahestry/crafting/obsidian` | `c:obsidians` | `8` | `+4` | Progression material |

### 2.3 Other Recipe → Shipping Bin Conversion Outliers (`> 2.2×`)
- None detected among single-input recipes.

### 2.4 `Carry On` Blacklist Audit (`pack/config/carryon-common.toml`)
- **Legacy 1.20.1 `#forge:` tags in `forbiddenTiles` (2):** `#forge:immovable`, `#forge:relocation_not_supported` *(Migrate to `#c:relocation_not_supported` / `#c:immovable` for NeoForge 1.21.1!)*
- **Stale dropped 1.20.1 entries (12):** `bloodmagic:*`, `botania:*`, `botania:doppleganger`, `skarrier_mobs:endorah*`, `skarrier_mobs:grave_construct*`, `tconstruct:*`, `terramity:gob`, `terramity:gundalf`, `terramity:super_sniffer`, `terramity:trial_guardian`, `terramity:ultra_sniffer`, `terramity:virtue`
- **Boss entities missing from `forbiddenEntities` (1):** `irons_spellbooks:fire_boss`
- **`powah:*` status:** Already blacklisted (`powah:*` present in `carryon-common.toml`).
- **`easyanvils` (Stateful Vanilla Anvils):** `minecraft:anvil`, `minecraft:chipped_anvil`, `minecraft:damaged_anvil` are NOT blacklisted in `forbiddenTiles` — Easy Anvils attaches persistent item-slot BlockEntity inventory to vanilla anvils (blacklist all 3 to prevent NBT dupe/item-drop exploits!).
- **Stateful / Multiblock / Inventory Mod Namespaces Missing `Carry On` Tile Blacklists (19):**
  - **`apothic_enchanting:*` recommended** (34 stateful blocks · BE classes: EnchantingTableBlockEntityMixin): `apothic_enchanting_table`, `basic_bookshelf`, `beeshelf`, `blazing_hellshelf`, `crystal_seashelf`, `deepshelf`, `dormant_deepshelf`, `draconic_endshelf`, `echoing_deepshelf`, `echoing_sculkshelf` *(+24 more)*
  - **`ars_additions:*` recommended** (2 stateful blocks): `enchanting_wixie_cauldron`, `source_spawner`
  - **`ars_ocultas:*` recommended** (1 stateful blocks): `altar`
  - **`brewinandchewin:*` recommended** (3 stateful blocks · BE classes: BnCBlockEntityTypes, CoasterBlockEntity, CoasterBlockEntityRenderer, KegBlockEntity): `heating_cask`, `keg`, `tankard`
  - **`compactmachines:*` recommended** (4 stateful blocks): `bound_machine_fallback`, `machine`, `machine_void_air`, `new_machine`
  - **`evilcraft:*` recommended** (4 stateful blocks · BE classes: AccumulateItemTickAction, AnvilRepairAction, BlockEntityBeacon, BlockEntityBloodChest, BlockEntityBloodChestConfig, BlockEntityBloodInfuser): `blood_infuser`, `dark_tank`, `sanguinary_pedestal_0`, `sanguinary_pedestal_1`
  - **`fluxnetworks:*` recommended** (6 stateful blocks · BE classes: RegistryBlockEntityTypes, TileEntityHandler): `basic_flux_storage`, `flux_controller`, `flux_plug`, `flux_point`, `gargantuan_flux_storage`, `herculean_flux_storage`
  - **`forbidden_arcanus:*` recommended** (7 stateful blocks · BE classes: ArcaneCrystalObeliskBlockEntity, BlackHoleBlockEntity, ClibanoFrameBlockEntity, ClibanoMainBlockEntity, EssenceUtremJarBlockEntity, HephaestusForgeBlockEntity): `darkstone_pedestal`, `hephaestus_forge_tier_1`, `hephaestus_forge_tier_2`, `hephaestus_forge_tier_3`, `hephaestus_forge_tier_4`, `hephaestus_forge_tier_5`, `magnetized_darkstone_pedestal`
  - **`functionalstorage:*` recommended** (10 stateful blocks · BE classes: ArmoryCabinetTile, CompactingDrawerTile, CompactingFramedDrawerTile, ControllableDrawerTile, ControllerExtensionTile, DrawerControllerTile): `armory_cabinet`, `compacting_drawer`, `compacting_framed_drawer`, `controller_extension`, `ender_drawer`, `framed_controller_extension`, `framed_simple_compacting_drawer`, `framed_storage_controller`, `simple_compacting_drawer`, `storage_controller`
  - **`irons_jewelry:*` recommended** (1 stateful blocks): `jewelcrafting_station`
  - **`justdirethings:*` recommended** (16 stateful blocks · BE classes: AreaAffectingBER, BlockBreakerT2BER, BlockPlacerT2BER, BlockSwapperT2BER, ClickerT2BER, DropperT2BER): `blockbreakert1`, `blockbreakert2`, `blockplacert1`, `blockplacert2`, `clickert1`, `clickert2`, `energytransmitter`, `fluidcollectort1`, `fluidcollectort2`, `fluidplacert1` *(+6 more)*
  - **`malum:*` recommended** (25 stateful blocks · BE classes: AbstractBoltProjectileEntity, AbstractGustGizmoBlockEntity, AbstractScytheProjectileEntity, ArcanaPylonBlockEntity, AscendingBlockEntity, AugmentBlockEntityInventory): `gilded_runewood_item_pedestal`, `ornate_soulwood_item_pedestal`, `runewood_item_pedestal`, `runic_workbench`, `soulbinding_brazier`, `soulwood_item_pedestal`, `spirit_altar`, `spirit_crucible`, `spirit_crucible_component`, `tainted_ether_brazier` *(+15 more)*
  - **`modern_industrialization:*` recommended** (107 stateful blocks · BE classes: AbstractCraftingMachineBlockEntity, AbstractCraftingMultiblockBlockEntity, AbstractElectricCraftingMultiblockBlockEntity, AbstractStorageBlockEntity, AbstractStorageMachineBlockEntity, AbstractTankBlockEntity): `advanced_fluid_input_hatch`, `advanced_fluid_output_hatch`, `advanced_item_input_hatch`, `advanced_item_output_hatch`, `advanced_large_steam_boiler`, `advanced_machine_casing`, `advanced_machine_hull`, `aluminum_tank`, `assembler`, `basic_machine_hull` *(+97 more)*
  - **`naturesaura:*` recommended** (15 stateful blocks · BE classes: BlockEntityAncientLeaves, BlockEntityAnimalContainer, BlockEntityAnimalGenerator, BlockEntityAnimalSpawner, BlockEntityAuraBloom, BlockEntityAuraDetector): `animal_generator`, `animal_spawner`, `chorus_generator`, `firework_generator`, `flower_generator`, `generator_limit_remover`, `moss_generator`, `nature_altar`, `oak_generator`, `offering_table` *(+5 more)*
  - **`oritech:*` recommended** (78 stateful blocks · BE classes: AcceleratorControllerBlockEntity, AcceleratorMotorBlockEntity, AcceleratorSensorBlockEntity, AddonBlockEntity, AssemblerBlockEntity, AtomicForgeBlockEntity): `accelerator_controller`, `advanced_augment_station`, `arcane_augment_station`, `assembler_block`, `atomic_forge_block`, `basic_generator_block`, `big_solar_panel_block`, `bio_generator_block`, `block_placer_head`, `centrifuge_block` *(+68 more)*
  - **`productivemetalworks:*` recommended** (83 stateful blocks · BE classes: CastingBlockEntity, CastingBlockEntityRenderer, FoundryCapacitorBlockEntity, FoundryCapacitorBlockEntityRenderer, FoundryControllerBlockEntity, FoundryControllerBlockEntityRenderer): `black_foundry_capacitor`, `black_foundry_controller`, `black_foundry_drain`, `black_foundry_tank`, `black_foundry_window`, `blue_foundry_capacitor`, `blue_foundry_controller`, `blue_foundry_drain`, `blue_foundry_tank`, `blue_foundry_window` *(+73 more)*
  - **`reliquary:*` recommended** (4 stateful blocks · BE classes: AlkahestryAltarBlockEntity, ApothecaryCauldronBlockEntity, ApothecaryMortarBlockEntity, BlockEntityBase, BlockEntityHelper, PassivePedestalBlockEntity): `alkahestry_altar`, `apothecary_cauldron`, `passive_pedestal`, `pedestal`
  - **`scguns:*` recommended** (26 stateful blocks · BE classes: AdvancedComposterBlockEntity, AdvancedRoundProjectileEntity, AmmoBoxBlockEntity, AmmoModuleBlockEntity, AutoTurretBlockEntity, BasicBulletProjectileEntity): `ammo_turret_module`, `auto_turret`, `basic_turret`, `damage_turret_module`, `enemy_turret`, `exo_suit_bench`, `fire_rate_turret_module`, `gun_bench`, `gun_shelf`, `hostile_turret_targeting_module` *(+16 more)*
  - **`tradingpost:*` recommended** (1 stateful blocks · BE classes: TradingPostBlockEntity, TradingPostRenderer): `trading_post`

---

## 3. Structure, Mob & Biome Spawn Mapping Audit (All 5 Dimensions)

- **Structures:** `545` total structures indexed · `68` in `#synota:tier_1..4` · `68` exact banners in `StructureDiscoveryHandler.java` (generic readable fallback present: `False`).
- **Biomes:** `272` total biomes across Overworld/Nether/End/Aether/Eternal Starlight · `6` missing from `biome_tier_0..4.json` · `45` missing from `pack/config/ambientfog/biome_fog.json`.

### 3.1 Major Structures Missing from `#synota:tier_1..4` & `StructureTierRegistry` (184)
- **`ars_elemental` (1):** `starbuncle_shrine`
- **`ars_nouveau` (3):** `guardian_wilden_den`, `hunter_wilden_den`, `stalker_wilden_den`
- **`betterdeserttemples` (1):** `desert_temple`
- **`betterdungeons` (5):** `skeleton_dungeon`, `small_dungeon`, `small_nether_dungeon`, `spider_dungeon`, `zombie_dungeon`
- **`betterjungletemples` (1):** `jungle_temple`
- **`betterwitchhuts` (2):** `witch_circle`, `witch_hut`
- **`biomeswevegone` (5):** `abandoned_prairie_house`, `aspen_manor_1`, `aspen_manor_2`, `bog_trial`, `prairie_house`
- **`born_in_chaos_v1` (30):** `clown_caravan_plains`, `clown_caravan_savanna`, `clown_caravan_taiga`, `dark_tower_forest`, `dark_tower_plain`, `dark_tower_taiga`, `farm`, `grave_2003wise`, `grave_2_dling`, `grave_d_4rk_devil_x`, `grave_darktitan`, `grave_derivas`, `grave_euthymia`, `grave_feral`, `grave_fubuki_banzai`, `grave_memesus`, `grave_mike_and_rory`, `grave_nino_4416`, `grave_orion`, `grave_petasi` *(+10 more)*
- **`cataclysm` (5):** `abandoned_spire`, `abandoned_temple`, `amethyst_nest`, `desert_site`, `desert_temple`
- **`caverns_and_chasms` (3):** `forge`, `tin_monolith`, `vault`
- **`deep_aether` (3):** `altar_camp`, `campfire`, `combiner_corridor`
- **`dungeons_arise` (2):** `kisegi_sanctuary`, `mining_complex`
- **`enigmaticlegacyplus` (1):** `spellstone_hut`
- **`eternal_starlight` (6):** `portal_ruins_cold`, `portal_ruins_common`, `portal_ruins_desert`, `portal_ruins_forest`, `portal_ruins_jungle`, `stranghoul_den`
- **`evilcraft` (1):** `dark_temple`
- **`hexerei` (3):** `nature_coven`, `owl_post_office`, `witch_hut`
- **`incendium` (3):** `abandoned_tower`, `quartz_kitchen`, `ruined_lab`
- **`irons_spellbooks` (2):** `mangrove_hut`, `mountain_tower`
- **`nova_structures` (79):** `badlands_miner_outpost`, `bunker`, `creeping_crypt`, `deepslate_camp`, `desert_ruins`, `end_castle`, `end_lighthouse`, `end_ship`, `firewatch_tower_birch`, `firewatch_tower_cherry`, `firewatch_tower_dark_oak`, `firewatch_tower_forest`, `firewatch_tower_jungle`, `firewatch_tower_mangrove`, `firewatch_tower_savanna`, `firewatch_tower_swamp`, `firewatch_tower_taiga`, `hamlet`, `illager_camp`, `illager_hideout` *(+59 more)*
- **`nullscape` (2):** `dragon_skeleton`, `rift`
- **`supplementaries` (1):** `galleon`
- **`terralith` (25):** `desert_outpost`, `glacial_hut`, `mage_complex`, `mage_tower`, `mage_tower_autumn`, `mage_tower_spring`, `mage_tower_summer`, `mage_tower_winter`, `rubble_desert`, `rubble_forest`, `rubble_jungle`, `rubble_mesa`, `rubble_mountain`, `rubble_taiga`, `spire`, `underground/frosted_dungeon`, `underground/giant_bee_hive`, `underground/mining_outpost`, `underground/oak_cabin`, `underground/old_refinery` *(+5 more)*

### 3.2 `#synota:tier_1..4` Structures Missing an Exact Banner in `StructureDiscoveryHandler.java` (2)
- `Tier 1` — `scguns:osgood_lab_outpost`
- `Tier 1` — `scguns:trench`

### 3.3 Biomes Missing from `pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_0..4.json` (6)
- **`ars_elemental` (1):** `vexing_caves`
- **`biomeswevegone` (1):** `pale_bog`
- **`compactmachines` (1):** `machine`
- **`deep_aether` (2):** `overgrown_cloud`, `sacred_lands`
- **`terralith` (1):** `deep_warm_ocean`

### 3.4 Biomes Missing from `pack/config/ambientfog/biome_fog.json` (Overworld/Nether/Aether/Starlight) (45)
- **`ars_elemental` (5):** `blazing_forest`, `cascading_forest`, `flashing_forest`, `flourishing_forest`, `vexing_caves`
- **`ars_nouveau` (1):** `archwood_forest`
- **`biomeswevegone` (1):** `pale_bog`
- **`deep_aether` (11):** `aerglow_forest`, `aerlavender_fields`, `blue_aerglow_forest`, `cloud`, `golden_grove`, `golden_heights`, `luminescent_forest`, `mystic_aerglow_forest`, `overgrown_cloud`, `sacred_lands`, `yagroot_swamp`
- **`eternal_starlight` (23):** `crystallized_desert`, `dark_swamp`, `ether_river`, `glimmer_scrubland`, `grim_shore`, `icy_sea`, `lucent_mycelium_isle`, `lush_shallow_sea`, `permafrost_peaks`, `scarlet_forest`, `shimmer_river`, `solaris_isles`, `spiral_kelp_forest`, `starlight_dense_forest`, `starlight_forest`, `starlight_permafrost_forest`, `starlight_taiga`, `starlit_sea`, `starlit_sky`, `the_abyss`, `torreya_forest`, `umbral_plains`, `warm_shore`
- **`evilcraft` (1):** `degraded`
- **`hexerei` (1):** `willow_swamp`
- **`streamsreflowing` (1):** `stream`
- **`terralith` (1):** `deep_warm_ocean`

### 3.5 Real `#forge:` Biome Tag / Legacy `forge/biome_modifier` Remnants (1)
- *(Excluded `102` harmless cross-loader optional `"required": false` `#forge:` entries in YUNG's/upstream mods that already ship a matching `#c:` sibling.)*
- **`#forge:` remnant (no `#c:` sibling or required):** `biome tag #nova_structures:collections/icy (dungeons-and-taverns-v4.4.4 [NeoForge].jar)` → `#forge:is_icy`

### 3.6 Modded Structures Restricted Solely to Explicit Vanilla `minecraft:*` Biomes (33)
- `bettermineshafts:mineshaft_dripstone -> #bettermineshafts:has_structure/better_mineshaft_dripstone` → `minecraft:dripstone_caves`
- `bettermineshafts:mineshaft_lush -> #bettermineshafts:has_structure/better_mineshaft_lush` → `minecraft:lush_caves`
- `block_factorys_bosses:kraken_ship -> #block_factorys_bosses:kraken_ship` → `minecraft:deep_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:deep_lukewarm_ocean`
- `cataclysm:amethyst_nest` → `minecraft:lush_caves`
- `cataclysm:sunken_city -> #cataclysm:has_structure/sunken_city_biomes` → `minecraft:deep_ocean`, `minecraft:deep_lukewarm_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`
- `ctov:large/village_mushroom` → `minecraft:mushroom_fields`
- `ctov:medium/village_mushroom` → `minecraft:mushroom_fields`
- `ctov:small/village_mushroom` → `minecraft:mushroom_fields`
- `dungeons_arise:aviary -> #dungeons_arise:has_structure/aviary_biomes` → `minecraft:end_midlands`, `minecraft:end_highlands`
- `dungeons_arise:giant_mushroom -> #dungeons_arise:has_structure/giant_mushroom_biomes` → `minecraft:plains`, `minecraft:meadow`, `minecraft:sunflower_plains`
- `dungeons_arise:typhon -> #dungeons_arise:has_structure/typhon_biomes` → `minecraft:deep_ocean`, `minecraft:deep_cold_ocean`, `minecraft:deep_frozen_ocean`, `minecraft:frozen_ocean`
- `explorify:badlands_pyramid -> #explorify:has_structure/badlands_pyramid` → `minecraft:badlands`
- `explorify:dark_forest_settlement -> #explorify:has_structure/dark_forest_settlement` → `minecraft:dark_forest`
- `explorify:guide_post_cold -> #explorify:has_structure/guide_post_cold` → `minecraft:grove`, `minecraft:snowy_slopes`, `minecraft:jagged_peaks`, `minecraft:frozen_peaks`, `minecraft:meadow`
- `explorify:guide_post_warm -> #explorify:has_structure/guide_post_warm` → `minecraft:stony_peaks`
- `explorify:mangrove_hut -> #explorify:has_structure/mangrove_hut` → `minecraft:mangrove_swamp`
- `explorify:supply_cache/birch -> #explorify:has_structure/supply_cache/birch` → `minecraft:birch_forest`, `minecraft:old_growth_birch_forest`
- `explorify:supply_cache/dark -> #explorify:has_structure/supply_cache/dark` → `minecraft:dark_forest`
- `explorify:supply_cache/forest -> #explorify:has_structure/supply_cache/forest` → `minecraft:forest`, `minecraft:flower_forest`
- `explorify:supply_cache/jungle -> #explorify:has_structure/supply_cache/jungle` → `minecraft:jungle`
- `explorify:supply_cache/mangrove -> #explorify:has_structure/supply_cache/mangrove` → `minecraft:mangrove_swamp`
- `explorify:supply_cache/taiga -> #explorify:has_structure/supply_cache/taiga` → `minecraft:taiga`, `minecraft:snowy_taiga`, `minecraft:old_growth_spruce_taiga`, `minecraft:old_growth_pine_taiga`
- `hexerei:nature_coven` → `minecraft:forest`
- `hexerei:owl_post_office` → `minecraft:forest`
- `nova_structures:nether_skeleton_tower_waste` → `minecraft:nether_wastes`
- `nova_structures:skeleton_camp_waste` → `minecraft:nether_wastes`
- `scguns:asgharian_tower -> #scguns:asgharian_tower` → `minecraft:forest`, `minecraft:birch_forest`, `minecraft:dark_forest`, `minecraft:flower_forest`, `minecraft:old_growth_birch_forest`, `minecraft:windswept_forest`, `minecraft:windswept_hills`, `minecraft:savanna`
- `structory_towers:engineer_tower -> #structory_towers:mangrove` → `minecraft:mangrove_swamp`
- `structory_towers:ocean_pillar -> #structory_towers:oceans` → `minecraft:ocean`, `minecraft:lukewarm_ocean`, `minecraft:cold_ocean`, `minecraft:warm_ocean`
- `structory_towers:overgrown_mangrove -> #structory_towers:mangrove` → `minecraft:mangrove_swamp`
- `structory_towers:sacred_relic_temple -> #structory_towers:sparse_jungle` → `minecraft:sparse_jungle`
- `totw_modded:ocean_warm -> #totw_modded:has_structure/ocean_warm_tower` → `minecraft:deep_lukewarm_ocean`
- `valhelsia_structures:witch_hut -> #valhelsia_structures:has_structure/witch_hut` → `minecraft:swamp`

### 3.7 Modded Mob Spawns Restricted Solely to Explicit Vanilla `minecraft:*` Biomes (6)
- `caverns_and_chasms:add_spawn/glare` (`caverns_and_chasms:glare`) → `#caverns_and_chasms:has_animal/glare (minecraft:lush_caves)`
- `scguns:hornlin_biome_modifier` (`scguns:hornlin`) → `minecraft:crimson_forest`
- `scguns:zombified_hornlin_biome_modifier` (`scguns:zombified_hornlin`) → `minecraft:nether_wastes`
- `wom:spawn_evil_skeleton` (`wom:evil_skeleton`) → `minecraft:soul_sand_valley`
- `wom:spawn_lupus_rex` (`wom:lupus_rex`) → `minecraft:old_growth_pine_taiga, minecraft:old_growth_spruce_taiga`
- `wom:spawn_saulomonk` (`wom:saulomonk`) → `minecraft:desert`

---

## 4. Structure & Mob Loot Table Audit

- **Total Loot Tables Indexed:** `11,830` (`991` chest/vault tables).
- **Chest Namespaces Mapped in `06_loot_balance.js`:** `ars_additions`, `block_factorys_bosses`, `cataclysm`, `caverns_and_chasms`, `dungeons_arise`, `dungeons_arise_seven_seas`, `eternal_starlight`, `explorify`, `hexerei`, `minecraft`, `nova_structures`, `scguns`, `structory`, `structory_towers`, `totw_modded`, `valhelsia_structures`.
- **Canonical `#c:bosses` Missing Coin Coverage (`04*` + `06*`):** `eternal_starlight:solar_creeper`

### 4.1 Standalone Modded Structure Chest Namespaces Not Mapped in `synotaGetStructureLootTier` (15)
- **`aether` (18 tables):** `chests/dungeon/bronze/bronze_dungeon`, `chests/dungeon/bronze/bronze_dungeon_disc`, `chests/dungeon/bronze/bronze_dungeon_gummies`, `chests/dungeon/bronze/bronze_dungeon_neptune`, `chests/dungeon/bronze/bronze_dungeon_reward`, `chests/dungeon/bronze/bronze_dungeon_trash`, `chests/dungeon/bronze/bronze_dungeon_treasure`, `chests/dungeon/gold/gold_dungeon_treasure` *(+10 more)*
- **`artifacts` (12 tables):** `chests/campsite_barrel`, `chests/campsite_barrel/cobblestone`, `chests/campsite_barrel/cobwebs`, `chests/campsite_barrel/crops`, `chests/campsite_barrel/food`, `chests/campsite_barrel/gems`, `chests/campsite_barrel/ingots`, `chests/campsite_barrel/minecarts` *(+4 more)*
- **`betterdeserttemples` (9 tables):** `chests/food_storage`, `chests/lab`, `chests/library`, `chests/pharaoh_hidden`, `chests/pot`, `chests/statue`, `chests/storage`, `chests/tomb` *(+1 more)*
- **`betterdungeons` (8 tables):** `skeleton_dungeon/chests/common`, `skeleton_dungeon/chests/middle`, `small_dungeon/chests/loot_piles`, `small_nether_dungeon/chests/common`, `spider_dungeon/chests/egg_room`, `zombie_dungeon/chests/common`, `zombie_dungeon/chests/special`, `zombie_dungeon/chests/tombstone`
- **`betterfortresses` (9 tables):** `chests/beacon`, `chests/extra`, `chests/hall`, `chests/keep`, `chests/obsidian`, `chests/puzzle`, `chests/quarters`, `chests/storage` *(+1 more)*
- **`betterjungletemples` (1 tables):** `chests/campsite`
- **`betterstrongholds` (10 tables):** `chests/armoury`, `chests/cmd_yung`, `chests/common`, `chests/crypt`, `chests/grand_library`, `chests/library_md`, `chests/mess`, `chests/prison_lg` *(+2 more)*
- **`biomeswevegone` (18 tables):** `chests/advancement/true_traveler/better_days_music_disc`, `chests/village/forgotten/armorer`, `chests/village/forgotten/cartographer`, `chests/village/forgotten/house`, `chests/village/forgotten/temple`, `chests/village/pumpkin_patch/house`, `chests/village/red_rock/cleric`, `chests/village/red_rock/house` *(+10 more)*
- **`bosses_of_mass_destruction` (1 tables):** `chests/obsidilith`
- **`deep_aether` (14 tables):** `chests/dungeon/altar_camp`, `chests/dungeon/brass/brass_dungeon`, `chests/dungeon/brass/brass_dungeon_combinder_loot`, `chests/dungeon/brass/brass_dungeon_combinder_loot_sub_1`, `chests/dungeon/brass/brass_dungeon_combinder_loot_sub_2`, `chests/dungeon/brass/brass_dungeon_combinder_loot_sub_3`, `chests/dungeon/brass/brass_dungeon_disc`, `chests/dungeon/brass/brass_dungeon_fodder` *(+6 more)*
- **`incendium` (26 tables):** `castle/barrel/alchemist`, `castle/barrel/barracks`, `castle/barrel/blacksmith`, `castle/barrel/food`, `castle/barrel/food_low`, `castle/barrel/generic`, `castle/barrel/ice`, `castle/barrel/library` *(+18 more)*
- **`irons_spellbooks` (45 tables):** `chests/battleground/burial_loot`, `chests/battleground/piglin_camp`, `chests/bookshelf_loot`, `chests/catacombs/armory_loot`, `chests/catacombs/coffin_loot`, `chests/catacombs/dead_king_vault`, `chests/catacombs/hidden_trough_treasure`, `chests/catacombs/pot` *(+37 more)*
- **`supplementaries` (1 tables):** `loot/galleon/chest`
- **`terralith` (25 tables):** `desert_outpost`, `ruin/glacial/junk`, `ruin/glacial/main_cs`, `spire/common`, `spire/junk`, `spire/rare`, `spire/treasure`, `underground/chest` *(+17 more)*
- **`yungsextras` (2 tables):** `desert/chillzone`, `desert/ruins`
- *Pure loot-injection / addon / trade namespaces (excluded above — inject into host chests):* `artifacts` (35), `cataclysm_spellbooks` (2), `enderio` (2), `enigmaticlegacyplus` (14), `farmersdelight` (14), `forbidden_arcanus` (7), `irons_jewelry` (11), `irons_spellbooks` (12), `lootr` (3), `mynethersdelight` (2), `silentgear` (5), `sophisticatedbackpacks` (9), `supplementaries` (1), `wares` (35)

### 4.2 Un-Sanitized (`sTier == 0`) Early Structure Chest Tables Containing Raw Tier 3–4 Items (43)
- *(Note: `19` additional mapped T1/T2 tables — e.g. `dungeons_arise:kisegi_sanctuary`, `caverns_and_chasms:vault`, `hexerei:*_coffer`, `minecraft:trial_chambers/*` — ARE already scrubbed at runtime by `synotaSanitizeWave14StructureLoot` because `synotaGetStructureLootTier` returns `1` or `2`. The tables below return `0`, so the sanitizer currently SKIPS them!)*
- **`artifacts:chests/campsite_barrel/ingots`** → `minecraft:gold_block`
- **`artifacts:chests/campsite_chest`** → `minecraft:enchanted_golden_apple`
- **`betterdeserttemples:chests/food_storage`** → `minecraft:enchanted_golden_apple`
- **`betterdeserttemples:chests/tomb_pharaoh`** → `minecraft:enchanted_golden_apple`
- **`betterdungeons:skeleton_dungeon/chests/common`** → `minecraft:enchanted_golden_apple`
- **`betterdungeons:spider_dungeon/chests/egg_room`** → `minecraft:enchanted_golden_apple`
- **`betterdungeons:zombie_dungeon/chests/common`** → `minecraft:enchanted_golden_apple`
- **`betterdungeons:zombie_dungeon/chests/special`** → `minecraft:enchanted_golden_apple`
- **`irons_spellbooks:chests/battleground/burial_loot`** → `minecraft:netherite_scrap`, `minecraft:netherite_sword`
- **`irons_spellbooks:chests/catacombs/dead_king_vault`** → `minecraft:enchanted_golden_apple`
- **`irons_spellbooks:chests/citadel/citadel_vault`** → `minecraft:ancient_debris`, `minecraft:netherite_ingot`, `minecraft:netherite_scrap`
- **`irons_spellbooks:chests/citadel/rampart_chest`** → `minecraft:ancient_debris`
- **`minecraft:chests/abandoned_mineshaft`** → `minecraft:enchanted_golden_apple`
- **`minecraft:chests/chest_level_2`** → `minecraft:enchanted_golden_apple`
- **`minecraft:chests/chest_level_3`** → `minecraft:enchanted_golden_apple`
- **`minecraft:chests/desert_pyramid`** → `minecraft:enchanted_golden_apple`
- **`minecraft:chests/illager_mansion/evoker_chest`** → `minecraft:totem_of_undying`
- **`minecraft:chests/illager_mansion/secret_room`** → `minecraft:emerald_block`
- **`minecraft:chests/ruined_portal`** → `minecraft:enchanted_golden_apple`, `minecraft:gold_block`
- **`minecraft:chests/simple_dungeon`** → `minecraft:enchanted_golden_apple`
- **`minecraft:chests/woodland_mansion`** → `minecraft:enchanted_golden_apple`
- **`minecraft:pots/trial_chambers/corridor`** → `minecraft:diamond_block`, `minecraft:emerald_block`
- **`nova_structures:chests/creeping_crypt/vault_creeping`** → `minecraft:emerald_block`, `minecraft:gold_block`
- **`nova_structures:chests/desert_ruins/desert_ruin_main_temple`** → `minecraft:enchanted_golden_apple`
- **`nova_structures:chests/hamlet/hamlet`** → `minecraft:netherite_scrap`
- **`nova_structures:chests/hamlet/hamlet_tresure`** → `minecraft:netherite_scrap`
- **`nova_structures:chests/illager_hideout_tresure`** → `minecraft:enchanted_golden_apple`
- **`nova_structures:chests/lone_citadel/c_vault`** → `minecraft:diamond_block`, `minecraft:emerald_block`, `minecraft:enchanted_golden_apple`, `minecraft:gold_block`
- **`nova_structures:chests/lone_citadel/c_vault_boss`** → `minecraft:diamond_block`, `minecraft:emerald_block`, `minecraft:enchanted_golden_apple`, `minecraft:gold_block`
- **`nova_structures:chests/shrine/combat_treasure_4`** → `minecraft:enchanted_golden_apple`
- **`nova_structures:chests/shrine/combat_treasure_5`** → `minecraft:enchanted_golden_apple`
- **`nova_structures:chests/shrine/shrine_lesser_treasure`** → `minecraft:enchanted_golden_apple`
- **`nova_structures:chests/trident_trial_monument/ttm_boss_vault_heart`** → `minecraft:diamond_block`, `minecraft:emerald_block`, `minecraft:gold_block`
- **`nova_structures:chests/trident_trial_monument/ttm_boss_vault_trident`** → `minecraft:diamond_block`, `minecraft:emerald_block`, `minecraft:gold_block`
- **`nova_structures:pots/end_castle/pot_end_castle`** → `minecraft:emerald_block`
- **`nova_structures:spawners/end_castle/spawner_endermite`** → `minecraft:enchanted_golden_apple`
- **`nova_structures:spawners/end_castle/spawner_mini_boss`** → `minecraft:enchanted_golden_apple`
- **`nova_structures:spawners/end_castle/spawner_phantom`** → `minecraft:enchanted_golden_apple`
- **`nova_structures:spawners/end_castle/spawner_shulker`** → `minecraft:enchanted_golden_apple`
- **`nova_structures:spawners/lone_citadel/c_spawner_boss`** → `minecraft:emerald_block`, `minecraft:gold_block`
- **`nova_structures:spawners/trident_trial_monument/ttm_elder_guardian`** → `minecraft:emerald_block`
- **`terralith:village/fortified/food`** → `minecraft:enchanted_golden_apple`
- **`terralith:village/treasure/emerald`** → `minecraft:emerald_block`

### 4.3 Upstream JARs Containing Legacy Plural `data/*/loot_tables/` (9 files — Info)
- Namespaces shipping plural `loot_tables/` (ignored by MC 1.21.1 unless also under `loot_table/`): `ars_nouveau` (2), `explorify` (3), `titanium` (4)

---

## 5. 100% Culinary `#synota:hearty_meals` Audit

- **Currently Tagged in `pack/kubejs/data/synota/tags/item/hearty_meals.json`:** **`147`** entries.
- **Missing Prepared Meals / Cheeses / Pies / Stews / Jams / Fermented Drinks (MUST ADD):** **`80`** items across `18` mods.
- **Optional Simple Single-Ingredient Cooked Meats / Fish / Produce:** `48` items across `10` mods (`165` raw crops, utensils, feast blocks & snacks cleanly excluded).

### 5.1 Prepared Meals, Pies, Stews, Sandwiches, Jams & Fermented Drinks Missing from `#synota:hearty_meals`
- **`aether` (1):** `aether:gingerbread_man`
- **`aethersdelight` (6):** `aethersdelight:blue_berry_jam`, `aethersdelight:enchanted_berry_jam`, `aethersdelight:gingerbread`, `aethersdelight:gingerbread_moa`, `aethersdelight:gingerbread_star`, `aethersdelight:white_apple_pie_slice`
- **`ars_nouveau` (2):** `ars_nouveau:source_berry_pie`, `ars_nouveau:source_berry_roll`
- **`artifacts` (1):** `artifacts:eternal_steak`
- **`born_in_chaos_v1` (2):** `born_in_chaos_v1:spiritual_gingerbread`, `born_in_chaos_v1:transforming_easter_cake`
- **`brewinandchewin` (5):** `brewinandchewin:apple_jelly`, `brewinandchewin:glow_berry_marmalade`, `brewinandchewin:jerky`, `brewinandchewin:pickled_pickles`, `brewinandchewin:sweet_berry_jam`
- **`dustydecorations` (1):** `dustydecorations:smoked_bratwurst_sausage`
- **`ends_delight` (6):** `ends_delight:chorus_cookie`, `ends_delight:chorus_fruit_pie_slice`, `ends_delight:chorus_sauce`, `ends_delight:ender_sausage`, `ends_delight:fried_dragon_egg`, `ends_delight:smoked_dragon_leg`
- **`enigmaticlegacyplus` (3):** `enigmaticlegacyplus:cosmic_cake`, `enigmaticlegacyplus:divine_fruit_pie`, `enigmaticlegacyplus:forbidden_juice`
- **`eternal_starlight` (6):** `eternal_starlight:crinoa_porridge`, `eternal_starlight:jinglestem_crisp`, `eternal_starlight:jinglestem_sandwich`, `eternal_starlight:pungency_stew`, `eternal_starlight:rookfish_skewer`, `eternal_starlight:shadow_snail_pie`
- **`farmersdelight` (20):** `farmersdelight:apple_pie_slice`, `farmersdelight:bacon_and_eggs`, `farmersdelight:bone_broth`, `farmersdelight:cabbage_rolls`, `farmersdelight:cake_slice`, `farmersdelight:chocolate_pie_slice`, `farmersdelight:cooked_rice`, `farmersdelight:egg_sandwich`, `farmersdelight:gleaming_salad`, `farmersdelight:glow_berry_custard`, `farmersdelight:honey_cookie`, `farmersdelight:hot_cocoa`, `farmersdelight:kelp_roll_slice`, `farmersdelight:peanut_butter_cookie`, `farmersdelight:pumpkin_pie_slice`, `farmersdelight:steak_and_potatoes`, `farmersdelight:stuffed_potato`, `farmersdelight:sweet_berry_cheesecake_slice`, `farmersdelight:sweet_berry_cookie`, `farmersdelight:tomato_sauce`
- **`forbidden_arcanus` (1):** `forbidden_arcanus:bat_soup`
- **`malum` (1):** `malum:primordial_soup`
- **`minecraft` (3):** `minecraft:baked_potato`, `minecraft:cookie`, `minecraft:suspicious_stew`
- **`mowziesmobs` (1):** `mowziesmobs:glowing_jelly`
- **`mynethersdelight` (19):** `mynethersdelight:bread_loaf`, `mynethersdelight:burnt_roll`, `mynethersdelight:deviled_egg`, `mynethersdelight:egg_soup`, `mynethersdelight:ghast_sourdough`, `mynethersdelight:giant_takoyaki`, `mynethersdelight:hoglin_sausage`, `mynethersdelight:hot_cream`, `mynethersdelight:hot_cream_cone`, `mynethersdelight:hot_wings`, `mynethersdelight:hotdog`, `mynethersdelight:magma_cake_slice`, `mynethersdelight:roast_ear`, `mynethersdelight:roasted_sausage`, `mynethersdelight:sausage_and_potatoes`, `mynethersdelight:scotch_eggs`, `mynethersdelight:tear_popsicle`, `mynethersdelight:toasts`, `mynethersdelight:twisted_ghasta`
- **`relics` (1):** `relics:cooked_meatball`
- **`supplementaries` (1):** `supplementaries:pancake`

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

### 6.2A CRITICAL — Hard (Non-Optional) Broken Registry IDs (2)
- **IMPACT:** Hard (bare-string) unknown IDs inside a Minecraft/NeoForge tag JSON cause **the entire tag to fail loading at boot**!
- **[CRITICAL] `pack/kubejs/data/synota/tags/block/mining_xp_ores.json` (2):** `caverns_and_chasms:copper_ore` (unknown item/block), `caverns_and_chasms:deepslate_copper_ore` (unknown item/block)

### 6.2B WARN — Stale Optional (`required: false`) Dead Biome IDs (52)
- *(These entries use `"required": false`, so they do NOT break tag loading, but they reference removed Tectonic 2.x `tectonic:*` biomes — Tectonic `3.0.28` ships 0 custom biomes — or renamed Terralith IDs like `terralith:skylands` → `skylands_{spring,summer,autumn,winter}`, `terralith:mountain_steppe` → `steppe`, `terralith:cave/crystal_caves` / `ice_caves`.)*
- **`pack/kubejs/data/block_factorys_bosses/tags/worldgen/biome/yeti_hideout.json` (1):** `tectonic:icy_cliff`
- **`pack/kubejs/data/bosses_of_mass_destruction/tags/worldgen/biome/collections/cold.json` (1):** `tectonic:icy_cliff`
- **`pack/kubejs/data/cataclysm/tags/worldgen/biome/amethyst_crab_spawn.json` (1):** `terralith:cave/crystal_caves`
- **`pack/kubejs/data/cataclysm/tags/worldgen/biome/has_structure/frosted_prison_biomes.json` (1):** `tectonic:icy_cliff`
- **`pack/kubejs/data/dungeons_arise/tags/worldgen/biome/has_structure/heavenly_challenger_biomes.json` (1):** `terralith:skylands`
- **`pack/kubejs/data/dungeons_arise/tags/worldgen/biome/has_structure/heavenly_conqueror_biomes.json` (1):** `terralith:skylands`
- **`pack/kubejs/data/dungeons_arise/tags/worldgen/biome/has_structure/heavenly_rider_biomes.json` (1):** `terralith:skylands`
- **`pack/kubejs/data/dungeons_arise/tags/worldgen/biome/has_structure/monastery_biomes.json` (1):** `tectonic:icy_cliff`
- **`pack/kubejs/data/naturalist/tags/worldgen/biome/has_mammoth.json` (1):** `tectonic:icy_cliff`
- **`pack/kubejs/data/naturalist/tags/worldgen/biome/variant/tiger/white_tiger.json` (1):** `tectonic:icy_cliff`
- **`pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_0.json` (13):** `tectonic:alpine_meadow`, `tectonic:autumn_birch_forest`, `tectonic:autumn_forest`, `tectonic:coral_river`, `tectonic:evergreen_forest`, `tectonic:island`, `tectonic:lagoon`, `tectonic:lantern_river`, `tectonic:lukewarm_beach`, `tectonic:lukewarm_cliffs`, `tectonic:lush_river`, `tectonic:warm_river` *(+1 more)*
- **`pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_1.json` (14):** `tectonic:badlands_spires`, `tectonic:cold_beach`, `tectonic:cold_cliffs`, `tectonic:cold_plains`, `tectonic:cold_river`, `tectonic:desert_dunes`, `tectonic:dripstone_river`, `tectonic:icy_river`, `tectonic:old_growth_evergreen_forest`, `tectonic:red_desert`, `tectonic:red_desert_dunes`, `tectonic:sandstone_cliffs` *(+2 more)*
- **`pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_2.json` (4):** `tectonic:icy_cliff`, `terralith:cave/crystal_caves`, `terralith:cave/ice_caves`, `terralith:skylands`
- **`pack/kubejs/data/synota/tags/worldgen/biome/geophilic_birch_forests.json` (1):** `tectonic:autumn_birch_forest`
- **`pack/kubejs/data/synota/tags/worldgen/biome/geophilic_forest_rocks.json` (2):** `tectonic:autumn_birch_forest`, `tectonic:autumn_forest`
- **`pack/kubejs/data/synota/tags/worldgen/biome/geophilic_plains_rocks.json` (2):** `tectonic:alpine_meadow`, `tectonic:cold_plains`
- **`pack/kubejs/data/synota/tags/worldgen/biome/geophilic_taiga_forests.json` (2):** `tectonic:evergreen_forest`, `tectonic:old_growth_evergreen_forest`
- **`pack/kubejs/data/synota/tags/worldgen/biome/geophilic_taiga_rocks.json` (2):** `tectonic:evergreen_forest`, `tectonic:old_growth_evergreen_forest`
- **`pack/kubejs/data/synota/tags/worldgen/biome/geophilic_temperate_forests.json` (1):** `tectonic:autumn_forest`
- **`pack/kubejs/data/synota/tags/worldgen/biome/geophilic_windswept_rocks.json` (1):** `terralith:mountain_steppe`

### 6.3 Keybind Integrity Check (`pack/config/defaultoptions/keybindings.txt`)
- Total entries: `203` · Bound (non-unknown): `65` · Actionable gameplay conflicts: **`0`**.
- **PASS:** Zero actionable gameplay keybinding conflicts!

### 6.4 Mod Manifest Integrity (`pack/mods/*.pw.toml`)
- **[HIGH] Duplicate `.pw.toml` target filename `OctoLib-NEOFORGE-0.6.3.3-1.21.jar`:** `octolib.pw.toml`, `shatterbyte-lib.pw.toml` *(Remove duplicate manifest and run `packwiz refresh`!)*

---

## 7. Step 6B Actionable Fix Plan Grouped by Agent

### Agent 1 — `synota_core` (`nf21/synota-core`)
- **Structure Banners & Tiers:** Add curated Valheim-style banners for `2` `#synota:tier_1..4` structures lacking exact entries in `StructureDiscoveryHandler.java` (§3.2 — `scguns:osgood_lab_outpost`, `scguns:trench`), and review `184` untagged major structures (§3.1).
- **Gear Lock / Tier Tags:** Tag `61` weapons (§1.3) and `69` armors (§1.4) missing from `#synota:tier_0..5` / `tier_1..5_locked` (notably `ars_elemental` light/heavy robes, `cataclysm:monstrous_helm`, `cataclysm:azure_sea_shield` / `black_steel_targe`, `mowziesmobs` masks/geomancer armor, `irons_spellbooks` melee uniques, `malum` boss weapons, `eternal_starlight` weapons, `scguns` headgear/weapons).
- **`WeaponClassifier.java` Gaps:** Add `28` unclassified weapons (§1.6 — e.g. `targe` in `isShield`, `cataclysm:meat_shredder`/`khopesh`/`wrath_of_the_desert`, `irons_spellbooks` uniques, `malum` uniques, `wom:blackstar`, `aether:pig_slayer`, `reliquary:mercy_cross`, `enigmaticlegacyplus:ender_slayer`).

### Agent 2 — Quests, Bosses & Gating (`nf21/quests-and-gating`)
- **AStages Gear Gating:** Gate `110` weapons (§1.1) and `74` armors (§1.2) not covered by `02*.js` (especially **`ars_elemental` 32 light/heavy armor pieces**, `cataclysm_spellbooks:nameless_sorcerer_*`, `cataclysm:monstrous_helm`/`azure_sea_shield`/`black_steel_targe`, `irons_spellbooks` melee uniques & `wizard_helmet_hat`, `malum` boss weapons, `eternal_starlight` weapons, `deep_aether:blade_of_luck`/`magnetic_staff`, `enigmaticlegacyplus:astral_spear`/`evil_dagger`, `mowziesmobs` masks/geomancer set, `scguns` respirators/helmets).
- **Boss Coverage:** Verify `04*` / `06*` boss coin & stage reward coverage for `1` uncovered canonical boss(es): `eternal_starlight:solar_creeper`.
- **Compendium Representation:** Confirm whether weapon/armor Compendium chapters want cards for currently unrepresented combat mods (§1).

### Agent 3 — Skill Tree, Economy & Loot (`nf21/skills-and-economy`)
- **[CRITICAL] Fix Broken Hard Tag IDs (§6.2A — `2`):** Remove invalid `caverns_and_chasms:copper_ore` & `caverns_and_chasms:deepslate_copper_ore` from `pack/kubejs/data/synota/tags/block/mining_xp_ores.json` (bare unknown IDs cause `#synota:mining_xp_ores` to fail loading!).
- **100% `#synota:hearty_meals` Coverage:** Add the `80` missing prepared meals/pies/stews/sandwiches/jams/drinks from §5.1 across `18` mods (and review `48` optional single-ingredient cooked foods in §5.2) to `pack/kubejs/data/synota/tags/item/hearty_meals.json`.
- **Biome Tier Coverage & Dead ID Cleanup:** Map `6` unmapped biomes (§3.3: `ars_elemental:vexing_caves`, `biomeswevegone:pale_bog`, `deep_aether:overgrown_cloud`/`sacred_lands`, `terralith:deep_warm_ocean`, `compactmachines:machine`) into `biome_tier_0..4.json` and prune stale optional `tectonic:*` / legacy `terralith:*` IDs (§6.2B).
- **Loot Table Tier Mapping & Leak Sanitization (`06_loot_balance.js`):** Map `15` standalone structure chest namespaces (§4.1: `betterdungeons`, `betterdeserttemples`, `betterfortresses`, `betterstrongholds`, `artifacts`, `irons_spellbooks`, `aether`, `deep_aether`, `incendium`, `terralith`, `biomeswevegone`, `bosses_of_mass_destruction`, `supplementaries`, `yungsextras`) + remaining `nova_structures:chests/*` in `synotaGetStructureLootTier`, closing **`43` un-sanitized (`sTier=0`) chest tables containing raw T3–4 items** (§4.2). Also add `28` unclassified weapons (§1.6) to `08_perk_subcategory_tags.js`.

### Agent 4 — Mod Integration & Cross-Mod Polish (`nf21/mod-integration`)
- **[CRITICAL] `Reliquary` Alkahestry Tome Exploit Guard:** Remove or disable `reliquary:alkahestry_crafting` duplication recipes (`event.remove({ type: 'reliquary:alkahestry_crafting' })`) in `05_compat_wave4_additions.js` (§2.2 — `8` high-value duplication recipes including Diamond/Emerald/Gold/Iron/Nether Star for cheap Redstone/Glowstone are live!).
- **[CRITICAL] `Carry On` Tile & Boss Hardening (`pack/config/carryon-common.toml`):** Migrate `2` `#forge:` tags → `#c:relocation_not_supported` / `#c:immovable`, remove `12` dropped 1.20.1 entries, add `1` missing boss (`irons_spellbooks:fire_boss`), blacklist vanilla anvils (`minecraft:anvil`, `chipped_anvil`, `damaged_anvil` for `easyanvils` stateful NBT), and blacklist `19` Wave 4–5/tech/magic namespaces (§2.4: `compactmachines:*`, `functionalstorage:*`, `apothic_enchanting:*`, `tradingpost:*`, `brewinandchewin:*`, `scguns:*`, `irons_jewelry:*`, `oritech:*`, `modern_industrialization:*`, `productivemetalworks:*`, `fluxnetworks:*`, `justdirethings:*`, `evilcraft:*`, `malum:*`, `naturesaura:*`, `forbidden_arcanus:*`, `reliquary:*`, `ars_additions:*`, `ars_ocultas:*`).
- **Epic Fight Melee Capabilities:** Add missing `capabilities/weapons/*.json` for high-priority modded melee weapons in §1.5 (`282` total candidates — focus on flagship boss/tier weapons across `aether`, `deep_aether`, `cataclysm`, `cataclysm_spellbooks`, `irons_spellbooks`, `block_factorys_bosses`, `born_in_chaos_v1`, `eternal_starlight`, `enigmaticlegacyplus`, `evilcraft`, `malum`, `mowziesmobs`, `oritech`, `modern_industrialization`, `justdirethings`).
- **Biome Tag Expansions & Dead ID Cleanup:** Expand `33` vanilla-only modded structure tags (§3.6 — e.g. `hexerei:nature_coven`/`owl_post_office`, `scguns:asgharian_tower`, `cataclysm:amethyst_nest`/`sunken_city`, `block_factorys_bosses:kraken_ship`, `dungeons_arise:aviary`→Nullscape) and `6` vanilla-only mob spawns (§3.7 — `scguns:hornlin`/`zombified_hornlin`, `wom:evil_skeleton`/`lupus_rex`/`saulomonk`, `caverns_and_chasms:glare`), clean `1` real `#forge:` remnants (§3.5 — notably `nova_structures:collections/icy` + YUNG's legacy `forge/biome_modifier/`), and prune stale `tectonic:*` / `terralith:skylands` / `terralith:cave/crystal_caves` entries from KubeJS biome tags (§6.2B).

### Agent 5 — Visual Overhaul & Performance (`nf21/visuals-and-perf`)
- **ATMOSPHERICS `biome_fog.json` Coverage:** Add tuned fog presets for `45` missing biomes in `pack/config/ambientfog/biome_fog.json` (§3.4 — notably `deep_aether` 11 biomes, `eternal_starlight` 23 biomes, `ars_elemental` 5 biomes, `ars_nouveau:archwood_forest`, `biomeswevegone:pale_bog`, `evilcraft:degraded`, `hexerei:willow_swamp`, `streamsreflowing:stream`, `terralith:deep_warm_ocean`).
- **[HIGH] Duplicate `.pw.toml` Manifest Cleanup (§6.4):** Deduplicate `OctoLib-NEOFORGE-0.6.3.3-1.21.jar` (octolib.pw.toml + shatterbyte-lib.pw.toml) and run `packwiz refresh` (`pack/mods/`).

### Agent 6 — `synota_oracle` / Verity (`nf21/synota-oracle`)
- After Step 6B merges and `scripts/generate_kb.py` refreshes `docs/MODPACK_GUIDE_AND_VERITY_KB.md`, re-run `pytest oracle-service/tests/test_oracle_service.py -v` and trigger `POST /v1/reindex` on `LXC 133:8787`.
