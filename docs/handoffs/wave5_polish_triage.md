# Wave 5 Polish, Expansion Tie-Up & Playtest Bug Triage

> **Prepared by:** Main / Integrator  
> **Baseline Release:** `0.7.0-wave4` (`main` @ `4949f25`)  
> **Trigger:** Live Wave 4 playtest (6 screenshots + `latest.log` + strict 200-JAR item-ID audit) + Wave 4b expansion mods (`Blood Magic`, `Ars Elemental`, `Hexerei`, `Deep Aether`, `The Aether: Redux`, `Deeper and Darker`, `End's Delight`, `Supplementaries`, `Chipped`, `CTOV`, `Dungeons and Taverns`, `YUNG's Better End Island`, `Nature's Compass`, `Explorer's Compass`) + Agent 4's finished mob-tier research & pending `Oh The Biomes We've Gone` biome/mob pass.  
> **Goal:** Eliminate every Wave 4 playtest rough edge, complete the Weapons & Armors Questbook showcase + Combat Manual descriptions + expanded Skill Trees + clean empty-inventory first join + working Gemini 3.x Oracle + full biome/mob tier mapping so the pack is rock-solid for co-op playtesting with friends.

---

## Executive Triage Matrix (All 10 Wave 4 Playtest Items)

| # | Playtest Finding | Root Cause (Verified) | Owner | Exact Fix |
| :-: | :--- | :--- | :---: | :--- |
| **1** | Supplementaries `"Warning: Amendments is not installed"` launch screen | `supplementaries-client.toml` `[general]` `no_amendments_screen = false` | **Agent 4** | Ship `pack/config/supplementaries-client.toml` with `[general]` `no_amendments_screen = true` (and `no_optifine_warn_screen = true`). |
| **2** | Main menu shows `The Aether: Redux` custom title screen | `cumulus_menus-client.toml` defaulted `"Active Menu" = "aether_redux:aether_redux_menu"` | **Agent 5** | Ship `pack/config/cumulus_menus-client.toml` (`"Enable Menu API" = false`, `"Active Menu" = "cumulus_menus:minecraft"`, `"Enables menu selection button" = false`) + disable Aether top-right menu buttons in `pack/config/aether-client.toml`. |
| **3** | Broken / `? Missing Item` icons in Questbook (`mynethersdelight:nether_stove`, `stuffed_hoglin`, `terramity_guidebook`, etc.) | **Strict 200-JAR audit found ALL 3 broken IDs across all 15 chapters (0 in Shipping Bin / Bountiful):**<br>1. `mynethersdelight:nether_stove` → **`mynethersdelight:nether_bricks_stove`**<br>2. `mynethersdelight:stuffed_hoglin` → **`mynethersdelight:roast_stuffed_hoglin`** (or `plate_of_stuffed_hoglin`)<br>3. `terramity:terramity_guidebook` → **`{ id: "patchouli:guide_book", Count: 1b, tag: { "patchouli:book": "terramity:terramity_guidebook" } }`** (icon: `terramity:terramity_guidebook_icon` or the Patchouli book NBT!) | **Agent 2** | Fix all 3 broken IDs in `side_culinary_and_ranching.snbt` & `side_terramity_and_skarrier.snbt`, and verify EVERY item/entity/book ID in all chapters (including new chapters) against actual JAR models/recipes. |
| **4** | Combat Manuals in Market lack clear descriptions of what each skill does | All 32 entries in `market_combat_manuals.snbt` currently only say `"Frontier Guild Market trade. (...)"` | **Agent 2** | Rewrite every manual's `description: [...]` in `market_combat_manuals.snbt` with exact slot type (`Dodge` / `Guard` / `Passive` / `Mover` / `Identity`), clear mechanical behavior, and playstyle tips (verified against Epic Fight & WoM `en_us.json`!). |
| **5** | Add a **Weapons & Armors** Questbook tab showing sets unlocked per tier | No unified visual reference showing craftable armor sets & signature weapons per Tier `0` → `5` | **Agent 2** | Add new optional showcase chapter `side_weapons_and_armors.snbt` under `Side Guides & Expeditions` (`3B8D4F129C60A7E5`) with 6 clean Tier `0`–`5` rows covering every major armor set & weapon line (verified item IDs only so JEI `R`/`U` lookup works on every icon!). |
| **6** | Expand Skill Trees (`puffish_skills`) with deeper stepping-stones, harder Combat multi-classing, **non-bridging Keystones**, & rebalanced XP | Currently `combat` has 41 nodes (4×10) and `mining`/`farming`/`exploration` have 12 nodes each; ALL `connections.json` edges are `"bidirectional"`, allowing players to hop across branches via `*_key`! | **Agent 3** | Expand all 4 trees (`combat` to ~61–69 nodes; `mining`/`farming`/`exploration` to ~18–22 nodes each), wire ALL keystones using **unidirectional incoming edges ONLY** (`normal.unidirectional`, ZERO outgoing edges from keystones!) so players can never bridge across sides, and rebalance `experience.json` curves & `level_limit` so maxing **one** full Combat branch takes many hours and multi-classing requires extreme endgame grinding. |
| **7** | First-join advancement spam (`[Coin Storage]`, `[My first penny!]`, `[Welcome To Dusty Decorations!]`) + Weather Glass chat nag; player should start empty-handed | `01_welcome_and_stages.js` gives `guild_charter` + `wallet_leather` + `25 coin_copper` on login; `dustydecorations` auto-grants `welcome_to_dusty_decor` on Overworld entry; `weatherglass.properties` lacks `chipped`/`deeperdarker` | **Agent 2** + **Agent 4** + **Agent 5** | • **Agent 2:** Remove all starter `player.give(...)` calls from `PlayerEvents.loggedIn` in `01_welcome_and_stages.js`; in `tier_0_homestead.snbt` Quest 1 (`Welcome to the Frontier Guild`), remove `farmersdelight:flint_knife` and reward `lightmanscurrency:wallet_leather` + `50x lightmanscurrency:coin_copper` instead.<br>• **Agent 4:** Silence `pack/kubejs/data/dustydecorations/advancements/welcome_to_dusty_decor.json` (`show_toast: false`, `announce_to_chat: false`, `hidden: true`).<br>• **Agent 5:** Pre-enable `chipped,deeperdarker,hexerei,supplementaries` (+ `biomeswevegone` once added) in `pack/config/weatherglass.properties`. |
| **8** | Duplicate top-left Tier Crest banner when Inventory (`E`) or Pause (`Esc`) is open | `SynotaHudOverlays.renderTierCrest` & `renderCoinHud` do NOT check `mc.screen`, so the live HUD crest at `(8, 8)` still renders underneath `GuildDrawerScreenOverlay`'s screen-aware crest! | **Agent 1** | In `SynotaHudOverlays.java`, skip `renderTierCrest`, `renderCoinHud`, and `renderLockedItemPill` whenever `mc.screen != null && !(mc.screen instanceof ChatScreen)`. |
| **9** | Oracle HTTP 404 on `gemini-2.5-flash` at `generativelanguage.googleapis.com` | **Verified in `latest.log` line 12897:** Key (`AQ.A...3XAQ`) & URL worked! Google replied: `This model models/gemini-2.5-flash is no longer available to new users. Please update your code to use models/gemini-3.8-flash...` | **Agent 6** | Switch default model in `OracleConfig.java` & `oracle-service/` to **`gemini-3.5-flash-lite`** (15 RPM for 4–6 co-op players; document `gemini-3.8-flash` [5 RPM] as high-reasoning option), show the actual `apiErr` message in HTTP 404 chat errors, and add OP command **`/oracle models`** (`GET <baseUrl>/models`) to list live valid model slugs in-game! |
| **10** | Agent 4 finished mob-tier research + needs to install/research **Oh The Biomes We've Gone** & assign biomes/mobs across all new mods | `synota-wt-mods` has 11 uncommitted mob-tier files on `b1de287`; `Oh The Biomes We've Gone` (`oh-the-biomes-weve-gone`) is NOT in `pack/mods/` yet | **Agent 4** | Commit/merge Agent 4's finished mob-tier work cleanly with `main`, install `oh-the-biomes-weve-gone` (+ required Forge 1.20.1 deps `corgilib` & `oh-the-trees-youll-grow`), audit ALL biome IDs across BWG + Wave 4b mods (`deep_aether`, `aether_redux`, `deeperdarker`, `ars_elemental`, `hexerei`), update `pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_{0..4}.json`, and assign all researched mobs to their exact tiers & biomes! |

