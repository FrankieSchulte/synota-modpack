# Multi-Agent Parallel Development & Handoff Guide

This document lets **up to 5 parallel conversations** (via Git worktrees or `/teamwork`) work on *ScrubNub Synota's Super Slimy Scientifically Sanctimonious Suite of Mods* simultaneously without stepping on each other's files, breaking the live CurseForge instance, or drifting on design.

---

## 1. Mandatory Reading & Hard Pack Laws (Every Agent)

Before making any edits, **every agent** must read:
1. [`docs/stages_and_tiers.md`](stages_and_tiers.md) — Canonical stage IDs (machine-checked by `scripts/validate_pack.py`).
2. [`docs/PROGRESSION_CONTRACT.md`](PROGRESSION_CONTRACT.md) — Tier 0–5 goals, mod placement, economy curve, reserved `synota:` IDs, and `/synota` command bridge.
3. This file (`docs/AGENT_OWNERSHIP.md`) — Your file boundaries and known engine gotchas.

### Non-Negotiable Technical Rules
- **Platform:** Minecraft `1.20.1` · Forge `47.4.x`.
- **Zero Create Rule:** Never add `Create`, `Flywheel`, or any Create addon (`scripts/validate_pack.py` will fail the build).
- **Digital Storage:** Use **Refined Storage** (+ addons), never AE2.
- **Terraria 100:1 Coin Economy:** `100` Copper (`coin_copper`) = `1` Silver (`coin_iron`), `100` Silver = `1` Gold (`coin_gold`), `100` Gold = `1` Platinum (`coin_emerald`).
- **KubeJS Rhino Rule (CRITICAL):** KubeJS 2001.6.5 / Rhino throws `TypeError: redeclaration of var ...` when `const` or `let` is used inside repeatedly invoked callbacks/functions. **Always use `var`** in all `pack/kubejs/**/*.js` files!
- **FTB Quests SNBT Rule (CRITICAL):** Escape every `& ` (ampersand followed by whitespace) as `\\& ` in SNBT titles/subtitles/descriptions, otherwise FTB Quests renders red `Invalid formatting!` errors (`scripts/validate_pack.py` enforces this).
- **AStages 2.5.3 Rule:** Resolve items via `Item.of(id).item` and chain `.restrict(item)` (do not pass JS arrays directly to Java varargs). Sync both `AStages.addStageToPlayer(...)` and `player.stages.add(...)` so FTB Quests `gamestage` tasks/rewards stay in sync.
- **Pufferfish's Skills 0.19.2 (v3) Rule:** Uses `"title"` (not `"name"`), `AttributeReward` uses `"value"` (not `"amount"`), `icon` must be `{"type":"item","data":{"item":"..."}}`, and `experience.json` only accepts valid numeric expressions or verified operations like `get_dropped_experience` (never invalid operations like `food_hunger` or `block_tag`).
- **Epic Fight 20.15.2 Rule:** Skill books are `epicfight:skillbook` with NBT `{skill:"epicfight:<id>"}`. Stamina attributes are `epicfight:staminar`, `epicfight:stamina_regen`, `epicfight:armor_negation`, `epicfight:impact`.
- **CurseForge Live Instance Rule:** Only the **Main / Integrator** workspace runs `./scripts/sync.sh` into `~/Documents/curseforge/minecraft/Instances/...`. Feature worktrees must **never** run `./scripts/sync.sh`!
- **Toolchain Paths (macOS):**
  - `packwiz`: `/Users/frankieschulte/go/bin/packwiz`
  - JDK 17 (ARM64): `~/Documents/curseforge/minecraft/Install/runtime/java-runtime-gamma/mac-os-arm64/java-runtime-gamma/jre.bundle/Contents/Home`

---

## 2. Agent Ownership Matrix (Strict File Boundaries)

Each agent works on its own branch & worktree and **only modifies files in its Owned column**.

