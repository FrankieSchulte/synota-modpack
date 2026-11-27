# Wave 7 — Questbook Sub-Branch Expansion, Ghost-Item Purge, Verity Voice Fix & SM64 Immersion

**Base Commit:** `009da1a` (`0.9.1-wave6-mario64`) + this triage commit  
**Active Agents:** **Agent 1 (`synota_core`)**, **Agent 2 (`quests-and-gating`)**, **Agent 6 (`synota_oracle` / Verity)**  
**Idle Agents:** Agents 3, 4, 5, 7 (no changes required this wave!)

---

## Live Playtest Evidence (`latest.log` + User Walkthrough)

### Confirmed Working
- Empty first-join inventory & clean chat (zero starter books, zero advancement spam).
- Vanilla main menu, single top-left Tier Crest, fixed My Nether's Delight & Terramity Guidebook icons.
- Hybrid A `mario64_dimension:mushroom_kingdom` loads smoothly with Retro64 1.2.4 + local `baserom.us.z64`.

### Exact Issues Found & Root Causes

1. **41 Unregistered Ghost Item IDs (Causing 6 `? Missing Item` Armor Icons & 42 AStages Runtime Warnings):**
   Several mods ship unused `assets/<ns>/models/item/*.json` files that are **never registered in `ForgeRegistries.ITEMS`**. `02_astages_gating.js#39` logged the complete exhaustive list at runtime:
   - **Tier 1 (13 IDs):**
     - `hexerei:druid_helmet`, `hexerei:druid_chestplate`, `hexerei:druid_leggings`, `hexerei:druid_boots`
     - `hexerei:scrap_helmet`, `hexerei:scrap_chestplate`, `hexerei:scrap_leggings`, `hexerei:scrap_boots`
     - `irons_spellbooks:wizard_helmet_hat`, `irons_spellbooks:stone_scythe`, `irons_spellbooks:fiery_dagger`
     - `mowziesmobs:umvuthana_mask`, `mowziesmobs:sunblock_staff`
   - **Tier 2 (8 IDs):**
     - `hexerei:orc_helmet`, `hexerei:orc_chestplate`, `hexerei:orc_leggings`, `hexerei:orc_boots`
     - `aether:green_candy_cane_sword`, `irons_spellbooks:firebrand`, `tconstruct:minotaur_axe`, `terramity:oversized_sword`
   - **Tier 3 (20 IDs):**
     - `malum:ancient_cloth_robe`, `malum:ancient_cloth_leggings`, `malum:ancient_cloth_boots`
     - `malum:ancient_metal_helmet`, `malum:ancient_metal_chestplate`, `malum:ancient_metal_leggings`, `malum:ancient_metal_boots`
     - `enigmaticlegacy:crying_helmet`, `enigmaticlegacy:crying_chestplate`, `enigmaticlegacy:crying_leggings`, `enigmaticlegacy:crying_boots`
     - `enigmaticlegacy:dark_helmet`, `enigmaticlegacy:dark_chestplate`, `enigmaticlegacy:dark_leggings`, `enigmaticlegacy:dark_boots`
     - `wom:netherite_tachi`, `irons_spellbooks:obsidian_katana`, `irons_spellbooks:dreadsword`, `enigmaticlegacy:crying_sword`, `enigmaticlegacy:crying_axe`