---

## Strict Wave 5 File Ownership (Zero Merge Conflicts)

| Agent | Worktree / Branch | Exclusive Wave 5 Ownership | MUST NOT Touch |
| :---: | :--- | :--- | :--- |
| **Agent 1** | `synota-wt-core` (`feat/synota-core`) | `companion-mod/**`, `pack/mods/synota_core-1.0.0.jar`, `docs/handoffs/from_synota_core.md` | `pack/config/**`, `pack/kubejs/**`, `oracle-mod/**`, `pack/mods/*.pw.toml` |
| **Agent 2** | `synota-wt-quests` (`feat/quests-and-gating`) | `pack/config/ftbquests/**`, `pack/kubejs/server_scripts/01_welcome_and_stages.js`, `02*_gating*.js`, `04*_bosses*.js`, `docs/handoffs/from_quests_gating.md` | `pack/config/puffish_skills/**`, `pack/kubejs/data/**`, `pack/mods/**`, `pack/config/*.toml` |
| **Agent 3** | `synota-wt-economy` (`feat/skills-and-economy`) | `pack/config/puffish_skills/**`, `pack/kubejs/data/shippingbin/**`, `pack/kubejs/data/bountiful/**`, `pack/kubejs/server_scripts/06_loot_balance.js`, `docs/handoffs/from_skills_economy.md` | `pack/kubejs/data/synota/tags/worldgen/biome/**` *(handed to Agent 4 for Wave 5!)*, `pack/config/ftbquests/**`, `pack/mods/**` |
| **Agent 4** | `synota-wt-mods` (`feat/mod-integration`) | `pack/mods/*.pw.toml`, `pack/index.toml`, `pack/config/supplementaries-client.toml`, `pack/config/defaultoptions/keybindings.txt`, `pack/kubejs/data/synota/tags/worldgen/biome/**`, `pack/kubejs/data/synota/forge/biome_modifier/**`, `pack/kubejs/data/skarrier_mobs/**`, `pack/kubejs/data/terramity/**`, `pack/kubejs/data/dustydecorations/**`, `pack/kubejs/server_scripts/03_recipes_and_unification.js`, `05_compat_*.js`, `pack/kubejs/client_scripts/00_synota_tooltips.js`, `01_jei_cleanup.js`, `docs/handoffs/from_mod_integration.md` | `pack/config/cumulus_menus-client.toml`, `pack/config/aether-client.toml`, `pack/config/weatherglass.properties`, `pack/config/entityculling.json`, `pack/config/ftbquests/**`, `pack/config/puffish_skills/**` |
| **Agent 5** | `synota-wt-visuals` (`feat/visuals-and-perf`) | `pack/config/cumulus_menus-client.toml`, `pack/config/aether-client.toml`, `pack/config/weatherglass.properties`, `pack/config/entityculling.json`, client visual/perf configs, `docs/handoffs/from_visuals_perf.md` | `pack/config/supplementaries-client.toml`, `pack/mods/*.pw.toml`, `pack/kubejs/**`, `companion-mod/**` |
| **Agent 6** | `synota-wt-oracle` (`feat/synota-oracle`) | `oracle-mod/**`, `oracle-service/**`, `pack/mods/synota_oracle-1.0.0.jar`, `docs/handoffs/from_oracle.md` | Everything under `pack/config/**`, `pack/kubejs/**`, `companion-mod/**` |

