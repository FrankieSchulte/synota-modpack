# Integration Wave 2 Report & Verified JAR Data (`main` · `0.5.0-wave2`)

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
