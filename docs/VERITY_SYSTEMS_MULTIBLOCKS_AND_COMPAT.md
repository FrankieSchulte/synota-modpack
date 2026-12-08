# Synota 2.0 — Verity Complete Systems, Events, Biomes, Multiblocks & Cross-Mod Reference

This curated player-facing reference grounds **Verity** (`synota_oracle`) on all NeoForge 1.21.1 gameplay systems, chat messages, world events, biome tier rules, weapon DPS curves, Lootr loot & rarity rules, multiblock construction, and cross-mod compatibility bridges.

---

## 1. World Events, Co-op Mechanics & Safety Rules

### 1.1 Tier 0 Peaceful Homestead Law (Zero Natural Hostile Spawns)
- **Zero Natural Hostile Mobs in Tier 0:** `synota_core` (`BiomeMobScalingHandler`) blocks all natural, chunk-generation, patrol, reinforcement, event, and jockey hostile mob spawns (`Enemy` and `MobCategory.MONSTER`) in **Tier 0** biomes — including **Allium Shrubland / Allium Fields** (`biomeswevegone:allium_shrubland`), Plains, Cherry Grove, Meadows, Rivers, Beaches, Shallow Oceans, Coral Reefs, and Compact Machines pocket rooms.
- **Peaceful Tier 0 Waters:** Aggressive Hybrid Aquatic predators (Bull, Great White, Hammerhead, Sand Tiger, Thresher, Tiger, Goblin, and Frilled Sharks, Box Jellyfish, Moray Eels, Barracudas, Piranhas, Viperfish, Anglerfish, Dragonfish, Giant/Colossal Squid) are also blocked in Tier 0 coastal waters.
- **What Still Spawns Normally:** Passive animals, gentle reef fish, villagers, Ars Nouveau familiars/Starbuncles, intentional mob spawners, trial spawners, spawn eggs, commands, deliberate boss summons, and monsters **inside Tier 1+ dungeons/structures** that happen to generate inside a Tier 0 biome (`effectiveTier = max(biomeTier, structureTier)`).
- **Tier 1–5 Mob Scaling:** Natural hostile mobs outside Tier 0 permanently scale to `max(biomeTier, structureTier)`:
  - Tier 1: `+25% HP`, `+15% DMG`
  - Tier 2: `+65% HP`, `+35% DMG`, `+2 Armor`
  - Tier 3: `+125% HP`, `+65% DMG`, `+4 Armor`, `+10% KB Res`
  - Tier 4: `+210% HP`, `+105% DMG`, `+6 Armor`, `+20% KB Res`, `+6% Speed`
  - Tier 5: `+300% HP`, `+150% DMG`, `+8 Armor`, `+30% KB Res`, `+10% Speed`

### 1.2 Scorched Guns Raids, Griefing & Born in Chaos Spawns
- **Scorched Guns Nightly Raids Disabled:** `raidsEnabled = false` in `pack/config/scguns-common.toml` so gun raids never ambush Tier 0 homesteads. Explosive block removal, glass breaking, fire spread, and beam mining are all disabled (`false`) to keep claimed co-op bases safe.
- **Tiered Modded Spawns:** Scorched Guns hostile mobs are tier-gated via datapack biome modifiers (`redcoat` & `hive` T1–T3; `trauma_unit`, `cog_minion`, `cog_knight`, `sulfurhead`, `dissident` T2–T3; 90 HP `praetor` T3–T4). Cataclysm `amethyst_crab` (200 HP), `koboleton`, and `deepling` spawns strictly exclude Tier 0. Born in Chaos mobs (including `pumpkin_dunce`, `barrel_zombie`, and `seared_spirit`) and Mowzie's Mobs (`naga`, `umvuthana`, `foliaath`, `grottol`) exclude `#synota:biome_tier_0`.

