# ScrubNub Synota's Suite — Master Modpack Guide & Verity Knowledge Base

Authoritative reference covering every system, tier, biome, structure, mob-scaling rule, loot table override, mod interaction, graphics feature, and player FAQ in **ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods** (Minecraft `1.20.1` Forge `47.4.29`).

This document is structured into self-contained sections so both human players and **Verity** (`oracle-service` RAG + `synota_oracle`) can retrieve exact, grounded answers with zero hallucination.

---

## 1. Pack Identity, Hard Rules & Key Controls

- **Platform:** Minecraft `1.20.1` Forge (`47.4.29`), designed for 4–6 friends co-op on `synota.frankieschulte.com`.
- **ZERO Create:** Create and Flywheel are **not** installed. Never use or suggest Create blocks, shafts, or kinetic power.
- **Digital Storage Rules:**
  - **Tech Storage:** **Refined Storage** (Tier 3+) — Applied Energistics 2 (AE2) is **not** installed.
  - **Magic Storage:** **Ars Nouveau Storage Lectern** (Tier 2+) and **Occultism Dimensional Storage** (Tier 3+).
- **Economy Rules:** Terraria 100:1 **Lightman's Currency** coins: `100 Copper = 1 Silver`, `100 Silver = 1 Gold`, `100 Gold = 1 Platinum`. Banked ATM coins are safe on death; raw infinite blocks cannot be sold in Shipping Bins.
- **Essential Controls & Shortcuts:**
  - **Questbook:** Press `N` (FTB Quests — 5 chapter groups, 17 chapters, 544 quests).
  - **JEI Tier Filter:** Type `tier 0` through `tier 5` (or `$tier_0` through `$tier_5`) in JEI to browse gear, ores, and stations by Frontier Tier.
  - **Graphics Presets:** Open **Options → Video Settings** and click **`Synota: Low / Medium / High`** in the top-right to switch Shaders, Distant Horizons, Embeddium, and Particular live without restarting.
  - **Toggle Shaders:** Press `K` (Oculus) anytime.
  - **Verity AI Companion:** `/verity`, `/ask <question>`, `/oracle`.
  - **Wallet Quick Actions:** Open any Lightman's Currency Wallet to toggle **Auto Pick-Up** (routes picked-up coins directly into the wallet with 100:1 auto-condensing) or **Break Down** (splits 1 higher coin into 100 lower coins).

---

## 2. Hybrid Progression & Tier 0–5 Roadmap (`AStages` + FTB Teams)

Major tier and boss milestones sync automatically across your **FTB Team** (including offline teammates on their next login). Personal specialization — **Pufferfish's 5-Wing Skill Tree**, **Roguelike Combat Mastery**, **Epic Fight manuals**, and high-tier **Curios** — stays per-player.

### How Gating Works
- **Disguised Locked Ores:** Higher-tier ores disguise themselves as stone, deepslate, netherrack, grimstone, voidstone, or holystone and intentionally drop cobblestone if mined before your team unlocks that ore's tier.
- **Soft-Loot Gear & Stations:** You can loot and store higher-tier weapons, armor, and machines found in chests, but you cannot equip, wield, craft, or place them until your team reaches the required tier.

### Tier Breakdown
- **Tier 0 — Homestead (Starting Tier):**
  - Primitive start: wood, flint, stone, copper, *Farmer's Delight* meals, *Shipping Bin*, *Chipped* benches, *Supplementaries* QoL, basic *Lightman's Currency* Wallet.
  - **How to Unlock Tier 1:** Craft and right-click the **Guild Initiation Seal**.
- **Tier 1 — Frontier:**
  - **Unlocks:** Iron, Tin, Silver, Lead ores; *Waystones*; *Nature's Compass*; balanced *Explorer's Compass* (Silver + Amethyst + Ender Pearl + Compass + Cracked Stone Bricks); *Tinkers' Construct* Smeltery; *Iron's Spells* Apprentice; *Ars Nouveau* Novice; *Hexerei* witchcraft (Book of Shadows, Brooms, Mixing Cauldron).
  - **How to Unlock Tier 2:** Defeat any **Frontier Guardian** (*Ferrous Wroughtnaut*, *Frostmaw*, *Umvuthi*, or *Void Blossom*) to earn the **Frontier Boss Trophy** (grants Tier 2 + `+1` Curios slot).