> **All 5 Stability Hotfixes (NEVER REVERT):**
> 1. `pack/config/badoptimizations.txt`: `enable_entity_flag_caching: false`, `enable_sky_angle_caching_in_worldrenderer: false`, `enable_sky_color_caching: false`
> 2. `pack/config/DistantHorizons.toml`: `_version = 5`, `rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"`
> 3. `pack/config/embeddium-options.json`: `use_advanced_staging_buffers: false`
> 4. `pack/config/embeddium-mixins.properties`: `mixin.features.render.world.clouds=false`
> 5. `pack/config/fml.toml`: `earlyWindowControl = false`

---

## Detailed Agent-by-Agent Wave 5 Work Orders

### Agent 1 — `synota_core` (`synota-wt-core`)
1. **[P0] Fix Duplicate Top-Left Tier Crest Banner on Inventory & Pause Screens:**
   - In `companion-mod/src/main/java/com/synota/core/client/SynotaHudOverlays.java`:
     - In `renderTierCrest(...)`, `renderCoinHud(...)`, and `renderLockedItemPill(...)`, return early whenever `mc.screen != null && !(mc.screen instanceof ChatScreen)`.
     - Verify `GuildDrawerScreenOverlay.java` remains the sole renderer on `PauseScreen` and `AbstractContainerScreen<?>` (including Inventory, Creative Inventory, Chests, Crafting Tables, and Wallets), and that nothing duplicates or collides with FTB Library's top-left icons.
2. **[P1] Wave 4b Expansion Awareness in `BiomeTierResolver` & `StructureDiscoveryHandler`:**
   - **`BiomeTierResolver.java`:**
     - Add dimension checks: `deeperdarker:otherside` → `TIER_3` (or `TIER_4` danger cues with `ABYSSAL_VOID` / Sculk palette), `bloodmagic:dungeon` → `TIER_4`.
     - Add namespace/biome handling: `deeperdarker:*` (`TIER_3`), `ars_elemental:*` (`TIER_1`), `hexerei:willow_swamp` (`TIER_1`), plus future-proof keyword coverage for `biomeswevegone:*` biomes (using the existing `TIER_1_KEYWORDS` / `TIER_2_KEYWORDS` + safe `TIER_0` default for peaceful homestead forests/plains/meadows!).
   - **`StructureDiscoveryHandler.java`:**
     - Register discovery banners for verified Wave 4b landmarks:
       - `deep_aether:brass_dungeon` (*"Brass Dungeon"*, `"Deep Aether · Eye of the Storm"`, Tier 2)
       - `deeperdarker:ancient_temple` (*"Ancient Temple"*, `"The Otherside · Sculk Citadel"`, Tier 3)
       - `hexerei:baba_yaga_hut`, `hexerei:dark_coven`, `hexerei:nature_coven` (Tier 1–2)
       - `ars_elemental:starbuncle_shrine` (Tier 1)
       - Major `nova_structures:*` landmarks (`illager_manor`, `undead_crypt`, `witch_villa`, `stray_fort`, `ruin_town`, `donjon`, `conduit_ruin`, Tier 1–2).
3. Rebuild `pack/mods/synota_core-1.0.0.jar` (`./gradlew build`), confirm clean compile & zero regressions, update `docs/handoffs/from_synota_core.md`, and commit on `feat/synota-core`.

---

### Agent 2 — Quests, Bosses & Gating (`synota-wt-quests`)
1. **[P0] Fix ALL 3 Broken / Missing Item IDs Across the Questbook:**
   - `pack/config/ftbquests/quests/chapters/side_culinary_and_ranching.snbt`:
     - Replace `mynethersdelight:nether_stove` (both icon & task) → **`mynethersdelight:nether_bricks_stove`** (verified in `MyNethersDelight-1.20.1-1.10.4-backport.1.jar`!).
     - Replace `mynethersdelight:stuffed_hoglin` (both icon & task) → **`mynethersdelight:roast_stuffed_hoglin`** (feast block item; or `mynethersdelight:plate_of_stuffed_hoglin`).
   - `pack/config/ftbquests/quests/chapters/side_terramity_and_skarrier.snbt`:
     - Replace `terramity:terramity_guidebook` (chapter icon, quest icon, Gob icon, and item task) →
       - For the item task (`76C1D72FD283878F`): `{ id: "patchouli:guide_book", Count: 1b, tag: { "patchouli:book": "terramity:terramity_guidebook" } }`
       - For icons: `{ id: "patchouli:guide_book", Count: 1b, tag: { "patchouli:book": "terramity:terramity_guidebook" } }` (or `terramity:terramity_guidebook_icon` if FTB Quests icon renders cleanly — Patchouli book item with NBT tag renders the actual book sprite AND lets players click it in JEI!).
   - Also run a quick check on all 15+ SNBT files to confirm zero other invalid item/entity IDs exist.
