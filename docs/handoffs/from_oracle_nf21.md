# Handoff from Agent 6 — `synota_oracle` (Verity) NeoForge 1.21.1 Migration (`nf21/synota-oracle`)

> **In-Game Companion:** **Verity** — 100% original 50cm (~0.55 block) floating bright-yellow 3D sphere companion (`synota_oracle:verity`) + pocketable `synota_oracle:verity_orb` item.
> **Artifact / Version:** `synota_oracle` **`2.0.0`** → `pack/mods/synota_oracle-2.0.0.jar`
> **Target Platform:** Minecraft **`1.21.1`** · NeoForge **`21.1.215`** (`versionRange = [21.1,)`) · Java **21** · ModDevGradle **`2.0.149`** (`net.neoforged.moddev`) · Gradle **`8.11.1`**
> **Build Command:** `./scripts/build_oracle_mod.sh` (auto-detects JDK 21 on macOS; compiles with **0 errors and 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`).
> **Keybinds (for Agent 4):** **0 keybinds** registered — no `pack/config/defaultoptions/keybindings.txt` edits required.
> **Rendering & Shader Safety:** **Zero mixins**, standard `EntityRenderer` using `RenderType.entityCutoutNoCull` + `LightTexture.FULL_BRIGHT` (100% **Sodium + Iris + Voxy + Bliss Shaders** safe).

---

## 1. NeoForge 1.21.1 & Java 21 Migration Summary

### Build System & Metadata
- Migrated `oracle-mod/build.gradle` from ForgeGradle 6 + Java 17 to **NeoForge ModDevGradle (`net.neoforged.moddev` `2.0.149`)** targeting MC `1.21.1`, NeoForge `21.1.215`, and Java 21; removed `reobfJar` and `fg.deobf(...)`.
- Replaced `META-INF/mods.toml` with `META-INF/neoforge.mods.toml` (`type="required"` dependencies for `neoforge` and `minecraft`) and bumped `pack.mcmeta` `pack_format` to **`34`**.
- Updated `scripts/build_oracle_mod.sh` to auto-detect **JDK 21** on macOS (`/usr/libexec/java_home -v 21`, Homebrew `openjdk@21`, `JavaVirtualMachines/*21*`, `~/.gradle/jdks/*21*`, CurseForge `java-runtime-delta`, PrismLauncher Java 21), with a Gradle foojay bootstrap fallback if JDK 21 hasn't been cached yet.

### Java API & Data Component Upgrades
- **Mod Entry, Configs & Registries:** Migrated `SynotaOracle(IEventBus, ModContainer)`, `ModConfigSpec` (keeping `synota_oracle-server.toml` registered as `ModConfig.Type.COMMON` so secrets NEVER sync to clients!), `DeferredRegister` (`Registries.ENTITY_TYPE`, `DeferredRegister.Items`), `PlayerTickEvent.Post`, and `ClientTickEvent.Post`.
- **Networking (`CustomPacketPayload`):** Migrated `OracleNetwork`, `VerityStatePacket`, and `VerityAudioChunkPacket` from `SimpleChannel` to `RegisterPayloadHandlersEvent` + `PayloadRegistrar.optional()` + `StreamCodec` + `PacketDistributor.sendToPlayer` + `player.connection.hasChannel(VerityStatePacket.TYPE)`. Vanilla / server-only clients still connect cleanly without installing `synota_oracle`.
- **1.21.1 Data Components & Capabilities (`NbtSanitizer` & `VerityOrbItem`):**
  - `VerityOrbItem` stores expression, stay mode, and owner UUID in `DataComponents.CUSTOM_DATA` (zero legacy `getOrCreateTag()`/`getTag()` calls) and implements 1.21.1 `appendHoverText(ItemStack, Item.TooltipContext, List<Component>, TooltipFlag)`.
  - `NbtSanitizer.inspectItem(...)` reads 1.21.1 data-driven enchantments (`DataComponents.ENCHANTMENTS` / `STORED_ENCHANTMENTS`), `DataComponents.CUSTOM_DATA`, and **all non-default patched ItemStack Data Components** (encoded via `DataComponentType.codec()` + `RegistryOps.create(NbtOps.INSTANCE, registries)` under a strict character budget) — giving Verity live insight into Oritech, Modern Industrialization, Just Dire Things, Refined Storage 2, Productive Metalworks, Ars Nouveau, and Iron's Spells items!
  - `NbtSanitizer.inspectBlockEntity(...)` and `DiagnosticEngine` query NeoForge 1.21.1 `BlockCapability` (`Capabilities.EnergyStorage.BLOCK`, `FluidHandler.BLOCK`, `ItemHandler.BLOCK`) via `level.getCapability(...)` with sided `Direction` fallback and `be.saveWithoutMetadata(level.registryAccess())`.
- **Rendering, HUD & Entity:**
  - `VerityEntity` migrated to `defineSynchedData(SynchedEntityData.Builder)`, `.eyeHeight(0.28f)` on `EntityType.Builder`, and `net.neoforged.neoforge.fluids.FluidType`.
  - `VeritySphereRenderer` migrated to 1.21.1 `VertexConsumer` (`addVertex` / `setColor` / `setUv` / `setOverlay` / `setLight` / `setNormal(pose, ...)`).
  - `VerityHudOverlay` migrated to `RegisterGuiLayersEvent` + `VanillaGuiLayers.HOTBAR` + `LayeredDraw.Layer` `(GuiGraphics, DeltaTracker)`.
  - `RecipeLookupHelper` migrated to `RecipeHolder<?>` and `BuiltInRegistries`.
- **Preserved v0.9.28–v0.9.36 Fixes:**
  - **HTTP/1.1 Sidecar Fix:** `OracleHttpClient` forces `HttpClient.Version.HTTP_1_1` on both the shared `HttpClient` and sidecar requests so FastAPI/uvicorn on `LXC 133` never rejects cleartext HTTP/2 (`h2c`) upgrades.
  - **Infinite HP / Invulnerability:** `VerityEntity` retains `MAX_HEALTH_VALUE = 1024.0`, `setInvulnerable(true)`, permanent health top-up, fire immunity, void rescue, and zero-damage punch reactions.
  - **Clean Minimal Chat Replies:** `OracleChatFormatter` preserves the clean non-bold `[Verity] ` reply format without noisy headers/footers.

---

## 2. Optional Jade Compatibility (NeoForge 1.21.1)

- **Compiled Against:** `compileOnly "maven.modrinth:jade:15.10.4+neoforge"` (Modrinth Maven `https://api.modrinth.com/maven`; Jade 15.x series for NeoForge 1.21.1).
- **Soft Dependency Guarantee:** `VerityJadePlugin` (`@WailaPlugin`) and `VerityUnlimitedHealthElement` are only loaded by Jade when Jade is installed; servers and clients without Jade remain completely unaffected.
- **Jade 15 API Updates:**
  - Switched `snownee.jade.api.Identifiers.MC_ENTITY_HEALTH` → **`snownee.jade.api.JadeIds.MC_ENTITY_HEALTH`**.
  - Updated `addTooltipCollectedCallback((box, accessor) -> ...)` to operate on `ITooltip tooltip = box.getTooltip()`.
  - Updated `VerityUnlimitedHealthElement` from removed 1.20.1 `textures/gui/icons.png` UV blitting to 1.21.1 GUI sprites (`graphics.blitSprite(hud/heart/container)` + `hud/heart/full`) beside `∞ / ∞`.

---

## 3. Commands (Unchanged Ergonomics)

### Player Commands (`permissionLevel = 0`)
| Command | Description |
| :--- | :--- |
| `/verity <question>` · `/ask <question>` | Ask Verity with live world, entity, Data Component, capability, recipe, and progression context; speaks aloud with spatial/muffled audio. |
| `/verity summon` · `/verity pocket` | Summon Verity beside you or tuck into inventory as `synota_oracle:verity_orb` (Shift+Right-Click Verity works too). |
| `/verity follow` · `/verity stay` | Toggle follow-shoulder vs hover-in-place (plain Right-Click on Verity also toggles). |
| `/verity remember <fact>` · `/verity forget <key>` · `/verity memory` | Store, delete, or list up to 24 per-player persistent memories + Affinity/Karma (0–20). |
| `/verity stop` · `/verity mute` | Stop current voice playback or toggle local client voice mute. |
| `/verity inspect` · `/verity more` · `/verity clear` · `/verity status` | Debug live snapshot (0 tokens), show paginated overflow lines, clear short-term history, or check backend/voice status. |

### OP Live-Testing Commands (`permissionLevel = 2`, Private Replies Only)
- `/oracle setkey <apiKey>` · `/oracle clearkey`
- `/oracle models` · `/oracle setmodel <model>` · `/oracle seturl <url|preset>`
- `/oracle setvoice <provider> [voiceId]` · `/oracle setttskey <apiKey>` · `/oracle clearttskey` · `/oracle setttsmodel <model|default>` · `/oracle setttsurl <url|preset>` · `/oracle testvoice`
- `/oracle personality <verity|friendly>` · `/oracle voice <on|off>`

---

## 4. Mario 64 / `retro64` Immersion Guard (Disabled by Default in Synota 2.0)

- **In `oracle-mod`:** Added `context.enableMushroomKingdomImmersion = false` in `config/synota_oracle-server.toml` (`OracleConfig.SERVER`). Both `Sm64ReflectionBridge.isMushroomKingdom(...)` and `OracleSystemPrompt.build(...)` check this flag first so Mushroom Kingdom immersion never fires while `mario64_dimension` / `retro64` is absent.
- **In `oracle-service`:** Added `ENABLE_MUSHROOM_KINGDOM_IMMERSION=false` (default `False` in `oracle-service/app/config.py`) guarding `is_mushroom_kingdom_context(...)` in both `llm.py` and `main.py`.
- **Re-enabling later:** Flip `enableMushroomKingdomImmersion = true` in `synota_oracle-server.toml` (and `ENABLE_MUSHROOM_KINGDOM_IMMERSION=true` on `LXC 133`) whenever a 1.21.1 Mario 64 dimension returns — zero code rewrite needed!

---

## 5. Synota 2.0 RAG Sidecar (`oracle-service`) & Proxmox `LXC 133:8787` Update Steps

### What Changed in `oracle-service/`
1. **Synota 2.0 System Prompt (`oracle-service/app/llm.py` + `OracleSystemPrompt.java`):**
   - Updated platform identity to **Minecraft 1.21.1 NeoForge (Synota 2.0)** with awareness of **Voxy + Bliss Shaders**, **Oritech**, **Productive Metalworks**, **Refined Storage 2** (never AE2), **Modern Industrialization**, **Just Dire Things**, and Vanilla 1.21 **Trial Chambers / Breeze / Heavy Core / Mace**, plus **Zero Create**, **Terraria 100:1 Coin Economy**, and **JEI Tier Search (`tier 0..5` / `$tier_0..5`)**.
   - Explicitly flags removed 1.20.1 mods (**Serene Seasons**, **Deeper & Darker**, **Retro64 / Mario 64**, **Thermal Series**, **Tinkers' Construct**) as not installed so Verity never recommends them.
   - *(Follow-up once `from_mod_integration_nf21.md` merges: verify the finalized Synota 2.0 mod roster and re-index via `/v1/reindex` — `indexer.py` already auto-indexes `docs/handoffs/from_*_nf21.md` as soon as they exist!)*
2. **Minecraft 1.21.1 Singular Datapack Indexing (`oracle-service/app/indexer.py` & `retriever.py`):**
   - Indexes 1.21.1 singular datapack folders (`pack/kubejs/data/*/recipe/**/*.json`, `loot_table/**/*.json`, `tags/item/**/*.json`, `tags/block/**/*.json`) alongside legacy 1.20.1 plural folders and handles 1.21.1 `result.id` / `output.id` JSON schemas.
   - Auto-indexes all `docs/handoffs/from_*_nf21.md` handoff documents once merged.
   - Verified **25/25** unit tests passing (`pytest oracle-service/tests/test_oracle_service.py -v`).

### Updating Proxmox `LXC 133` (`:8787`) for Synota 2.0
Run on Proxmox **`LXC 133`** once the `neoforge-1.21.1` branch (or merged `main`) is ready to serve Synota 2.0:

```bash
# 1. Pull the latest Synota 2.0 (NeoForge 1.21.1) repo checkout on LXC 133
cd /path/to/synota-modpack
git fetch origin
git checkout neoforge-1.21.1   # or main once merged
git pull --ff-only

# 2. Confirm ENABLE_MUSHROOM_KINGDOM_IMMERSION=false (default) in oracle-service/.env
cd oracle-service
grep -E '^(UPSTREAM_MODEL|TTS_PROVIDER|TTS_VOICE|ENABLE_MUSHROOM_KINGDOM_IMMERSION)=' .env || true

# 3. Rebuild and restart the FastAPI RAG + TTS sidecar container on port 8787
docker compose up -d --build

# 4. Verify health, platform=neoforge-1.21.1, and indexed datapack/doc counts
curl -s http://127.0.0.1:8787/health | python3 -m json.tool

# 5. Anytime future Synota 2.0 quests/scripts/handoffs are pulled, hot-reindex with zero restart:
curl -s -X POST http://127.0.0.1:8787/v1/reindex | python3 -m json.tool
# (Include `-H "Authorization: Bearer <SIDECAR_AUTH_TOKEN>"` if SIDECAR_AUTH_TOKEN is set.)
```

### Pelican NeoForge 1.21.1 Server Environment Variables
In Pelican's Startup / Environment Variables (never inside `pack/config/`):
```bash
SYNOTA_ORACLE_SIDECAR_URL=http://<LXC-133-IP>:8787
# Only if SIDECAR_AUTH_TOKEN is set in LXC 133 oracle-service/.env:
SYNOTA_ORACLE_API_KEY=<same-as-SIDECAR_AUTH_TOKEN>
```