| Agent & Branch | Role | Exclusively Owned Paths | Must NOT Edit |
| :--- | :--- | :--- | :--- |
| **Agent 1: `synota_core` Mod Dev**<br>`feat/synota-core` | Custom Forge 1.20.1 Java mod: Valheim HUD banners, animations, death stakes, custom UI/sounds, biome mapping, pack-gap mechanics. | `companion-mod/**`<br>`pack/mods/synota_core-*.jar` *(built via `./scripts/build_companion_mod.sh`)* | `pack/kubejs/**`, `pack/config/**`, `pack/mods/*.pw.toml`, `pack/index.toml` |
| **Agent 2: Quests, Bosses & Gating**<br>`feat/quests-and-gating` | Chapters 2–5 quests, AStages ore/item/dimension gating, boss kill/trophy hooks, custom `synota:` progression items, anti-skip audits. | `pack/config/ftbquests/**`<br>`pack/kubejs/startup_scripts/00_synota_items.js`<br>`pack/kubejs/server_scripts/01_welcome_and_stages.js`<br>`pack/kubejs/server_scripts/02*.js`<br>`pack/kubejs/server_scripts/04*.js` | `companion-mod/**`, `pack/config/puffish_skills/**`, `pack/kubejs/data/shippingbin/**`, `pack/kubejs/data/bountiful/**`, `pack/mods/*.pw.toml` |
| **Agent 3: Skill Tree, Economy & Loot**<br>`feat/skills-and-economy` | 5-Wing Pufferfish Skill Tree expansion/balance, Terraria 100:1 economy curve, Shipping Bin trades, Bountiful pools, Market pricing balance, chest/mob loot balance. | `pack/config/puffish_skills/**`<br>`pack/kubejs/data/shippingbin/**`<br>`pack/kubejs/data/bountiful/**`<br>`pack/config/lightmanscurrency/MasterCoinList.json`<br>`pack/kubejs/server_scripts/06_loot_balance*.js` | `companion-mod/**`, `pack/config/ftbquests/**` *(except handing off Market price table to Agent 2)*, `pack/mods/*.pw.toml` |
| **Agent 4: Mod Integration & Polish**<br>`feat/mod-integration` | Adding gameplay mods (Phase 3–4), Forge 1.20.1 dependency/compat verification, ore/recipe unification, cross-mod synergy recipes, JEI cleanup, tooltips, keybinds. | Gameplay `pack/mods/*.pw.toml`<br>`pack/config/almostunified/**`<br>`pack/config/defaultoptions/keybindings.txt`<br>`pack/kubejs/server_scripts/03*.js`<br>`pack/kubejs/server_scripts/05_compat_*.js`<br>`pack/kubejs/client_scripts/**`<br>Gameplay `pack/config/<mod>*` & `pack/defaultconfigs/<mod>*` | `companion-mod/**`, `pack/config/ftbquests/**`, `pack/config/puffish_skills/**`, `pack/kubejs/server_scripts/01*`, `02*`, `04*`, visual/shader mods |
| **Agent 5: Visual Overhaul & Performance**<br>`feat/visuals-and-perf` | Distinct visual & audio look/feel (client visual mods, resourcepacks, custom textures, optional shader presets) **balanced with** low-end hardware FPS/RAM/TPS optimization & server/client side auditing. | Visual/audio/perf `pack/mods/*.pw.toml`<br>`pack/resourcepacks/**`<br>`pack/shaderpacks/**`<br>`pack/kubejs/assets/**`<br>Rendering/perf configs (`embeddium*`, `oculus*`, `modernfix*`, `ferritecore*`, `immediatelyfast*`, `entityculling*`, `spark*`)<br>`docs/PERFORMANCE_GUIDE.md` | `companion-mod/**`, `oracle-mod/**`, `pack/kubejs/server_scripts/**`, `pack/config/ftbquests/**`, `pack/config/puffish_skills/**`, gameplay balance configs |
| **Agent 6: `synota_oracle` AI Helper Mod & Sidecar**<br>`feat/synota-oracle` | Standalone Forge 1.20.1 AI helper mod (`/ask` + in-game Frontier Oracle UI, live world/multiblock/NBT diagnostics, async OpenAI-compatible HTTP client) + optional Proxmox/Docker RAG sidecar service indexing pack docs/scripts/quests. | `oracle-mod/**`<br>`oracle-service/**`<br>`scripts/build_oracle_mod.sh`<br>`pack/mods/synota_oracle-*.jar` *(built via `./scripts/build_oracle_mod.sh`)*<br>`docs/handoffs/from_oracle.md` | `companion-mod/**`, `pack/kubejs/**`, `pack/config/**`, `pack/mods/*.pw.toml`, `pack/index.toml` |
| **Main / Integrator**<br>`main` | Owns canonical contracts, merges feature branches in order, resolves `pack/index.toml` via `packwiz refresh`, runs full validation + JAR audit + CurseForge sync, triages in-game logs. | `docs/stages_and_tiers.md`<br>`docs/PROGRESSION_CONTRACT.md`<br>`docs/AGENT_OWNERSHIP.md`<br>`pack/index.toml`, `pack/pack.toml`<br>`scripts/**` *(except `build_oracle_mod.sh`)* | Delegates domain implementation to Agents 1–6 |

