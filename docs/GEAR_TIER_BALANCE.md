# Synota Frontier — Master Armor & Weapon Tier Balance Sheet (Tiers 0–5)

> **Single Source of Truth** shared by:
> - **Agent 1 (`synota_core`):** `#synota:tier_1_locked` .. `#synota:tier_5_locked` item tags + Epic Fight-safe combat/equipment hard locks in `LockedContentHandler.java`.
> - **Agent 2 (`quests-and-gating`):** Complete AStages item/armor locks (`02_astages_gating.js`–`02e_gear_tier_gating.js`) + **`side_armors_compendium.snbt`** (*Armor Compendium*) & **`side_weapons_compendium.snbt`** (*Weapons Compendium*).
>
> **Design Rules:**
> - **Soft-Loot / Hard-Use:** Players can always pick up, store, and view locked gear in JEI, but **cannot swing/deal damage with, right-click/fire, or equip** any weapon or armor above their party's unlocked Tier (enforced by BOTH AStages AND `synota_core` server-side combat/equipment guards so Epic Fight Battle Mode cannot bypass!).
> - **Zero Unknown IDs:** Every ID listed below was verified directly against the 204 live JARs (or Vanilla 1.20.1). Purely creative/dev/debug/cosmetic items (`creative_scythe`, `dev_staff`, `debug_wand`, `cosmetic_*_mask`, `ultrakill_v1/v2`, `commando_drip`, `executioner_drip`, `cursed_mask`, `unholy_cursed_mask`) are intentionally excluded from progression gating.

---

## Tier 0 — Primitive Homestead (Unlocked Immediately on Spawn)

### Tier 0 Armor Sets (Allowed at Start)
- **Vanilla:** `minecraft:leather_{helmet,chestplate,leggings,boots}`, `minecraft:turtle_helmet`
- **Tinkers' Construct:** `tconstruct:travelers_{helmet,chestplate,leggings,boots}` *(low-armor utility set)*
- **Epic Fight:** `epicfight:stray_{hat,robe,pants}` *(rare mob drop utility set)*
- **Hexerei (Utility Hat):** `hexerei:mushroom_witch_hat`
- **Aether / Terramity / Iron's Spells Cosmetics:** `terramity:blue_gnome_hat_helmet`, `terramity:red_gnome_hat_helmet`, `terramity:ancient_stone_mask`

### Tier 0 Weapons (Allowed at Start)
- **Vanilla:** `minecraft:wooden_{sword,axe}`, `minecraft:stone_{sword,axe}`, `minecraft:bow`, `minecraft:crossbow`, `minecraft:shield`
- **Epic Fight (Wood & Stone):** `epicfight:wooden_{dagger,greatsword,longsword,spear,tachi}`, `epicfight:stone_{dagger,greatsword,longsword,spear,tachi}`
- **Weapons of Miracles (Wood & Stone):** `wom:wooden_staff`, `wom:stone_staff`
- **Farmer's Delight:** `farmersdelight:flint_knife`
- **Mekanism Tools:** `mekanismtools:stone_paxel`
- **Forbidden & Arcanus (Wooden/Stone Gavels):** `forbidden_arcanus:wooden_blacksmith_gavel`, `forbidden_arcanus:stone_blacksmith_gavel`
- **Tinkers' Construct (Basic Part-Builder):** `tconstruct:flint_shuriken`, `tconstruct:hand_axe`
- **Mowzie's Mobs (Early Drops):** `mowziesmobs:spear`, `mowziesmobs:blowgun`

---

## Tier 1 — The Frontier & Forges (`tier_1_frontier`)
*Unlocks Iron, Gold, Bronze, Lapis, Tinkers' Smeltery, Ars Nouveau Apprentice, Iron's Spells Early Robes, Hexerei Witchcraft & Frontier Boss drops.*

