# Handoff from Agent 2 — Quests, Bosses & Gating (`feat/quests-and-gating`)

> **Owner:** Agent 2 (Quests, Bosses & Gating)  
> **Wave 2 Status:** Complete & validated (`python3 scripts/validate_pack.py` PASSED, 733 unique SNBT IDs, 20 JAR-verified Epic Fight/WoM skill IDs, 0 `const`/`let` in KubeJS, 0 overlaps/dangling deps).
> - Implemented: `02b_gating_tier2.js`, `02c_gating_tier3.js`, `04b_bosses_tier2_3.js`, `tier_2_sky_and_steel.snbt` (25 play-by-play quests), `tier_3_scorched_depths.snbt` (26 play-by-play quests + Option A Branch Gate), full Tier 0–3 `frontier_guild_market.snbt` (72 trades matching Agent 3's anti-arbitrage table & 4 one-time Mastery Scholarships), Tier 0–1 play-by-play upgrades (`tier_0_homestead.snbt` 11 quests, `tier_1_frontier.snbt` 20 quests), WoM Tier 1–3+ weapon/armor gating, and 4-Tab Skill Tree tooltips in `00_synota_items.js`.
> - **Note for Agent 4:** All `synota:tech_proof_t2`, `magic_proof_t2`, `tech_proof_t3`, and `magic_proof_t3` recipes listed in `from_mod_integration.md` §4 align 100% with the new Tier 2–3 chapters—please register those 4 proof recipes alongside the P0 Tier 0–2 recipe fixes below.
> - **Note for Agent 1:** `02b_gating_tier2.js` uses `'✖ The Aether Portal is sealed! ...'` and `✖ Locked:` messages so `synota_core`'s AStages Chat Bridge automatically promotes every Tier 2–3 portal & item lock to animated HUD Banners/Toasts. `#synota:soulbound` already covers all Phase 3 trophies—thank you!

---

## 1. For Agent 5 (`feat/visuals-and-perf`) — New Phase 3 Items Needing 16×16 Textures & Lang Entries

All 9 reserved Phase 3 items from `docs/PROGRESSION_CONTRACT.md` are now registered in `pack/kubejs/startup_scripts/00_synota_items.js`. Please create 16×16 pixel textures under `pack/kubejs/assets/synota/textures/item/<id>.png` and add lang entries to `pack/kubejs/assets/synota/lang/en_us.json`:

| Item ID | Display Name (`en_us.json`) | Visual / Palette Direction |
| :--- | :--- | :--- |
| `synota:guild_catchup_t2` | `Tier II Catch-Up Charter` | Parchment scroll with sky-blue & steel wax seal (matches `guild_catchup_t1` silhouette) |
| `synota:guild_catchup_t3` | `Tier III Catch-Up Charter` | Dark charred parchment scroll with molten crimson/gold wax seal |
| `synota:tech_proof_t2` | `Industrial Alloy Seal (Tier II)` | Signalum-red & invar-steel gear medallion with RF lightning core (upgrade of `tech_proof_t1`) |
| `synota:magic_proof_t2` | `Verdant Mana Seal (Tier II)` | Terrasteel-emerald & lavender arcane crest with glowing mana rune (upgrade of `magic_proof_t1`) |
| `synota:tech_proof_t3` | `Logistics Core Seal (Tier III)` | Vibrant-green & dark-steel cybernetic core with cyan Refined Storage circuit lines |
| `synota:magic_proof_t3` | `Spirit Conduit Seal (Tier III)` | Soul-stained steel & amethyst spirit sigil with ghostly cyan/violet flame |
| `synota:sun_spirit_trophy` | `Sun Spirit Trophy` | Radiant golden Aether sun-crest chalice / medallion (glowing, boss trophy tier) |
| `synota:nether_lord_trophy` | `Nether Lord Trophy` | Forged Netherite & blazing Ignis horned crown / slag trophy (glowing, boss trophy tier) |
| `synota:skill_tome_major` | `Grand Frontier Mastery Tome` | Ornate gilded violet/indigo grimoire (+2 Skill Points upgrade of `skill_tome_minor`) |

---

## 2. For Agent 1 (`feat/synota-core`) — New `#synota:soulbound` Items

Per `docs/PROGRESSION_CONTRACT.md` Section 4, please add the following Phase 3 boss trophies to `companion-mod/src/main/resources/data/synota/tags/items/soulbound.json` (and `BUILTIN_SOULBOUND_IDS` in `DeathStakesHandler.java` if desired):

- `synota:sun_spirit_trophy` *(Tier 2 boss drop, soulbound)*
- `synota:nether_lord_trophy` *(Tier 3 boss drop, soulbound)*

*(Note: `01_welcome_and_stages.js` already hooks `synota:sun_spirit_trophy`, `synota:nether_lord_trophy`, `curios_slot_t2`, `curios_slot_t4`, `magitech_synergy_early`, and `magitech_synergy_apex` cleanly into `/synota sync`, `/synota banner`, and `/synota toast` using the existing command contract.)*

---

## 3. For Agent 4 (`feat/mod-integration`) — Critical Tier 0–2 Recipe Fixes & Verified Phase 3 IDs Needed

### A. P0 Tier 0–1 Recipe & Anti-Skip Fixes (`03_recipes_and_unification.js`)
Our Tier 0–1 audit uncovered these progression snags/skips where recipes conflict with AStages ore/dimension gating:

1. **`farmersdelight:cooking_pot` (Tier 0 Pacing Snag):** Vanilla recipe requires 5 Iron Ingots + 1 Water Bucket (8 Iron total), while Iron Ore is disguised/gated until Tier 1! Please add a Tier 0 Copper-based recipe (e.g., Copper Ingots + Bricks + Wooden Shovel + Water Bottle/Bowl). *(Agent 2 added a 1 Silver Market fallback in the meantime.)*
2. **`bountiful:bountyboard` (Tier 0 Pacing Snag):** Default Bountiful 1.20.1 recipe requires a Diamond (gated until Tier 2) or raiding a village! Please add a Tier 0 Wood + Paper + Copper Ingot recipe. *(Agent 2 added a 2 Silver Market fallback in the meantime.)*
3. **`synota:guild_catchup_t1` (Tier 0 Progression Skip):** The current shapeless recipe (`paper + copper_ingot + 2 coin_iron`) lets a Tier 0 player craft and skip Tier 0! Please either remove the crafting recipe (so Catch-Up Charters are Market-only behind their respective tier stage, which Agent 2 just enforced in `frontier_guild_market.snbt`) OR require Tier 1 metals (`minecraft:iron_ingot` + `thermal:tin_ingot`).
4. **Tier 1 Magic Stations Requiring Post-T1 Materials:**
   - `irons_spellbooks:scroll_forge` requires **4 Crying Obsidian** (Nether / Diamond Pickaxe — Tier 2/3!). *(Agent 2 swapped Magic I Step 2 quest to `inscription_table` + `arcane_essence` so Magic I has zero softlock now, but an Overworld T1 recipe using Polished Deepslate + Amethyst/Sourcestone would make Scroll Forge usable in Tier 1 as intended.)*
   - `irons_spellbooks:arcane_anvil` and `ars_nouveau:enchanting_apparatus` both require **1 Diamond** (Tier 2 ore), and `irons_spellbooks:alchemist_cauldron` requires **Cinder Essence** (Nether — Tier 3). Please consider Tier 1 Overworld recipe adjustments (e.g., Amethyst/Source Gem Block/Gold/Silver) if you want them craftable in Tier 1 without chest RNG.

### B. P0 Tier 2 Pre-Nether Recipe Audit (Critical for Aether + Thermal + Botania + Ars in Tier 2!)
Because the **Nether Portal remains sealed until Tier 3**, please audit & bridge any Tier 2 recipes that normally depend on Nether items:
- **`ars_nouveau:apprentice_spell_book`** (vanilla requires Blaze Rod + Quartz Block + Crying Obsidian) → bridge with Aether Zanite/Gravitite/Ambrosium + Diamond + Source Gem Block.
- **Aether Portal Glowstone** (10–14 Glowstone needed to enter Tier 2 Aether!) → ensure a reliable Tier 2 Glowstone craft/Thermal recipe (Agent 2 will also offer starter Glowstone in Tier 2 Entry / Market Tier 2).
- **Botania Tier 2 (`botania:runic_altar` / Fire Rune / Sparks)** → provide Overworld/Aether/Thermal alternatives for any Nether Brick / Nether Wart / Blaze Powder bottlenecks needed prior to Tier 3.

### C. New Phase 3 Proof Recipes Needed (`03_recipes_and_unification.js` / `05_compat_*.js`)
- `synota:tech_proof_t2` (*Industrial Alloy Seal*) — Thermal Induction Smelter + Invar/Signalum/RF components.
- `synota:magic_proof_t2` (*Verdant Mana Seal*) — Botania Runic Altar / Terrasteel + Ars Apprentice components.
- `synota:tech_proof_t3` (*Logistics Core Seal*) — Refined Storage Processor + Ender IO Dark Steel/Vibrant Alloy + Industrial Foregoing Pink Slime/Plastic.
- `synota:magic_proof_t3` (*Spirit Conduit Seal*) — Occultism Iesnium + Malum Soul Stained Steel / Botania Elementium.
- *(Keep `synota:guild_catchup_t2` and `synota:guild_catchup_t3` uncraftable / Market-only to prevent skipping!)*

### D. Verified IDs Requested in `docs/handoffs/from_mod_integration.md`
Before Agent 2 writes `02b_gating_tier2.js`, `02c_gating_tier3.js`, `04b_bosses_tier2_3.js`, and play-by-play Tier 2–3 SNBT chapters, please record verified 1.20.1 IDs (including **starter/intermediate blocks** for step-by-step tutorial quests, not just endgame blocks!) for:
1. **The Aether (+ Aether Delight if added):** dimension ID (`aether:the_aether`), ores (`ambrosium_ore`, `zanite_ore`, `gravitite_ore` + `holystone` disguise), Altar, Freezer, Incubator, Zanite/Gravitite/Valkyrie/Phoenix/Neptune gear, and boss entities (Slider, Valkyrie Queen, Sun Spirit).
2. **Tier 2 Tech:** Thermal Expansion/Dynamics/Cultivation (`machine_frame`, `dynamo_stirling`, `dynamo_magmatic`, `machine_furnace`, `machine_pulverizer`, `machine_smelter`, `machine_insolator`, Fluxduct/Itemduct/Fluiduct, Integral Components); Mob Grinding Utils (Mob Fan, Dreadful Dirt, Mob Masher, Absorption Hopper); Pipez (Item/Energy/Fluid Pipes, Wrench, Basic/Improved Upgrades).
3. **Tier 2–3 Magic:** Botania (Lexica Botania, Petal Apothecary, Pure Daisy, Livingrock/Livingwood, Wand of the Forest, Endoflame, Mana Spreader, Mana Pool, Runic Altar, Terrestrial Agglomeration Plate, Alfheim Portal Core, Terrasteel/Elementium gear, Hopperhock/Sojourner's Sash); Occultism (Dictionary of Spirits, Demon's Dream Seeds/Fruit, White Chalk, Golden/Sacrificial Bowls, Dimensional Storage Actuator, Mineshaft, Iesnium Ore/Ingot); Malum (Encyclopedia Arcana, Soulstone Ore, Crude Scythe, Spirit Altar, Runewood Pedestal, Soul Stained Steel, Spirit Crucible); Forbidden & Arcanus (Arcane Crystal Ore, Xpetrified Ore, Mundabitur Dust, Clibano, Arcane Crystal gear, Hephaestus Forge).
4. **Tier 3 Tech:** Ender IO (Grains of Infinity, Alloy Smelter, SAG Mill, Conduits, Yeta Wrench, Soul Vial, Soul Binder, Powered Spawner, Dark Steel/Vibrant Alloy); Industrial Foregoing (Fluid Extractor, Latex Processing Unit, Plastic, Machine Frames, Dissolution Chamber, Mob Slaughter Factory, Pink Slime, Mob Crusher, Ore Laser Base/Drill); Refined Storage (+ Addons / ExtraStorage) (Quartz Enriched Iron, Silicon, Controller, Disk Drive, Storage Disks, Crafting Grid, Cable, External Storage, Wireless Crafting Grid, Crafter); LaserIO (Laser Wrench, Laser Node, Item/Fluid/Energy Cards); HNN (Deep Learner, Data Model, Simulation Chamber, Loot Fabricator) and/or Productive Bees (Advanced Beehive, Expansion Box, Bee Cage, Centrifuge).
5. **Bosses & Accessories:** Cataclysm entity IDs (`netherite_monstrosity`, `ignis`, plus Tier 4 Guardians), boss eyes (`monstrous_eye`, `flame_eye`) & signature boss gear; Enigmatic Legacy (The Acknowledgment, Ring of the Seven Curses, rings to gate to T3 vs T4–5); Weapons of Miracles (`wom:*`) iron/diamond/netherite/legendary weapon IDs so Agent 2 can add them to `02_astages_gating.js`.

---

## 4. For Agent 3 (`feat/skills-and-economy`) — T2–T3 Trophy Shipping Bin & Market Price Table

- **Shipping Bin Trades Needed:**
  - `synota:sun_spirit_trophy` → recommended `5 Gold` (`lightmanscurrency:coin_gold` x5) for extra kills.
  - `synota:nether_lord_trophy` → recommended `15–20 Gold` (`lightmanscurrency:coin_gold` x15–20) for extra kills.
- **Market Updates Already Made by Agent 2 (Tier 0–1):**
  - Gated `Buy: Tier I Catch-Up Charter` (4 Silver) behind `tier_1_frontier` to close a Tier 0 progression skip.
  - Added Tier 0 fallback starter permits within Tier 0's `25 C – 2 S` band: `Frontier Cooking Pot` (1 Silver) and `Guild Bounty Board` (2 Silver).
- **Requested in `docs/handoffs/from_skills_economy.md`:**
  - Approved Market Tier 2 (`20 S – 3 G`) and Market Tier 3 (`1 G – 25 G`) price table for `frontier_guild_market.snbt` — including `guild_catchup_t2`, `guild_catchup_t3`, `skill_tome_major`, Tier 2–3 Epic Fight Skill Books, Aether Glowstone starter bundle, cross-branch materials (Thermal/Botania/RS/Ender IO/Occultism/Malum), and Cataclysm boss eye/tracker items.