---

## 3. Modular Naming Conventions (Zero-Conflict Scripts)

To avoid multiple commits colliding in one giant script file, use numbered domain-scoped filenames:

- **Agent 2 (Gating & Bosses):**
  - `02_astages_gating.js` (Tiers 0–1 core)
  - `02b_gating_tier2.js` (Tier 2: Aether, Thermal, Botania, Ars Apprentice)
  - `02c_gating_tier3.js` (Tier 3: Nether, Ender IO, IF, RS, Occultism, Malum, F&A)
  - `02d_gating_tier4_5.js` (Tiers 4–5: End, Mekanism, Hephaestus, Convergence)
  - `04_loot_and_bosses.js` (Tier 1 bosses) → `04b_bosses_tier2_3.js`, `04c_bosses_tier4_5.js`
- **Agent 4 (Recipes & Cross-Mod Polish):**
  - `03_recipes_and_unification.js` (Core unification)
  - `05_compat_<modname>.js` (One small file per major mod synergy/fix, e.g., `05_compat_aether.js`, `05_compat_refined_storage.js`, `05_compat_cataclysm.js`)
- **Agent 3 (Economy & Loot):**
  - `pack/kubejs/data/shippingbin/trades/tier2_*.json`, `tier3_*.json`
  - `pack/kubejs/data/bountiful/bounty_pools/bountiful/synota_t2_*.json`
  - `pack/kubejs/server_scripts/06_loot_balance_tier2_3.js`

---

## 4. Cross-Agent Handoff Dropbox (`docs/handoffs/`)

Never edit another agent's files to wire a cross-cutting dependency. Instead, leave a concise markdown note in `docs/handoffs/<your-agent>.md` (owned exclusively by that agent!) listing verified IDs or requests:

