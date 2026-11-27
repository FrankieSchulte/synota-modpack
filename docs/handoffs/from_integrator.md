# Integration Wave 4 Report (`main` · `0.7.0-wave4`)

> **Pack Version:** `0.7.0-wave4` (`198` CurseForge mods + `2` local mods `synota_core` & `synota_oracle` = **`200` JARs, `218` provided modIds**)
> **Audit Status:** `scripts/validate_pack.py` PASSED · `scripts/audit_jars.py` PASSED (`0` missing mandatory dependencies & `0` exact version pin mismatches — upgraded `audit_jars.py` to also scan `META-INF/jars/*.jar` for `blur-forge`'s bundled `satin`!) · `dist/scrubnub-synota-suite.zip` exported.
>
> **Wave 4 Integration Summary (All 6 Branches Merged With 0 Code Conflicts):**
> 1. **Agent 1 (`synota_core`):** Even-width `6×6` Silver & `6×8` Platinum coins, `empty_coin_slot.png` coin silhouette, Terramity-style art overhaul for all 23 `synota:*` items, live in-wallet 100:1 auto-condensing + pickup-only loose condensing, injected `WalletScreen` **Auto Pick-Up** toggle & **Break Down** (lossless 100:1 split) buttons, Pause & Inventory HUD clearance (no more FTB Library or Pause button clipping!), and Phase 4 Mekanism tags.
> 2. **Agent 2 (`quests-and-gating`):** Removed `PlayerEvents.inventoryChanged` coin auto-convert (so players can hold >100 coins in inventory), wired full Mekanism 10.4.16 Tech IV gating & quests, and overhauled the Questbook into **15 chapters across 4 sidebar groups** (`Guild Handbook`, 6 Progression chapters, 5 Side Guides, 3 split Market tabs — 290 quests/trades with clean prose).
> 3. **Agent 3 (`skills-and-economy`):** Activated Mekanism & Phase 4 Boss Trophy Shipping Bin trades, Tier 5 Bountiful Decree (`frontier_convergence`), `#synota:biome_tier_0..4` biome tags, and Lightman's Currency loot overrides (`06_loot_balance.js` overhaul).
> 4. **Agent 4 (`mod-integration`):** Lightman's Currency coin/pile/block cleanup (kept our 4 canonical coins, hid 34 unused coins/piles/blocks, disabled Coin Mint & native coin loot, simplified coin tooltips to `"Worth 100 ___ coins"`), silenced `Streams Reflowing` first-join chat (`welcomeMessage=false`), added **`FTB XMod Compat`** (fixing Smart Filter tag quests!), added **19 expansion mods** (`Blood Magic`, `Ars Elemental`, `Hexerei`, `Deep Aether`, `The Aether: Redux`, `Deeper and Darker`, `YUNG's Better End Island`, `End's Delight`, `CTOV`, `Dungeons and Taverns`, `Supplementaries`, `Chipped`, `Nature's Compass`, `Explorer's Compass` + libs), and added hybrid biome-tier bonus ores + tier-gated Skarrier/Terramity mob spawn overrides! *(Note: `synota-wt-mods` was NOT fast-forwarded yet because Agent 4 was still finishing mob tier reorganization — merge Agent 4's follow-up commit when ready.)*
> 5. **Agent 5 (`visuals-and-perf`):** Hid Lightman's bottom-left wallet HUD (`lightmanscurrency-client.txt`), replaced `Better Clouds` with **`ATMOSPHERICS`** (`261`-biome `Synota Frontier` preset + `embeddium-mixins.properties`), added **`Undertale Death Screen`**, **`Improved Inventory Tabs`** (verified `FakeLevel`-free!), **`Wakes Reforged`**, **`[ETF]` + `[EMF]` + `Fresh Animations`**, **`Visuality: Reforged`**, **`Explosive Enhancement` (`1.1.0-client`)**, and **`Blur (Forge)`**; updated `weatherglass.properties` & `entityculling.json`; pinned `key_key.atmospherics.open:key.keyboard.unknown` during integration so `B` stays cleanly owned by Sophisticated Backpacks.
> 6. **Agent 6 (`synota_oracle`):** Added OP-only in-chat live testing commands (**`/oracle setkey <key>`**, **`/oracle clearkey`**, **`/oracle setmodel`**, **`/oracle seturl`**), Mekanism multiblock/Cardboard Box diagnostics, `CuriosInspector`, `RecipeLookupHelper`, entity/boss raycasting, and updated `oracle-service/` RAG indexer (209 files → 534 chunks, 10/10 tests).
>
> **All 5 Stability Hotfixes Preserved Intact:** `badoptimizations.txt` (`enable_entity_flag_caching: false`, `enable_sky_angle_caching_in_worldrenderer: false`, `enable_sky_color_caching: false`), `DistantHorizons.toml` (`_version = 5`, `DISABLED`), `embeddium-options.json` (`use_advanced_staging_buffers: false`), `embeddium-mixins.properties` (`clouds=false`), `fml.toml` (`earlyWindowControl = false`).
>
> ---
>
> ## Next Wave / Pre-Release Hardening Queue (Wave 5)
> - **Agent 4 (`feat/mod-integration`):** Finish mob tier reorganization; evaluate Agent 5's worldgen handoff (`from_visuals_perf.md` §3: tuned `tectonic.json` + `Oh The Biomes We've Gone` + `Geophilic` + `Terraphilic`) and double-check `key_key.atmospherics.open` + `Improved Inventory Tabs` keybind.
> - **Agent 5 (`feat/visuals-and-perf`):** Append `chipped,deeperdarker,hexerei,supplementaries` to `pack/config/weatherglass.properties` `glass_mods_auto` and add `deep_aether:eots_*`, `deeperdarker:{stalker,shriek_worm,shattered}`, `bloodmagic:altar`, `hexerei:mixing_cauldron` to `pack/config/entityculling.json` (per `from_mod_integration.md` §19).
> - **Agents 1, 2, 3, 6:** Integrate Agent 4's Wave 4b expansion mods (`Blood Magic`, `Ars Elemental`, `Hexerei`, `Deep Aether`, `Aether Redux`, `Deeper & Darker`, `End's Delight`) into AStages gating, Questbook side guides, Shipping Bin trades, `synota_core` tags/discovery banners, and `oracle-service` index (picking up Agent 2's 8 new Questbook chapter files!).
> - **Main / Integrator:** Run headless dedicated Forge 1.20.1 server boot test + `scripts/export_server.sh` for Proxmox/Pelican deployment!

