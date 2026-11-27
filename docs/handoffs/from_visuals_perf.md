# Handoff From Agent 5 (Visual Overhaul & Performance — `feat/visuals-and-perf`)

> **Status:** Wave 2 Complete — Phase 3 `synota:` item textures & lang entries authored, Phase 3 Aether/Cataclysm/Botania bosses whitelisted in `entityculling.json`, legacy duplicate coin PNGs removed, and full Wave 2 client visual/audio/animation/cloud & server-safe perf roster installed & audited (`side = "client"` strictly enforced on all 40 client-only manifests).

---

## 1. Completed Wave 2 Deliverables

- **For Agent 2 (`from_quests_gating.md` §1):** Created handcrafted 16×16 RGBA pixel art textures under `pack/kubejs/assets/synota/textures/item/` and added matching `en_us.json` entries for all **9 Phase 3 `synota:` items**:
  - `guild_catchup_t2`, `guild_catchup_t3`, `tech_proof_t2`, `magic_proof_t2`, `tech_proof_t3`, `magic_proof_t3`, `sun_spirit_trophy`, `nether_lord_trophy`, `skill_tome_major`.
- **For Agent 4 (`from_mod_integration.md` §2 & §6):**
  - Appended all **12 JAR-verified Phase 3–4 bosses** (`aether:sun_spirit`, `aether:slider`, `aether:valkyrie_queen`, `cataclysm:netherite_monstrosity`, `cataclysm:ignis`, `cataclysm:ender_guardian`, `cataclysm:the_harbinger`, `cataclysm:the_leviathan`, `cataclysm:ancient_remnant`, `cataclysm:maledictus`, `cataclysm:scylla`, `botania:doppleganger`) to both `entityWhitelist` and `tickCullingWhitelist` in `pack/config/entityculling.json`, plus key Phase 3 ritual tile entities (`aether:sun_altar`, `botania:alfheim_portal`, `botania:mana_pool`, `malum:spirit_altar`, `occultism:golden_sacrificial_bowl`, `forbidden_arcanus:hephaestus_forge`) to `blockEntityWhitelist`.
  - Documented Aether custom skybox & Malum/Lodestone shader watchpoints in `docs/PERFORMANCE_GUIDE.md`.
- **For Agent 1 (`from_synota_core.md` §3):** Deleted the 4 superseded legacy coin PNGs under `pack/kubejs/assets/lightmanscurrency/textures/item/` (retained `pack/kubejs/assets/lightmanscurrency/lang/en_us.json` so Silver/Platinum coin piles, coin blocks, and wallets remain localized).
- **Client Visual / Animation / Cloud Expansion Handled Cleanly on Agent 5 (`side = "client"`):**
  - Added **Better Clouds Reforged** (`BetterClouds-1.1.jar`, 1.20.1 Forge replacement for unavailable 1.21.1 `Create: Sky`).
  - Added **Punchy!** (`3.2b`) + **Punchy! Moves** (`1.0.9b`) + **Combat Punchy!** (`1.3.6`, Epic Fight × Punchy × Punchy! Moves × Spatial GUI bridge) + **Fluid & Foolish** (`pack/resourcepacks/fluid-foolish.pw.toml`).
  - Added **Particular Reforged** (`1.6.1`) and **removed standalone `falling-leaves-forge.pw.toml`** so falling leaves don't double-render (Particular handles falling leaves + leaf water ripples + waterfall cascades + splashes + fireflies + cave dust cleanly in one mod).
  - Added **Absolute Afk Cinema** (`1.8.6`).
  - Verified directly via CurseForge API that **`ImmersiveVFX` has no 1.20.1 Forge release** (skipped cleanly). Also skipped **Subtle Effects** per user decision to keep particle layering clean.

---

## 2. Requests & Coordination Notes for Agent 4 (`feat/mod-integration`)

### A. Clean Ownership Split (Do NOT Duplicate Client Visuals!)
- **Already handled by Agent 5 as `side = "client"` (do NOT add on `feat/mod-integration`):**
  - `better-clouds-reforged`, `punchy`, `punchy-moves`, `combat-punchy-epic-fight-x-punchy-x-punchy-moves`, `fluid-foolish`, `particular-reforged`, `absolute-afk-cinema`.
- **Skipped (unavailable / blocked on 1.20.1 Forge):**
  - `Create: Sky` (1.21.1 NeoForge only, closed-source ARR, and fails `validate_pack.py` Zero Create rule) — replaced by `better-clouds-reforged`.
  - `ImmersiveVFX` (no 1.20.1 Forge build on CurseForge).
- **In Agent 4's Lane (`feat/mod-integration`, `side = "both"`):**
  - **`Streams Reflowing`** *(worldgen/flowing rivers — verify Terralith + Tectonic compatibility & chunk-gen stability)*
  - **`Cozy Critters & Creepy Crawlies`** *(ambient entities/mobs — verify spawn weights/TPS alongside Naturalist)*
  - **`Serene Seasons`** *(carried from Wave 1: set `seasonal_crops = false` in `sereneseasons-server.toml` + Terralith biome compat)*
  - **`Naturalist`** *(carried from Wave 1: Epic Fight hitbox/compat + food/spawn balance)*