### 1.3 Co-op Boss Scaling, Boss Loot Sharing & Magitech Convergence Ritual
- **Co-op Boss HP Scaling (`BossCoopScalingHandler`):** Boss Max HP scales smoothly when multiple players engage together so group boss fights remain thrilling without solo players hitting bullet sponges.
- **Independent Personal Boss Loot (`CoopBossLootHandler`):** Every teammate who damages a boss (within 5 minutes) or stands alive within 48 blocks when it dies receives their own personal roll of the boss loot table AND an independent **Fateweaver Reroll Token** roll (`T1: 25%`, `T2: 35%`, `T3: 50%`, `T4: 75%`, `T5: 100%`).
- **Magitech Convergence Ritual (Tier 5 Finale):** Combine Tech IV (`synota:tech_proof_t4`) and Magic IV (`synota:magic_proof_t4`) — solo or pooled across teammates — into the **Magitech Convergence Catalyst** (`synota:convergence_catalyst`), then right-click it in open air to trigger the Convergence Ritual and earn the **Frontier Guild Hall of Fame Trophy** (`synota:apex_guild_trophy`).
- **1-Player Sleep & Death Recovery:** Any single player sleeping in a bed skips the night cleanly on multiplayer servers. On death, all items remain permanently safe inside a **Corpse** (check death coordinates with `F7`), key progression Seals & Boss Trophies are **Soulbound**, **PlayerRevive** lets teammates revive downed players before bleed-out, and ATM-banked coins are 100% protected (only unbanked carried coins risk a selective death drop).

---

## 2. Chat Messages, HUD Toasts & Banner Glossary