2. **[P0] Clean Empty-Inventory First Join (Zero Login Advancement Spam):**
   - `pack/kubejs/server_scripts/01_welcome_and_stages.js`:
     - In `PlayerEvents.loggedIn`, **remove** `player.give('synota:guild_charter')`, `player.give('lightmanscurrency:wallet_leather')`, and `player.give(Item.of('lightmanscurrency:coin_copper', 25))`! Keep `synota_initialized`, `synotaGrantStage(..., T0, true, true)`, the welcome chat lines, and the `synota toast` induction banner so players spawn completely empty-handed with ZERO Lightman's Currency login advancement spam.
   - `pack/config/ftbquests/quests/chapters/tier_0_homestead.snbt`:
     - On Quest 1 (`Welcome to the Frontier Guild`, `1D8327667A7F38DA`):
       - **Remove** the `farmersdelight:flint_knife` reward (`229B7B0AA50F75E6`).
       - Reward **`lightmanscurrency:wallet_leather`** (1x) + **`lightmanscurrency:coin_copper`** (count: `50` — combining the old 25 login + 25 quest starter coins!) so players receive their Wallet & starter Copper Coins only once they open the Questbook and claim Quest 1.
       - Update Quest 1's subtitle/description (and Quest 3's Kitchen hint if it assumes a free Flint Knife) accordingly!
3. **[P1] Detailed Combat Manual Descriptions (`market_combat_manuals.snbt`):**
   - Replace the boilerplate `"Frontier Guild Market trade. (...)"` descriptions on all **32** Epic Fight & Weapons of Miracles manuals with rich, accurate descriptions covering:
     1. **Skill Slot / Category** (`Dodge`, `Guard`, `Passive`, `Mover`, or `Identity`),
     2. **Exact mechanical effect** (verified against Epic Fight / WoM `en_us.json` — e.g., `Roll` vs `Step` vs `Shadow Step` vs `Ender Step`, `Guard` vs `Parrying` vs `Impact Guard` vs `Counter Attack` vs `Vengeful Parry` vs `Perfect Bulwark`, `Technician`, `Swordmaster`, `Stamina Pillager`, `Endurance`, `Berserker`, `Phantom Ascent`, `Hypervitality`, `Forbidden Strength`, `Emergency Escape`, `Demolition Leap`, `Death Harvest`, `Mindset`, `Revelation`, `Meteor Slam`, `Dodge Master`, `True Wrath`, `Essence Extortion`, `Soul Protection`, `Lunar Eclipse`, `Solar Arcano`, `Demonic Ascension`, `Time Travel`),
     3. **Build / Weapon Synergy Tip** so players know *why* to buy it!
