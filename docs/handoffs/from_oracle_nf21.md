# Handoff from Agent 6 — `synota_oracle` (Verity) NeoForge 1.21.1 Migration (`nf21/synota-oracle`)

> **In-Game Companion:** **Verity** — 100% original 50cm (~0.55 block) floating bright-yellow 3D sphere companion (`synota_oracle:verity`) + pocketable `synota_oracle:verity_orb` item.
> **Artifact / Version:** `synota_oracle` **`2.0.0`** → `pack/mods/synota_oracle-2.0.0.jar`
> **Target Platform:** Minecraft **`1.21.1`** · NeoForge **`21.1.268`** (`versionRange = [21.1,)`) · Java **21** · ModDevGradle **`2.0.149`** (`net.neoforged.moddev`) · Gradle **`8.11.1`**
> **Build Command:** `./scripts/build_oracle_mod.sh` (auto-detects JDK 21 on macOS; compiles with **0 errors and 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`).
> **Keybinds (for Agent 4):** **1 keybind** registered — **`key.synota_oracle.talk_to_verity`** (category `key.categories.synota_oracle`, default **`Right Bracket`** / `key.keyboard.right.bracket`, matching Agent 4's Wave 5 reservation).
> **Rendering & Shader Safety:** **Zero mixins**, standard `EntityRenderer` using `RenderType.entityCutoutNoCull` + `LightTexture.FULL_BRIGHT` (100% **Sodium + Iris + Voxy + Bliss Shaders** safe).

---

## 1. NeoForge 1.21.1 & Java 21 Migration Summary

### Build System & Metadata
- Migrated `oracle-mod/build.gradle` from ForgeGradle 6 + Java 17 to **NeoForge ModDevGradle (`net.neoforged.moddev` `2.0.149`)** targeting MC `1.21.1`, NeoForge `21.1.268`, and Java 21; removed `reobfJar` and `fg.deobf(...)`.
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

---

## 6. Wave 4 Update — World Audit Knowledge, RAG Indexing Hygiene & Live Diagnostics

### 6.1 World Audit Worldgen & Boss-Location Rules (`OracleSystemPrompt.java` & `oracle-service/app/llm.py`)
Both the local fallback prompt (`OracleSystemPrompt.java`) and RAG sidecar prompt (`oracle-service/app/llm.py`) are synchronized 1:1 with the finalized 1.21.1 World Audit rules:
- **Continental Climate Scale (`temperature_scale: 0.25`):** Verity warns players exploring within `1,500–2,500` blocks of spawn that they may still be inside a single temperate/cool continental band and should **not** assume deserts, badlands, jungles, or snowy tundra are missing — advising **Nature's Compass**, **Explorer's Compass**, wild **Waystones** (`512`-block spacing), and **Cataclysm Boss Eyes** for multi-thousand-block expeditions.
- **Verified 1.21.1 Boss & Structure Biomes:**
  - **Cataclysm Acropolis (Scylla):** Warm Oceans, Lukewarm Oceans, Deep Lukewarm Oceans, and OTBWG Lush Stacks.
  - **Cataclysm Sunken City (Leviathan) & Bosses' Rise Kraken Ship:** Deep Oceans (preserved by Tectonic `ocean_offset: -0.55`).
  - **Cataclysm** (Cursed Pyramid, Burning Arena, Soul Blacksmith, Ruined Citadel, Frosted Prison), **Bosses' Rise** (`Yeti Hideout`, `Sandworm Nest`, `Underworld Arena`, `Dragon Tower`), **BOMD** (`Night Lich`, `Obsidilith`), **Mowzie's Mobs** (`Frostmaw`, `Umvuthi`, `Sculptor`), and **Hexerei** (`Dark Coven`, `Witch Hut` in Swamps / Willow Swamps / Weeping Witch Forests): confirmed biome-tagged for Terralith, OTBWG, Incendium, and Nullscape.

### 6.2 RAG Indexing Hygiene (`oracle-service/app/indexer.py`)
- Added explicit `EXCLUDED_DOC_NAMES` + `is_excluded_doc(path)` guard enforced in both `build_knowledge_chunks(...)` and `_index_markdown_file(...)`:
  - **`docs/handoffs/world_audit_1201_to_1211.md`** (and any `*world_audit*` document) is **strictly excluded** from player-facing RAG chunks so raw 1.20.1 audit tables and dropped 1.20.1 mod identifiers can never pollute Verity's answers.
  - Legacy 1.20.1 handoffs (`from_mod_integration.md`, `from_quests_gating.md`, `from_skills_economy.md`, `from_synota_core.md`, `from_visuals_perf.md`, `from_oracle.md`, `from_mario64.md`) are also excluded; `CURATED_DOC_GLOBS` now indexes all clean 1.21.1 `from_*_nf21.md` handoffs (`from_mod_integration_nf21.md`, `from_synota_core_nf21.md`, `from_quests_gating_nf21.md`, `from_skills_economy_nf21.md`, `from_visuals_perf_nf21.md`, `from_oracle_nf21.md`).

### 6.3 Finalized Wave 4 Mod Roster Awareness
- **Combat & Magic:** `Simply Swords` (Epic Fight movesets), `Scorched Guns Neoforged` (co-op safe, `Left Arrow` reload, `F9` attachments), `Cataclysm: Spellbooks`, `Ars Nouveau` + `Ars Elemental` + `Ars Additions` + `Ars Ocultas`, `Apothic Enchanting` (standalone Eterna/Quanta/Arcana bookshelf ladder & Enchantment Library — explicitly clarifying full Apotheosis affix loot & bosses are **NOT** installed), `Iron's Spells 'n Spellbooks` + `Iron's Gems 'n Jewelry`, `Reliquified Artifacts`, `Reliquary Reincarnations`, `Silent Gear` + `Silent Gear Metalworks`, `Not Enough Trials`, `Nature's Aura`, `EvilCraft`, `Enigmatic Legacy+`, `Occultism`, `Malum`, `Forbidden & Arcanus`, `Hexerei`, `The Aether` + `Deep Aether` + `Aether's Delight` + `Aether: Treasure Reforging`, `Eternal Starlight`, `Cataclysm`, `Bosses' Rise`, `BOMD`, `Mowzie's Mobs`, and `Orbital Railgun: Renewed`.
- **Tech & Co-op QoL:** `Productive Metalworks`, `Powah!` (Synota-balanced up to `64,000 FE/t` Nitro Reactor; `powah:uraninite` crafted via Energizing Orb from Mekanism Uranium), `Functional Storage` (Drawers + RS2 External Storage), `Flux Networks`, `Compact Machines`, `Oritech`, `Modern Industrialization`, `Just Dire Things`, `Refined Storage 2` (+ Quartz Arsenal, ExtraStorage, Cable Tiers, RSInfinityBooster), `Ender IO`, `Industrial Foregoing`, `Pipez`, `LaserIO`, `Hostile Neural Networks`, `Productive Bees`, `Mekanism`, `Torchmaster`, `Trading Post`, `Visual Workbench`, `Easy Magic`, `Ping Wheel` (`Right Arrow`), `Horseman`, `Simple Voice Chat` (PTT `Caps Lock`), `Corpse x Curios API Compat`, `Waystones`, `Lootr`, `Farmer's Delight` + `Spice of Life: Onion`, and `Loot Beams: Refork`.
- **Explicitly Excluded (Never Recommended):** `Create` / `Flywheel` / `Create: Sky`, `AE2`, full `Apotheosis` affix loot, `Nyf's Spiders`, `Visuality`, `Citadel`, `ThreadTweak`, Christmas mods, `Serene Seasons`, `Deeper & Darker`, `Retro64 / Mario 64` (deferred), `Tinkers' Construct`, `Thermal Series`, `Botania`, `Blood Magic`, `Terramity`, `Skarrier Mobs`, `Aether Redux`, and `From the Fog`.

### 6.4 Live Diagnostics Coverage Upgrade (`DiagnosticEngine.java`, `CuriosInspector.java`, `WorldContextCollector.java`)
All checks are zero-token, deterministic, zero-mixin, and powered by MC 1.21.1 Data Components + NeoForge `BlockCapability` APIs:
1. **`Productive Metalworks` (`productivemetalworks:*`) + `Silent Gear` / `Silent Gear Metalworks` (`silentgear:*`, `sgearmetalworks:*`):** Checks Foundry Controller formation (`attached`/`in_structure`), Fuel Tank presence + fluid level, Foundry Drain + Casting Table/Basin tap adjacency, `sgearmetalworks:*_cast` casting hints, and broken/critically low Silent Gear durability reminders.
2. **`Powah!` (`powah:*`):** Reactor 3×4×3 (`36`-block) assembly check, liquid coolant & Uraninite fuel checks (noting Synota's Energizing Orb recipe), Energizing Orb ↔ Energizing Rod 4-block range & FE checks, Thermo Generator heat-block + Water coolant checks, Magmator fluid check, Solar Panel sky-visibility check, Furnator fuel check, and Ender Cell / Ender Gate channel/capacity status.
3. **`Flux Networks` (`fluxnetworks:*`):** Flags unbound blocks (`networkID <= 0`), checks Flux Plug/Point adjacency against live NeoForge `IEnergyStorage` neighbors, surfaces Flux Controller wireless-charging tips, and reports Flux Storage FE.
4. **`Functional Storage` (`functionalstorage:*`):** Reads live `IItemHandler` slot counts vs `getSlotLimit(i)` and `IFluidHandler` tank fill %, reports Locked state & Void Upgrade status, warns at `>= 95%` fill without a Void Upgrade, and surfaces Storage Controller linked drawer counts + RS2 External Storage integration tips.
5. **`Compact Machines` (`compactmachines:*`):** Reports machine cube room code, checks whether the player carries a `compactmachines:personal_shrinking_device`, surfaces Tunnel routing guidance, and detects when the player stands inside `compactmachines:compact_world` with FTB Chunks force-load & exit reminders.
6. **`Apothic Enchanting` (`minecraft:enchanting_table`, `apothic_enchanting:*`):** Scans the 5×2×5 bookshelf ring for vanilla and categorized Apothic shelves (`seashelf`, `hellshelf`, `deepshelf`, `sculkshelf`, `endshelf`, `draconic_endshelf`), flags obstructing blocks (torches/carpets/snow) in the inner 3×2×3 air gap that cancel bookshelf power, supports `library`/`ender_library`, and explains Eterna/Quanta/Arcana without Apotheosis affix loot.
7. **`Scorched Guns Neoforged` (`scguns:*`):** Reads 1.21.1 Data Components on held firearms to warn on `0` loaded ammo (reminding `Left Arrow` reload / `F9` attachments), flags empty `scguns:*turret*` ammo slots, and recognizes Gun Bench / Macerator / Press workstations.
8. **`Reliquified Artifacts` / `Relics` / `Reliquary` (`artifacts:*`, `relics:*`, `reliquified_artifacts:*`, `reliquary:*`) & `Enigmatic Legacy+` (`enigmaticlegacyplus:cursed_ring`):** `CuriosInspector` captures compact 1.21.1 Data Component summaries for equipped Artifacts/Relics/Reliquary/Iron's Jewelry Curios; `DiagnosticEngine` checks both `enigmaticlegacyplus:cursed_ring` and `enigmaticlegacy:cursed_ring`, surfaces Reliquified Artifacts/Relics leveling/research notes, and flags toggled-OFF Reliquary items (`enabled=false`) or empty Alkahestry Tomes (`charge=0`).
9. **Rendering & Shader Safety Preserved:** `VerityEntity` / `VeritySphereRenderer` remains 100% zero-mixin and Sodium + Iris + Voxy + Bliss safe.

### 6.5 Verification & Proxmox `LXC 133` Reindex Reminder
- **Java Build:** `./scripts/build_oracle_mod.sh` against NeoForge **`21.1.268`** / JDK **`21.0.13.1`** → `BUILD SUCCESSFUL` (**0 errors, 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`) → `pack/mods/synota_oracle-2.0.0.jar`.
- **Sidecar Tests:** `pytest oracle-service/tests/test_oracle_service.py -v` → **26/26 passed** (including live Synota 2.0 RAG checks, synthetic + live `world_audit_1201_to_1211.md` exclusion tests, and full Wave 4 prompt assertions).
- **Proxmox `LXC 133:8787` Action Required After Wave 4 Merge:** Pull `neoforge-1.21.1` on `LXC 133`, rebuild the container (`docker compose up -d --build`) to pick up the updated `llm.py` prompt and `indexer.py` `world_audit_1201_to_1211.md` exclusion, and verify via `POST http://127.0.0.1:8787/v1/reindex` + `GET http://127.0.0.1:8787/health`.

---

## 7. Wave 5 Update — Push-to-Talk "Ask Verity" (Simple Voice Chat + Sidecar STT) & Wave 5 Refresh

### 7.1 Push-to-Talk Voice Questioning (`oracle-mod/`)
- **Optional Simple Voice Chat API Integration:**
  - Added `compileOnly "de.maxhenkel.voicechat:voicechat-api:2.6.0"` (matching installed `voicechat-neoforge-1.21.1-2.6.27.jar`) from `https://maven.maxhenkel.de/repository/public`.
  - All `de.maxhenkel.voicechat.*` imports live exclusively inside `com.synota.oracle.compat.voicechat.VerityVoicechatPlugin` (`@ForgeVoicechatPlugin`) and its client-only helper `VerityVoicechatClientBridge` (guarded behind `FMLEnvironment.dist == Dist.CLIENT` for dedicated-server safety and `ModList.get().isLoaded("voicechat")` on the client). `synota_oracle` loads and functions 100% cleanly even if Simple Voice Chat is absent.
- **Dedicated Keybind (For Agent 4 `keybindings.txt`):**
  - Exact keybind ID: **`key.synota_oracle.talk_to_verity`**
  - Keybind category: **`key.categories.synota_oracle`** (`"Verity (Synota Oracle)"`)
  - Default binding: **`InputConstants.KEY_RBRACKET`** (`key.keyboard.right.bracket` / `Right Bracket`, `KeyConflictContext.IN_GAME`)
- **Client Capture, Proximity Mute & HUD (`VerityVoiceRecorder`, `OracleClientConfig`, `VerityHudOverlay`, `VerityClientState`):**
  - Captures 48 kHz 16-bit mono PCM microphone frames via Simple Voice Chat's `ClientSoundEvent` (priority `100`), with a seamless automatic 16 kHz `TargetDataLine` fallback when a player uses Simple Voice Chat in Push-to-Talk mode (`Caps Lock`) so they only need to hold `]` without chording two keys.
  - Added `muteNormalVoiceWhileTalkingToVerity = true` (default `true`) and `voiceQueryMaxSeconds = 15` (`3..20`) in `config/synota_oracle-client.toml` (`[verity_voice]`): holding `]` cancels SVC proximity transmission so talking to Verity never broadcasts to nearby players or triggers **Voice Chat Interaction** Sculk/Warden alerts.
  - Enforces a `0.35s` minimum hold (ignores accidental taps silently) and `15s` max clip length, shows a crisp **"Listening to Verity..."** mic indicator with live RMS meter & timer on `VerityHudOverlay`, and switches 3D Verity's sphere face to `curious` while listening and thinking.
  - Downsamples 48 kHz PCM → 16 kHz 16-bit mono RIFF WAV (`PcmAudioCodec.pcmToWav16k`, ~32 KB/sec) and streams over a new **optional** chunked C2S payload `synota_oracle:verity_voice_query` (`VerityVoiceQueryPacket`, `PayloadRegistrar.optional()`, protocol `"3"` — vanilla/non-oracle clients still connect cleanly).
- **Server Relay (`VerityVoiceQueryHandler`, `OracleHttpClient`, `OracleChatFormatter`):**
  - Reassembles chunked WAV uploads with strict caps (`30` chunks / `540 KB`, `12s` TTL, logout cleanup), enforces `OracleConfig.SERVER.enabled`, permission level, and `ConversationMemory` per-player cooldown/in-flight locks, captures live `WorldContextSnapshot`, and POSTs audio + snapshot to `POST <sidecarUrl>/v1/ask-audio` over `HttpClient.Version.HTTP_1_1` (with native Gemini multimodal fallback if running in Direct Gemini mode without a sidecar).
  - On reply: echoes non-bold **`[You → Verity] <transcribed_text>`** to the player, runs Verity Karma evaluation & companion actions, displays Verity's reply, and streams spatial/muffled TTS audio back as usual.

### 7.2 Sidecar Speech-to-Text Endpoints & `oracle-service/.env` Config (`oracle-service/`)
- Added `oracle-service/app/stt.py` + `POST /v1/ask-audio` and helper `POST /v1/transcribe` in `oracle-service/app/main.py` (plus STT status fields in `GET /health`).
- Rejects malformed, too-short (`< 0.25s`), oversized (`> STT_MAX_SECONDS`), silent (low RMS/peak), or blank-marker transcripts (`[silence]`, `[BLANK_AUDIO]`, `[inaudible]`) with HTTP `422` **before** burning LLM tokens.
- **New `oracle-service/.env` STT Variables (zero extra paid keys needed when using Gemini or OpenAI):**
  ```bash
  STT_ENABLED=true
  # auto (default): Gemini native audio input when UPSTREAM_BASE_URL/model is Gemini,
  # or OpenAI/Groq Whisper /audio/transcriptions otherwise (inherits UPSTREAM_API_KEY).
  STT_PROVIDER=auto          # auto | gemini | openai | groq | none
  STT_MODEL=                 # blank = auto (gemini -> UPSTREAM_MODEL, groq -> whisper-large-v3-turbo, openai -> whisper-1)
  STT_BASE_URL=              # blank = auto for provider
  STT_API_KEY=               # blank = inherits UPSTREAM_API_KEY (or Groq TTS_API_KEY for groq)
  STT_MAX_SECONDS=15
  STT_TIMEOUT_SECONDS=25
  ```

### 7.3 Wave 5 Knowledge & Diagnostics Refresh
- Synchronized `OracleSystemPrompt.java` & `oracle-service/app/llm.py` with Wave 5 additions: **Brewin' and Chewin'** (Keg fermentation + **Hands-On Delight** support), **Easy Anvils**, **Voice Chat Interaction** (Sculk/Warden mic alerts + Verity PTT proximity mute), **Universal Bone Meal**, **Animal Feeding Trough**, **Comfortable Campfires**, **Item Descriptions**, and **Push-to-Talk Voice Queries** (`Right Bracket` default key).
- Added zero-token Wave 5 live diagnostics in `DiagnosticEngine.java` for `brewinandchewin:keg` (surrounding heat/cold block temperature check) and `feeding_trough` (empty feed alert).
- Verified `VerityEntity` / `VeritySphereRenderer` remains 100% zero-mixin and Sodium + Iris + Voxy + Bliss safe.

### 7.4 Verification & Proxmox `LXC 133:8787` Rebuild Steps
- **Java Build:** Clean `./scripts/build_oracle_mod.sh` against NeoForge **`21.1.268`** / JDK **`21.0.13.1`** → `BUILD SUCCESSFUL` (**0 errors, 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`) → `pack/mods/synota_oracle-2.0.0.jar`.
- **Sidecar Tests:** `pytest oracle-service/tests/test_oracle_service.py -v` → **30/30 passed** (covering Gemini + OpenAI STT transcription, silent/short/oversized/blank-transcript guards, STT auto-key inheritance, World Audit RAG exclusion, and Wave 4–5 prompts).
- **Proxmox `LXC 133:8787` Rebuild After Wave 5 Merge:**
  ```bash
  cd /path/to/synota-modpack
  git fetch origin && git checkout neoforge-1.21.1 && git pull --ff-only
  cd oracle-service
  # Optional: add STT_ENABLED=true / STT_PROVIDER=auto to .env (these are already the defaults!)
  docker compose up -d --build
  curl -s http://127.0.0.1:8787/health | python3 -m json.tool
  # Confirm "stt_enabled": true, "stt_ready": true, and run /v1/reindex whenever docs/quests update:
  curl -s -X POST http://127.0.0.1:8787/v1/reindex | python3 -m json.tool
  ```

---

## 8. Wave 6B Update — Live Party Progression, Boss Checklist, Held-Item Lock & FTB Quests Inspector + RAG Audit Exclusions

### 8.1 Zero-Dependency Live Progression, Boss Checklist, Lock Diagnosis & Next-Quest Inspector (`oracle-mod/`)
Every `/verity`, `/ask`, and Push-to-Talk voice query now automatically captures a compact, structured live progression snapshot using **100% fail-safe, zero-hard-dependency reflection** (plus standard MC 1.21.1 `TagKey<Item>` checks), so `synota_oracle` continues to load cleanly standalone if any companion mod is absent:

1. **Authoritative Party/Tech/Magic Tiers & Live Stages (`StageInspector.java`):**
   - Reads live `partyTier` (`0..5`), `techTier` (`0..4`), and `magicTier` (`0..4`) directly from `synota_core`'s NeoForge Data Attachment **`com.synota.core.attachment.SynotaAttachments.PROGRESSION`** (`player.hasData(...)` + `player.getData(...)`), with seamless fallback to legacy `synota_core_progress` persistent NBT.
   - Reads live unlocked stages across **AStages 2.5.x** (`AStagesUtil` / `AStagesHelper` / `AHolder`), **KubeJS** (`dev.latvian.mods.kubejs.stages.Stages`), and entity scoreboard tags (`tier_0_homestead`..`tier_5_convergence`, `boss_t1_frontier_slain`..`boss_t5_apex_conquered`, `tech_t1_foundry`..`tech_t4_quantum`, `magic_t1_initiate`..`magic_t4_archmage`, `magitech_synergy_early/apex`, `curios_slot_t1/t2/t4`).
2. **Deterministic Boss Checklist & Unlock Requirements (`StageInspector.BossChecklist`):**
   - Computes `player.progression.boss_checklist` (`slain`, `next_tier`, `next_tier_name`, `next_stage`, `remaining_bosses`, `unlock_requirement`, plus `missing_proof` when Tech/Magic III–IV proof is still needed and `trophies_held` when the player is already carrying Seals/Trophies — including `N/2` count for `synota:void_guardian_trophy` in Tier 4).
   - Matches `docs/PROGRESSION_CONTRACT.md` & `01_welcome_and_stages.js` / `04*.js` across all 6 tiers (Tier 0 Guild Initiation Seal → Tier 1 Frontier Guardians → Tier 2 Aether Sun Spirit → Tier 3 Netherite Monstrosity/Ignis + T3 Proof → Tier 4 `2+` Cataclysm Guardians + T4 Proof → Tier 5 Convergence Catalyst & Apex Finale).
3. **Structured Held-Item & Target-Block Lock Diagnosis (`DiagnosticEngine.java` + `WorldContextSnapshot.java`):**
   - Added **`TIER_5_LOCKED_ITEMS`** (`#synota:tier_5_locked`) alongside `#synota:tier_1_locked`..`#synota:tier_4_locked` (matching `LockedContentHandler.java`) plus **live AStages `ARestrictionManager.ITEM_INSTANCE` reflection** (`StageInspector.findAStagesItemRestrictionStage(...)`) and Tier 5 fallback items.
   - Emits structured top-level **`held_item_lock`** (`{ hand, item, display_name, required_tier, stage, current_tier, how_to_unlock }`) whenever mainhand or offhand holds an under-tiered soft-loot item, plus **`target_lock`** for sealed portals or locked stations (strictly preserving non-X-ray ore masking so disguised ores never leak).
4. **Live Next FTB Quest Steps (`FtbQuestsInspector.java`):**
   - Fail-safe reflection into **`dev.ftb.mods.ftbquests.quest.ServerQuestFile`** (`ServerQuestFile.INSTANCE.getOrCreateTeamData(player)`).
   - Locates the player's current-tier chapter (`tier_0_homestead`..`tier_5_magitech_convergence`), counts completed vs total quests, and injects the **top 5 currently unlocked, incomplete quest titles** (prioritizing non-optional mainline quests left-to-right) under `player.progression.next_quests` (`{ chapter, completed, total, available }`).
5. **Local Zero-Token Debug (`OracleChatFormatter.java`):**
   - `/verity inspect` now displays `Boss Gate`, `Next Quests`, `Held Lock`, and `Target Lock` lines directly in chat for instant live testing without burning LLM tokens.

### 8.2 System Prompts, Retriever Boosting & RAG Audit Exclusions (`OracleSystemPrompt.java` & `oracle-service/`)
- **Live Progression Grounding (`OracleSystemPrompt.java` & `oracle-service/app/llm.py`):** Instructs Verity to prioritize `player.progression` (`party_tier`, `tech_tier`, `magic_tier`, `stages`, `boss_checklist`, `next_quests`), `held_item_lock`, and `target_lock` whenever players ask about their tier, remaining bosses, next steps, or why an item/weapon/machine cannot be used/fired/equipped.
- **Retriever Boosting (`oracle-service/app/retriever.py`):** Incorporates `held_item_lock`, `target_lock`, and progression-intent `boss_checklist` / `next_quests` fields into `_build_enriched_query(...)` so vague voice/chat questions (*"Why can't I fire this?"*, *"What boss is next?"*) pull exact matching KB and quest chunks.
- **RAG Indexing Hygiene (`oracle-service/app/indexer.py`):**
  - Confirmed auto-generated **`docs/MODPACK_GUIDE_AND_VERITY_KB.md`** indexes cleanly (`CURATED_DOC_GLOBS`).
  - Excluded **`wave6_qa_audit.md`** alongside **`world_audit_1201_to_1211.md`** (plus any `*qa_audit*`, `*world_audit*`, or `wave<N>_*audit*` filename) via `EXCLUDED_DOC_NAMES` and `is_excluded_doc(path)` so internal QA/world audit tables and dropped-mod lists can never leak into player-facing RAG chunks.

### 8.3 Verification & Proxmox `LXC 133:8787` Reindex Reminder
- **Java Build:** `./scripts/build_oracle_mod.sh` against NeoForge **`21.1.268`** / JDK **`21.0.13.1`** → `BUILD SUCCESSFUL` (**0 errors, 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`) → `pack/mods/synota_oracle-2.0.0.jar`.
- **Pack Validation:** `python3 scripts/validate_pack.py` → `Validation PASSED!` (`317` CurseForge mods + `2` local mods, `24` canonical stages).
- **Sidecar Unit Tests:** `pytest oracle-service/tests/test_oracle_service.py -v` → **32/32 passed** (including Wave 6B live progression/boss/lock/next-quest prompt & retriever tests, live `MODPACK_GUIDE_AND_VERITY_KB.md` indexing check, and live + synthetic exclusion tests for `wave6_qa_audit.md` and `world_audit_1201_to_1211.md`).
- **Proxmox `LXC 133:8787` Update & Reindex After Wave 6B Merge:**
  ```bash
  cd /path/to/synota-modpack
  git fetch origin && git checkout neoforge-1.21.1 && git pull --ff-only
  cd oracle-service
  docker compose up -d --build
  curl -s -X POST http://127.0.0.1:8787/v1/reindex | python3 -m json.tool
  curl -s http://127.0.0.1:8787/health | python3 -m json.tool
  ```