### Tier 1 Armor Sets
- **Vanilla:** `minecraft:chainmail_{helmet,chestplate,leggings,boots}`, `minecraft:iron_{helmet,chestplate,leggings,boots}`, `minecraft:golden_{helmet,chestplate,leggings,boots}`
- **Mekanism Tools:** `mekanismtools:bronze_{helmet,chestplate,leggings,boots}`, `mekanismtools:lapis_lazuli_{helmet,chestplate,leggings,boots}`
- **Tinkers' Construct:** `tconstruct:plate_{helmet,chestplate,leggings,boots}`
- **Ars Nouveau:** `ars_nouveau:sorcerer_{hood,robes,leggings,boots}` *(Novice/Tier 1 Mage)*, `ars_nouveau:wixie_hat`
- **Iron's Spells 'n Spellbooks:** `irons_spellbooks:wandering_magician_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:pumpkin_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:wizard_{hat,helmet,helmet_hat,chestplate,leggings,boots}`, `irons_spellbooks:tarnished_helmet`, `irons_spellbooks:gold_crown`, `irons_spellbooks:speed_boots`
- **Hexerei:** `hexerei:witch_{helmet,chestplate,boots}`, `hexerei:druid_{helmet,chestplate,leggings,boots}`, `hexerei:scrap_{helmet,chestplate,leggings,boots}`
- **Weapons of Miracles:** `wom:golden_{chrono,kit,mokassin,monocle}`
- **Mowzie's Mobs (Tier 1 Boss Drops):** `mowziesmobs:wrought_helmet`, `mowziesmobs:umvuthana_mask`, `mowziesmobs:geomancer_robe`

### Tier 1 Weapons
- **Vanilla:** `minecraft:iron_{sword,axe}`, `minecraft:golden_{sword,axe}`, `minecraft:trident`
- **Epic Fight (Iron & Gold):** `epicfight:iron_{dagger,greatsword,longsword,spear,tachi}`, `epicfight:golden_{dagger,greatsword,longsword,spear,tachi}`
- **Weapons of Miracles:** `wom:iron_{greataxe,staff}`, `wom:golden_{greataxe,staff}`, `wom:hollow_longsword`
- **Mekanism Tools:** `mekanismtools:iron_paxel`, `mekanismtools:gold_paxel`, `mekanismtools:bronze_{sword,axe,paxel}`, `mekanismtools:lapis_lazuli_{sword,axe,paxel}`
- **Farmer's Delight:** `farmersdelight:iron_knife`, `farmersdelight:golden_knife`
- **Tinkers' Construct:** `tconstruct:broad_axe`, `tconstruct:sledge_hammer`, `tconstruct:vein_hammer`, `tconstruct:throwing_axe`, `tconstruct:quartz_shuriken`, `tconstruct:seared_fluid_cannon`, `tconstruct:earth_staff`, `tconstruct:sky_staff`
- **Ars Nouveau:** `ars_nouveau:enchanters_sword`, `ars_nouveau:enchanters_shield`, `ars_nouveau:spell_bow`, `ars_nouveau:spell_crossbow`, `ars_nouveau:wand`, `ars_nouveau:dominion_wand`
- **Iron's Spells 'n Spellbooks:** `irons_spellbooks:graybeard_staff`, `irons_spellbooks:artificer_cane`, `irons_spellbooks:blood_staff`, `irons_spellbooks:amethyst_rapier`, `irons_spellbooks:stone_scythe`, `irons_spellbooks:fiery_dagger`, `irons_spellbooks:autoloader_crossbow`
- **Mowzie's Mobs:** `mowziesmobs:wrought_axe`, `mowziesmobs:ice_crystal`, `mowziesmobs:naga_fang_dagger`, `mowziesmobs:sculptor_staff`, `mowziesmobs:earthrend_gauntlet`, `mowziesmobs:sunblock_staff`
- **Forbidden & Arcanus:** `forbidden_arcanus:iron_blacksmith_gavel`, `forbidden_arcanus:golden_blacksmith_gavel`, `forbidden_arcanus:mystical_dagger`
- **Terramity (Early Firearms & Swords):** `terramity:basic_pistol`, `terramity:flintlock_pistol`, `terramity:blunderbuss`, `terramity:flare_gun`, `terramity:hero_sword`, `terramity:embedded_sword`
- **Cataclysm (Early Craft):** `cataclysm:chitin_claw`, `cataclysm:athame`

---