- **`docs/handoffs/from_mod_integration.md`** *(written by Agent 4)*: Exact verified CurseForge slugs, mod IDs, item/block/entity/biome IDs of newly added mods (e.g., Aether portal/ores/boss IDs, Thermal machine IDs, Cataclysm boss IDs) so Agents 1, 2, and 3 never guess IDs!
- **`docs/handoffs/from_synota_core.md`** *(written by Agent 1)*: Any newly added `/synota` commands, config options, or biome/tag hooks available to KubeJS & FTB Quests.
- **`docs/handoffs/from_quests_gating.md`** *(written by Agent 2)*: Newly created `synota:` items needing custom 16×16 pixel textures (for Agent 5) or `#synota:soulbound` tagging (for Agent 1).
- **`docs/handoffs/from_skills_economy.md`** *(written by Agent 3)*: Updated Frontier Guild Market price table for Agent 2 to put into `frontier_guild_market.snbt`.
- **`docs/handoffs/from_visuals_perf.md`** *(written by Agent 5)*: Visual mods that conflict with specific gameplay/Epic Fight mods or recommended client/server config adjustments.
- **`docs/handoffs/from_oracle.md`** *(written by Agent 6)*: `synota_oracle` commands, keybinds (for Agent 4's `keybindings.txt`), server config / env var setup for Proxmox + Pelican, and sidecar deployment notes.

---

## 5. Git Worktree Setup & Merge Runbook

### Setting Up Parallel Worktrees (Run Once from Main Repo)
Create sibling folders outside `/Users/frankieschulte/Documents/synota-modpack` so each conversation has its own isolated working directory while sharing one `.git` object store:

```bash
cd /Users/frankieschulte/Documents/synota-modpack

git worktree add ../synota-wt-core     -b feat/synota-core
git worktree add ../synota-wt-quests   -b feat/quests-and-gating
git worktree add ../synota-wt-economy  -b feat/skills-and-economy
git worktree add ../synota-wt-mods     -b feat/mod-integration
git worktree add ../synota-wt-visuals  -b feat/visuals-and-perf
git worktree add ../synota-wt-oracle   -b feat/synota-oracle
```

> **Alternative:** Instead of manual worktrees + separate chat windows, you can use the `/teamwork` slash command inside a single Antigravity conversation to spin up autonomous sub-agents in isolated workspaces automatically.

### Per-Agent Pre-Commit Checklist
Before finishing a task on a feature branch, each agent runs:
- **All agents:** `python3 scripts/validate_pack.py` (must print `Validation PASSED!`).
- **Agent 1 (`synota_core`):** `./scripts/build_companion_mod.sh` (must compile with 0 errors and 0 warnings).
- **Agents 4 & 5 (when adding mods):** Confirm every new `.pw.toml` has `side = "client"` if it is client-only (shaders, HUD, animations, sounds, Embeddium/Oculus/EntityCulling), and do **not** run `./scripts/sync.sh` from a worktree.

### Integrator Merge Protocol (Run in Main Workspace `/Users/frankieschulte/Documents/synota-modpack`)
Recommended merge order: **`feat/mod-integration` → `feat/visuals-and-perf` → `feat/synota-core` → `feat/quests-and-gating` → `feat/skills-and-economy`** (mods first so IDs exist, scripts/quests/economy next).

```bash
cd /Users/frankieschulte/Documents/synota-modpack
git checkout main

# 1. Merge a feature branch
git merge --no-ff feat/mod-integration

# 2. If pack/index.toml has a merge conflict, NEVER hand-merge it:
#    git checkout --ours pack/index.toml
#    (cd pack && /Users/frankieschulte/go/bin/packwiz refresh)
#    git add pack/index.toml && git commit

# 3. Always refresh packwiz + validate + sync + audit JARs before launching Minecraft
(cd pack && /Users/frankieschulte/go/bin/packwiz refresh)
python3 scripts/validate_pack.py
./scripts/sync.sh
python3 scripts/audit_jars.py
```

When a phase is verified in-game, push `main` and cut a CurseForge export with `./scripts/export_curseforge.sh`, then rebase active worktrees onto `main`:
```bash
git -C ../synota-wt-core rebase main
```

---

## 6. Copy-Paste Kickoff Prompts for Parallel Conversations

Open a new conversation pointed at the corresponding worktree folder and paste the matching prompt:

### Agent 1 — `synota_core` Companion Mod (`../synota-wt-core`)
> Read `docs/AGENT_OWNERSHIP.md`, `docs/stages_and_tiers.md`, and `docs/PROGRESSION_CONTRACT.md`. You are **Agent 1 (`synota_core` Mod Dev)** working on branch `feat/synota-core`. You own `companion-mod/**` exclusively—do not modify `pack/kubejs/**`, `pack/config/**`, or `.pw.toml` files, and do not run `./scripts/sync.sh`. Verify all changes compile cleanly with `./scripts/build_companion_mod.sh` (zero warnings) and document any new `/synota` hooks in `docs/handoffs/from_synota_core.md`. Here is your task: [DESCRIBE TASK]

### Agent 2 — Quests, Bosses & Stage Gating (`../synota-wt-quests`)
> Read `docs/AGENT_OWNERSHIP.md`, `docs/stages_and_tiers.md`, `docs/PROGRESSION_CONTRACT.md`, and `docs/handoffs/from_mod_integration.md` (if present). You are **Agent 2 (Quests, Bosses & Gating)** working on branch `feat/quests-and-gating`. Follow your file ownership boundaries strictly (`pack/config/ftbquests/**`, `00_synota_items.js`, `01*`, `02*`, `04*` scripts). Remember: `var`-only in KubeJS (never `const`/`let` in callbacks), escape `& ` as `\\& ` in SNBT, no duplicate boss+quest rewards, and keep disguised-ore -> cobblestone behavior. Validate with `python3 scripts/validate_pack.py` before finishing. Here is your task: [DESCRIBE TASK]

### Agent 3 — Skill Tree, Economy & Loot (`../synota-wt-economy`)
> Read `docs/AGENT_OWNERSHIP.md`, `docs/stages_and_tiers.md`, `docs/PROGRESSION_CONTRACT.md`, and `docs/handoffs/from_mod_integration.md` (if present). You are **Agent 3 (Skill Tree, Economy & Loot)** working on branch `feat/skills-and-economy`. You own `pack/config/puffish_skills/**`, `pack/kubejs/data/shippingbin/**`, `pack/kubejs/data/bountiful/**`, `MasterCoinList.json`, and `06_loot_balance*.js`. Align all payouts/prices to the Terraria 100:1 coin curve (`coin_copper` -> `coin_iron` Silver -> `coin_gold` Gold -> `coin_emerald` Platinum), never make raw infinite blocks sellable, and follow Pufferfish's Skills 0.19.2 v3 schema strictly. Validate with `python3 scripts/validate_pack.py`. Here is your task: [DESCRIBE TASK]

### Agent 4 — Mod Integration & Cross-Mod Polish (`../synota-wt-mods`)
> Read `docs/AGENT_OWNERSHIP.md`, `docs/mod_manifest_plan.md`, `docs/stages_and_tiers.md`, and `docs/PROGRESSION_CONTRACT.md`. You are **Agent 4 (Mod Integration & Cross-Mod Polish)** working on branch `feat/mod-integration`. You own gameplay `.pw.toml` mods, Almost Unified, `03*` / `05_compat_*` KubeJS scripts, `client_scripts/**`, `keybindings.txt`, and gameplay mod configs. Hard rules: Forge 1.20.1 only, Zero Create, Refined Storage only, `var`-only in KubeJS, and zero keybind conflicts. Record all verified mod/item/block/entity/biome IDs you add in `docs/handoffs/from_mod_integration.md` for Agents 1–3. Do not run `./scripts/sync.sh`; validate with `python3 scripts/validate_pack.py`. Here is your task: [DESCRIBE TASK]

### Agent 5 — Visual Overhaul & Performance (`../synota-wt-visuals`)
> Read `docs/AGENT_OWNERSHIP.md`, `docs/DESIGN_BLUEPRINT.md`, and `docs/PROGRESSION_CONTRACT.md`. You are **Agent 5 (Visual Overhaul & Performance)** working on branch `feat/visuals-and-perf`. You own client visual/audio/performance mods, `pack/resourcepacks/**`, `pack/shaderpacks/**`, `pack/kubejs/assets/**`, and rendering/perf configs. Hard rules: every visual/HUD/audio mod must be `side = "client"` (server-safe), compatible with **Embeddium + Oculus + Epic Fight 20.15.2**, and look cohesive & run smoothly on lower-end hardware *with shaders disabled* (with optional shader presets for stronger PCs). Never add Create or edit gameplay scripts/quests. Do not run `./scripts/sync.sh`; validate with `python3 scripts/validate_pack.py`. Here is your task: [DESCRIBE TASK]

### Agent 6 — `synota_oracle` Standalone AI Helper Mod & Sidecar (`../synota-wt-oracle`)
> Read `docs/AGENT_OWNERSHIP.md`, `docs/stages_and_tiers.md`, `docs/PROGRESSION_CONTRACT.md`, and `companion-mod/build.gradle` (as a Gradle 8.8 + ForgeGradle 6.0 / Forge 1.20.1 build template, read-only!). You are **Agent 6 (`synota_oracle` AI Helper Mod & Sidecar)** working on branch `feat/synota-oracle`. You own `oracle-mod/**`, `oracle-service/**`, `scripts/build_oracle_mod.sh`, `pack/mods/synota_oracle-*.jar`, and `docs/handoffs/from_oracle.md` exclusively. Do not modify `companion-mod/**`, `pack/kubejs/**`, `pack/config/**`, or `.pw.toml` files, and do not run `./scripts/sync.sh`. Here is your task: [DESCRIBE TASK]
