# Wave 8 — Final Pre-Playtest Polish, Parity & Server Readiness

**Base Commit:** `e948307` (`0.9.7-mario64-v8`) + Integrator Chunky/TOML/Server-Exporter prep  
**Active Agents:** **Agent 1 (`synota_core`)**, **Agent 3 (`skills-and-economy`)**, **Agent 4 (`mod-integration`)**, **Agent 6 (`synota_oracle`)**, **Agent 7 (`mario64_dimension`)**  
**Idle Agents:** Agent 2 (`quests-and-gating`), Agent 5 (`visuals-and-perf`)

---

## Integrator Pre-Completed on `main` Before Wave 8
1. Added **Chunky (`Chunky-1.3.146.jar`, `side = "both"`)** via `packwiz` for dedicated server & optional singleplayer world pre-generation.
2. Committed Forge's canonical expanded versions of the **6 partial TOML configs** (`ars_nouveau-common.toml`, `blur-client.toml`, `botania-common.toml`, `epicfight-common.toml`, `supplementaries-client.toml`, `tconstruct-common.toml`) with all custom overrides intact — silences all 6 Forge boot warnings.
3. Fixed `streamsreflowing.properties` `watershedSize=BLOCKS_512` (the closest valid enum below `BLOCKS_768`; `BLOCKS_384` was silently reverting to `BLOCKS_768`).
4. Added [`scripts/export_server.py`](../../scripts/export_server.py) to export a Proxmox/Pelican dedicated server pack (strips all `side = "client"` mods, bundles tuned `server.properties`, Java 17 G1GC `start.sh`, and `SERVER_SETUP.md` with Chunky pre-gen commands).

---

## Strict Zero-Overlap File Ownership (Wave 8)

| Agent | Worktree / Branch | Exclusive Owned Paths |
|---|---|---|
| **Agent 1** | `synota-wt-core` (`feat/synota-core`) | `companion-mod/**`, `pack/mods/synota_core-1.0.0.jar`, `docs/handoffs/from_core.md` |
| **Agent 3** | `synota-wt-economy` (`feat/skills-and-economy`) | `pack/config/puffish_skills/**`, `pack/kubejs/data/shippingbin/**`, `pack/kubejs/data/bountiful/**`, `pack/kubejs/data/synota/tags/**`, `pack/kubejs/server_scripts/06_loot_balance.js`, `docs/handoffs/from_skills_economy.md` |
| **Agent 4** | `synota-wt-mods` (`feat/mod-integration`) | `pack/kubejs/assets/synota/lang/en_us.json`, `pack/kubejs/data/*/capabilities/weapons/**`, `pack/kubejs/server_scripts/03_recipes_and_unification.js`, `pack/kubejs/server_scripts/05_compat_*.js`, `pack/config/TerramityCommonConfig.toml`, `pack/config/enigmaticlegacy-common.omniconf`, `pack/config/forbidden_arcanus-common.toml`, `docs/handoffs/from_mod_integration.md` |
| **Agent 6** | `synota-wt-oracle` (`feat/synota-oracle`) | `oracle-mod/**`, `oracle-service/**`, `pack/mods/synota_oracle-1.0.0.jar`, `docs/handoffs/from_oracle.md` |
| **Agent 7** | `synota-wt-mario64` (`feat/mario64-dimension`) | `mario64-mod/**`, `pack/mods/mario64_dimension-1.0.0.jar`, `docs/handoffs/from_mario64.md` |

> **IMPORTANT ZERO-OVERLAP NOTES:**
> - **Agent 1** owns `companion-mod/src/main/resources/data/synota/tags/items/tier_*.json` (the Tier 0–5 item tags + client `ItemTooltipEvent`!).
> - **Agent 3** owns `pack/kubejs/data/synota/tags/**` (Skill Tree Mining/Farming XP tags like `#synota:mining_xp_ores`, `#synota:farming_xp_crops`, `#synota:hearty_meals` — do NOT create `tier_*.json` under `pack/kubejs/data/synota/tags/items/`).
> - **Agent 4** owns `pack/kubejs/data/<modid>/capabilities/weapons/*.json` (Epic Fight weapon capabilities — never touch `shippingbin`, `bountiful`, or `synota/tags`!) and `pack/kubejs/assets/synota/lang/en_us.json` (loading screen Pro Tips!).
> - **DO NOT** touch `pack/config/badoptimizations.txt`, `pack/config/DistantHorizons.toml`, `pack/config/embeddium-*`, `pack/config/fml.toml`, `pack/config/servercore/**`, `pack/config/sound_physics_remastered/**`, `pack/config/streamsreflowing.properties`, `pack/config/modernfix-mixins.properties`, or `verity-6.0.0.jar`.