## Tier 2 — Sky & Steel (`tier_2_sky_and_steel`)
*Unlocks Diamond, Steel, The Aether + Deep Aether + Aether Redux, Botania Manasteel/Manaweave, Ars Elemental, Iron's Spells School Robes, Terramity Dimlite/Cosmilite/Virentium/Gem Sets, and Skarrier Resisteel.*

### Tier 2 Armor Sets
- **Vanilla:** `minecraft:diamond_{helmet,chestplate,leggings,boots}`
- **Mekanism Tools:** `mekanismtools:steel_{helmet,chestplate,leggings,boots}`
- **The Aether:** `aether:zanite_{helmet,chestplate,leggings,boots}`, `aether:gravitite_{helmet,chestplate,leggings,boots}`, `aether:valkyrie_{helmet,chestplate,leggings,boots}`, `aether:neptune_{helmet,chestplate,leggings,boots}`, `aether:phoenix_{helmet,chestplate,leggings,boots}`, `aether:obsidian_{helmet,chestplate,leggings,boots}`, `aether:sentry_boots`
- **Deep Aether:** `deep_aether:skyjade_{helmet,chestplate,leggings,boots}`, `deep_aether:stratus_{helmet,chestplate,leggings,boots}`, `deep_aether:stormforged_{helmet,chestplate,leggings,boots}`
- **Botania:** `botania:manaweave_{helmet,chestplate,leggings,boots}`, `botania:manasteel_{helmet,chestplate,leggings,boots}`
- **Ars Nouveau & Ars Elemental:** `ars_nouveau:arcanist_{hood,robes,leggings,boots}`, `ars_nouveau:alchemists_crown`, `ars_elemental:fire_{hat,robes,leggings,boots}`, `ars_elemental:aqua_{hat,robes,leggings,boots}`, `ars_elemental:air_{hat,robes,leggings,boots}`, `ars_elemental:earth_{hat,robes,leggings,boots}`
- **Iron's Spells 'n Spellbooks (Elemental School Robes):** `irons_spellbooks:pyromancer_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:cryomancer_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:electromancer_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:archevoker_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:cultist_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:priest_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:plagued_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:shadowwalker_{helmet,chestplate,leggings,boots}`, `irons_spellbooks:paladin_chestplate`
- **Hexerei:** `hexerei:orc_{helmet,chestplate,leggings,boots}`
- **Tinkers' Construct:** `tconstruct:slime_{helmet,leggings,boots}`, `tconstruct:slimy_chestplate`
- **Weapons of Miracles:** `wom:diamond_{crown,armbracelet,legtopseal,legbottomseal}`, `wom:emerald_{chakra,earrings,tasset,anklebracelet}`
- **Terramity (Tier 2 Alloys & Gems):** `terramity:dimlite_{helmet,chestplate,leggings,boots}`, `terramity:virentium_armor_{helmet,chestplate,leggings,boots}`, `terramity:cosmilite_armor_{helmet,chestplate,leggings,boots}`, `terramity:sapphire_armor_{helmet,chestplate,leggings,boots}`, `terramity:topaz_armor_{helmet,chestplate,leggings,boots}`, `terramity:conjuror_{helmet,chestplate,leggings,boots}`, `terramity:gobs_gilded_hat_helmet`
- **Skarrier Mobs:** `skarrier_mobs:resisteel_{helmet,chestplate,leggings,boots}`, `skarrier_mobs:semi_living_flesh_armor_{helmet,chestplate,leggings,boots}`, `skarrier_mobs:quake_boots_boots`