Players often ask what a chat message, toast notification, or banner means:
- **Disguised Locked Ore Drops Cobblestone / Stone:** If a player mines an ore above their Party Tier (e.g., Diamond in Tier 0–1, Ancient Debris in Tier 0–2, Osmium/Uranium in Tier 0–3), AStages disguises the ore block as host stone/deepslate/netherrack/holystone and drops cobblestone with a chat hint showing the required World Tier.
- **Soft-Loot Locked Item / Armor / Workstation Message:** Players can freely loot, inspect, and store higher-tier items, but trying to equip, swing, fire, cast, or place a locked item displays a chat/actionbar alert stating the exact required World Tier (`tier_1_frontier` through `tier_5_convergence`) and which boss or seal unlocks it.
- **Valheim-Style Biome & Structure Discovery Banners:** Entering a new biome or discovering a landmark structure displays an atmospheric top banner with its region name and recommended **Frontier Tier** (and a red danger indicator on the Tier Crest HUD if the area's tier exceeds your Party Tier).
- **Boss Triumph Global Banner & Chat Broadcast:** Defeating a primary or side boss broadcasts a server-wide Triumph Banner announcing the boss name, slayer(s), and next progression milestone (e.g., `"SUN SPIRIT CONQUERED — Claim Trophy to Unseal The Nether"`).
- **Curios Accessory Slot Unlocked Message (`✦ Frontier Milestone`):** Permanent `+1` Curios Charm slots unlock at **three specific milestones**: Tier 1 → Tier 2 (`synota:frontier_boss_trophy`, `curios_slot_t1`), Tier 2 → Tier 3 (`synota:sun_spirit_trophy`, `curios_slot_t2`), and Tier 4 → Tier 5 (`2x synota:void_guardian_trophy`, `curios_slot_t4`). Tier 3 → Tier 4 (`synota:nether_lord_trophy`) unseals The End and does **not** grant a Curios slot.
- **Quest Market Wallet Auto-Payment & Auto-Change:** Buying items in the FTB Quests Frontier Guild Market automatically draws coins directly from your equipped Lightman's Currency Wallet (or inventory) and refunds exact change in smaller coins — no manual stack splitting needed.
- **Shipping Bin Morning Payout Message:** Placing sellable crops, cooked meals, alloys, or repeat boss trophies into a Shipping Bin pays out Terraria-standard coins overnight at dawn with a chat summary (boosted by Farming & Mining Life Skill sell multipliers).
- **Co-op Downed Alert:** When a teammate enters PlayerRevive downed state, teammates receive a chat alert with coordinates so they can rush in to revive them.
- **Verity Commands & Voice Triggers:** Type `/verity <question>`, `/ask <question>`, start chat with `Verity, ...`, or hold **Right Bracket (`]`)** with Simple Voice Chat to speak directly to Verity (holding `]` automatically mutes proximity voice so talking to Verity will not alert nearby Sculk Sensors or Wardens).

---

## 3. Biomes & Dimensional Tier Breakdown (All 290+ Biomes)

`BiomeTierResolver` reads authoritative **`#synota:biome_tier_0..4`** datapack tags first on both client and server:
- **Tier 0 — Safe Homestead (`#synota:biome_tier_0`, 84 biomes, ZERO natural hostile spawns):** Vanilla Plains, Sunflower Plains, Meadow, Forest, Flower Forest, Birch Forest, Cherry Grove, Taiga, Savanna, River, Beach, Stony Shore, Lush Caves, Grove, Sparse Jungle, Shallow Oceans (`ocean`, `warm_ocean`, `lukewarm_ocean`), **Oh The Biomes We've Gone** pastoral biomes including **Allium Shrubland / Allium Fields** (`biomeswevegone:allium_shrubland`), Rose Fields, Sakura Grove, Orchard, Prairie, Pumpkin Valley, Lush Stacks, **Terralith** Blooming/Sakura/Lavender valleys & oases, **Hybrid Aquatic** sunlit coasts (`coral_reef`, `seagrass_bed`, `tide_pools`, `red_meadow`, `tropical_river`), and **Compact Machines** pocket rooms (`compactmachines:machine`).
- **Tier 1 — The Frontier (`#synota:biome_tier_1`, 94 biomes):** Deserts, Badlands, Swamps, Mangrove Swamps, Jungles, Dark Forests, Dripstone Caves, Cold/Frozen/Deep Oceans (`deep_ocean`, `deep_lukewarm_ocean`, `terralith:deep_warm_ocean`), **Hybrid Aquatic** deep waters (`deep_warm_ocean`, `deep_coral_reef`, `tropical_deep_coral_reef`), Ars Elemental Archwoods, Hexerei Willow Swamps, and rugged Terralith/OTBWG frontier biomes.
- **Tier 2 — Sky & High Peaks (`#synota:biome_tier_2`, 60 biomes):** **The Aether** & **Deep Aether**, jagged/frozen/stony peaks, Terralith Skylands, Glacial/Alpine ridges, Thermal/Frostfire/Deep Caves, and **Hybrid Aquatic** abyssal zones (`trench`, `warm_trench`, `lukewarm_trench`, `cold_trench`, `frozen_trench`, `sulfuric_caves`, plus the Tier 2 `hybrid_aquatic:whale_fall` structure).
- **Tier 3 — Scorched Depths & Starlight (`#synota:biome_tier_3`, 44 biomes):** **The Nether** (Vanilla + **Incendium**), **Eternal Starlight** (all 23 biomes), Overworld **Deep Dark**, Volcanic Crater/Peaks, Caldera, Mantle Caves, and EvilCraft Degraded Wastes.
- **Tier 4 — The Outer Void (`#synota:biome_tier_4`, 10 biomes):** **The End** (Vanilla + **Nullscape** Crystal Peaks, Shadowlands, Void Barrens).
- **Continental Climate Scale Tip:** Tectonic uses `temperature_scale: 0.25` and `continents_scale: 0.18`. Spawn sits inside one continental climate band — use **Nature's Compass**, **Explorer's Compass**, **Small Ships**, wild **Waystones** (every ~512 blocks), and **Cataclysm Boss Eyes** for 2,000–5,000 block expeditions to deserts, tundra, or deep oceans.

---

## 4. Weapons, Est. DPS Bands, Epic Fight & Scorched Guns

### 4.1 Target Combat Est. DPS Bands
Every melee weapon, bow, crossbow, staff, and Scorched Guns firearm is normalized by `CombatBalanceTable` + `GearBalanceHandler` + `WeaponDpsCalculator` and displays live **Est. DPS**, **XP Track**, and **Perk Class** on its tooltip:
- **Tier 0 (Homestead):** `6.0 – 8.5` Est. DPS (Wood/Stone/Flint/Copper, Vanilla Bow `8.1`)
- **Tier 1 (Frontier):** `8.5 – 12.5` Est. DPS (Iron/Bronze/Silver, Early Firearms tuned to `7.5+` floor)
- **Tier 2 (Sky & Steel):** `12.5 – 17.0` Est. DPS (Diamond, Aether/Deep Aether, Steam Chainsaw `12.3`, Mid Firearms)
- **Tier 3 (Scorched Depths):** `17.0 – 22.0` Est. DPS (Netherite, Eternal Starlight, Born in Chaos, Simply Swords T3 Uniques, Incinerator)
- **Tier 4 (Void & Mastery):** `20.0 – 28.0` Est. DPS (Cataclysm Boss Weapons, Mekanism/Oritech/Eclipse Alloy, Extended Industrialization `nano_saber` `25.1` & `ultimate_laser_drill` `21.4`, Tier 4 Firearms)
- **Tier 5 (Convergence Apex):** `28.0+` / Apex (`modern_industrialization:quantum_sword`, `extended_industrialization:nano_quantum_saber`)

### 4.2 Controls & Mechanics
- **Epic Fight (ADAPTIVE Mode):** Epic Fight automatically enters combat mode when swinging a weapon (`switch_mode` is intentionally unbound). Press **`Left Alt`** to Dodge, **`G`** to Lock-On, and **`J`** for the Epic Fight Skill Menu.
- **Scorched Guns (`R` Reload, `Page Down` Attachments):** All 141 firearms automatically scale burst cooldowns, empty-mag reload timers, and per-tier DPS ceilings (with anti-hotbar-swap projectile stamping on `ProjectileEntity`). Gun enchantments (`Trigger Finger`, `Quick Hands`, `Heavy Shot`, `Puncturing`) reflect live on weapon DPS tooltips.
- **Combat Mastery (`K`) — 197 Balanced Perks:** Four tracks (`Melee`, `Ranged`, `Magic`, `Defense`) with 15 evenly distributed subcategories (≥2 Legendaries per archetype, 8+ Legendaries per category). Rerolls via **Fateweaver Reroll Tokens** (`synota:perk_reroll_token`) are completely unweighted.

---

## 5. Lootr Chests, Item Rarities, Loot Beams & Mob Drops

- **Lootr Per-Player Instancing:** Every dungeon/structure chest is instanced per player. Tiered Terraria coins and rare **Fateweaver Reroll Tokens** scale to `max(biomeTier, structureTier)` (`T0: Copper`, `T1: Copper`, `T2: Copper + rare Silver`, `T3: Silver + Copper`, `T4: Silver + rare Gold`, `T5: Silver + Gold`).
- **Trial Chambers & Not Enough Trials:** Trial Vaults remain per-player vanilla Vaults (`2–5S` ominous, `1–3S` luck potion, rare Reroll Tokens) while supply chests use Lootr.
- **Anti-Skip & Fair Structure Caps:** Overworld non-Cataclysm chests never drop Netherite/Ancient Debris. Cumulative raw Diamonds per chest are capped by tier (`T1: 0`, `T2: max 3`, `T3: max 5`, `T4: max 8`), mineral blocks (`iron_block`, `gold_block`, `diamond_block`) are clamped in early tiers, and Overworld sky castles (`heavenly_rider`, `heavenly_challenger`, `heavenly_conqueror`) are balanced as Tier 3 (leaving End-only `aviary` at Tier 4). Previously barren library/utility chests drop modest XP bottles, arcane essence, or copper coins.
- **At-a-Glance Item Rarities (`ItemRarityHandler` + Loot Beams Refork + Legendary Tooltips):**
  - **`COMMON` (White — No Beam Clutter):** Everyday stone, wood, dirt, seeds, basic blocks, Copper Coins.
  - **`UNCOMMON` (Yellow Beam & Name):** Tier 1–2 modded weapons/armor, Diamonds/Emeralds, Silver Coins, Progression Seals, Frontier Mastery Tomes, Small Ships, Fishing Rods, Beachparty wearables.
  - **`RARE` (Aqua Beam & Gilded Border):** Tier 2–3 Boss Gear, Relics & Artifacts, Netherite/Aether/Starlight/Malum/Occultism gear, Gold Coins, Fateweaver Reroll Tokens, Frontier & Sun Spirit Trophies, Skill Books.
  - **`EPIC` (Magenta Beam & Ornate Border):** Tier 4–5 Apex Gear (Cataclysm, Quantum, MekaSuit, Nano Saber, Processing Array, Tesla Tower, Simply Swords T4 Uniques, Orbital Railgun), Nether Lord / Void Guardian / Apex Trophies, Convergence Catalyst, Platinum Coins.

---

## 6. Multi-Block Structures & Assembly Troubleshooting

When a player asks how to build or fix a multi-block structure, consult these exact Synota 2.0 rules:

1. **Productive Metalworks Foundry (Tier 1 Tech):**
   - Hollow rectangular prism (`3×3` up to `9×9` exterior) with solid floor (no missing floor corners) and walls made of Foundry Bricks/Windows; vertical corners are optional.
   - Required blocks on walls: **Foundry Controller**, **Foundry Drain** (with Faucet + Casting Table/Basin below), and **Foundry Tank** filled with Lava or Blazing Blood. Must be fueled and sealed with zero holes in floor/walls.
2. **Oritech Multiblocks (Tier 2–4 Tech):**
   - Place the main Machine Core block first, then right-click with wrench/preview or place **Machine Core** blocks in the exact highlighted footprint slots (typically `3×3×3` around the controller).
   - Attach **Machine Extender**, **Speed Addon**, **Efficiency Addon**, or **Crop/Fluid Addons** directly to valid addon ports on the sides, and supply FE to the Machine Core's energy face.
3. **Modern Industrialization & Extended Industrialization Multiblocks (Tier 2–4 Tech):**
   - Includes **Steam Blast Furnace**, **Electric Blast Furnace (EBF)**, **Vacuum Freezer**, **Distillation Tower**, **Nuclear Reactor**, plus Extended Industrialization's **Large Steam Furnace**, **Large Steam Macerator**, **Large Electric Furnace**, **Large Electric Macerator**, **Processing Array** (runs up to 64 singleblock MI machines in parallel), and **Tesla Tower** (wireless EU transmitter).
   - Hold an **MI Wrench** while looking at the Controller to render the live hologram and missing-block readout. Every multiblock needs matching **Item Input/Output Hatches**, **Fluid Input/Output Hatches**, and a **Steam or Energy Input Hatch** (voltage tier LV/MV/HV/EV/Superconductor must match or exceed the recipe voltage). Use **Machine Chainers** to link identical machines cleanly.
4. **Powah! Reactors (Tier 2–4 Tech):**
   - Hold **36 Reactor blocks** of the same tier (Starter → Nitro) and right-click the ground in a clear `3×4×3` area to auto-assemble.
   - Supply **Uraninite** (fuel — crafted in Powah's **Energizing Orb** from Mekanism Uranium!), **Coal/Carbon** (efficiency), **Redstone** (output boost), and **Water + Ice/Dry Ice** (coolant). Capped at `64,000 FE/t` at Nitro tier.
5. **Mekanism Multiblocks (Tier 4 Tech):**
   - **Thermal Evaporation Plant**, **Industrial Turbine**, **Fission Reactor**, **Fusion Reactor**, and **Supercritical Phase Shifter (SPS)**.
   - All edges/corners must be solid Casing blocks (never Glass on frame edges); ports/valves only go on inner faces. **Fission Reactors MUST stay water-cooled** — never break a Radioactive Waste Barrel or pipe holding Nuclear Waste (causes Radiation!). Route Nuclear Waste into a **Solar Neutron Activator** for **Polonium**.
6. **Forbidden & Arcanus — Hephaestus Forge (Tier 3–4 Magic):**
   - Requires a flat `9×9` base of **Polished Darkstone** with exact **Chiseled Polished Darkstone** and **Gilded Chiseled Polished Darkstone** placement (check JEI/Sanctum guide), the **Hephaestus Forge** centered on top, surrounded by **Darkstone Pedestals** and **Arcane Crystal Obelisks** to passively feed Aureal. Shift-right-click the Smithing Table with Mundabitur Dust to form the Forge, and keep Aureal, Souls, Blood, and Experience stocked for Tier 1–5 rituals.
7. **Occultism Pentacles (Tier 3 Magic):**
   - Center a **Golden Sacrificial Bowl** on flat ground, draw the exact colored **Chalk** glyphs shown in the **Dictionary of Spirits** (right-click the pentacle preview in the book to project a ghost hologram!), and place required **Candles**, **Skulls**, or **Spirit Attuned Crystals** inside the ring.
8. **Malum Spirit Altar (Tier 3 Magic):**
   - Place the **Spirit Altar** surrounded by **Runewood** or **Soulwood Item Pedestals** (within 4 blocks) and optional **Runewood/Soulwood Obelisks** to speed up Spirit Infusion. Harvest Elemental Spirits by killing mobs with any Malum **Scythe**.
9. **Nature's Aura — Natural Altar (Tier 2 Magic):**
   - `9×9` stepped platform built from **Stone Bricks**, **Chiseled Stone Bricks**, **Gold Bricks**, and **Infused Brick** pillars around the central **Natural Altar** (use the **Book of Natural Aura** visualizer). Requires positive ambient Aura from generators like the **Herb Absorber** or **Firework Generator**.
10. **Ars Nouveau — Enchanting Apparatus (Tier 1–2 Magic):**
    - Place an **Arcane Core** directly underneath the **Enchanting Apparatus**, surround with **Arcane Pedestals** within 3 blocks, and place a filled **Source Jar** nearby for Source-consuming rituals.

---

## 7. Cross-Mod Compatibility, Bridges & Server Rules

- **Storage Evolution Path:**
  - **Tier 1–2:** **Tom's Simple Storage** (`Inventory Connector` + `Crafting Terminal` + `Inventory Cables`) links chests, barrels, and **Functional Storage Drawers** immediately; magic players can also use **Ars Nouveau Storage Lectern** (Tier 2) or **Occultism Dimensional Storage** (Tier 3).
  - **Tier 3–5:** **Refined Storage 2** (`Controller` + `Crafting Grid` + `Disk Drive` + **Cable Tiers** + **ExtraStorage** + **Quartz Arsenal** + **RSInfinityBooster**) connected to **Functional Storage** via an RS2 **External Storage** bus. **Applied Energistics 2 (AE2) is NOT installed.**
- **Tech Bridges:**
  - **Mekanism Steel Casing (`mekanism:steel_casing`):** Requires `enderio:dark_steel_ingot` + `oritech:prometheum_ingot` (bridging Ender IO & Oritech into Tier 4 Mekanism).
  - **Powah Uraninite:** Crafted in Powah's **Energizing Orb** from **Mekanism Uranium** (no duplicate worldgen ores).
  - **Ender IO 8 Machines:** Always require a **Capacitor** (`basic_capacitor` or better) in the bottom-left slot before drawing FE.
  - **Wireless Power:** **Flux Networks** (Tier 3 wireless FE Plugs/Points/Controller) and **Extended Industrialization Tesla Towers** (Tier 4 wireless EU).
- **Magic & Gear Bridges:**
  - **Silent Gear Metalworks:** Cast Silent Gear tool/weapon parts cleanly inside a **Productive Metalworks Foundry**.
  - **Ars Ocultas:** Bridges Ars Nouveau Source into Occultism spirit rituals.
  - **Apothic Enchanting:** Standalone Eterna/Quanta/Arcana bookshelf enchanting & Enchanting Library — full Apotheosis affix loot & bosses are NOT installed.
- **Ocean & Coastal Bundle Integration:**
  - **Hybrid Aquatic + Tide + Crabber's Delight + Ocean's Delight + Beachparty + Small Ships + Do a Barrel Roll** work together seamlessly: coconuts, pearls, and seafood recipes are unified (`05_compat_ocean_bundle.js`), Ocean Bundle dishes grant **Spice of Life: Onion** hearts & **Homesteading Life Skill XP**, **Small Ships** sailing awards **Exploration Life Skill XP**, and **Tide** crates follow Synota's anti-skip tier rules.
- **Anti-Cheese & Server Protections:**
  - **Carry On & Mekanism Cardboard Box Blacklists:** Waystones, Shipping Bins, Bountiful Boards, Lightman's Currency traders/ATMs, Lootr chests, Trial Spawners/Vaults, Boss Altars, Hephaestus Forge, Mixing Cauldron, and Spirit Altars cannot be picked up or boxed.
  - **Boss Anti-Capture:** All `#c:bosses` are immune to Industrial Foregoing Mob Imprisonment Tools, Ender IO Soul Vials, Ars Containment Jars, Carry On, and seating inside Boats/Minecarts (`GearBalanceHandler.onBossMount`).
  - **Reliquary Alkahestry Tome:** Disabled to preserve material economy.
  - **Simple Voice Chat & Sculk Stealth:** Proximity voice alerts Sculk Sensors & Wardens (`Voice Chat Interaction`), while holding `]` for Verity Push-to-Talk automatically mutes proximity voice.

---

## 8. Pufferfish Life Skills (`P`) — 13-Level Specialization & Balanced XP

Each of the 3 Life Skill trees (**Mining & Metallurgy**, **Farming & Homestead**, **Exploration & Pathfinding**) has **19 nodes** and a **13-level cap** (plus bonus points from Grand Mastery Tomes), encouraging genuine specialization between two distinct branches per tree:
- **Mining & Metallurgy:** Earn XP by mining ores **without Silk Touch** (12–18 XP per ore — Silk Touch yields 0 XP to prevent infinite loops), smelting ores (5 XP), and crafting modded ingots/alloys (3–18 XP).
- **Farming & Homestead:** Earn XP by harvesting **fully mature crops without Silk Touch** (3–4 XP — unripe or placed blocks yield 0 XP), fishing with vanilla/Tide/Hybrid Aquatic (16 XP), breeding animals (16 XP), and cooking/eating **Hearty Meals** (including Farmer's Delight Cooking Pot, Brewin' & Chewin' Keg, Beachparty Palm Bar, Crabber's Delight, and Ocean's Delight!).
- **Exploration & Pathfinding:** Earn XP by discovering **unique Biomes** (+140–280 XP), discovering **new Landmarks/Structures** (+235–400 XP), opening **first-time Lootr chests** (+45–105 XP), sailing **Small Ships**, and traveling on foot/mount/swim/climb/glider.