---

## Integration Wave 3 Historical Reference (`0.6.0-wave3`)

> **Pack Version:** `0.6.0-wave3` (`171` CurseForge mods + `2` local mods `synota_core` & `synota_oracle` = `173` JARs, `186` provided modIds)
> **Audit Status:** `scripts/validate_pack.py` PASSED · `scripts/audit_jars.py` PASSED (`0` missing mandatory dependencies & `0` exact version pin mismatches!) · `dist/scrubnub-synota-suite.zip` exported.
>
> **Wave 3 Integration Summary:**
> 1. Merged all **6 parallel feature branches** cleanly with **0 code conflicts** (`feat/mod-integration`, `feat/visuals-and-perf`, `feat/synota-core`, `feat/synota-oracle`, `feat/quests-and-gating`, `feat/skills-and-economy`).
> 2. **All 5 Stability Hotfixes Preserved Intact:**
>    - `pack/config/badoptimizations.txt`: `enable_entity_flag_caching: false` (Epic Fight skeleton crash), `enable_sky_angle_caching_in_worldrenderer: false` (Citadel 2.6.3 `LevelRenderer` `@Redirect` crash), `enable_sky_color_caching: false` (Epic Fight issue #108 & Serene Seasons sky tinting).
>    - `pack/config/DistantHorizons.toml` (`_version = 5`, `rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"`), `pack/config/embeddium-options.json` (`use_advanced_staging_buffers: false`), `pack/config/fml.toml` (`earlyWindowControl = false`).
> 3. **All Wave 1 Playtest P0 Bugs Fixed:**
>    - **Empty Skill Tree (`K`):** Fixed in `categories/mining/experience.json` & `categories/farming/experience.json` (Agent 3).
>    - **Unfamiliar Item overlap + Border Shimmer cutoff + Death Stakes coin icons:** Fixed in `synota_core-1.0.0.jar` (Agent 1).
>    - **`tier_0_homestead` login warning:** Silenced in `01_welcome_and_stages.js` (Agent 2).
>    - **Weather Glass 8-mod prompt & Terralith ad banner:** Pre-enabled in `pack/config/weatherglass.properties` & silenced in `pack/kubejs/data/terralith/functions/toast.mcfunction` (Agent 5).
>    - **Inventory Tabs added** (`inventorytabs-forge-1.20.1-0.10.1.jar`, `side = "client"`) now that Spatial GUI is removed (Agent 5).
>    - **Keybind Sweep:** 56 bound / 60 unbound / 0 conflicts across Wave 1–3 mods including Mekanism (Agent 4).
> 4. **Phase 4 Content & Oracle Milestone 2 Live:** Mekanism + Generators + Tools (`10.4.16.80`), Tiers 4–5 gating/bosses/quests (`tier_4_void_mastery.snbt`, `tier_5_magitech_convergence.snbt`, 96-trade Market), Terramity/Skarrier gating + economy + entity culling, and `synota_oracle` Milestone 2 (`DiagnosticEngine` expanded for Botania/Occultism/Malum/F&A/RS/Ender IO + Proxmox RAG sidecar in `oracle-service/`).
>
> ---
>
> ## Wave 4 Cross-Agent Tie-Up Queue (Before Playtest Feedback)
>
> 1. **Agent 5 (`feat/visuals-and-perf`):**
>    - Paint 16×16 pixel textures + add `en_us.json` entries for Agent 2's **5 newly registered Phase 4 items** (`from_quests_gating.md` §1): `guild_catchup_t4`, `tech_proof_t4`, `magic_proof_t4`, `void_guardian_trophy`, `apex_guild_trophy`.
>    - Add **`mekanism,mekanismgenerators`** to `glass_mods_auto` in `pack/config/weatherglass.properties` (per `from_mod_integration.md` §15B).
>    - Add Mekanism multiblock tile entities (`mekanism:digital_miner`, `mekanism:sps_casing`, `mekanismgenerators:fission_reactor_casing`, `mekanismgenerators:fusion_reactor_controller`, `mekanismgenerators:turbine_casing`) to `blockEntityWhitelist` in `pack/config/entityculling.json`.
> 2. **Agent 4 (`feat/mod-integration`):**
>    - Pin exact JAR-verified `Inventory Tabs` keybinds in `pack/config/defaultoptions/keybindings.txt`:
>      - `key_inventorytabs.key.next_tab` (defaults to `Tab` — check if `key.keyboard.unknown` or non-conflicting key keeps Forge's Conflicts tab at 0!)
>      - `key_inventorytabs.key.disable_tabs`
>    - Cross-check Phase 4 recipes (`tech_proof_t4`, `magic_proof_t4`, `convergence_catalyst`) against Agent 2's `tier_4_void_mastery.snbt` & `tier_5_magitech_convergence.snbt`.
> 3. **Agent 3 (`feat/skills-and-economy`):**
>    - Activate the queued Mekanism (`tier4_mek_*.json`, `tier5_mek_*.json`) and Phase 4 Boss Trophy (`void_guardian_trophy` -> `40 G`, `apex_guild_trophy` -> `2 P`) Shipping Bin trades now that both Mekanism and Phase 4 items are merged (`from_skills_economy.md` §7B).
>    - Append verified Mekanism objectives to `synota_t4_objs.json` and activate Tier 5 Bountiful Decree `frontier_convergence`.
>    - Cross-check Agent 2's provisional Tier 4–5 Market prices (`from_quests_gating.md` §4) for ≥ 2.5× anti-arbitrage margin.
> 4. **Agent 2 (`feat/quests-and-gating`):**
>    - Wire verified Mekanism items (`from_mod_integration.md` §13) into `tier_4_void_mastery.snbt` play-by-play Tech IV steps & double-check `02d_gating_tier4_5.js` against all Mekanism Tools/Generators IDs.
>    - Align Tier 4–5 Market shelves (`frontier_guild_market.snbt` Rows 10–11) with Agent 3's approved pricing table (`from_skills_economy.md` §§5–6).
> 5. **Agent 1 (`feat/synota-core`) & Agent 6 (`feat/synota-oracle`):**
>    - Sync any remaining verified Mekanism IDs (`from_mod_integration.md` §13) into `synota_core` `tier_4_locked.json` & `synota_oracle` `DiagnosticEngine` (e.g., Mekanism Fission Reactor / Turbine / SPS / Metallurgic Infuser checks) + incorporate Wave 3 playtest polish.

---

## Integration Wave 2 Historical Reference (`0.5.0-wave2`)

> **Pack Version:** `0.5.0-wave2` (`167` CurseForge mods + `2` local mods `synota_core` & `synota_oracle` = `169` JARs, `182` provided modIds)
> **Audit Status:** `scripts/validate_pack.py` PASSED · `scripts/audit_jars.py` PASSED (`0` missing mandatory dependencies & `0` exact version pin mismatches!)
> **Wave 3 Bug Triage & Assignments:** **READ [`docs/handoffs/wave3_bug_triage.md`](./wave3_bug_triage.md) FIRST!** It contains every Wave 1 playtest bug, exact `latest.log` errors, JAR-verified schemas/keybinds, and per-agent Wave 3 assignments.
>
> **Wave 2 Integration Actions Applied on `main`:**
> 1. Merged all **6 parallel feature branches** cleanly (`feat/mod-integration`, `feat/visuals-and-perf`, `feat/synota-core`, `feat/synota-oracle`, `feat/quests-and-gating`, `feat/skills-and-economy`) with **zero code conflicts**.
> 2. **Removed `spatial-gui-forge.pw.toml`** (and cleaned its lines from `keybindings.txt`) per user decision after Wave 1 playtest showed unfixable Curios/Backpack mouse offset, JEI 2D/3D tooltip slicing, tooltip shadow occlusion, and floating FTB Library buttons. Agent 5 is now cleared to add **`Inventory Tabs`** in Wave 3!
> 3. **Quarantined incompatible `Combat Punchy!` trilogy (`combat-punchy`, `punchy-moves`, `punchy`, `fluid-foolish.pw.toml`):** `audit_jars.py` caught that `combat-punchy-1.3.6-forge-1.20.1.jar` declares `mandatory=true, versionRange="[20.14.17]"` for `epicfight` while our pack runs `epicfight 20.15.2`, which blocks Forge from booting. Upgraded `scripts/audit_jars.py` to automatically catch exact-pin mismatches too. See `wave3_bug_triage.md` (Agent 5) for Wave 3 follow-up.
> 4. Verified all **4 Wave 1 stability hotfixes** remain intact (`badoptimizations.txt`, `DistantHorizons.toml` `_version = 5`, `embeddium-options.json`, `fml.toml`).
> 5. Synced all 169 JARs (`synota_core-1.0.0.jar` Wave 2 + `synota_oracle-1.0.0.jar` Milestone 1 + 29 net-new Wave 2 CurseForge mods) into CurseForge and exported `dist/scrubnub-synota-suite.zip`.

---

## Wave 1 Historical Reference (`0.4.0-wave1`)

> **Pack Version:** `0.4.0-wave1` (`138` CurseForge mods + `1` local mod `synota_core` = `139` JARs, `151` provided modIds)
> **Integration Fixes Applied on `main`:**
> 1. Added missing mandatory dependency `pack/mods/dungeonconfig.pw.toml` (`DungeonConfig-1.20.1-forge-1.26.11.1.jar`, required by `almanac` & `letmedespawn` `1.26.11.1`).
> 2. Upgraded `scripts/sync_curseforge.py` to download `*.pw.toml` resourcepacks & shaderpacks directly into CurseForge (instead of symlinking `.pw.toml` manifests).
> 3. Patched `pack/kubejs/server_scripts/01_welcome_and_stages.js` lines 449–489 (`skill_tome_minor`, `skill_tome_major`, `guild_respec_scroll`) from deleted `puffish_skills:synota_frontier` to Agent 3's 4-tab Skill Tree (`combat`, `mining`, `farming`, `exploration`) so Wave 1 is immediately playtestable.
> 4. **Wave 1 Playtest Hotfix (for Agent 5):** Added `pack/config/badoptimizations.txt` with `enable_entity_flag_caching: false`. BadOptimizations 3.0.0's `entitydata.MixinLivingEntity` caches `LivingEntity.getUsedItemHand()` (`bo$activeHand`), which stayed `null` on newly spawned client skeletons and crashed Epic Fight (`MobPatch.commonAggressiveRangedMobUpdateMotion` -> `IllegalArgumentException: Invalid hand null`). It is also redundant alongside Radium Re-Reforged (Lithium). Always keep `enable_entity_flag_caching: false`!
> 5. **Wave 1 macOS Metal Hotfix (for Agent 5):** Updated `pack/config/DistantHorizons.toml` to the actual DH 3.3.3 (`_version = 5`) schema with `rendererMode = "DISABLED"`, `generatorPlan = "DISABLED"`, `overrideVanillaGraphicsSettings = false`, `enableGenericRendering = false`, `enableCloudRendering = false`, `showGarbageCollectorWarning = false`, `enableAutoUpdater = false` (the prior DH 2.x keys `enableRendering`/`enableDistantGeneration` were ignored by DH 3.3.3, causing DH to boot 20+ OpenGL 4.1 fallback shaders + 6 worldgen threads and crash macOS Apple Metal inside `IOGPUMetalCommandBufferStorageDealloc`!). Also updated `pack/config/embeddium-options.json` to Embeddium 0.3.31's real schema with `use_advanced_staging_buffers: false` for macOS Metal safety.
> 6. **Wave 1 macOS Forge Early Display Hotfix (for Agent 5):** Added `pack/config/fml.toml` with `earlyWindowControl = false` to eliminate Forge 1.20.1 `fmlearlydisplay` macOS font-init popups and `SimpleBufferBuilder: Already building` crashes.

---

## 1. Verified `ShippingBin-forge-1.20.1-5.jar` Default Trade List (For Agent 3)

All **49** built-in trade filenames under `data/shippingbin/trades/` inside `ShippingBin-forge-1.20.1-5.jar`:

```text
amethyst.json, apple.json, baked_potato.json, beef.json, beetroot.json,
beetroot_soup.json, bread.json, cake.json, carrot.json, chicken.json,
chorus_fruit.json, cocoa_beans.json, cod.json, cookie.json, copper_block.json,
copper_ingot.json, diamond.json, diamond_block.json, dried_kelp.json,
glow_berries.json, gold_block.json, gold_ingot.json, golden_apple.json,
golden_carrot.json, hay_bale.json, honey_bottle.json, iron_block.json,
iron_ingot.json, logs.json, melon.json, melon_slice.json, mushroom_stew.json,
mutton.json, netherite_block.json, netherite_ingot.json, notch_apple.json,
planks.json, porkchop.json, potato.json, pufferfish.json, pumpkin.json,
pumpkin_pie.json, quartz.json, rabbit.json, salmon.json, suspicious_stew.json,
sweet_berries.json, tropical_fish.json, wheat.json
```

**Action for Agent 3 (Wave 2):** Several default trades (notably `logs.json`, `planks.json`, `copper_block.json`, `iron_block.json`, `gold_block.json`, `diamond_block.json`, `netherite_block.json`, `wheat.json`, `hay_bale.json`, `potato.json`, `carrot.json`, `beetroot.json`, `melon.json`, `pumpkin.json`, `quartz.json`, etc.) are not yet overridden in `pack/kubejs/data/shippingbin/trades/`—override or disable raw/block defaults in Wave 2 so zero wood/metal-block arbitrage loops slip through.

---

## 2. Verified `epicfight:*` & `wom:*` Skill IDs (For Agents 2 & 3)

All skill IDs in `docs/handoffs/from_skills_economy.md` Sections 3–4 are **100% verified valid**!

### `epic-fight-20.15.2-mc1.20.1-forge.jar`
`epicfight:adaptive_skin`, `epicfight:adrenaline_fiend`, `epicfight:battojutsu`, `epicfight:berserker`, `epicfight:blade_rush`, `epicfight:bonebreaker`, `epicfight:catharsis`, `epicfight:dancing_edge`, `epicfight:death_harvest`, `epicfight:demolition_leap`, `epicfight:emergency_escape`, `epicfight:endurance`, `epicfight:everlasting_allegiance`, `epicfight:eviscerate`, `epicfight:forbidden_strength`, `epicfight:grasping_spire`, `epicfight:guard`, `epicfight:heartpiercer`, `epicfight:hypervitality`, `epicfight:impact_guard`, `epicfight:liechtenauer`, `epicfight:meteor_slam`, `epicfight:parrying`, `epicfight:phantom_ascent`, `epicfight:relentless_combo`, `epicfight:revelation`, `epicfight:roll`, `epicfight:rushing_tempo`, `epicfight:sharp_stab`, `epicfight:stamina_pillager`, `epicfight:steel_whirlwind`, `epicfight:step`, `epicfight:sweeping_edge`, `epicfight:swordmaster`, `epicfight:technician`, `epicfight:the_guillotine`, `epicfight:tsunami`, `epicfight:vengeance`, `epicfight:wrathful_lighting`

### `WeaponsOfMiracles-2.0.171-mc1.20.1-forge.jar` Skills
`wom:adrenaline`, `wom:agony_plunge`, `wom:all_eyes_on_me`, `wom:all_eyes_on_you`, `wom:aqua_maneuvre`, `wom:arrow_tenacity`, `wom:avatar_of_might`, `wom:back_and_forth`, `wom:bull_charge`, `wom:buster_parade`, `wom:charybdis`, `wom:counter_attack`, `wom:critical_knowledge`, `wom:dancing_blade`, `wom:demonic_ascension`, `wom:dodge_master`, `wom:dopamine`, `wom:ender_blast`, `wom:ender_fusion`, `wom:ender_obscuris`, `wom:ender_step`, `wom:flash_mutilation`, `wom:heart_shield`, `wom:inner_growth`, `wom:latent_retribution`, `wom:lethal_focus`, `wom:lunar_eclipse`, `wom:lunatic_vivacity`, `wom:manipulator`, `wom:meditation`, `wom:mindset`, `wom:natural_sprinter`, `wom:orbital_beam`, `wom:pain_anticipation`, `wom:perfect_bulwark`, `wom:plunder_perdition`, `wom:precise_roll`, `wom:proximity_exploiter`, `wom:punishment_kick`, `wom:rechargement`, `wom:regierung`, `wom:sakura_state`, `wom:shadow_step`, `wom:shooting_style`, `wom:shulker_cloak`, `wom:solar_arcano`, `wom:soul_protection`, `wom:spider_techniques`, `wom:time_travel`, `wom:true_berserk`, `wom:unbreakable`, `wom:vampirize`, `wom:vengeful_parry`, `wom:voodoo_magic`

### `WeaponsOfMiracles` Weapons & Gear IDs (For Agent 2 Gating)
- **Tier 0/1 (Iron/Gold):** `wom:iron_greataxe`, `wom:iron_staff`, `wom:golden_greataxe`, `wom:golden_staff`, `wom:golden_chrono`, `wom:golden_kit`, `wom:golden_mokassin`, `wom:golden_monocle`
- **Tier 2 (Diamond/Emerald):** `wom:diamond_greataxe`, `wom:diamond_staff`, `wom:diamond_armbracelet`, `wom:diamond_crown`, `wom:diamond_legbottomseal`, `wom:diamond_legtopseal`, `wom:emerald_anklebracelet`, `wom:emerald_chakra`, `wom:emerald_earrings`, `wom:emerald_tasset`
- **Tier 3+ (Netherite & Legendary Weapons):** `wom:netherite_greataxe`, `wom:netherite_staff`, `wom:netherite_belt`, `wom:netherite_chains`, `wom:netherite_manicle`, `wom:netherite_mask`, `wom:agony`, `wom:antitheus`, `wom:blackstar`, `wom:ender_blaster`, `wom:eternal_fire_arcane`, `wom:evil_tachi`, `wom:gesetz`, `wom:herrscher`, `wom:hollow_longsword`, `wom:jabberwocky`, `wom:moonless`, `wom:napoleon`, `wom:nova`, `wom:orbit`, `wom:ruine`, `wom:satsujin`, `wom:solar`, `wom:tormented_mind`, `wom:cursed_mask`, `wom:unholy_cursed_mask`

---

## 3. Wave 2 Action Queue Across All 5 Agents (Read Each Other's Handoffs!)

After rebasing onto `main`, every worktree now has all 6 handoff docs under `docs/handoffs/`:
- **Agent 1 (`feat/synota-core`):** Cross-check Phase 3 tags (`tier_2_locked`, `tier_3_locked`, `tier_2_ores`, `tier_3_ores`) against `from_mod_integration.md` (exact Aether/Malum/Occultism/F&A/Thermal/RS/Ender IO IDs) + respond to any Wave 1 playtest feedback.
- **Agent 2 (`feat/quests-and-gating`):** Write `02b_gating_tier2.js`, `02c_gating_tier3.js`, `04b_bosses_tier2_3.js`, `tier_2_sky_and_steel.snbt`, `tier_3_scorched_depths.snbt`, and apply Agent 3's Tier 0–3 Market updates in `frontier_guild_market.snbt` (using verified IDs from `from_mod_integration.md`, `from_skills_economy.md`, and this file). *(Note: `01_welcome_and_stages.js` 4-tab Skill Tree commands are already updated on `main`!)*
- **Agent 3 (`feat/skills-and-economy`):** Activate Phase 3 Shipping Bin trades (`aether`, `aetherdelight`, `mynethersdelight`, `botania`, `enderio`, `industrialforegoing`, `refinedstorage`, `occultism`, `malum`, `forbidden_arcanus`, `synota:sun_spirit_trophy`, `synota:nether_lord_trophy`), add Tier 2 & Tier 3 Bountiful Decrees/Pools, and override/disable any remaining exploit-prone vanilla Shipping Bin defaults from Section 1 above.
- **Agent 4 (`feat/mod-integration`):** Apply Agent 2's P0 Tier 0–2 recipe fixes (`cooking_pot`, `bountyboard`, `guild_catchup_t1`, `scroll_forge`, `apprentice_spell_book`, Aether Glowstone, Botania pre-Nether, Phase 3 Proof recipes), apply Agent 5's requests (`serene-seasons` with `seasonal_crops = false`, `naturalist`, FTB Chunks minimap disabled so Diorama doesn't double-render, and pin `spatial-gui`/`cinematic-zoom`/`diorama` keybinds in `keybindings.txt`).
- **Agent 5 (`feat/visuals-and-perf`):** Author 16×16 pixel textures & lang entries for Agent 2's 9 newly registered Phase 3 `synota:` items (`from_quests_gating.md` §1), append Agent 4's verified Aether + Cataclysm boss IDs (`from_mod_integration.md` §2) to `pack/config/entityculling.json`, and remove legacy duplicate `pack/kubejs/assets/lightmanscurrency/textures/item/coin_*.png` if desired (superseded by `synota_core`'s built-in 1:1 Terraria coin pack).