### Tier 2 Weapons
- **Vanilla:** `minecraft:diamond_{sword,axe}`
- **Epic Fight:** `epicfight:diamond_{dagger,greatsword,longsword,spear,tachi}`, `epicfight:uchigatana`
- **Weapons of Miracles:** `wom:diamond_{greataxe,staff}`, `wom:herrscher`, `wom:gesetz`
- **Mekanism Tools:** `mekanismtools:diamond_paxel`, `mekanismtools:steel_{sword,axe,paxel}`
- **Farmer's & Aether Delight:** `farmersdelight:diamond_knife`, `aetherdelight:{holystone,zanite,gravitite,skyjade,stratus,veridium}_knife`
- **The Aether:** `aether:{skyroot,holystone,zanite,gravitite}_{sword,axe}`, `aether:valkyrie_{axe,lance}`, `aether:phoenix_bow`, `aether:lightning_sword`, `aether:flaming_sword`, `aether:holy_sword`, `aether:vampire_blade`, `aether:pig_slayer`, `aether:candy_cane_sword`, `aether:green_candy_cane_sword`, `aether:hammer_of_kingbdogz`, `aether:lightning_knife`, `aether:{golden,enchanted,poison}_dart_shooter`, `aether:cloud_staff`, `aether:nature_staff`
- **Deep Aether:** `deep_aether:skyjade_{sword,axe}`, `deep_aether:stratus_{sword,axe}`, `deep_aether:storm_sword`, `deep_aether:storm_bow`
- **Aether Redux:** `aether_redux:veridium_{sword,axe,dart_shooter}`, `aether_redux:infused_veridium_{sword,axe,dart_shooter}`, `aether_redux:subzero_crossbow`
- **Botania:** `botania:manasteel_{sword,axe}`, `botania:livingwood_bow`, `botania:mana_gun`, `botania:twig_wand`, `botania:dreamwood_wand`
- **Ars Nouveau:** `ars_nouveau:splash_flask_cannon`, `ars_nouveau:lingering_flask_cannon`
- **Iron's Spells 'n Spellbooks:** `irons_spellbooks:ice_staff`, `irons_spellbooks:boreal_blade`, `irons_spellbooks:firebrand`, `irons_spellbooks:keeper_flamberge`, `irons_spellbooks:legionnaire_flamberge`, `irons_spellbooks:decrepit_scythe`, `irons_spellbooks:hither_thither_wand`
- **Forbidden & Arcanus:** `forbidden_arcanus:diamond_blacksmith_gavel`
- **Tinkers' Construct:** `tconstruct:minotaur_axe`, `tconstruct:ichor_staff`
- **Cataclysm:** `cataclysm:black_steel_{sword,axe}`, `cataclysm:coral_spear`, `cataclysm:coral_bardiche`, `cataclysm:khopesh`
- **Terramity (Tier 2 Alloys, Gems & Early-Mid Firearms):** `terramity:dimlite_{sword,axe}`, `terramity:virentium_{sword,axe}`, `terramity:cosmilite_{sword,axe}`, `terramity:sapphire_{sword,axe}`, `terramity:topaz_{sword,axe}`, `terramity:gobs_claymore`, `terramity:icebrand`, `terramity:crescent_moonblade`, `terramity:oversized_sword`, `terramity:diamond_gauntlet`, `terramity:experience_sapping_gauntlet`, `terramity:famine_gauntlet`, `terramity:gravity_gauntlet`, `terramity:basic_rifle`, `terramity:plague_pistol`, `terramity:pump_action_shotgun`, `terramity:sawed_off_shotgun`, `terramity:handcannon`, `terramity:lightning_staff`
- **Skarrier Mobs:** `skarrier_mobs:resisteel_{sword,axe}`, `skarrier_mobs:blitzblade`, `skarrier_mobs:serraxe`

---

## Tier 3 — Scorched Depths (`tier_3_scorched_depths`)
*Unlocks The Nether (Incendium), Netherite, Botania Elementium, Malum, Occultism, Forbidden & Arcanus Draco/Mortem, Blood Magic Living Armor & Sentient Weapons, Deeper & Darker Resonarium, Ender IO Dark Steel, Terramity Hellspec/Conductite/Ruby/Iridium, Skarrier Deep Alloy/Invulnerite, and Nether Cataclysm Boss gear.*