4. **[P1] New Questbook Tab: Weapons & Armors Showcase (`side_weapons_and_armors.snbt`):**
   - Create `pack/config/ftbquests/quests/chapters/side_weapons_and_armors.snbt` under chapter group `3B8D4F129C60A7E5` (`Side Guides & Expeditions`), `order_index: 4`.
   - Organize cleanly into **6 horizontal Tier lanes (`Tier 0` → `Tier 5`)**, showing the major craftable armor sets & weapon lines unlocked at each tier (each quest `optional: true`, with checkmark/inspect showcase tasks or item showcase icons so players can hover/press `R` in JEI directly from the quest icons to browse recipes without being forced to craft every set!):
     - **Tier 0:** Stone/Flint/Copper basics & Leather/Copper utility gear (`farmersdelight:flint_knife`, `minecraft:leather_chestplate`, `minecraft:bow`).
     - **Tier 1:** Iron/Bronze/Tinkers' Construct T1 Forged Tools & Plate (`tconstruct:cleaver`/`pickaxe`), Ars Nouveau Novice (`ars_nouveau:novice_robes`), Iron's Spells Apprentice/Wandering Magician (`irons_spellbooks:wandering_magician_chestplate`), Hexerei Witch Attire (`hexerei:witch_chestplate`), Epic Fight / WoM Iron-tier weapons.
     - **Tier 2:** Diamond/Steel/Invar, Aether Zanite & Gravitite (`aether:zanite_chestplate`, `aether:gravitite_chestplate`), Deep Aether Skyjade / Stratus / Stormforged (`deep_aether:skyjade_chestplate`, `stratus_chestplate`, `stormforged_chestplate`), Aether Redux Veridium (`aether_redux:infused_veridium_sword`), Botania Manasteel (`botania:manasteel_chestplate`), Terramity Dimlite / Cosmilite / Virentium (`terramity:dimlite_chestplate`, `virentium_chestplate`), Skarrier Resisteel (`skarrier_mobs:resisteel_chestplate`), Ars Elemental Elemental Robes (`ars_elemental:fire_robes`).
     - **Tier 3:** Netherite, Botania Elementium (`botania:elementium_chestplate`), Malum Soul Stained Steel (`malum:soul_stained_steel_chestplate`), Forbidden & Arcanus Tyr/Draco (`forbidden_arcanus:draco_arcanus_chestplate`), Blood Magic Living Armor (`bloodmagic:livingplate`), Deeper & Darker Resonarium (`deeperdarker:resonarium_chestplate`), Terramity Hellspec / Conductite (`terramity:hellspec_chestplate`, `conductite_chestplate`), Skarrier Deep Alloy / Invulnerite (`skarrier_mobs:deep_alloy_chestplate`).
     - **Tier 4:** Cataclysm Ignitium & Cursium (`cataclysm:ignitium_chestplate`, `cursium_chestplate`), Mekanism MekaSuit & Meka-Tool (`mekanism:mekasuit_bodyarmor`, `mekanism:meka_tool`), Botania Terrasteel (`botania:terrasteel_chestplate`), Deeper & Darker Warden Armor (`deeperdarker:warden_chestplate`), Blood Magic Hellforged (`bloodmagic:ingot_hellforged`), Terramity Void / Nyxium / Reverium (`terramity:void_mage_chestplate` — **VERIFY exact item ID in JAR first!**), Skarrier Tyrant Armor (`skarrier_mobs:tyrant_chestplate`), Ars Archmage & Iron's Spells Netherite Mage (`ars_nouveau:archmage_robes`, `irons_spellbooks:netherite_mage_chestplate`).
     - **Tier 5:** Terramity Black Matter / Profanum / Antiprism & Convergence Apex gear (`terramity:antiprism`, `synota:convergence_catalyst`).
   - **MANDATORY:** Verify EVERY single item ID in `side_weapons_and_armors.snbt` against the actual JAR item models/recipes before committing — ZERO unverified IDs!