2. **Questbook Layout & Mod Coverage Gaps:**
   - `side_armors_compendium.snbt` (`102` dependency arrows) and `side_weapons_compendium.snbt` (`92` dependency arrows) render linear progression chains between armor sets/weapons instead of standalone reference cards like Market tabs.
   - `market_combat_manuals.snbt` has 5 clean Tier rows (`y = 0.0d, 1.8d, 3.6d, 5.4d, 7.2d`, `x = 0.0d..11.2d`) but lacks big diamond Tier markers (`shape: "diamond"`, `size: 1.45d`) on the left column (`x = -2.0d`) to label Tiers 1–5 at a glance.
   - Multiple major installed content mods currently have **zero** story quests across `tier_0`–`tier_5` and Side Guides:
     - `hexerei`, `bloodmagic`, `ars_elemental`, `deep_aether`, `aether_redux`, `deeperdarker`, `biomeswevegone` (Oh The Biomes We've Gone), `supplementaries`, `chipped`, `dusty_decorations`, `artifacts`, `relics`, `naturescompass`, `explorerscompass`, `refinedstorageaddons`, `choicetheorems-overhauled-village` / `dungeons_and_taverns` / YUNG's structures, `hands_on_delight` / `spice_of_life_apple_pie`, `playerrevive` / `corpse`.

3. **Verity Voice Silent Bug (3 Compound Root Causes Verified in `OracleConfig.java` & `latest.log`):**
   - **Smoking Gun #1 (`OracleConfig.java#L139-L150`):** `ResolvedTts.isReadyForDirectSynthesis()` checks `fish`, `cartesia`, `openai`, and `gemini` — and **completely omits `groq`**! As a result, when `groq (daniel)` (the default voice!) is active, `isReadyForDirectSynthesis()` returns `false` every time, causing `OracleHttpClient.askAsync()` to skip TTS completely with zero sound and zero log output!
   - **Bug #2 (`OracleConfig.java#L316-L346`):** Cross-provider key collision — when a user saves a Groq key (`gsk_...`) via `/oracle setttskey` and later switches to `/oracle setvoice gemini Charon`, `resolveTts()` sends the Groq `gsk_...` key to Google's Gemini endpoint (`HTTP 400: API key not valid`) instead of ignoring mismatched provider key prefixes and falling back to `shared-gemini-key`! Also add `/oracle clearttskey`, `/oracle setttsmodel <model>`, and `/oracle testvoice`!
   - **Bug #3 (Silent TTS Error Swallowing + Gemini TTS Model Update):** `OracleHttpClient` swallows `synth.errorDetail()` silently if TTS returns HTTP 400/403/404 (e.g., Groq Orpheus `model_terms_required` on console.groq.com, or retired `gemini-2.5-flash-preview-tts` on new Gemini keys where `gemini-3.8-flash-tts` / `gemini-3.8-flash-lite-tts` / `gemini-3.1-flash-tts` are available). Surface a concise warning to OPs in chat if TTS fails, AND log `[Verity TTS]` info on start/success/failure so debugging is instant!

4. **Verity Inside `mario64_dimension:mushroom_kingdom`:**
   - Currently `WorldContextCollector` feeds `mario64_dimension:sm64_terrain_proxy` blocks and `Tier 0: Primitive Homestead` into Verity's prompt, breaking immersion.
   - Intra-dimension SM64 warps (`Courtyard z=0` ↔ `Lobby z=300` ↔ `Bob-omb z=650`) unload Verity's chunk, leaving Verity behind instead of warping smoothly beside Mario!
   - **Required Behavior:** Full Mushroom Kingdom awareness (Courtyard / Lobby / Bob-omb Battlefield zone detection, strip `sm64_terrain_proxy`, read SM64 entities including non-living `power_star`/`coin`/`launch_cannon`, safely read `Sm64SavedData` via reflection for Stars/Coins/Red Coins, and switch `OracleSystemPrompt` into genuine **Mushroom Kingdom Roleplay Mode** where Verity truly believes he is floating beside Mario in the real Mushroom Kingdom — never mentioning Minecraft, modpacks, simulations, terrain proxies, or Tier 0 Homestead!).

5. **Verity Bigger Default Smile:**
   - Currently `VerityEntity` defaults to `"neutral"`, whose texture (`neutral.png`) is a flat straight line (`:|`), and `happy.png` has a modest grin.
   - Give Verity a much wider, bolder, classic iconic Verity smile as the **default resting expression** (redraw original 64×64 entity textures + HUD spritesheet + `verity_orb.png` item icon with a big, cheerful wide curved smile, while keeping `serious`, `curious`, and `annoyed` clearly distinct!).

---

## Strict Zero-Overlap File Ownership (Wave 7)

| Agent | Worktree / Branch | Exclusive Owned Paths |
|---|---|---|
| **Agent 1** | `synota-wt-core` (`feat/synota-core`) | `companion-mod/**`, `pack/mods/synota_core-1.0.0.jar`, `docs/handoffs/from_core.md` |
| **Agent 2** | `synota-wt-quests` (`feat/quests-and-gating`) | `pack/config/ftbquests/**`, `pack/kubejs/server_scripts/02c_gating_tier3.js`, `pack/kubejs/server_scripts/02e_gear_tier_gating.js`, `docs/handoffs/from_quests.md` |
| **Agent 6** | `synota-wt-oracle` (`feat/synota-oracle`) | `oracle-mod/**`, `oracle-service/**`, `pack/mods/synota_oracle-1.0.0.jar`, `docs/handoffs/from_oracle.md` |

> **DO NOT** touch `docs/GEAR_TIER_BALANCE.md` (already cleaned on `main`), `pack/config/badoptimizations.txt`, `pack/config/DistantHorizons.toml`, `pack/config/embeddium-*`, `pack/config/fml.toml`, `verity-6.0.0.jar`, or another agent's directories.

---

## Detailed Directives Per Agent

### Agent 1 (`synota_core`)
1. Remove ALL 41 unregistered ghost item IDs listed above from:
   - `companion-mod/src/main/resources/data/synota/tags/items/tier_1_locked.json` (13 IDs)
   - `companion-mod/src/main/resources/data/synota/tags/items/tier_2_locked.json` (8 IDs)
   - `companion-mod/src/main/resources/data/synota/tags/items/tier_3_locked.json` (20 IDs)
2. Verify JSON validity & item counts match cleaned `docs/GEAR_TIER_BALANCE.md`.
3. Rebuild `./gradlew build` and copy jar to `pack/mods/synota_core-1.0.0.jar`.
4. Update `docs/handoffs/from_core.md` and commit cleanly on `feat/synota-core`.

### Agent 2 (`quests-and-gating`)
1. **Zero Ghost Items & Zero Runtime Warnings:**
   - Remove the 6 ghost armor quests (`Malum: Ancient Cloth & Metal`, `Enigmatic Legacy: Crying Armor`, `Enigmatic Legacy: Dark Armor`, `Hexerei: Orc Armor`, `Hexerei: Druid Armor`, `Hexerei: Scrap Armor`) from `pack/config/ftbquests/quests/chapters/side_armors_compendium.snbt`.
   - Remove ALL 41 unregistered ghost IDs listed above from `pack/kubejs/server_scripts/02e_gear_tier_gating.js` and `wom:netherite_tachi` from `pack/kubejs/server_scripts/02c_gating_tier3.js`.
   - Double-check EVERY new item ID you add to ANY quest chapter against the real installed JARs (`pack/mods/*.jar` or CurseForge `mods/*.jar` — **verify via `lang/en_us.json` or Java registry**, never blindly trust unused model JSONs!) so there are **0** `? Missing Item` icons!
2. **Non-Linear Standalone Compendiums:**
   - In BOTH `side_armors_compendium.snbt` AND `side_weapons_compendium.snbt`:
     - Set `default_hide_dependency_lines: true`.
     - Remove all `dependencies: [...]` blocks from armor/weapon quests so every armor set & weapon card stands alone cleanly per Tier row (just like Market chapters!). Keep the big diamond Tier header markers on the left (`x: -2.0d`, `shape: "diamond"`, `size: 1.45d`).
3. **Big Diamond Tier Markers in `market_combat_manuals.snbt`:**
   - Add 5 big standalone Tier header markers at `x: -2.0d` (`shape: "diamond"`, `size: 1.45d`, `tasks: [{ type: "checkmark" }]` or matching `gamestage` display) for each row:
     - `y: 0.0d` — **Tier 1: Frontier Manuals** (`synota:guild_initiation_seal`)
     - `y: 1.8d` — **Tier 2: Sky & Steel Manuals** (`synota:frontier_boss_trophy`)
     - `y: 3.6d` — **Tier 3: Scorched Depths Manuals** (`synota:sun_spirit_trophy`)
     - `y: 5.4d` — **Tier 4: Void & Mastery Manuals** (`synota:void_sigil`)
     - `y: 7.2d` — **Tier 5: Convergence Manuals** (`synota:convergence_catalyst`)
4. **Rich Distinct Branches & Sub-Quests Across Tier 0–5 & Side Guides (Full Mod Coverage!):**
   Keep each chapter's main progression spine crystal clear, and sprout visually clean, non-overlapping **distinct side-branches & sub-quests** (using `y` lanes above/below the main spine with clean `dependencies` back to the Tier intro or milestone!) so players discover EVERY major content mod naturally:
   - **`tier_0_homestead.snbt`:** Add sub-branches for **Chipped** (mason/botanist/carpenter benches), **Supplementaries** (globe/signpost/sack/lantern QoL), **Dusty Decorations** / Homestead décor, **Oh The Biomes We've Gone** exploration teaser, and **Spice of Life: Apple Pie Edition** culinary variety.
   - **`tier_1_frontier.snbt`:** Add distinct sub-branches for:
     - **Hexerei Witchcraft** (Book of Shadows → Mixing Cauldron + Willow Broom → Witch Robes)
     - **Wayfinding & Cartography** (`Nature's Compass` + `Explorer's Compass` + `Waystones` + exploring **YUNG's Dungeons/Mineshafts/Temples**, **CTOV Villages**, **Dungeons & Taverns**, and **Oh The Biomes We've Gone** frontier biomes!)
     - **Relic & Curio Hunting** (`Artifacts` & `Relics` mimics/loot chests)
     - **Co-op Survival** (`Corpse` & `PlayerRevive` safety note / sub-quest)
     - Deeper **Tinkers' Construct** (Part Builder → Smeltery → Casting & Alloying) and **Ars Nouveau / Iron's Spells** beginner sub-steps.
   - **`tier_2_sky_and_steel.snbt`:** Add distinct sub-branches for:
     - **Deep Aether** (Skyjade & Stratus progression + Brass Dungeon / Eye of the Storm!)
     - **The Aether: Redux** (Veridium tools & Aether biome flora/alchemy!)
     - **Ars Elemental** (Elemental Focuses, Bangles & School Robes branching off Ars Nouveau!)
     - **Thermal Dynamics & Pipez** (Energy/Fluid Ducts + Pipez Item logistics sub-branch!)
     - **Botania Early Magic** (Pure Daisy → Mana Pool → Runic Altar → Manasteel)
     - **Mob Grinding Utils** & **Thermal Cultivation** sub-quests.
   - **`tier_3_scorched_depths.snbt`:** Add distinct sub-branches for:
     - **Blood Magic** (Sacrificial Knife & Blood Altar → Blank/Reinforced Slates → Hellfire Forge & Living Armor!)
     - **Deeper and Darker / The Otherside** (Heart of the Deep + Clearing Ancient City Portal → Resonarium Gear!)
     - **Malum Spirit Alchemy** (Crude Scythe → Spirit Altar → Soul-Stained Steel!)
     - **Occultism** (Dictionary of Spirits → Chalk & Golden Bowl → Foliot Crusher & Dimensional Storage!)
     - **Forbidden & Arcanus** (Arcane Crystal → Hephaestus Forge!)
     - **Enigmatic Legacy** (Opt-in Ring of the Seven Curses warning & rewards sub-quest!)
     - **Tech Sub-branches:** **Refined Storage** (+ `Refined Storage Addons` Wireless Crafting Grid), **Ender IO** (Capacitors & Alloy Smelter), **Industrial Foregoing** (Fluid Extractor → Dissolution Chamber → Mob Crusher), **LaserIO** & **Hostile Neural Networks**!
   - **`tier_4_void_mastery.snbt`:** Add distinct sub-branches for:
     - **Mekanism Power & Ore Chain** (Metallurgic Infuser → Osmium Compressor → Fission/Fusion Reactors → MekaSuit!)
     - **Deeper & Darker Endgame** (Warden Armor & Sonic Gear!)
     - **Blood Magic Endgame** (Archmage Slates, Endless Realm & Hellforged Ingots!)
     - **Ars Elemental Mastery** (Mark of Mastery & Archmage Gear!)
     - **End Exploration** (`Nullscape`, `YUNG's Better End Island`, `End's Delight`!)
     - **Refined Storage Endgame** (`ExtraStorage`, `Cable Tiers`, `RSInfinityBooster`!)
     - **Botania Gaia Guardian I & II**, **Maxed Hephaestus Forge**, **Enigmatic Legacy Etherium**.
   - **`tier_5_magitech_convergence.snbt`:** Add optional post-Convergence celebration/completionist branches (Apex Cataclysm Rematches, Terramity Superbosses, Full Relic Mastery, & Secret **Mushroom Kingdom** Easter Egg side-quest teasing Peach's Castle & Bob-omb Battlefield!).
5. Validate ALL `.snbt` files (balanced braces, unique 16-char uppercase hex IDs, zero duplicate coordinates in any chapter, zero missing item IDs against live mod registries/lang files) + `python3 scripts/validate_pack.py`.

### Agent 6 (`synota_oracle` / Verity)
1. **Fix Verity Voice Playback (Critical!):**
   - **Fix `OracleConfig.ResolvedTts.isReadyForDirectSynthesis()`:** Include `"groq"` alongside `"fish"`, `"cartesia"`, `"openai"` so Groq Orpheus (`canopylabs/orpheus-v1-english`, voice `daniel`) actually synthesizes audio!
   - **Prevent Cross-Provider Key Collisions in `OracleConfig.resolveTts()`:**
     - If `provider.equals("gemini")` and the saved `ttsApiKey` clearly belongs to another provider (e.g., starts with `gsk_` or `sk-`), do NOT send it to Google — fall back to `shared-gemini-key` if available, else mark key as mismatched!
     - Similarly, if `provider.equals("groq")` and `ttsApiKey` starts with `AIza` or `AQ.`, do not send a Google key to Groq!
     - Add `/oracle clearttskey`, `/oracle setttsmodel <model>`, and `/oracle testvoice` (OP command that runs a short 1-sentence direct TTS test immediately and reports exact success/latency/byte count OR exact HTTP error directly to chat!).
   - **Update Gemini TTS Default Model:** Support modern Gemini TTS slugs (`gemini-3.8-flash-tts`, `gemini-3.8-flash-lite-tts`, `gemini-3.1-flash-tts`, `gemini-2.5-flash-preview-tts`); check whether `gemini-2.5-flash-preview-tts` or `gemini-3.8-flash-lite-tts` should be the Gemini fallback default and document `/oracle setttsmodel` clearly.
   - **Never Fail TTS Silently:**
     - Add `ttsError` field to `OracleResponse`; when `wantAudio && tts.isReadyForDirectSynthesis()` fails, log a clear `[Verity TTS]` warning AND display a subtle gray/gold notice to OPs in chat (e.g., `Voice unavailable: Groq Orpheus HTTP 400 — accept Orpheus model terms at console.groq.com/playground?model=canopylabs/orpheus-v1-english or switch via /oracle setvoice gemini Charon`).
     - Also log `[Verity TTS] Synthesized X bytes (Y.Ys) via <provider>/<voice> in Zms` on success, and `[Verity Audio] Playing stream #id (X bytes, gain=G)` on client playback start so logs confirm end-to-end audio delivery!
2. **Full Super Mario 64 (`mario64_dimension:mushroom_kingdom`) Compatibility & Immersion:**
   - **Seamless Intra-Dimension Follow (`VerityCompanionManager` + `SynotaOracle`):**
     - Add a lightweight server-side `PlayerTickEvent` check (every 20 ticks) so when a player in Follow mode teleports 32+ blocks within the SAME dimension (e.g. Peach's Castle Courtyard `z=0` → Grand Lobby `z=300` → Bob-omb Battlefield `z=650`, or Waystone teleport!) and Verity's chunk unloads, `VerityCompanionManager` automatically teleports/re-summons Verity right beside the player!
   - **Mushroom Kingdom World Context (`WorldContextCollector.java` + `WorldContextSnapshot.java`):**
     - Detect `inMushroomKingdom = "mario64_dimension:mushroom_kingdom".equals(dimension)`.
     - Add `mario64_dimension:sm64_terrain_proxy` to `BACKGROUND_TERRAIN_IDS` AND suppress `targetBlock` if looking at `mario64_dimension:sm64_terrain_proxy` so Verity NEVER sees or mentions terrain proxies!
     - When `inMushroomKingdom`:
       - Compute exact SM64 area from player `z` (`z < 160` → `"Peach's Castle Courtyard"`, `160 <= z < 480` → `"Peach's Castle Grand Lobby"`, `z >= 480` → `"Course 1: Bob-omb Battlefield"`).
       - Safely read `com.synota.mario64.dimension.Sm64SavedData` via reflection (`get(ServerLevel)` → `getPlayerStars(UUID)`, `getCoins(UUID)`, `getRedCoinCount(UUID)`, `isChainChompFreed()`, `isSunCarpetStarSpawned()`, `isRedCoinStarSpawned()` — zero hard dependency on `mario64_dimension`!).
       - Scan nearby SM64 entities including non-living SM64 entities (`mario64_dimension:power_star`, `mario64_dimension:coin`, `mario64_dimension:launch_cannon`, `mario64_dimension:king_bob_omb`, `mario64_dimension:chain_chomp`, `mario64_dimension:bob_omb`, `mario64_dimension:goomba`) and present them with clean human names (`King Bob-omb`, `Chain Chomp`, `Bob-omb`, `Goomba`, `Power Star`, `Launch Cannon`, `Red Coin`, `Yellow Coin`).
       - Omit Synota Frontier `stages` / Tier 0 Homestead / Minecraft diagnostic findings from the serialized JSON when inside `mario64_dimension:mushroom_kingdom`!
   - **Mushroom Kingdom Roleplay Prompt (`OracleSystemPrompt.java`):**
     - Overload `OracleSystemPrompt.build(WorldContextSnapshot snapshot)` (keep no-arg `build()` delegating to default).
     - When `inMushroomKingdom` is true, switch cleanly into **Mushroom Kingdom Immersion Mode**:
       - Verity genuinely believes he is floating beside **Mario** in the **real Mushroom Kingdom** — NOT Minecraft, NOT a modpack, NOT a simulation!
       - Give Verity rich canon awareness of Peach's Castle Courtyard (moat, bridge, secret moat star, front castle doors), Peach's Castle Grand Lobby (checkered floor, twin staircases, glowing Sun Carpet — looking up at the light beam summons a secret Star, Bob-omb Battlefield warp painting on the left!), and Course 1: Bob-omb Battlefield (rolling boulders, Chain Chomp chained to its wooden stake, 8 Red Coins, Launch Cannons to the Floating Sky Island, and King Bob-omb atop Bob-omb Mountain!).
       - Keep Verity's exact calm, dryly articulate, quietly attached personality, Karma/affinity flavor, `[happy]`/`[neutral]`/`[serious]` tags, and `[action:...]` support!
       - Hard rule: NEVER mention Minecraft, blocks, modpacks, simulations, terrain proxies, Homestead, or Progression Tiers while in the Mushroom Kingdom.
3. **Bigger Default Smile (Iconic Verity Look):**
   - Redraw original 64×64 entity face textures (`oracle-mod/src/main/resources/assets/synota_oracle/textures/entity/verity/*.png`), HUD face sheet, and `verity_orb.png` item icon with a **much bigger, wider, bolder classic curved Verity smile** (100% original pixel art — NEVER copy any asset from `verity-6.0.0.jar`!):
     - Make Verity's default resting expression (`neutral` AND initial spawn state `"happy"`) display a big, prominent, warm classic smiley grin spanning wide across the yellow sphere (bold crisp black oval eyes + thick wide upward-curving smile arc!), with `happy` beaming even wider, `talking` opening into a bold expressive smiling mouth, and `serious`/`annoyed`/`curious` staying visually unmistakable!
   - Update `VerityEntity.defineSynchedData()` default expression from `"neutral"` to `"happy"` (or keep `"neutral"` itself smiling broadly so Verity always greets the player with his signature big smile!).
4. **Build & Test:**
   - Run `./gradlew build` in `oracle-mod/`, copy JAR to `pack/mods/synota_oracle-1.0.0.jar`.
   - Run `pytest` in `oracle-service/` (add unit tests covering SM64 prompt mode & `isReadyForDirectSynthesis` if applicable) and verify `python3 scripts/validate_pack.py`.
   - Update `docs/handoffs/from_oracle.md` and commit cleanly on `feat/synota-oracle`.