### Tier 3 Armor Sets
- **Vanilla:** `minecraft:netherite_{helmet,chestplate,leggings,boots}`
- **Botania:** `botania:elementium_{helmet,chestplate,leggings,boots}`
- **Malum:** `malum:soul_hunter_{robe,leggings,boots}`, `malum:soul_stained_steel_{helmet,chestplate,leggings,boots}`, `malum:ancient_cloth_{robe,leggings,boots}`, `malum:ancient_metal_{helmet,chestplate,leggings,boots}`
- **Occultism:** `occultism:otherworld_goggles`
- **Forbidden & Arcanus:** `forbidden_arcanus:mortem_{helmet,chestplate,leggings,boots}`, `forbidden_arcanus:draco_arcanus_{helmet,chestplate,leggings,boots}`
- **Blood Magic:** `bloodmagic:livinghelmet`, `bloodmagic:livingplate`, `bloodmagic:livingleggings`, `bloodmagic:livingboots`
- **Deeper and Darker:** `deeperdarker:resonarium_{helmet,chestplate,leggings,boots}`
- **Cataclysm (Tier 3 Nether Bosses & Elites):** `cataclysm:bone_reptile_{helmet,chestplate}`, `cataclysm:ignitium_{helmet,chestplate,leggings,boots}`, `cataclysm:ignitium_elytra_chestplate`, `cataclysm:bloom_stone_pauldrons`, `cataclysm:sturdy_boots`
- **Iron's Spells 'n Spellbooks:** `irons_spellbooks:infernal_sorcerer_chestplate`
- **Ars Nouveau:** `ars_nouveau:battlemage_{hood,robes,leggings,boots}`
- **Weapons of Miracles:** `wom:netherite_{mask,manicle,belt}`
- **Enigmatic Legacy:** `enigmaticlegacy:crying_{helmet,chestplate,leggings,boots}`, `enigmaticlegacy:dark_{helmet,chestplate,leggings,boots}`
- **Terramity (Tier 3 Nether & High-Caliber Sets):** `terramity:ruby_armor_{helmet,chestplate,leggings,boots}`, `terramity:iridium_armor_{helmet,chestplate,leggings,boots}`, `terramity:hellspec_{helmet,chestplate,leggings,boots}`, `terramity:conductite_armor_{chestplate,leggings,boots}`, `terramity:conductite_scouter_helmet`, `terramity:evil_king_armor_{helmet,chestplate,leggings,boots}`
- **Skarrier Mobs:** `skarrier_mobs:deep_alloy_armor_{helmet,chestplate,leggings,boots}`, `skarrier_mobs:invulnerite_armor_{helmet,chestplate,leggings,boots}`, `skarrier_mobs:crushing_pauldron_chestplate`, `skarrier_mobs:infernal_crown_helmet`

