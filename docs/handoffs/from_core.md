# Handoff from Agent 1 (`synota_core` · `feat/synota-core`) — Wave 7

> **Mod Version:** `1.0.0` (`pack/mods/synota_core-1.0.0.jar`)
> **Prior Wave History:** See [`docs/handoffs/from_synota_core.md`](from_synota_core.md) for Waves 1–6 (Valheim HUD banners, Terraria coins & wallet condenser, Terramity-style custom item art, Wave 4b expansion awareness, and Wave 6 Epic Fight-safe combat/use/armor hard locks).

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
