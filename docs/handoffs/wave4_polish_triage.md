# Wave 4 Final Polish & Playtest Triage (`0.6.0-wave3` → Wave 4)

> **Source:** Wave 3 live in-game playtest (112 FPS baseline on M2 Pro macOS, Spatial GUI removed, Inventory Tabs active, all Wave 1 P0 fixes verified) + Wave 3 cross-agent tie-up queue from `docs/handoffs/from_integrator.md`.
> **Strict File Ownership Reminder:** Stay strictly inside your owned paths (`docs/AGENT_OWNERSHIP.md`) and never run `./scripts/sync.sh`.

---

## Agent 1 — `synota_core` Mod Dev (`feat/synota-core`)

### P0 Playtest Fixes (Coins, Wallet & Inventory/Pause UI Clipping)
1. **Shrink Silver Coin (`coin_iron.png`) to 6px Tall (Aligned With Copper Coin):**
   - Edit `companion-mod/src/main/resources/resourcepacks/synota_terraria_coins/assets/lightmanscurrency/textures/item/coin_iron.png`.
   - Remove the middle horizontal row of pixels so Silver is **6×6** (matching `coin_copper.png`'s exact top & bottom pixel rows so their tops align cleanly side-by-side).
2. **Replace Wallet Empty-Slot Gray Square (`¢`) With Terraria Coin Circle Silhouette:**
   - Add `companion-mod/src/main/resources/resourcepacks/synota_terraria_coins/assets/lightmanscurrency/textures/item/empty_coin_slot.png` (verified path inside `lightmanscurrency-1.20.1-2.3.0.6.jar`!).
   - Draw a subtle muted gray 6×6 circular coin outline matching `coin_copper.png`'s shape so empty wallet & coin slots match our coin style.
3. **Wallet Auto-Convert (100:1), Auto Pick-Up Toggle Button & Coin Breakdown Button:**
   - **Auto-Convert Only on Pickup & Wallet Deposit (Allow >100 Coins in Player Inventory!):**
     - Agent 2 is removing `PlayerEvents.inventoryChanged` auto-conversion from `01_welcome_and_stages.js` so players can hold >100 of a coin tier in their main inventory.
     - Update `WalletCoinCondenser.java`:
       - **In-Wallet Auto-Convert:** Condense `100 Copper → 1 Silver → 1 Gold → 1 Platinum` inside any wallet whenever coins are inserted/deposited (including **immediately while `WalletMenu` is open**, syncing container slots cleanly, as well as on close/pickup!).
       - **On-Pickup Auto-Convert:** In `EntityItemPickupEvent`: if the player has an equipped wallet with **Auto Pick-Up ON**, route picked-up Terraria coins directly into the equipped wallet (and auto-condense 100:1 inside it); if Auto Pick-Up is OFF (or no wallet equipped), let the coins enter player inventory and run 100:1 condensation on pickup *only* (never re-condensing coins already sitting in inventory from breaking down / withdrawing!).
   - **Wallet UI "Auto Pick-Up" Toggle Button (on Lightman's Currency `WalletScreen`):**
     - Inject a crisp toggle button on `WalletScreen` via `ScreenEvent.Init.Post` labeled/tooltipped **`Auto Pick-Up: ON`** / **`Auto Pick-Up: OFF`** (persisted on the wallet ItemStack's NBT `synota_auto_pickup`, default `true`, synced via a lightweight C2S packet). Works for ALL wallets starting from Basic Wallet (`wallet_leather`)!
   - **Wallet UI "Break Down Coin" Button (100:1 Lossless Splitting!):**
     - Inject a crisp **`Break Down`** button on `WalletScreen` (next to Auto Pick-Up) that converts `1` coin of the lowest breakable tier (or cycles/splits the hovered/highest tier — e.g., `1 Silver → 100 Copper` as `64 + 36`, `1 Gold → 100 Silver`, `1 Platinum → 100 Gold`) cleanly into the wallet (overflowing safely to player inventory if the wallet is full, with zero coin loss!). *(Also support clicking a specific coin tier if easy, or clearly explain which coin splits in the button tooltip!)*
4. **Fix Top-Left Banners/Guild Drawer Clipping UI on Pause & Inventory Screens (`GuildDrawerScreenOverlay.java` & `SynotaHudOverlays.java`):**
   - **Screenshot 3 (`PauseScreen`):** Top-left Guild Summary Drawer overlapped the centered `"Back to Game"` button on compact window widths.
     - **Fix:** Calculate available space to the left of the centered Pause menu (`availW = (screen.width - 208) / 2 - 14`). Dynamically narrow/scale the drawer to stay strictly `< availW`, OR place it cleanly below/aside or collapse to a compact hover-only badge whenever `availW < 160` so it **NEVER overlaps Pause menu buttons** at any window size or GUI scale!
   - **Screenshot 4 (`AbstractContainerScreen` / Inventory):** Top-left Tier Crest & Coin Pill (`x = 8, y = 8`) directly collided with **FTB Library's top-left sidebar buttons** (`x = 0..64, y = 0..60`).
     - **Fix:** On Inventory/Container screens, position the Tier Crest + Coin Pill + hover-expanded Guild Drawer cleanly **below FTB Library's sidebar buttons** (e.g., scan `screen.children()`/`renderables` in top-left `x < 96, y < 120` to compute dynamic `safeTopY = maxBottom + 6`, falling back to `y = 64`), AND ensure the hover drawer width stays strictly left of `containerScreen.getGuiLeft() - 6` (or scales/shifts below) so it never clips FTB buttons OR the inventory/Curios panel!
   - **Coin HUD Readout Polish:** In the Live Coin Pill and Guild Drawer Unbanked Risk line, since miniature coin sprites are already drawn next to each number, make sure there are no redundant `c`/`s`/`g`/`p` suffix letters (e.g., `[gold icon] 1  [copper icon] 25` instead of `[gold icon] 1g  [copper icon] 25c`, and inline coin sprites on the Guild Drawer Unbanked Risk line too!).
5. **Phase 4 Mekanism Tag Sync:** Cross-check `tier_4_locked.json` & `tier_4_ores.json` against Agent 4's verified Mekanism IDs (`from_mod_integration.md` §13) and rebuild `pack/mods/synota_core-1.0.0.jar` via `./scripts/build_companion_mod.sh`.

---

## Agent 2 — Quests, Bosses & Gating (`feat/quests-and-gating`)

### P0 Playtest Fix (Allow Holding >100 Coins in Inventory!)
1. **Remove `PlayerEvents.inventoryChanged` Coin Auto-Conversion in `pack/kubejs/server_scripts/01_welcome_and_stages.js`:**
   - Remove/disable the `PlayerEvents.inventoryChanged('lightmanscurrency:coin_*')` hooks (lines ~357–365) and `synotaAutoConvertCoins` inventory-change trigger so players can freely hold >100 of a coin tier in their inventory (e.g., after breaking down 1 Silver into 100 Copper or withdrawing from a chest/ATM).
   - Agent 1 (`synota_core` `WalletCoinCondenser`) now handles auto-conversion cleanly ONLY on ground pickup and wallet deposit!

### Wave 4 Phase 4 Tie-Up
2. **Add Verified Mekanism Play-by-Play Tech IV Chain (`tier_4_void_mastery.snbt` & `02d_gating_tier4_5.js`):**
   - Use Agent 4's verified Mekanism IDs (`docs/handoffs/from_mod_integration.md` §13: `metallurgic_infuser`, `enrichment_chamber`, `osmium_compressor`, `alloy_atomic`, `ultimate_control_circuit`, `fission_reactor_casing`, `pellet_polonium`, `pellet_antimatter`, `mekasuit_*`, `mekanismtools:*`).
   - Verify `02d_gating_tier4_5.js` gates Mekanism Tools (`mekanismtools:{osmium,refined_obsidian,refined_glowstone}_*`) cleanly at Tier 4 alongside Mekanism machines & generators.
3. **Align Tier 4–5 Market Shelves (`frontier_guild_market.snbt` Rows 10–11):**
   - Sync prices with Agent 3's approved Tier 4–5 tables (`docs/handoffs/from_skills_economy.md` §§5–6), including Mekanism cross-branch materials (`ingot_osmium`, `ingot_refined_obsidian`, `alloy_atomic`, `pellet_polonium`, `pellet_antimatter`) and `frontier_void_mastery` / `frontier_convergence` Bountiful Decrees.

---

## Agent 3 — Skill Tree, Economy & Loot (`feat/skills-and-economy`)

### Wave 4 Phase 4 Economy Activation & Verification
1. **Activate Mekanism & Phase 4 Boss Trophy Shipping Bin Trades (`pack/kubejs/data/shippingbin/trades/`):**
   - Now that Mekanism (`10.4.16.80`) and Agent 2's Phase 4 items are merged on `main`, activate all queued trades from `from_skills_economy.md` §7B:
     - `tier4_mek_osmium.json` (`8x mekanism:ingot_osmium` → `3 G`)
     - `tier4_mek_refined_glowstone.json` (`4x mekanism:ingot_refined_glowstone` → `4 G`)
     - `tier4_mek_refined_obsidian.json` (`4x mekanism:ingot_refined_obsidian` → `5 G`)
     - `tier4_mek_atomic_alloy.json` (`2x mekanism:alloy_atomic` → `3 G`)
     - `tier4_mek_polonium.json` (`1x mekanism:pellet_polonium` → `6 G`)
     - `tier4_mek_plutonium.json` (`1x mekanism:pellet_plutonium` → `6 G`)
     - `tier5_mek_antimatter.json` (`1x mekanism:pellet_antimatter` → `25 G`)
     - `tier4_boss_void_guardian_trophy.json` (`1x synota:void_guardian_trophy` → `40 G`)
     - `tier5_boss_apex_guild_trophy.json` (`1x synota:apex_guild_trophy` → `2 P`)
2. **Activate Tier 5 Bountiful Decree & Append Mekanism Objectives to Tier 4 Bountiful:**
   - Add verified Mekanism objectives to `synota_t4_objs.json`.
   - Create `frontier_convergence.json` + `synota_t5_objs.json` + `synota_t5_rews.json` (`25–75 Gold` + rare `1 Platinum` & `synota:skill_tome_major`).
3. **Final Anti-Arbitrage Audit:** Cross-check every trade in `frontier_guild_market.snbt` Rows 10–11 against your live Tier 4–5 Shipping Bin trades (guaranteeing ≥ 2.5× buy/sell margin) and ensure `06_loot_balance.js` has zero non-Terraria Lightman's coin leaks (`coin_diamond`, `coin_netherite`, `coinpile_*`, `coinblock_*`).

---

## Agent 4 — Mod Integration & Cross-Mod Polish (`feat/mod-integration`)

### P0 Playtest Fixes (Lightman's Currency Cleanup, Coin Tooltips, Wallet Config & Inventory Tabs Keybinds)
1. **Remove Unused Lightman's Currency Coins, Coin Piles & Coin Blocks:**
   - **CRITICAL:** Keep our 4 canonical Terraria coins intact: `coin_copper` (Copper), `coin_iron` (Silver), `coin_gold` (Gold), and **`coin_emerald` (Platinum — our Platinum coin uses `coin_emerald`'s item ID!)**.
   - **Edit `pack/config/lightmanscurrency/MasterCoinList.json`:** Remove the `"emeralds"` chain AND empty `"SideChains": []` (removing all `coinpile_*` and `coinblock_*` entries from the coin chain so Lightman's Currency never generates/exchanges coin piles or coin blocks!).
   - **Create `pack/config/lightmanscurrency-server.txt` & `pack/config/lightmanscurrency-common.txt`** (owned by Agent 4; Agent 5 owns `lightmanscurrency-client.txt`!):
     - In `lightmanscurrency-server.txt` `[wallet]`: put **ALL** wallets (`wallet_leather`, `wallet_copper`, `wallet_iron`, `wallet_gold`, `wallet_emerald`, `wallet_diamond`, `wallet_netherite`, `wallet_nether_star`, `wallet_ender_dragon`) into `exchangeAbility`, and set `pickupAbility=[]` (so `synota_core`'s new **Auto Pick-Up ON/OFF** toggle button cleanly controls coin pickup for every wallet tier!).
     - In `lightmanscurrency-common.txt` `[crafting.coin_mint]`: set `canCraftCoinMint=false`, `canMint=false`, `canMelt=false` (prevents minting raw ingots into free coins / minting removed Diamond/Netherite coins!).
   - **Recipes (`03_recipes_and_unification.js`):** Remove crafting/coin-mint recipes for ALL unused Lightman's coin items (`coin_diamond`, `coin_netherite`, `coin_chocolate_*`, `coin_ancient`, `coinpile_*`, `coinblock_*`, `coinmint`).
   - **JEI Cleanup (`01_jei_cleanup.js`):** Hide ALL of the following from JEI:
     - `lightmanscurrency:coin_diamond`, `lightmanscurrency:coin_netherite`, `lightmanscurrency:coin_ancient`, `lightmanscurrency:coinmint`
     - All 6 `lightmanscurrency:coin_chocolate_{copper,iron,gold,emerald,diamond,netherite}`
     - All 12 `lightmanscurrency:coinpile_{copper,iron,gold,emerald,diamond,netherite}` & `coinpile_chocolate_*`
     - All 12 `lightmanscurrency:coinblock_{copper,iron,gold,emerald,diamond,netherite}` & `coinblock_chocolate_*`
2. **Simplify Coin Tooltips (`pack/kubejs/client_scripts/00_synota_tooltips.js`):**
   - Replace lines 11–20 (removing the full conversion math chain and `(Auto-Converts!)` text!).
   - Set crisp individual tooltips:
     - `lightmanscurrency:coin_iron` (Silver): **`Worth 100 Copper coins`**
     - `lightmanscurrency:coin_gold` (Gold): **`Worth 100 Silver coins`**
     - `lightmanscurrency:coin_emerald` (Platinum): **`Worth 100 Gold coins`**
     - `lightmanscurrency:coin_copper` (Copper): *(base coin — no conversion tooltip needed!)*
3. **Silence Streams Reflowing First-Join Chat Banner & Verify Keybinds:**
   - Create `pack/config/streamsreflowing.properties` setting **`welcomeMessage=false`** (verified key at line 376 of live config — silences the `"Rivers and streams are now weaving across your world..."` first-join chat block!).
   - *(Note: `inventory-tabs-forge` `0.10.1` was removed in a Wave 3 hotfix because its `TabProviderRegistry.init` calls `EntityType.create(new FakeLevel())` with no `try/catch`, crashing on `Bosses of Mass Destruction`'s `ObsidilithEntity` and freezing world join on `Joining world...`.)* Verify `keybindings.txt` has 0 remaining conflicts.
4. **Verify Phase 4 Recipes:** Cross-check `tech_proof_t4`, `magic_proof_t4`, and `convergence_catalyst` in `03_recipes_and_unification.js` against Agent 2's `tier_4_void_mastery.snbt` & `tier_5_magitech_convergence.snbt`.

---

## Agent 5 — Visual Overhaul & Performance (`feat/visuals-and-perf`)

### P0 Playtest Fix + Phase 4 Textures & Mekanism Configs
1. **Hide Lightman's Currency Bottom-Left Wallet & Coin HUD (`pack/config/lightmanscurrency-client.txt`):**
   - Verified exact schema from the live CurseForge instance:
     ```ini
     [wallet_hud]
         enabled=false
     ```
   - Create `pack/config/lightmanscurrency-client.txt` with `[wallet_hud]` `enabled=false` (keeping safe defaults for the other sections) so the duplicate wallet & coins stop rendering in the bottom-left corner (since `synota_core` already displays coins cleanly in the top-left!).
2. **Paint 16×16 Textures + Lang Entries for Agent 2's 5 Phase 4 `synota:` Items (`from_quests_gating.md` §1):**
   - Create 16×16 RGBA PNGs under `pack/kubejs/assets/synota/textures/item/` and add entries to `pack/kubejs/assets/synota/lang/en_us.json` for:
     - `guild_catchup_t4` (*Tier IV Catch-Up Charter*)
     - `tech_proof_t4` (*Quantum Singularity Seal (Tier IV)*)
     - `magic_proof_t4` (*Archmage Astral Seal (Tier IV)*)
     - `void_guardian_trophy` (*Void Guardian Trophy*)
     - `apex_guild_trophy` (*Frontier Guild Hall of Fame Trophy*)
3. **Update Weather Glass, Better Clouds & Entity Culling (`from_mod_integration.md` §15B + Wave 3 Playtest):**
   - Add **`mekanism,mekanismgenerators,naturalist`** to `glass_mods_auto` in `pack/config/weatherglass.properties` (`structural_glass`, `reactor_glass`, and Naturalist's detected glass blocks — silences all 3 remaining Wave 3 Weather Glass prompts!).
   - Create `pack/config/better_cloud.toml` with **`usePersistentBuffers = false`** and **`gpuIncompatibleMessageEnabled = false`** (fixes Better Clouds' macOS OpenGL 4.1 GPU warning & raw `betterclouds.message.disable` chat line!).
   - Add Mekanism multiblock tile entities (`mekanism:digital_miner`, `mekanism:sps_casing`, `mekanismgenerators:fission_reactor_casing`, `mekanismgenerators:fusion_reactor_controller`, `mekanismgenerators:turbine_casing`) to `blockEntityWhitelist` in `pack/config/entityculling.json`.
   - Keep all 5 stability hotfixes intact (`badoptimizations.txt` must keep `enable_entity_flag_caching: false`, `enable_sky_angle_caching_in_worldrenderer: false`, `enable_sky_color_caching: false` — do NOT re-enable any of those three!).
4. **Install User-Requested Client Visual/UI Mods (Wave 3 Playtest Follow-Up):**
   - **Add `Undertale Death Screen` (`1.20.1` Forge, `side = "client"`):** User specifically wants this active (it was skipped in Wave 3 pending confirmation). Add it and verify compatibility/load order with `PlayerRevive` and `Corpse`.
   - **Replace Crashed `Inventory Tabs` With a Crash-Free 1.20.1 Forge Container-Tabs Mod (`side = "client"`):** `inventory-tabs-forge` `0.10.1` had to be removed because `TabProviderRegistry.init` blindly calls `EntityType.create(new FakeLevel())` with no `try/catch` and crashes on `Bosses of Mass Destruction`'s `ObsidilithEntity`. Search CurseForge for a safe 1.20.1 Forge alternative — specifically **`Quick Container Tabs`** (or `Nearby Inventory Tabs` / `Improved Inventory Tabs`) — inspect its JAR/bytecode to confirm it does NOT instantiate unguarded `EntityType.create(FakeLevel)` on login, add it as `side = "client"`, and record any keybind in `from_visuals_perf.md` for Agent 4!

---

## Agent 6 — `synota_oracle` Standalone AI Helper (`feat/synota-oracle`)

### Wave 4 Final Polish, In-Chat API Key Testing & Mekanism Diagnostics
1. **P0 User Request — In-Chat Gemini API Key Setup for Easy Pre-Server Testing (`OracleCommands.java` & `OracleConfig.java`):**
   - Add OP-only (`permissionLevel = 2`, works immediately in singleplayer with cheats or for server admins) subcommands so the user can paste a Gemini API key directly in chat and test `/ask` immediately without restarting Minecraft:
     - **`/oracle setkey <apiKey>`** — saves `<apiKey>` to runtime `config/synota_oracle-server.toml` (`OracleConfig.COMMON.apiKey.set(...)` + `.save()`) and updates the active runtime key immediately! **Security rules:** NEVER broadcast the key to other players, NEVER print the full key to logs or chat, only reply to the command sender with a masked confirmation (e.g., `Oracle API key updated (AIza...xxxx) · Model: gemini-2.5-flash — run /ask to test!`). If `SYNOTA_ORACLE_API_KEY` env var is set, notify the caller clearly (or allow runtime override until restart).
     - **`/oracle clearkey`** — clears the saved API key from `config/synota_oracle-server.toml`.
     - **`/oracle setmodel <model>`** and **`/oracle seturl <baseUrl>`** — handy OP commands to test Gemini (`gemini-2.5-flash`), local Ollama, Groq, or OpenAI live in-game.
   - Keep `synota_oracle-server.toml` registered as `ModConfig.Type.COMMON` (NEVER `SERVER`) so secrets never sync to connecting clients and never enter `pack/config/`.
2. **Add Mekanism Multiblock & Machine Pre-Checks (`DiagnosticEngine.java`):**
   - Using Agent 4's verified Mekanism IDs (`from_mod_integration.md` §13), add deterministic diagnostics for:
     - **Metallurgic Infuser** (missing/empty infusion chemical or missing power/item)
     - **Fission Reactor / Industrial Turbine / SPS** (structure formed vs unformed state, missing ports/coolant/fuel assembly warning)
     - **Digital Miner** (0 FE / missing filter / `maxRadius = 24` / blacklisted spawners & black-matter reminder)
     - **Cardboard Box** (remind players Waystones / Lootr / Boss Altars / Shipping Bin are blacklisted)
3. **Re-Verify `oracle-service/` Indexer & Unit Tests Against Wave 3 Content:**
   - Ensure `oracle-service/app/indexer.py` cleanly indexes the newly merged `tier_4_void_mastery.snbt`, `tier_5_magitech_convergence.snbt`, `05_compat_mekanism.js`, and new Tier 4–5 Shipping Bin trades, and verify `pytest` / unit tests pass 100%.
4. **Rebuild `pack/mods/synota_oracle-1.0.0.jar`** via `./scripts/build_oracle_mod.sh`, update `docs/handoffs/from_oracle.md`, and run `python3 scripts/validate_pack.py`.