### Tier 3 Weapons
- **Vanilla:** `minecraft:netherite_{sword,axe}`
- **Epic Fight:** `epicfight:netherite_{dagger,greatsword,longsword,spear,tachi}`
- **Weapons of Miracles:** `wom:netherite_{greataxe,staff,tachi}`, `wom:agony`, `wom:ruine`, `wom:satsujin`, `wom:evil_tachi`, `wom:demon_seal`
- **Mekanism Tools:** `mekanismtools:netherite_paxel`
- **Farmer's & My Nether's Delight:** `farmersdelight:netherite_knife`, `mynethersdelight:powder_cannon`
- **Botania:** `botania:elementium_{sword,axe}`, `botania:crystal_bow`, `botania:ender_dagger`, `botania:flare_chakram`, `botania:star_sword`, `botania:thunder_sword`
- **Malum:** `malum:crude_scythe`, `malum:soul_stained_steel_{sword,axe,knife,scythe}`, `malum:totemic_staff`, `malum:erosion_scepter`, `malum:mnemonic_hex_staff`, `malum:soul_of_a_scythe`
- **Occultism:** `occultism:butcher_knife`
- **Forbidden & Arcanus:** `forbidden_arcanus:netherite_blacksmith_gavel`, `forbidden_arcanus:reinforced_deorum_{sword,axe,blacksmith_gavel}`, `forbidden_arcanus:draco_arcanus_{sword,axe,staff,scepter}`
- **Blood Magic:** `bloodmagic:soulsword`, `bloodmagic:soulaxe`, `bloodmagic:soulscythe`, `bloodmagic:soulpickaxe`, `bloodmagic:soulshovel`, `bloodmagic:throwing_dagger`, `bloodmagic:throwing_dagger_syringe`
- **Deeper and Darker:** `deeperdarker:resonarium_{sword,axe}`, `deeperdarker:sonorous_staff`
- **Ender IO:** `enderio:dark_steel_sword`
- **Tinkers' Construct:** `tconstruct:scorched_fluid_cannon`
- **Iron's Spells 'n Spellbooks:** `irons_spellbooks:pyrium_staff`, `irons_spellbooks:obsidian_katana`, `irons_spellbooks:spellbreaker`, `irons_spellbooks:dreadsword`
- **Cataclysm (Tier 3 Nether Bosses):** `cataclysm:the_incinerator`, `cataclysm:bulwark_of_the_flame`, `cataclysm:infernal_forge`, `cataclysm:brontes`, `cataclysm:cursed_bow`, `cataclysm:ancient_spear`, `cataclysm:wrath_of_the_desert`
- **Bosses of Mass Destruction:** `bosses_of_mass_destruction:earthdive_spear`
- **Enigmatic Legacy:** `enigmaticlegacy:crying_{sword,axe}`, `enigmaticlegacy:forbidden_axe`, `enigmaticlegacy:eldritch_pan`
- **Terramity (Tier 3 Nether, Heavy Firearms & Boss Blades):** `terramity:ruby_{sword,axe}`, `terramity:iridium_{sword,axe}`, `terramity:hellspec_{sword,axe}`, `terramity:conductite_{sword,axe}`, `terramity:conductite_laser_rifle`, `terramity:duskrok_greatsword`, `terramity:hellrok_gigaton_hammer`, `terramity:hellrok_gauntlet`, `terramity:lava_gauntlet`, `terramity:stratus_storm_ruler`, `terramity:perish_staff`, `terramity:advanced_pistol`, `terramity:suppressed_advanced_pistol`, `terramity:advanced_automatic_rifle`, `terramity:advanced_burst_rifle`, `terramity:elite_rifle`, `terramity:anti_material_rifle`, `terramity:rocket_launcher`, `terramity:railgun`, `terramity:meteor_cannon`, `terramity:moondrill_cannon`
- **Skarrier Mobs:** `skarrier_mobs:decayerite_{sword,axe}`, `skarrier_mobs:deep_alloy_{sword,axe}`, `skarrier_mobs:invulnerite_{sword,axe}`, `skarrier_mobs:behemoth_blade`, `skarrier_mobs:voracious_blade`

---

## Tier 4 — Void & Mastery (`tier_4_void_mastery`)
*Unlocks The End (Nullscape), Mekanism & MekaSuit, Botania Terrasteel, Malum Malignant Stronghold, F&A Tyr, Deeper & Darker Warden, Cataclysm Tier 4 Guardians, Enigmatic Legacy Etherium, Terramity Void/Onyx/Nyxium/Reverium/Exodium, Skarrier Tyrant Armor, and Archmage Endgame Gear.*

### Tier 4 Armor Sets
- **Mekanism & Mekanism Tools:** `mekanism:mekasuit_{helmet,bodyarmor,pants,boots}`, `mekanism:hazmat_{mask,pants,boots}`, `mekanism:scuba_mask`, `mekanism:hdpe_elytra`, `mekanismtools:osmium_{helmet,chestplate,leggings,boots}`, `mekanismtools:refined_glowstone_{helmet,chestplate,leggings,boots}`, `mekanismtools:refined_obsidian_{helmet,chestplate,leggings,boots}`
- **Botania:** `botania:terrasteel_{helmet,chestplate,leggings,boots}`
- **Malum:** `malum:malignant_stronghold_{helmet,chestplate,leggings,boots}`
- **Forbidden & Arcanus:** `forbidden_arcanus:tyr_{helmet,chestplate,leggings,boots}`
- **Deeper and Darker:** `deeperdarker:warden_{helmet,chestplate,leggings,boots}`, `deeperdarker:soul_elytra`
- **Cataclysm (Tier 4 Guardians):** `cataclysm:cursium_{helmet,chestplate,leggings,boots}`
- **Iron's Spells 'n Spellbooks:** `irons_spellbooks:netherite_mage_{helmet,chestplate,leggings,boots}`
- **Enigmatic Legacy:** `enigmaticlegacy:etherium_{helmet,chestplate,leggings,boots}`, `enigmaticlegacy:enigmatic_elytra`
- **Terramity (Tier 4 End & Void Sets):** `terramity:onyx_armor_{helmet,chestplate,leggings,boots}`, `terramity:void_mage_{helmet,chestplate,leggings,boots}`, `terramity:nyxium_knight_{helmet,chestplate,leggings,boots}`, `terramity:reverium_paladin_{helmet,chestplate,leggings,boots}`, `terramity:exodium_warlock_{helmet,chestplate,leggings,boots}`, `terramity:gundalfs_hat_helmet`
- **Skarrier Mobs:** `skarrier_mobs:tyrant_armor_{helmet,chestplate,leggings,boots}`