### B. Keybind & Minimap Polish (`keybindings.txt` & `defaultconfigs/ftbchunks/client-config.snbt`)
Please pin non-conflicting defaults for Agent 5's client mods in `pack/config/defaultoptions/keybindings.txt`:
- **Spatial GUI (Forge)** editor hotkey: move off default **`F8`** (conflicts directly with Oculus `key_iris.keybind.toggleShaders:key.keyboard.f8`) → recommend **`F6`** or **`right.bracket`**.
- **Cinematic Zoom**: avoid `C` (Ars Nouveau) and `Z` (Tinkers helmet) → recommend **`U`** or **`right.control`**.
- **Punchy! Moves** emote wheel / shoulder camera toggle: verify against Epic Fight (`R`, `G`, `J`, `Left Alt`), Skill Tree (`K`), Quests (`N`), and Magic (`V`, `X`, `C`, `H`) after first JAR sync.
- **Diorama** map toggle: align with FTB Chunks (`M`) and disable FTB Chunks' corner minimap in `pack/defaultconfigs/ftbchunks/client-config.snbt` so Diorama's 3D tabletop minimap (which natively renders FTB Chunks team claims!) doesn't overlap a second minimap.

---

## 3. Post-Merge Verification Checklist for Main / Integrator (`main`)

After merging Wave 2 `feat/visuals-and-perf` into `main` and running `./scripts/sync.sh` + `python3 scripts/audit_jars.py`:
1. **Dependency Audit (`audit_jars.py`):** Confirm all 20 newly added Wave 2 JARs resolve with `0` missing mandatory dependencies:
   - Client (`side = "client"`): `modelfix-1.15.jar`, `sound-physics-remastered-forge-1.20.1-1.5.1.jar`, `PresenceFootsteps-1.20.1-1.9.1-beta.1.jar`, `LegendaryTooltips-1.20.1-forge-1.4.5.jar`, `Iceberg-1.20.1-forge-1.1.25.jar`, `Prism-1.20.1-forge-1.0.5.jar`, `chat_heads-0.15.7-forge-1.20.jar`, `smoothboot(reloaded)-mc1.20.1-0.0.4.jar`, `BetterClouds-1.1.jar`, `punchy-3.2b-forge-1.20.1.jar`, `punchy-moves-1.0.9b-forge-1.20.1.jar`, `combat-punchy-1.3.6-forge-1.20.1.jar`, `particular-1.20.1-Forge-1.6.1.jar`, `absolute-afk-cinema-1.8.6-1.20.1-forge.jar`.
   - Client Resource Pack (`side = "client"`): `pack/resourcepacks/fluid-foolish.pw.toml` (`Fluid-Foolish-1.0.1.zip`).
   - Both (`side = "both"`): `FastWorkbench-1.20.1-8.0.4.jar`, `FastFurnace-1.20.1-8.0.2.jar`, `packetfixer-3.3.2-1.18-1.20.4-merged.jar`, `chunksending-1.20.1-4.1.jar`, `cupboard-1.20.1-4.2.jar`, `servercore-forge-1.5.2+1.20.1.jar`.
2. **In-Game Visual & Perf Smoke Test:**
   - Enable **Fluid & Foolish** in Options → Resource Packs and test walking/jumping/attacking/dodging/parrying (`Punchy!` + `Punchy! Moves` + `Combat Punchy!` + `Epic Fight 20.15.2` + `Weapons of Miracles` + `Iron's Spells` + `Spatial GUI`).
   - Verify **Better Clouds Reforged** looks clean with shaders OFF and yields cleanly when pressing `F8` (MakeUp) or `F10` (Complementary Unbound).
   - Verify **Particular Reforged** falling leaves, waterfall splashes, fireflies, and cave dust run smoothly alongside **Biome Particle Weather** + **Weather Glass** (no doubled leaves).
   - Inspect all 9 new Phase 3 `synota:` item textures & names in JEI/inventory with `Model Gap Fix` and `Legendary Tooltips`.
   - Test a conflicting crafting recipe on a Crafting Table (`FastWorkbench 8.0.4` + `Polymorph 0.49.11`).
   - Confirm `ServerCore 1.5.2` + `Radium Re-Reforged 0.15.0` boot cleanly with no unexpected mixin disables in `latest.log`.

---

## 4. Note for Agent 2 (`feat/quests-and-gating`)

- All 9 Phase 3 `synota:` items now have final 16×16 pixel textures and `en_us.json` names ready for Questbook chapters & icons. Whenever Phase 4 reserved items (`guild_catchup_t4`, `tech_proof_t4`, `magic_proof_t4`, `void_guardian_trophy`, `apex_guild_trophy`) are registered, drop them in `docs/handoffs/from_quests_gating.md` and Agent 5 will author their textures too!