5. **[P2] Gate & Integrate Wave 4b Expansion Mods (`02*_gating*.js` + existing chapters):**
   - Cleanly gate `hexerei` (Tier 1–2 Magic), `ars_elemental` (Tier 2–4 Magic), `deep_aether` + `aether_redux` (Tier 2 Aether — including `skyjade_ore` & `veridium_ore`), `bloodmagic` (Tier 3–4 Magic — including `bloodmagic:dungeon_ore` & `bloodmagic:dungeon` dimension), `deeperdarker` (Tier 3–4 Otherside — dimension `deeperdarker:otherside` + `warden_*` in Tier 4, `resonarium_*` in Tier 3), and `ends_delight` (Tier 4 Culinary — add a Tier 4 End's Delight quest in `side_culinary_and_ranching.snbt`!).
   - Follow Rhino `var`-only rules and FTB Quests `\\& ` escaping!

---

### Agent 3 — Skill Trees, Economy & Loot (`synota-wt-economy`)
1. **[P0] Expand All 4 Pufferfish's Skills Trees (`pack/config/puffish_skills/categories/{combat,mining,farming,exploration}/`):**
   - **Non-Bridging Keystones (CRITICAL):**
     - Remove EVERY outgoing edge from all 7 keystones (`melee_key`, `arcane_key`, `ranged_key`, `bulwark_key`, `mining_key`, `farming_key`, `exploration_key`)!
     - Wire each keystone strictly via `"normal": { "unidirectional": [ [ "<deep_side_a_node>", "<keystone>" ], [ "<deep_side_b_node>", "<keystone>" ] ] }` (e.g., after 4–5 skills deep down either sub-branch), so:
       - Players CAN earn the keystone once they've invested deep into a branch,
       - Players **CANNOT** traverse *through* the keystone to cross over to the opposite side or skip intermediate nodes toward an apex!
     - Keep `exclusive.bidirectional` pairs between the two apex ultimates of every branch (`*_apex_a` ↔ `*_apex_b`).
   - **Deeper Intermediate Upgrades (All 4 Tabs):**
     - **`combat` (expand from 41 → ~65 skills: `origin` + 4 branches × 16 nodes):**
       - Each class branch (`melee`, `arcane`, `ranged`, `bulwark`) gains 2–3 additional intermediate tiers per sub-branch (`1 -> 2a/2b -> 3a/3b -> 4a/4b -> 5a/5b -> 6a/6b -> 7a/7b -> apex_a/apex_b`, plus the dead-end unidirectional keystone unlocked from `4a` or `4b`).
       - Fully maxing ONE sub-branch to its apex + keystone takes ~9–10 points, and fully completing an entire class branch (both halves + keystone + chosen apex) takes ~15–16 points.
       - Tune `combat/experience.json` (`level_limit`: ~28–30, steeper mid-to-endgame curve):
         - Levels 1–10: crisp, satisfying progression across Tiers 0–2.
         - Levels 11–18: multi-hour Tier 2–4 commitment letting a player max **one full combat branch** plus light utility.
         - Levels 19–28+: steep endgame grind (`experience_per_level` scaling steeply in the late teens/20s) so heavily speccing into a 2nd/3rd/4th combat class requires true endgame dedication!
     - **`mining`, `farming`, `exploration` (expand from 12 → ~18–20 skills each):**
       - Add 2–3 extra meaningful intermediate upgrades per side before the apex ultimates (`origin -> 1 -> 2a/2b -> 3a/3b -> 4a/4b -> 5a/5b -> 6a/6b -> apex_a/apex_b` + dead-end unidirectional keystone from `4a`/`4b`).
       - Rebalance each category's `level_limit` (~16–18) and `experience.json` curve proportionally so leveling stays brisk early and steadily rewarding through Tier 4–5.
   - **Schema & Runtime Validation:** Strictly match Pufferfish's Skills `0.19.2` JSON schema (valid `x`/`y` non-overlapping grid coordinates, valid `definitions.json` icons & Forge/mod attribute IDs, valid `connections.json` `normal.bidirectional` + `normal.unidirectional` + `exclusive.bidirectional`). Run a Python structural validator confirming zero orphan nodes, zero broken refs, and **zero paths crossing between side A and side B through any keystone**!
2. **[P1] Wave 4b Shipping Bin & Loot Integration:**
   - Add balanced Shipping Bin sell trades (`pack/kubejs/data/shippingbin/trades/`) for verified Wave 4b goods (`ends_delight` Tier 4 meals, `deep_aether` Skyjade/Stratus, `aether_redux` Veridium, `deeperdarker` Warden Carapace / Echo components, `bloodmagic` Slates, `hexerei` crafted herbs/bundles) — verify every item ID against the JARs!
   - Add coin/loot drops in `06_loot_balance.js` for new bosses/elites (`deep_aether:eots_controller`, `deeperdarker:stalker`, `deeperdarker:shriek_worm`, `deeperdarker:shattered`) and ensure zero raw/infinite exploits.
   - **Note:** Do NOT edit `pack/kubejs/data/synota/tags/worldgen/biome/*` in Wave 5 (Agent 4 owns biome tier tag updates this wave while integrating `Oh The Biomes We've Gone` & Wave 4b biomes!).

---

### Agent 4 — Mod Integration & Cross-Mod Polish (`synota-wt-mods`)
> **First Step (Preserve Your Finished Work!):** Your worktree currently has 11 uncommitted files from your finished mob-tier research on top of `b1de287`. Commit those finished changes first on `feat/mod-integration`, then `git merge main` (resolving `pack/index.toml` cleanly via `packwiz refresh` later) so you have all Wave 4 changes and `docs/handoffs/wave5_polish_triage.md` before starting Wave 5!

1. **[P0] Silence Supplementaries `"Warning: Amendments is not installed"` Screen:**
   - Create `pack/config/supplementaries-client.toml` setting `[general]` `no_amendments_screen = true` (and `no_optifine_warn_screen = true`), verified against Supplementaries `3.1.45`'s exact `[general]` table!
2. **[P0] Silence Dusty Decorations First-Join Advancement Spam:**
   - Override `pack/kubejs/data/dustydecorations/advancements/welcome_to_dusty_decor.json` setting `"show_toast": false`, `"announce_to_chat": false`, `"hidden": true` so players never get `[Welcome To Dusty Decorations!]` blasted into chat upon spawning.
3. **[P0] Install `Oh The Biomes We've Gone` + Complete Full Biome & Mob Tier Mapping:**
   - Note: `Oh The Biomes We've Gone` is NOT installed in `pack/mods/` yet! Install the 1.20.1 Forge version via `/Users/frankieschulte/go/bin/packwiz curseforge install` (including its required Forge 1.20.1 dependencies `corgilib` and `oh-the-trees-youll-grow`, verifying zero missing deps or version pin conflicts!).
   - Inspect ALL biome IDs from:
     - `Oh The Biomes We've Gone` (`biomeswevegone:*`)
     - ALL Wave 4b newly added mods (`deep_aether:*`, `aether_redux:*`, `deeperdarker:*`, `ars_elemental:*`, `hexerei:*`, plus check `bloodmagic` / `ctov` / `dungeons_andtaverns` / any other installed mods for new biomes or mobs!).
   - Update `pack/kubejs/data/synota/tags/worldgen/biome/biome_tier_{0,1,2,3,4}.json` so EVERY Overworld, Aether, Nether, Otherside, and End biome across Vanilla, Terralith, Tectonic, Oh The Biomes We've Gone, Deep Aether, Aether Redux, Deeper & Darker, Ars Elemental, Hexerei, Incendium, and Nullscape is assigned to its proper tier (keeping peaceful plains/meadows/starter forests in `biome_tier_0`!).
   - Apply all researched **mob-to-tier & biome spawn assignments** cleanly across `skarrier_mobs`, `terramity`, and any other newly checked mods (`mowziesmobs`, `deeperdarker`, `deep_aether`, `aether_redux`, `naturalist`, etc.) — ensuring `biome_tier_0` Homestead stays welcoming while Tiers 1–4 biomes scale cleanly in danger and atmospheric fit!
   - Also check `pack/config/defaultoptions/keybindings.txt` for any new keybinds from `biomeswevegone` / `corgilib` / `oh-the-trees-youll-grow` and pin conflicts to `unknown`.
   - Document the complete `biomeswevegone` + Wave 4b biome tier list and any `weatherglass.properties` / `entityculling.json` additions in `docs/handoffs/from_mod_integration.md`, run `/Users/frankieschulte/go/bin/packwiz refresh`, and commit cleanly on `feat/mod-integration`.

---

### Agent 5 — Visual Overhaul & Performance (`synota-wt-visuals`)
1. **[P0] Revert Main Menu Back to Normal Default Minecraft Title Screen:**
   - Create `pack/config/cumulus_menus-client.toml`:
     ```toml
     [Menu]
     	#Determines whether the Menu API is enabled or not
     	"Enable Menu API" = false
     	#Sets the current active menu title screen
     	"Active Menu" = "cumulus_menus:minecraft"
     	#Adds a button to the top right of the main menu screen to open a menu selection screen
     	"Enables menu selection button" = false
     ```
   - Update `pack/config/aether-client.toml`:
     - Keep `"Enables Aether menu button" = false`, `"Enables world preview" = false`.
     - Set `"Enables toggle world button" = false`, `"Enables quick load button" = false`, and `"Disable Cumulus button" = true` so the vanilla Minecraft title screen renders 100% cleanly without Aether/Cumulus corner buttons!
2. **[P0] Pre-Enable Weather Glass for Wave 4b Mods (Silence First-Join Chat Prompt):**
   - Update `pack/config/weatherglass.properties`:
     - Append `chipped,deeperdarker,hexerei,supplementaries` (and `biomeswevegone` so once Agent 4 installs BWG it won't prompt either!) to `glass_mods_auto`.
     - Ensure `glass_mods_off=` is completely empty!
3. **[P1] Update Entity Culling Whitelist for Wave 4b Bosses & Ritual Stations:**
   - Append to `pack/config/entityculling.json`:
     - Entities: `deep_aether:eots_controller`, `deep_aether:eots_segment`, `deeperdarker:stalker`, `deeperdarker:shriek_worm`, `deeperdarker:shattered`
     - Block Entities (`blockEntityWhitelist`): `bloodmagic:altar`, `hexerei:mixing_cauldron`
4. **[P1] Guard All 5 Stability Hotfixes:**
   - Verify `badoptimizations.txt`, `DistantHorizons.toml`, `embeddium-options.json`, `embeddium-mixins.properties`, and `fml.toml` remain 100% intact. Update `docs/handoffs/from_visuals_perf.md` and commit on `feat/visuals-and-perf`.

---

### Agent 6 — `synota_oracle` Standalone AI Helper & Sidecar (`synota-wt-oracle`)
1. **[P0] Fix Gemini HTTP 404 & Upgrade Default Model (Gemini 3.x):**
   - **Verified Root Cause (`latest.log` line 12897):** Google retired `models/gemini-2.5-flash` for new keys (`"This model models/gemini-2.5-flash is no longer available to new users. Please update your code to use models/gemini-3.8-flash..."`). Both the user's `AQ.A...3XAQ` key and `https://generativelanguage.googleapis.com/v1beta/openai/chat/completions` authenticated properly!
   - Update `DEFAULT_MODEL` in `OracleConfig.java` (plus help strings/comments) AND `oracle-service/app/config.py`, `oracle-service/app/llm.py`, `oracle-service/.env.example` from `gemini-2.5-flash` to **`gemini-3.5-flash-lite`** (15 RPM on free tier — 3x higher than the 5-RPM Flash models, ideal for a 4–6 player co-op server!). Also document `gemini-3.8-flash` (5 RPM, deeper reasoning) and `gemini-3.1-flash-lite` (15 RPM) as tested alternatives in help text & `from_oracle.md`.
   - **Better 404 Error Reporting (`OracleHttpClient.java`):** In `friendlyHttpError(404, apiErr, backend)`, include a concise sanitized snippet of `apiErr` (and do NOT truncate `extractApiError` before 260 chars!) plus a hint: `"Try /oracle models to list available models, or /oracle setmodel gemini-3.8-flash."`
   - **New OP Command: `/oracle models`** (`permissionLevel = 2`, replies privately to sender):
     - Calls `GET <baseUrl>/models` asynchronously with `Authorization: Bearer <apiKey>` (when set), parses the OpenAI-compatible `data[].id` list, and prints the top matching model slugs cleanly in chat (stripping any `models/` prefix if present) so the admin can verify exact live model IDs directly in-game and switch with `/oracle setmodel <id>`!
   - **Safe Migration for Existing `synota_oracle-server.toml`:** If a player/admin still has the retired `gemini-2.5-flash` saved in their local `synota_oracle-server.toml` while targeting `generativelanguage.googleapis.com`, log a clear startup/status warning or auto-hint in `/oracle status` telling them to run `/oracle setmodel gemini-3.5-flash-lite` (or `gemini-3.8-flash`).
2. **[P1] Wave 4b Expansion Diagnostics & Knowledge Refresh:**
   - Add live block/multiblock inspection diagnostics in `DiagnosticEngine.java` for:
     - **Blood Magic** (`bloodmagic:altar` Blood Altar — scan nearby rune tier structure & check LP fluid/contents),
     - **Hexerei** (`hexerei:mixing_cauldron` — check heat source underneath & fluid/contents),
     - **Deeper & Darker** (`deeperdarker:otherside` portal/Heart of the Deep readiness).
   - Update `OracleSystemPrompt.java` & `oracle-service/indexer/` to recognize the new Wave 4b mods (`Blood Magic`, `Ars Elemental`, `Hexerei`, `Deep Aether`, `Aether Redux`, `Deeper & Darker`, `End's Delight`, `Supplementaries`, `Chipped`, `Nature's/Explorer's Compass`) and the upcoming Weapons & Armors / expanded Combat Manual Questbook content.
3. Rebuild `pack/mods/synota_oracle-1.0.0.jar` (`./gradlew build`), run `oracle-service` unit tests (`pytest`), verify zero secrets committed, update `docs/handoffs/from_oracle.md`, and commit on `feat/synota-oracle`.

---

## Reference Appendix — Verified Epic Fight & WoM Skill Descriptions (For Agent 2)

| Skill ID | Official Name | Core Behavior (from JAR `en_us.json`) |
| :--- | :--- | :--- |
| `epicfight:roll` | Roll | **Dodge:** Roll in movement direction to evade incoming attacks. |
| `epicfight:step` | Step | **Dodge:** Fast short-distance sidestep in movement direction; snappier recovery than Roll. |
| `epicfight:guard` | Guard | **Guard:** Hold right-click to block frontal melee attacks at the cost of stamina. |
| `epicfight:parrying` | Parrying | **Guard:** Upgrades Guard — timed blocks negate stamina cost and deflect ranged projectiles. |
| `epicfight:technician` | Technician | **Passive:** Refunds stamina when executing a perfectly timed dodge right before impact. |
| `epicfight:swordmaster` | Swordmaster | **Passive:** Grants bonus attack speed with bladed weapons. |
| `epicfight:stamina_pillager` | Stamina Pillager | **Passive:** Restores a percentage of missing stamina upon slaying an enemy. |
| `epicfight:endurance` | Endurance | **Passive:** Consumes stamina to grant temporary stun resistance when struck mid-attack windup. |
| `epicfight:berserker` | Berserker | **Passive:** Scales bonus attack damage & attack speed for every 1% of missing health. |
| `epicfight:impact_guard` | Impact Guard | **Guard:** Heavy bulwark block reducing stamina drain/guard break and blocking explosions, fire, magic, & projectiles. |
| `epicfight:phantom_ascent` | Phantom Ascent | **Mover:** Grants extra mid-air jump(s) for aerial mobility & dodging. |
| `epicfight:hypervitality` | Hyper Vitality | **Passive:** Spend stamina to trigger an innate Weapon Skill even when its charge gauge is not full. |
| `epicfight:forbidden_strength` | Forbidden Strength | **Passive:** Burns your Health instead of Stamina when stamina runs dry. |
| `epicfight:emergency_escape` | Emergency Escape | **Passive:** Allows animation-canceling attacks into a dodge and dodging even when staggered or out of stamina. |
| `epicfight:demolition_leap` | Demolition Leap | **Mover:** Charge energy to launch forward/upward toward your aim, cutting the next fall damage by 50%. |
| `epicfight:death_harvest` | Death Harvest | **Passive:** Refills weapon skill charge whenever you finish an enemy with an innate weapon skill. |
| `epicfight:revelation` | Revelation | **Identity:** Blocking, Parrying, and Dodging builds Revelation stacks; at max stacks, unleash a devastating counter-strike. |
| `epicfight:meteor_slam` | Meteor Slam | **Identity/Mover:** Dive-slam from mid-air into the ground; greater fall height boosts slam damage & stamina cost. |
| `wom:counter_attack` | Counter Attack | **Guard:** Upgrades Perfect Guard to trigger an instant weapon-specific counter-slash. |
| `wom:vengeful_parry` | Vengeful Parry | **Guard:** Enter a 2-second zero-stamina fortress stance absorbing all hits, then retaliate with stored vengeance. |
| `wom:shadow_step` | Shadow Step | **Dodge:** Phase through shadows at blinding speed with brief invulnerability during execution. |
| `wom:mindset` | Mindset | **Passive:** While above 80% HP, gain +30% damage dealt and -20% damage taken. |
| `wom:perfect_bulwark` | Perfect Bulwark | **Guard:** 360-degree omnidirectional guard with low progressive stamina drain; releasing after 5 blocked hits unleashes a shockwave. |
| `wom:dodge_master` | Dodge Master | **Dodge:** Reflexive 0.30s counter-window that auto-evades incoming hits and chains continuous evasions. |
| `wom:ender_step` | Ender Step | **Dodge:** Instant blink teleport away from danger with physical-attack immunity mid-phase. |
| `wom:true_berserk` | True Wrath | **Passive (Torment):** Overcharges Torment's wrath mode for relentless endgame melee output (hides the skill gauge). |
| `wom:vampirize` | Essence Extortion | **Passive:** Lifesteal — heals you for 20% of damage dealt. |
| `wom:soul_protection` | Soul Protection | **Guard Replacement:** Disables Guard; passively summons souls every second (+1% DR each on top of 20% base DR) until struck. |
| `wom:lunar_eclipse` | Lunar Eclipse | **Identity:** Cleaves foes ahead and marks them Glowing for 7s, empowering follow-up combos against marked targets. |
| `wom:solar_arcano` | Solar Arcano | **Identity:** Basic attacks open timed combo prompts — hit Skill on cue to unleash solar burst finishers. |
| `wom:demonic_ascension` | Demonic Ascension | **Identity:** Channel demonic possession in an area, inflicting Wither and empowering scythe/melee devastation. |
| `wom:time_travel` | Time Travel | **Identity/Dodge:** Anchor your current position & health; 5 seconds later rewind back and recover half of damage taken during the window. |