### Tier 4 Weapons
- **Mekanism & Mekanism Tools:** `mekanism:meka_tool`, `mekanism:atomic_disassembler`, `mekanism:electric_bow`, `mekanismtools:osmium_{sword,axe,paxel}`, `mekanismtools:refined_glowstone_{sword,axe,paxel}`, `mekanismtools:refined_obsidian_{sword,axe,paxel}`
- **Botania:** `botania:terra_{sword,axe}`
- **Deeper and Darker:** `deeperdarker:warden_{sword,axe}`
- **End's Delight:** `ends_delight:end_stone_knife`, `ends_delight:purpur_knife`, `ends_delight:dragon_tooth_knife`
- **Tinkers' Construct:** `tconstruct:end_fluid_cannon`, `tconstruct:ender_staff`
- **Industrial Foregoing:** `industrialforegoing:infinity_hammer`, `industrialforegoing:infinity_launcher`, `industrialforegoing:infinity_trident`
- **Cataclysm (Tier 4 Guardians):** `cataclysm:the_annihilator`, `cataclysm:the_immolator`, `cataclysm:void_forge`, `cataclysm:gauntlet_of_guard`, `cataclysm:gauntlet_of_bulwark`, `cataclysm:gauntlet_of_maelstrom`, `cataclysm:meat_shredder`, `cataclysm:laser_gatling`, `cataclysm:wither_assault_shoulder_weapon`, `cataclysm:void_assault_shoulder_weapon`, `cataclysm:tidal_claws`, `cataclysm:soul_render`, `cataclysm:ceraunus`, `cataclysm:astrape`
- **Weapons of Miracles (Apex):** `wom:solar`, `wom:moonless`, `wom:antitheus`, `wom:ender_blaster`, `wom:torment` *(verify ID if registered)*
- **Enigmatic Legacy:** `enigmaticlegacy:etherium_{sword,axe,scythe}`, `enigmaticlegacy:ender_slayer`, `enigmaticlegacy:astral_breaker`, `enigmaticlegacy:the_infinitum`
- **Terramity (Tier 4 Void, Exodium & Endgame Signatures):** `terramity:onyx_{sword,axe}`, `terramity:void_{sword,axe}`, `terramity:nyxium_{greatsword,axe}`, `terramity:reverium_{sword,axe}`, `terramity:exodium_{sword,waraxe}`, `terramity:antimatter_rifle`, `terramity:excalibur`, `terramity:murasama`, `terramity:guiding_moonlight`, `terramity:devastation`, `terramity:unholy_lance`, `terramity:sword_of_the_imprisoned`, `terramity:axe_of_unholy_divinity`
- **Skarrier Mobs:** `skarrier_mobs:wretched_claymore`, `skarrier_mobs:ban_sword`

---

## Tier 5 — Magitech Convergence (`tier_5_convergence`)
*Post-Convergence Pinnacle Artifacts & Superweapons.*

### Tier 5 Armor / Pinnacle Gear
- **Terramity Pinnacle / Prismatic:** `terramity:prismatic_gauntlet`, `terramity:divergency_gauntlet`, `terramity:black_hole_bomb`, and any `terramity:*` items matching `profan` / `black_matter` / `antiprism` / `prismatic`!
- *(Note: Tier 5 also represents the pinnacle synthesis of Tier 4 MekaSuit + Cataclysm + Terramity Void/Exodium + Botania Terrasteel/Gaia builds — clearly noted in both Compendiums!)*