---

## Detailed Directives Per Agent

### Agent 1 (`synota_core` — JEI Tier Search Tags & 100% Gated Gear/Item Tooltips)
1. **JEI-Searchable Tier Tags (`companion-mod/src/main/resources/data/synota/tags/items/`):**
   - Create clean search-friendly alias tags so players can search `$tier_0`, `$tier_1`, `$tier_2`, `$tier_3`, `$tier_4`, `$tier_5` (or `$synota:tier_1`) in JEI:
     - `tier_0.json`: Tier 0 starter armor, weapons, tools, and core Homestead blocks (leather/wood/stone/flint/copper gear, Farmer's Delight stove/cooking pot/flint knife, Shipping Bin, Bountiful Board, Chipped benches, Supplementaries essentials — verify every item ID exists!).
     - `tier_1.json` through `tier_5.json`: Reference `#synota:tier_1_locked` .. `#synota:tier_5_locked` (and also verify `tier_1_locked.json` .. `tier_5_locked.json` include any major progression stations/tools gated in `02_astages_gating.js`–`02d_gating_tier4_5.js` that aren't already tagged, without adding any unregistered ghost IDs!).
2. **100% Gated Weapon, Armor & Progression Tooltip Coverage (`ItemTooltipEvent` in `synota_core`):**
   - Add a clean client-side `ItemTooltipEvent` listener (in `com.synota.core.client`) that checks `LockedContentHandler.getRequiredTierForItem(stack)` AND `tier_0` tag:
     - For Tiers 1–5 (including dynamic `isTerramityTier5Pinnacle(stack)`!), append a clean, color-coded Tier line if no existing tooltip line already contains `"Tier "` (preventing duplicates with `00_synota_tooltips.js`):
       - Tier 1: `Tier 1 · Frontier` (Aqua)
       - Tier 2: `Tier 2 · Sky & Steel` (Gold)
       - Tier 3: `Tier 3 · Scorched Depths` (Red/Orange)
       - Tier 4: `Tier 4 · Void & Mastery` (Light Purple)
       - Tier 5: `Tier 5 · Convergence` (Gold)
     - For `tier_0` tag items (if no `"Tier "` line yet): `Tier 0 · Homestead` (Green).
     - Bonus UX: When the local player's synced `ClientProgressState` tier is BELOW the item's required tier, append `(Locked)` in muted gray/red; when unlocked, show the clean Tier badge only (keeps JEI tooltip search working seamlessly!).
   - Because JEI 15 ships with `tooltipSearchMode = ENABLED` by default, typing plain **`tier 1`**, **`tier 2`**, **`tier 3`**, **`tier 4`**, **`tier 5`**, or **`tier 0`** in JEI will IMMEDIATELY filter to ALL items of that tier, AND `$tier_1`..`$tier_5` will match via tag search!
3. Rebuild `./gradlew build`, copy JAR to `pack/mods/synota_core-1.0.0.jar`, update `docs/handoffs/from_core.md`, and commit cleanly on `feat/synota-core`.

### Agent 3 (`skills-and-economy` — Shipping Bin Fix, Skill XP Parity & Economy/Loot Audit)
1. **Fix Broken Shipping Bin Trade & Audit All 222 Trades + Bountiful:**
   - Fix `pack/kubejs/data/shippingbin/trades/tier3_malum_refined_soulstone.json`: replace unregistered `malum:refined_soulstone` with real registered `malum:processed_soulstone` (and rename file or keep filename clean).
   - Audit EVERY SINGLE one of the 222 `pack/kubejs/data/shippingbin/trades/*.json` files AND all `pack/kubejs/data/bountiful/**/*.json` pools against the real installed JARs (`lang/en_us.json` / recipes) — fix any other broken item IDs so `latest.log` has **0** trade/bounty parse errors!
2. **Mining & Farming Skill Tree XP Parity (`pack/config/puffish_skills/categories/{mining,farming}/experience.json`):**
   - Audit every installed content mod's ores, smeltable materials, crops, wild plants, and crafted foods (**The Aether**, **Deep Aether**, **Aether Redux**, **Deeper & Darker**, **Oh The Biomes We've Gone**, **Terramity**, **Skarrier Mobs**, **Malum**, **Occultism**, **Forbidden & Arcanus**, **Hexerei**, **Thermal**, **Mekanism**, **Ender IO**, **Farmer's Delight**, **My Nether's Delight**, **Aether Delight**, **End's Delight**):
     - Verify whether ores like `aether:ambrosium_ore`, `aether:zanite_ore`, `aether:gravitite_ore`, `deep_aether:skyjade_ore`, `aether_redux:veridium_ore`, `deeperdarker:sculk_*_ore`, `deeperdarker:gloomslate_*_ore`, `terramity:*_ore`, `skarrier_mobs:*_ore`, `malum:*_ore`, `forbidden_arcanus:*_ore`, `occultism:*_ore` are already in `#forge:ores` — add a comprehensive `#synota:mining_xp_ores` block tag (including `#forge:ores` + any missing mod ores!) and `#synota:mining_xp_smeltables` item tag (including `#forge:ingots`, `#forge:gems`, plus any missing mod smelted gems/alloys!) and wire `mining/experience.json` to them!
     - Verify crops & crafted foods across `Oh The Biomes We've Gone`, `Hexerei`, `Aether Redux`, `Deep Aether`, `Farmer's Delight`, `My Nether's Delight`, `Aether Delight`, `End's Delight` — expand `#synota:farming_xp_crops` (wrapping `#minecraft:crops` + modded crops/bushes/melons/squashes/peppers) and `#synota:hearty_meals` (adding Aether Delight, My Nether's Delight, End's Delight, and BWG meals!) and wire `farming/experience.json` cleanly!
3. **Economy & Loot Balance Pass (`06_loot_balance.js`, Shipping Bin, Bountiful):**
   - Check for any infinite-coin / cobblestone-or-bonemeal exploit loops in Shipping Bin trades or Bountiful decrees, and verify `06_loot_balance.js` has zero broken item IDs or Tier-skipping loot leaks (e.g., Tier 3–4 items dropping in Tier 0–1 chests without soft-loot control).
4. Validate JSON + `node --check` + `python3 scripts/validate_pack.py`, update `docs/handoffs/from_skills_economy.md`, and commit cleanly on `feat/skills-and-economy`.

### Agent 4 (`mod-integration` — Epic Fight Weapon Capabilities, Pack-Wide Loading Pro Tips & Cross-Mod Balance Audit)
1. **Pack-Wide Loading Screen Pro Tips (`pack/kubejs/assets/synota/lang/en_us.json`):**
   - Verified via `TriviaGenerator.class` bytecode: The Aether's loading screen reads **every** `en_us.json` key starting with `"aether.pro_tips.line."`!
   - Add **90–100 genuinely useful `"aether.pro_tips.line.synota.<slug>"`** entries to `pack/kubejs/assets/synota/lang/en_us.json` covering the full breadth of our modpack:
     - Progression Tiers 0–5, FTB Teams shared progression, Questbook, JEI search (`tier 1`..`tier 5` and `$tier_1`..`$tier_5`), Skill Tree (`K`), Guild Respec Scrolls
     - Combat: Epic Fight Battle Mode (`R`), dodging, parrying, Combat Manuals, Weapons of Miracles, Armor/Weapon tier gating, PlayerRevive & Corpse
     - Economy & Storage: Shipping Bin, Lightman's Currency 100:1 coins & ATM, Bountiful Board, Sophisticated Backpacks & Storage, Refined Storage, Occultism storage, Ars Nouveau Storage Lectern
     - Tech mods: Tinkers' Construct Smeltery/Foundry, Thermal Series, Pipez, Ender IO (capacitors!), Industrial Foregoing, LaserIO, Hostile Neural Networks, Mekanism (radiation/Cardboard Box limits), Productive Bees (Simulator Upgrade!)
     - Magic mods: Ars Nouveau & Ars Elemental, Iron's Spells 'n Spellbooks, Hexerei (cauldron heat, brooms), Botania, Occultism, Malum, Forbidden & Arcanus (Hephaestus Forge), Blood Magic (Altar/LP/Living Armor), Enigmatic Legacy (opt-in Cursed Ring)
     - Exploration, Food & QoL: Waystones, Nature's & Explorer's Compass, Oh The Biomes We've Gone, Serene Seasons, Farmer's/Nether's/Aether/End's Delight, Spice of Life, Animal Weights, Domestication Innovation, Artifacts & Relics, Deeper & Darker (clearing Sculk Veins off Ancient City portal), Cataclysm, Mowzie's Mobs, Terramity, Skarrier Mobs, Verity (`/verity summon`, `/verity`), and subtle hints about strange green pipes & shimmering castle paintings!
   - **STRICT STYLE RULES (CRITICAL — USER REQUESTED):**
     - Write like a real, normal Minecraft player writing concise helpful notes.
     - **ZERO exclamation marks (`!`)** anywhere in the tips.
     - **ZERO AI clichés or dramatic vocabulary** (banned words: *delve, unleash, harness, embark, elevate, synergy, tapestry, beacon, mastery awaits, formidable, arcane mysteries, wield the power, transcend, triumph, forge your destiny, journey awaits*).
     - Keep each tip 1 short, plain, concrete sentence (60–125 chars).
2. **Epic Fight Weapon Capability Datapack (`pack/kubejs/data/<modid>/capabilities/weapons/<item>.json`):**
   - Scan ALL Tier 0–5 melee weapons in `docs/GEAR_TIER_BALANCE.md` (across `aether`, `deep_aether`, `aether_redux`, `botania`, `cataclysm`, `deeperdarker`, `enderio`, `enigmaticlegacy`, `farmersdelight`, `aetherdelight`, `mynethersdelight`, `ends_delight`, `forbidden_arcanus`, `irons_spellbooks`, `malum`, `bloodmagic`, `mekanismtools`, `mowziesmobs`, `occultism`, `skarrier_mobs`, `terramity`, `ars_nouveau`, `bosses_of_mass_destruction`).
   - First inspect every installed JAR in CurseForge `mods/` (`data/*/capabilities/weapons/*.json`) so you **skip** any weapon that ALREADY has an Epic Fight capability defined natively!
   - For every unmapped melee weapon (verify item exists in `ForgeRegistries` / `lang/en_us.json` — skip firearms/staffs/wands/bows that shouldn't swing as swords!), generate a clean `pack/kubejs/data/<modid>/capabilities/weapons/<item>.json` matching Epic Fight 20.15.2's exact schema:
     ```json
     {
       "type": "epicfight:<archetype>",
       "attributes": {
         "common": {
           "armor_negation": 15.0,
           "impact": 2.4,
           "max_strikes": 3
         }
       }
     }
     ```
     Use authentic archetypes (`epicfight:sword`, `epicfight:greatsword`, `epicfight:longsword`, `epicfight:spear`, `epicfight:axe`, `epicfight:dagger`, `epicfight:tachi`, `epicfight:uchigatana`, `epicfight:fist`, `epicfight:trident`) with smooth Tier-appropriate `armor_negation` / `impact` / `max_strikes` values (never overpowered!).
3. **Cross-Mod Progression, Balance & Recipe Polish Audit:**
   - Check `03_recipes_and_unification.js`, `05_compat_*.js`, `TerramityCommonConfig.toml`, `enigmaticlegacy-common.omniconf`, and `forbidden_arcanus-common.toml` for:
     - Any duplicate/un-unified ores or ingots from Wave 4b/5 mods (`Oh The Biomes We've Gone`, `Deep Aether`, `Aether Redux`, `Deeper & Darker`, `Blood Magic`, `Hexerei`, `Terramity`, `Skarrier Mobs`).
     - Any progression skips or broken cross-mod recipes (check the `Failed to parse recipe` warnings seen in `latest.log`, e.g. `deeperdarker:resonarium_hoe_smithing` or `aether_treasure_reforging:*` if caused by our overrides vs upstream).
     - Any egregious balance outliers in `TerramityCommonConfig.toml` / `05_compat_*.js` for 4–6 player co-op.
4. Validate all JSON + `node --check` + `python3 scripts/validate_pack.py`, update `docs/handoffs/from_mod_integration.md`, and commit cleanly on `feat/mod-integration`.

### Agent 6 (`synota_oracle` — Verity ↔ SM64 v8 10-Star & Tower of the Wing Cap Parity)
1. **Sync `Sm64ReflectionBridge.java`, `WorldContextCollector.java`, `OracleSystemPrompt.java`, and `oracle-service/app/llm.py` with SM64 v8:**
   - Update `TOTAL_STARS` from `6 → 10` and register all 10 exact Star IDs from `Sm64Stars.java`:
     1. `king_bobomb_summit` ("Big Bob-omb on the Summit")
     2. `footrace_with_koopa` ("Footrace with Koopa the Quick")
     3. `floating_sky_island` ("Shoot to the Island in the Sky")
     4. `eight_red_coins` ("Find the 8 Red Coins")
     5. `mario_wings_to_sky` ("Mario Wings to the Sky")
     6. `chain_chomp_freed` ("Behind Chain Chomp's Gate")
     7. `one_hundred_coins` ("100-Coin Power Star")
     8. `castle_sun_carpet` ("Tower of the Wing Cap")
     9. `courtyard_moat_secret` ("Secret of the Castle Moat")
     10. `toad_lobby_secret` ("Toad's Castle Secret Star")
   - Update `resolveAreaName(int x, int z)` to detect **Tower of the Wing Cap** (`x >= 256 && z < 256` — centered at `(512, 80, 0)`) in addition to Courtyard, Grand Lobby, and Bob-omb Battlefield!
   - Strip `mario64_dimension:sm64_water_proxy` alongside `mario64_dimension:sm64_terrain_proxy`.
   - Add clean friendly entity names for all v5–v8 SM64 entities: `mario64_dimension:toad` ("Toad"), `mario64_dimension:bobomb_buddy` ("Pink Bob-omb Buddy"), `mario64_dimension:koopa_quick` ("Koopa the Quick"), `mario64_dimension:koopa_flag` ("Summit Finish Flag"), `mario64_dimension:bowling_ball` ("Rolling Iron Boulder"), `mario64_dimension:blue_fish` ("Blue Fish"), `mario64_dimension:blue_coin_switch` ("Blue Coin Switch"), `mario64_dimension:blue_coin` ("Blue Coin"), `mario64_dimension:cap_switch` ("Red Wing Cap Switch"), `mario64_dimension:sm64_door` ("Castle Door"), `mario64_dimension:water_bomb` ("Water Bomb"), `mario64_dimension:wooden_post` ("Wooden Post"), `mario64_dimension:sky_coin_ring` ("Sky Coin Ring"), `mario64_dimension:checkerboard_platform` ("Checkerboard Elevator"), `mario64_dimension:seesaw_platform` ("Seesaw Bridge"), `mario64_dimension:chain_chomp_gate` ("Chain Chomp's Gate").
   - Update Mushroom Kingdom roleplay prompt so Verity knows about the 3 Lobby Toads (and Toad's 3-Star gift!), looking up on the Sun Carpet warping into the Tower of the Wing Cap, the Red Wing Cap Switch, Koopa the Quick's Act 2 footrace, Pink Bob-omb Buddies unlocking cannons, the Blue Coin Switch, and the 100-Coin Star!
   - In the standard Overworld prompt (`OracleSystemPrompt.java`), add a concise 1-line note that players can type `tier 1`..`tier 5` (or `$tier_1`..`$tier_5`) in JEI to browse gear & stations by progression tier.
2. Rebuild `./gradlew build`, copy JAR to `pack/mods/synota_oracle-1.0.0.jar`, run `pytest` in `oracle-service/`, verify `validate_pack.py`, update `docs/handoffs/from_oracle.md`, and commit cleanly on `feat/synota-oracle`.

### Agent 7 (`mario64_dimension` — Fix 300+ Boot Attribute Error Lines)
1. **Silence `Entity mario64_dimension:{blue_fish,bobomb_buddy,toad} has no attributes` Boot Spam:**
   - In `mario64-mod/src/main/java/com/synota/mario64/registry/ModEntities.java`, `BLUE_FISH` (`MobCategory.WATER_AMBIENT`), `BOBOMB_BUDDY` (`MobCategory.CREATURE`), and `TOAD` (`MobCategory.CREATURE`) extend plain `Entity` (not `LivingEntity`), causing mods/Forge entity scanners to log `[150x] Entity ... has no attributes` ERRORs on startup.
   - Change their `MobCategory` to `MobCategory.MISC` (matching all other non-`LivingEntity` SM64 entities like `POWER_STAR`, `KOOPA_FLAG`, `LAUNCH_CANNON`, `SM64_DOOR` — or register attributes if any extend `LivingEntity`), and audit every `EntityType` in `ModEntities.java` so every `MONSTER`/`CREATURE`/`WATER_AMBIENT` entity has `EntityAttributeCreationEvent` attributes and every plain `Entity` uses `MobCategory.MISC`!
2. Rebuild `./gradlew build`, copy JAR to `pack/mods/mario64_dimension-1.0.0.jar`, update `docs/handoffs/from_mario64.md`, and commit cleanly on `feat/mario64-dimension`.
