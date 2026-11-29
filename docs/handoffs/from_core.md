# Handoff from Agent 1 (`synota_core` · `feat/synota-core`) — Waves 7–8

> **Mod Version:** `1.0.0` (`pack/mods/synota_core-1.0.0.jar`)
> **Prior Wave History:** See [`docs/handoffs/from_synota_core.md`](from_synota_core.md) for Waves 1–6 (Valheim HUD banners, Terraria coins & wallet condenser, Terramity-style custom item art, Wave 4b expansion awareness, and Wave 6 Epic Fight-safe combat/use/armor hard locks).

---

## Wave 8 — JEI-Searchable Tier Tags (`#synota:tier_0..5`) & 100% Gated Item Tooltips

1. **JEI-Searchable Alias Item Tags (`companion-mod/src/main/resources/data/synota/tags/items/tier_{0..5}.json`):**
   - **`tier_0.json`** (`107` verified items): Covers all 43 canonical Tier 0 starter armor & weapons from `docs/GEAR_TIER_BALANCE.md`, Vanilla starter tools & workstations, Farmer's Delight kitchen (`stove`, `cooking_pot`, `cutting_board`, `flint_knife`, `organic_compost`), Shipping Bin, Bountiful Board/Decree, Lightman's Currency starter wallets & ATM, Spice of Life Food Book, Animal Weights Magnifying Glass, Sophisticated Backpacks/Storage starters, Tinkers' Part Builder & Tinker Station, all 7 Chipped drafting benches, Supplementaries Homestead essentials, and Tier 0 Guild tokens (`guild_charter`, `guild_initiation_seal`).
   - **`tier_1.json` .. `tier_5.json`**: Wrap `#synota:tier_1_locked` .. `#synota:tier_5_locked` plus each tier's own `synota:*` progression tokens/proofs/trophies (`tech_proof_t1..t4`, `magic_proof_t1..t4`, `guild_catchup_t1..t4`, boss trophies, `convergence_catalyst`, `apex_guild_trophy`) without adding non-locked tokens to `tier_*_locked.json`.
   - **Synced Missing AStages Gated Stations & Tools (`+137` verified entries into `tier_1..4_locked.json`, zero ghost IDs):**
     - `tier_1_locked.json`: `136 → 146` (`+10` — Iron's Spells Alchemist Cauldron / Rotten Spell Book, Waystones Warp Stone, Explorer's Compass, Hexerei workstations & Crow Flute)
     - `tier_2_locked.json`: `335 → 387` (`+52` — Iron's Spells T2 spellbooks, Ars Nouveau Storage Lectern, Thermal Windowed Fluid Duct, MGU Delightful Dirt, Pipez Basic Upgrade, Botania Diluted Pool / Manasteel Shears, Hexerei Brooms, Ars Elemental focuses/bangles/charms, Deep Aether Combiner & Skyjade/Stratus tools/rings/gloves, Aether Redux Veridium tools & accessories)
     - `tier_3_locked.json`: `293 → 352` (`+59` — Tinkers Foundry/Scorched Alloyer, Iron's Spells T3 spellbooks, Refined Storage importer/exporter/external storage & ExtraStorage crafters, Ender IO capacitor banks & conduits, IF Mob Imprisonment Tool, Pipez Advanced/Ultimate Upgrades, My Nether's Delight Nether Bricks Stove, Occultism chalks & Soul Gem, Botania Elementium Shears, Enigmatic Legacy charms/relics, Blood Magic Altars/Orbs/Rituals/Sigils, Deeper & Darker Resonarium tools & Sculk Transmitter)
     - `tier_4_locked.json`: `249 → 265` (`+16` — Ars Nouveau Archmage Spell Book, Occultism Marid Miner, Enigmatic Legacy T4 relics, Ars Elemental Mark of Mastery, Blood Magic Archmage Orb / Ethereal Slate / Hellforged Ingot & Parts, End's Delight End Stove & Dragon Egg Shell Knife, Deeper & Darker Warden tools & upgrade template)
     - `tier_5_locked.json`: `7` explicit Terramity Pinnacle entries + runtime `isTerramityTier5Pinnacle` fallback.
   - Total JEI-searchable tiered coverage: **1,282 unique items** (`107` Tier 0 + `1,157` Tier 1–5 locked + `18` Synota tier tokens), `0` ghost IDs, `0` Tier 0 leaks, `0` cross-tier duplicates.

2. **Unified Client-Side JEI-Searchable Tier Badge Tooltips (`LockedContentHandler.java` & `LockedFeedbackClientHandler.java`):**
   - Added `TIER_0_ITEMS`..`TIER_5_ITEMS` tag keys and `LockedContentHandler.getDisplayTierForItem(ItemStack)` (checks `getRequiredTierForItem` including dynamic Terramity Tier 5 pinnacle gear, then `#synota:tier_5`..`#synota:tier_0`, returning `-1` for untiered items).
   - Updated `LockedFeedbackClientHandler.onItemTooltip` (`EventPriority.LOW`, running after KubeJS `00_synota_tooltips.js`):
     - Works even when `event.getEntity() == null` so JEI's background tooltip indexer captures every badge (`tier 0` .. `tier 5` plain search AND `$tier_0` .. `$tier_5` tag search both work out of the box!).
     - Stamps color-coded badges (`Tier 0 · Homestead` Green, `Tier 1 · Frontier` Aqua, `Tier 2 · Sky & Steel` Gold, `Tier 3 · Scorched Depths` Red, `Tier 4 · Void & Mastery` Light Purple, `Tier 5 · Convergence` Gold).
     - Appends muted gray `(Locked)` live when hovered by a non-Creative, non-Spectator player whose synced `ClientProgressState` tier is lower.
     - Skips cleanly if any existing tooltip line already contains `"Tier "` so there are **0** duplicates with `00_synota_tooltips.js`.

3. **Build & Validation:**
   - Rebuilt via `./scripts/build_companion_mod.sh` (`./gradlew --no-daemon build`) — `BUILD SUCCESSFUL` with **0 errors and 0 warnings**, installed to `pack/mods/synota_core-1.0.0.jar`.
   - Verified all 11 item tags (`tier_0..5.json` & `tier_1..5_locked.json`) and compiled tooltip/tag bytecode directly inside `pack/mods/synota_core-1.0.0.jar`, and confirmed `python3 scripts/validate_pack.py` passes cleanly.

---

## Wave 7 — Ghost-Item Purge & 1:1 `GEAR_TIER_BALANCE.md` Alignment

1. **Purged All 41 Unregistered Ghost Item IDs from `#synota:tier_{1,2,3}_locked`:**
   - **`companion-mod/src/main/resources/data/synota/tags/items/tier_1_locked.json`** (`149 → 136`, removed **13** ghost IDs):
     - `hexerei:druid_{helmet,chestplate,leggings,boots}`
     - `hexerei:scrap_{helmet,chestplate,leggings,boots}`
     - `irons_spellbooks:wizard_helmet_hat`, `irons_spellbooks:stone_scythe`, `irons_spellbooks:fiery_dagger`
     - `mowziesmobs:umvuthana_mask`, `mowziesmobs:sunblock_staff`
   - **`companion-mod/src/main/resources/data/synota/tags/items/tier_2_locked.json`** (`343 → 335`, removed **8** ghost IDs):
     - `hexerei:orc_{helmet,chestplate,leggings,boots}`
     - `aether:green_candy_cane_sword`, `irons_spellbooks:firebrand`, `tconstruct:minotaur_axe`, `terramity:oversized_sword`
   - **`companion-mod/src/main/resources/data/synota/tags/items/tier_3_locked.json`** (`313 → 293`, removed **20** ghost IDs):
     - `malum:ancient_cloth_{robe,leggings,boots}`
     - `malum:ancient_metal_{helmet,chestplate,leggings,boots}`
     - `enigmaticlegacy:crying_{helmet,chestplate,leggings,boots}`, `enigmaticlegacy:crying_{sword,axe}`
     - `enigmaticlegacy:dark_{helmet,chestplate,leggings,boots}`
     - `wom:netherite_tachi`, `irons_spellbooks:obsidian_katana`, `irons_spellbooks:dreadsword`

2. **Verified Tag Counts (1,020 Unique Entries Across Tiers 1–5 — 100% 1:1 with Cleaned `docs/GEAR_TIER_BALANCE.md`):**
   - `tier_1_locked.json`: `136` entries (`119` canonical gear + `17` stations/tools)
   - `tier_2_locked.json`: `335` entries (`261` canonical gear + `74` stations/machines/tools)
   - `tier_3_locked.json`: `293` entries (`178` canonical gear + `115` stations/machines/tools)
   - `tier_4_locked.json`: `249` entries (`145` canonical gear + `104` Mekanism/endgame stations)
   - `tier_5_locked.json`: `7` entries (`3` canonical gear + `4` pinnacle crafting materials; plus runtime Terramity Tier 5 fallback in `LockedContentHandler`)
   - **0** remaining ghost IDs, **0** Tier 0 leaks, **0** cross-tier or in-tier duplicates, and **100%** valid JSON syntax.

3. **Build & Validation:**
   - Rebuilt via `./gradlew --no-daemon build` (`./scripts/build_companion_mod.sh`) — `BUILD SUCCESSFUL` with **0 errors and 0 warnings**, installed cleanly to `pack/mods/synota_core-1.0.0.jar`.
   - Verified packaged tag JSONs directly inside `pack/mods/synota_core-1.0.0.jar` and confirmed `python3 scripts/validate_pack.py` passes cleanly.