- **Tier 2 — Sky & Steel:**
  - **Unlocks:** **The Aether** (*Aether* + *Deep Aether* Brass Dungeon / Eye of the Storm / Skyjade / Stratus + *Aether Redux* Veridium); Diamond, Emerald, Nickel ores; *Thermal Series* (*Thermal Dynamics* energy & fluid ducts; use *Pipez* for Tier 2 item transport); *Mob Grinding Utils*; *Ars Nouveau* Apprentice & Storage Lectern + *Ars Elemental* (T2–4 focuses, robes, bangles, Mark of Mastery); *Botania* Mana & Runic Altar; early *Terramity* & *Skarrier Mobs*; *Bosses' Rise* Tier 2 (*Skor, The Yeti*).
  - **How to Unlock Tier 3:** Defeat the **Aether Sun Spirit** (Gold Dungeon) for the **Sun Spirit Trophy** (unseals The Nether, Eternal Starlight, and Tier 3 + `+1` Curios slot).
- **Tier 3 — Scorched Depths:**
  - **Unlocks:** **Sealed Nether** (*Incendium*), **Eternal Starlight** (sealed Tier 3 dimension & Starcore / Starlit Diamond / Deepsilver / Malarite ores), and **The Otherside** (*Deeper & Darker* — clear every Sculk Vein off an Ancient City Reinforced Deepslate frame and ignite with a Warden's Heart of the Deep; Resonarium T3, Warden gear T4).
  - **Tech & Magic Unlocks:** Netherite, Cobalt, Iridescent ore; *Tinkers' Foundry*; *Ender IO* (machines require a Capacitor); *Industrial Foregoing*; *Refined Storage*; *LaserIO*; *Hostile Neural Networks*; *Productive Bees*; *Occultism* (Dimensional Storage); *Malum*; *Forbidden & Arcanus* (Hephaestus Forge); *Blood Magic* (Blood Altar LP/runes, slates, Living Armor, Soul Forge); *Botania* Alfheim; curated *Enigmatic Legacy* (opt-in Cursed Ring); *Relics* Infinity Ham; mid-tier *Terramity*, *Skarrier Mobs*, *Born in Chaos*, and *Bosses' Rise*.
  - **How to Unlock Tier 4:** Defeat a Tier 3 Nether Lord (*Netherite Monstrosity* or *Ignis*) **plus** craft a **Tech III Proof** or **Magic III Proof** to unseal The End.
- **Tier 4 — Void & Mastery:**
  - **Unlocks:** **The End** (*Nullscape*, *YUNG's Better End Island*, *End's Delight* & End Stove); *Mekanism* (Digital Miner capped at `maxRadius=24`, Anchor chunkloading disabled in favor of FTB Chunks; Tinkers Steel & Thermal Tin/Lead stay canonical); **Orbital Arsenal** (full Tier 4 armor & weaponry); progression-skipping endgame Curios (*Helium Flamingo*, *Elytra Booster*, *Space Dissector*); full Refined Storage autocrafting; *Botania* Gaia Guardian I/II; maxed Hephaestus Forge; Archmage spells; *Blood Magic* Endless Realm / Hellforged Ingots (and alternate Magic IV Proof).
  - **How to Unlock Tier 5:** Defeat **2+ Tier 4 Cataclysm Guardians** (*Ender Guardian*, *The Harbinger*, *The Leviathan*, *Ancient Remnant*, *Maledictus*, *Scylla*) **plus** craft a **Tech IV Proof** or **Magic IV Proof**.
- **Tier 5 — Magitech Convergence:**
  - Combine **Tech IV** and **Magic IV** mastery (solo or cooperating across teammates) into the **Convergence Catalyst** to trigger the Apex Finale.

---

## 3. Biome Tiers (Tiers 0–4)

Worldgen combines **Tectonic + Terralith + Oh The Biomes We've Gone (BWG) + Geophilic + Streams Reflowing** in the Overworld, **Incendium** in the Nether, **Nullscape** in the End, **The Aether + Deep Aether + Aether Redux**, **Deeper & Darker (The Otherside)**, **Eternal Starlight**, and the **Super Mario 64 Mushroom Kingdom**.

Every biome is mapped to a Frontier Tier (`#synota:biome_tier_0` through `#synota:biome_tier_4`):

- **Tier 0 Biomes (Homestead — 92 biomes):** Safe starting regions — Plains, Sunflower Plains, Meadow, Forest, Flower Forest, Birch Forest, Cherry Grove, Taiga, Savanna, River, Beach, Warm/Lukewarm Ocean, Mushroom Fields, Lush Caves, Grove, Sparse Jungle, and peaceful Terralith/BWG equivalents (Alpha Islands, Blooming Plateau/Valley, Cloud Forest, Desert Oasis, Lush valleys).
- **Tier 1 Biomes (Frontier — 102 biomes):** Mild danger — Dark Forest, Swamp, Mangrove Swamp, Desert, Badlands, Jungle, Bamboo Jungle, Old Growth Taiga, Snowy Plains/Taiga/Slopes, Cold/Deep/Frozen Oceans, Windswept Hills/Forest/Savanna, Dripstone Caves, and rugged Terralith/BWG highlands (Alpine Grove, Alpine Highlands, Arid Highlands, Cold Shrubland).
- **Tier 2 Biomes (Sky & Steel — 64 biomes):** High peaks & sky realms — Frozen/Jagged/Stony Peaks, Ice Spikes, **The Aether / Deep Aether / Aether Redux**, Terralith high-altitude/exotic biomes (Amethyst Canyon/Rainforest, Ancient Sands, Ashen Savanna, Basalt Cliffs, Bryce Canyon, Emerald Peaks, Frozen Cliffs, Glacial Chasm, Mirage Isles, Moonlight Grove/Valley, Rocky/Scarlet Mountains, Skylands, Crystal/Deep/Frostfire Caves).
- **Tier 3 Biomes (Scorched Depths — 25 biomes):** Deadly depths & realms — Deep Dark, **All Nether & Incendium biomes** (Nether Wastes, Crimson/Warped Forest, Soul Sand Valley, Basalt Deltas, Ash Barrens, Infernal Dunes, Inverted Forest, Quartz Flats, Toxic Heap, Volcanic Deltas, Weeping Valley, Withered Forest), Terralith Volcanic Crater/Peaks/Caldera/Mantle Caves, Terramity Scorched Caves, **Deeper & Darker / The Otherside** (Blooming Caverns, Deeplands, Echoing Forest, Overcast Columns), and **Eternal Starlight**.
- **Tier 4 Biomes (Void & Mastery — 11 biomes):** Endgame realms — **All End & Nullscape biomes** (The End, End Highlands/Midlands/Barrens, Crystal Peaks, Shadowlands, Void Barrens) and Blood Magic Dungeon (`bloodmagic:none`).

---

## 4. Structure & Dungeon Tiers (`StructureTierRegistry`)

Seven major landmark and dungeon mods were integrated with **42 unique-salt `structure_set` overrides** (zero StructureEssentials salt collisions) and **13 biome-tag overrides**, alongside vanilla, YUNG's, Nova Structures, Aether, Cataclysm, Incendium, Terramity, Deeper & Darker, and Bosses of Mass Destruction.

### Tier 1 Structures (Frontier)
- **Towers of the Wild Modded:** Regular, Desert, Ice, Derelict, Derelict Grass, Jungle, Badlands, Ocean, Warm Ocean towers.
- **Structory:** Abandoned Camp, Abandoned Chapel, Boat, Firetower, Graveyard, Outcast Villager (Desert/Grassy), Grassy/Swamp/Taiga/Jungle/Dense Forest Ruins.
- **Structory: Towers:** Farmer Outpost, Foraging Outpost, Small Firetower, Nomad Outpost, Taiga Outpost.
- **When Dungeons Arise:** Fishing Hut, Wishing Well, Small Prairie House, Merchant Campsite, Small Blimp, Greenwood Pub, Jungle Tree House.
- **When Dungeons Arise — Seven Seas:** Small Yacht.
- **Explorify:** Campsite, Farmstead, Guide Posts, Mangrove Hut, Supply Caches, Tavern, Desert Shrine, Ruins.
- **Valhelsia Structures:** Big Tree, Desert House, Player House, Spawner Room, Tower Ruin.
- **Classic / Nova:** Ocean Monument (`betteroceanmonuments`), Woodland Mansion, Undead Crypt, Witch Villa, Ruin Town.

### Tier 2 Structures (Sky & Steel)
- **Towers of the Wild Modded:** Aether Tower.
- **Structory:** Old Manor, Northern Ruin, Underground Taiga Ruin.
- **Structory: Towers:** Ancient Temple, Engineer Tower, Great Toadstool, Lighthouse, Mirage Outpost, Ocean Pillar, Overgrown Mangrove, Pillager Lookout, Quarter Outpost, Sacred Relic Temple, Wizard Tower.
- **When Dungeons Arise:** Abandoned Temple, Aviary, Bandit Village, Bathhouse, Giant Mushroom, Illager Campsite/Corsair/Fort/Galley/Windmill, Infested Temple, Lighthouse, Mushroom House/Village, Thornborn Towers, Undead Pirate Ship.
- **When Dungeons Arise — Seven Seas:** Corsair Corvette, Pirate Junk, Victory Frigate.
- **Explorify:** Badlands Pyramid, Dark Forest Settlement, Mausoleum, Plains/Savanna/Taiga Watchtowers.
- **Valhelsia Structures:** Castle, Castle Ruin, Deep Spawner Room, Forge, Spawner Dungeon, Witch Hut.
- **Classic / Modded:** Ancient City, Aether Bronze/Silver/Gold Dungeons, Deep Aether Brass Dungeon, Nova Illager Manor/Stray Fort/Donjon/Conduit Ruin, BoMD Lich Tower, Terramity Infested Laboratory/Overgrown Facility/Mausoleum.

### Tier 3 Structures (Scorched Depths)
- **Towers of the Wild Modded:** Nether Tower.
- **Structory: Towers:** Nether Fortress Tower, Strange Outpost, Warped Outpost, Warped Greatsword.
- **When Dungeons Arise:** Bandit Towers, Ceryneian Hind, Coliseum, Foundry, Keep Kayra, Mechanical Nest, Mining System, Monastery, Mushroom Mines, Plague Asylum, Scorched Mines, Shiraz Palace, Typhon.
- **When Dungeons Arise — Seven Seas:** Unicorn Galleon.
- **Explorify:** Black Spiral.
- **Classic / Modded:** Nether Fortress (`betterfortresses`), Bastion Remnant, Deeper & Darker Ancient Temple, Incendium Forbidden Castle/Sanctum/Infernal Altar/Pipeline/Reactor, Cataclysm Soul Blacksmith & Burning Arena, Terramity Trial Spire/Chthonic Cathedral/Chthonic Dungeon/Chthonian Breach.

### Tier 4 Structures (Void & Mastery)
- **Towers of the Wild Modded:** End Tower.
- **Structory: Towers:** End Tower.
- **When Dungeons Arise:** Heavenly Rider, Heavenly Challenger, Heavenly Conqueror.
- **Explorify:** End Shipwreck.
- **Classic / Modded:** Stronghold (`betterstrongholds`), End City, Cataclysm Ruined Citadel, Ancient Factory, Sunken City, Cursed Pyramid, Frosted Prison, Acropolis.

---

## 5. Hostile Mob Scaling & Spawn Safety (`BiomeMobScalingHandler`)

Whenever a regular hostile mob spawns, `synota_core` calculates its effective difficulty tier as:

> **`effectiveTier = Math.max(biomeTier, structureTier)`**

That means a **Tier 3 dungeon (like Keep Kayra or Shiraz Palace)** spawning inside a **Tier 0 Plains biome** scales all hostile mobs inside that dungeon to **Tier 3**, even though mobs outside in the Plains stay Tier 0!

### Permanent Hostile Mob Attribute Scaling
| Effective Tier | Max Health | Attack Damage | Bonus Armor | Knockback Resist | Move Speed |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Tier 0 (Homestead)** | Base (`+0%`) | Base (`+0%`) | `+0` | `+0%` | `+0%` |
| **Tier 1 (Frontier)** | `+25%` | `+15%` | `+0` | `+0%` | `+0%` |
| **Tier 2 (Sky & Steel)** | `+65%` | `+35%` | `+2` | `+0%` | `+0%` |
| **Tier 3 (Scorched Depths)** | `+125%` | `+65%` | `+4` | `+10%` | `+0%` |
| **Tier 4 (Void & Mastery)** | `+210%` | `+105%` | `+6` | `+20%` | `+6%` |
| **Tier 5 (Convergence)** | `+300%` | `+150%` | `+8` | `+30%` | `+10%` |

- **Curated Bosses Are Excluded:** Bosses (`>= 80 HP`, `#forge:bosses`, Cataclysm, BoMD, Bosses' Rise, Mowzie's, Aether, Deep Aether, Botania Gaia, Iron's Spells Dead King, Eternal Starlight bosses, Born in Chaos bosses, Vanilla Dragon/Wither/Warden/Elder Guardian) keep their hand-balanced stats and are never double-scaled.
- **Biome-Tier Spawn Safety Filter:** Dangerous *Born in Chaos* and *Caverns & Chasms* elites are biome-filtered so high-tier nightmares never ambush Day-1 Homestead players in Tier 0 biomes.

---

## 6. Loot Generation, Lootr, Coin Economy & Anti-Skip Rules (`06_loot_balance.js`)

- **Lootr Instanced Co-op Chests:** Every dungeon and structure chest is instanced per player — all 4–6 friends get their own loot from every chest without fighting over spawns.
- **Spawn-Locked Mob Coin & XP Rewards:** `synota_core` stamps `synota_biome_tier` onto each hostile mob at spawn time. Killing mobs drops tiered Copper/Silver/Gold coins and bonus XP based on their spawn tier — kiting a Tier 2–3 mob across a biome border cannot cheese rewards.
- **Additive Tiered Chest Caches:** Real dungeon chests receive additive biome/structure-tiered Terraria coin caches, bonus tier-appropriate ores/supplies, and **Fateweaver Reroll Tokens** (junk/decorative chests are filtered out so village cupboards don't rain coins).
- **Anti-Skip & Anti-Flood Sanitization:**
  - Lightman's native random chest GLM and Epic Fight's random skillbook GLM are disabled so Day-1 Buried Treasure never drops Platinum Coins and Combat Manuals remain curated quest/market rewards.
  - No Day-1 Desert Ancient Debris or Netherite; no Tier 4 Onyx, Tier 3 Daemonium, or Wither Skulls in Overworld Terramity structures; no Tier 5 Black Matter in Tier 3 Nether; no Tier 3 Ender IO Dark Steel/Vibrant alloys in Tier 0–1 Overworld chests.
  - All 7 Wave 14 structure mods are structure-tier balanced so massive Dungeons Arise castles reward fair Tier 2–4 loot without skipping boss gates.
- **Economy Loops:** Sell gourmet *Farmer's Delight* meals, tech/magic crafts, and boss trophies overnight in the **Shipping Bin**; complete Tier 1–5 **Bountiful** guild decrees at village Bounty Boards; spend coins at the tier-gated **Frontier Guild Market**.

---

## 7. Key Mod Interactions, Custom Systems & Troubleshooting

- **Epic Fight + Weapons of Miracles + Mario 64 Dimension:**
  - `synota_core` enforces Epic Fight mode on login, respawn, and dimension travel (disabling `canSwitchPlayerMode` and heavy fall-landing `hasFallAnimation` gamerules) in all normal dimensions, while automatically leaving `mario64_dimension:*` untouched so *Retro64* authentic Mario physics & jumps work cleanly.
  - Players who want authentic N64 Mario physics and textures place their own legally owned US ROM at `mods/baserom.us.z64` on their **client** (zero ROM data is on the server).
- **Roguelike Combat Mastery (`synota_core`):**
  - Hooks directly into **Iron's Spells** (Cast, Damage, Heal, Summon, Mana) and **Ars Nouveau** (events & mana bridge), alongside melee/ranged mastery and Fateweaver Reroll Tokens.
- **Tinkers' Construct + Almost Unified:**
  - Smeltery Controller (Tier 1) and Foundry Controller (Tier 3) must sit on a wall face (never a corner). Metals across Thermal, Mekanism, Tinkers, and Caverns & Chasms are unified via Almost Unified (Tinkers Steel and Thermal Tin/Lead are canonical).
- **Thermal Series & Pipes:** Thermal Dynamics provides energy and fluid ducts only — use **Pipez** for Tier 2 item transport, and **LaserIO / Refined Storage / Ender IO** at Tier 3+.
- **Ender IO (Tier 3+):** Every powered Ender IO machine requires a **Capacitor** installed in its capacitor slot to run.
- **Hexerei (Tier 1–2):** The Mixing Cauldron requires an **active heat source directly underneath** (campfire, magma, fire) plus the required fluid inside.
- **Blood Magic (Tier 3–4):** Blood Altar requires LP and tier-appropriate Rune rings; Teleposer blacklists spawners, Waystones, boss altars, and ritual centerpieces.
- **Deeper & Darker / The Otherside (Tier 3–4):** Clear **every single Sculk Vein** off an Ancient City Reinforced Deepslate portal frame, then right-click with a Warden's **Heart of the Deep** (requires Tier 3 unlocked).
- **Mekanism (Tier 4):** Digital Miner `maxRadius=24`; Anchor Upgrade chunkloading is disabled (use **FTB Chunks** to claim and force-load chunks); Cardboard Box blacklists Waystones, Lootr chests, Shipping Bins, Spawners, Boss Altars, Blood Altars, Mixing Cauldrons, and ritual blocks.
- **Distant Horizons + Bliss Shaders + Auto-Tuning Graphics (`v0.9.23`):**
  - Server runs **Distant Horizons `3.3.3`** with pre-generated inner Chunky chunks (`3,000`-block radius) plus pre-generated outer DH LODs (`DistantHorizons.sqlite`), streaming the horizon automatically to every player on first join (`synchronizeOnLoad = true`).
  - Client auto-detects GPU, CPU threads, and RAM on first launch to choose **Low**, **Medium**, or **High** (`config/synota-graphics-preset.json`). Players can switch anytime in **Options → Video Settings → `Synota: Low / Medium / High`** (applies Shaders and Distant Horizons live!).

---

## 8. Quick Player FAQ (For Verity & New Players)

- **Why did an ore drop cobblestone?** That ore belongs to a higher Frontier Tier your team hasn't unlocked yet. Check the Questbook (`N`) or type `tier 1`–`tier 5` in JEI to see what unlocks it.
- **Why can't I equip or place an item I found in a dungeon?** Soft-loot gating lets you loot and store higher-tier items early, but you must unlock that item's Frontier Tier first to use it.
- **Why are mobs inside this tower/castle way stronger than outside?** `StructureTierRegistry` scales hostile mobs inside higher-tier structures to `Math.max(biomeTier, structureTier)` — e.g., a Tier 3 Dungeons Arise fortress in a Tier 0 Plains spawns Tier 3 mobs!
- **How do I unlock the Aether / Nether / Eternal Starlight / Otherside / End?**
  - **Aether (Tier 2):** Defeat a Tier 1 Frontier Guardian (*Ferrous Wroughtnaut*, *Frostmaw*, *Umvuthi*, or *Void Blossom*).
  - **Nether, Eternal Starlight & The Otherside (Tier 3):** Defeat the **Aether Sun Spirit** (Gold Dungeon).
  - **The End (Tier 4):** Defeat *Netherite Monstrosity* or *Ignis* + craft a Tech III or Magic III Proof.
- **How do I get better FPS or switch shaders?** Open **Options → Video Settings** and click **`Synota: Low / Medium / High`** in the top-right corner, or press `K` to toggle shaders instantly.
- **How do I update my modpack when new versions release?** Close Minecraft and double-click **`Update-Synota.bat`** (Windows) or **`Update-Synota.command`** (macOS) inside your CurseForge instance folder — it preserves all your personal keybinds, video settings, and server list.
