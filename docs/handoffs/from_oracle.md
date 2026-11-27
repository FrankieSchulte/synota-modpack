# Handoff from Agent 6 (`synota_oracle` · `feat/synota-oracle`)

> **In-Game Companion Name:** **Verity** *(friendly yellow smiley companion — strictly positive, zero evil/horror)*
> **Internal Mod ID / Version:** `synota_oracle` `1.0.0` (`pack/mods/synota_oracle-1.0.0.jar`)
> **Sidecar Service:** `oracle-service/` (FastAPI + Docker Compose + pure-Python hybrid BM25/TF-IDF RAG + pluggable Verity TTS voice)
> **Build Command:** `./scripts/build_oracle_mod.sh` (Gradle 8.8 + ForgeGradle 6.0 / Forge `1.20.1-47.4.0` / JDK 17, compiles with 0 errors and 0 warnings under `-Xlint:deprecation -Xlint:unchecked`).
> **Compatibility:** Zero hard mod dependencies and zero shaded libraries (Java 17 `java.net.http.HttpClient`, `javax.sound.sampled`, Minecraft's bundled Gson). Declares `displayTest="IGNORE_ALL_VERSION"` and optional `SimpleChannel` version acceptance so **server-only** clients still connect cleanly (getting formatted chat replies, while modded clients also get Verity's animated yellow smiley face HUD + spoken voice!).

---

## 1. Commands

All commands run server-side and never block the Minecraft server tick thread.

### Player Commands (`/verity` and `/ask`)
| Command | Permission | Description |
| :--- | :--- | :--- |
| `/verity <question>` or `/ask <question>` | All players (`permissionLevel = 0` default) | Captures a live world/entity/gear/Curios/multiblock/NBT/recipe snapshot, pops in Verity's animated yellow smiley HUD, answers in chat, and speaks the reply aloud via Verity's voice! |
| `/verity stop` (or `/oracle stop`) | All players | Immediately stops Verity's current voice playback. |
| `/verity mute` (or `/oracle mute`) | All players | Toggles Verity's client voice playback mute on/off (also clickable `[Mute]` pill in chat). |
| `/verity inspect` (or `/oracle inspect`) | All players | Prints your live world/entity/gear/recipe snapshot, target blockstate/BlockEntity capabilities (including probed face), nearby entities & blocks, and deterministic diagnostics locally (**0 AI tokens spent**). |
| `/verity more` (or `/oracle more`) | All players | Prints the next page of lines if a longer reply was paginated (clickable `[Show More (+N)]` pill). |
| `/verity clear` (or `/oracle clear`) | All players | Clears your per-player sliding conversation memory and overflow pages. |
| `/verity status` (or `/oracle status`) | All players | Displays active brain mode/host/model, Verity voice TTS provider/voice/key source (masked — never prints secrets), cooldown, and memory turns. Warns automatically if an older config still uses retired `gemini-2.5-flash` on Google's endpoint (with one-click switch pills for OPs). |

### OP Live-Testing Commands (Zero-Restart Setup)
Works immediately in singleplayer with cheats enabled, for server OPs (`permissionLevel = 2`), or from the dedicated console. **Security:** Replies privately to the command sender only via `sendSystemMessage` (NEVER broadcasts to other players/ops, NEVER logs full keys).

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/oracle setkey <apiKey>` · `/oracle clearkey` | OP (`level 2`) | Save or clear the brain API key in local `config/synota_oracle-server.toml` immediately (if using Gemini, automatically powers **both** Verity's brain AND Gemini TTS voice!). |
| `/oracle models` | OP (`level 2`) | Asynchronously calls `GET <baseUrl>/models` with Bearer auth, strips any `models/` prefix, filters to chat models, and prints available slugs privately (with clickable `[Use]` pills for players). |
| `/oracle setmodel <model>` · `/oracle seturl <url\|preset>` | OP (`level 2`) | Switch brain model/endpoint live (`gemini-3.5-flash-lite` [15 RPM default], `gemini-3.8-flash` [5 RPM], `gemini-3.1-flash-lite` [15 RPM]; URL presets: `gemini`, `ollama`, `groq`, `openai`, `openrouter`, or full `http(s)://...`). |
| `/oracle setvoice <provider> [voiceId]` | OP (`level 2`) | Switch Verity's TTS provider & voice live: `gemini` (`Leda`/`Aoede`/`Kore`/`Puck`), `fish` (`<reference_id>`), `cartesia` (`<voice_uuid>`), `openai` (`af_heart` for Kokoro / `alloy` for OpenAI), or `none`. |
| `/oracle setttskey <apiKey>` · `/oracle setttsurl <url\|preset>` | OP (`level 2`) | Set a dedicated TTS key or custom TTS endpoint (`gemini`, `fish`, `cartesia`, `openai`, `kokoro`, `piper`, or full URL). |
| `/oracle voice <on\|off>` | OP (`level 2`) | Toggle server-side Verity voice synthesis on/off. |

### Wave 5 Gemini 3.x Defaults & HTTP 404 Resilience
- Google retired `gemini-2.5-flash` for new Gemini API keys (HTTP 404); live tests confirmed `AQ.A...` keys authenticate cleanly against `https://generativelanguage.googleapis.com/v1beta/openai`.
- Default chat model across both `OracleConfig.java` and `oracle-service/app/{config.py,llm.py}` + `.env.example` is now **`gemini-3.5-flash-lite`** (**15 RPM** on free tier — ideal for 4–6 co-op players). Alternatives: **`gemini-3.1-flash-lite`** (15 RPM) and **`gemini-3.8-flash`** (5 RPM, stronger reasoning).
- `OracleHttpClient.java` caps `extractApiError` at 260 chars (sanitized) and includes the upstream error detail plus `/oracle models` and `/oracle setmodel gemini-3.5-flash-lite` / `gemini-3.8-flash` hints in HTTP 404 messages.
- Existing worlds upgrading from Wave 4 that still have `gemini-2.5-flash` saved in `config/synota_oracle-server.toml` get a clear warning in server startup logs, `/oracle status`, and `/oracle setkey`.

---

## 2. Verity Yellow Smiley HUD & Client Preferences (`config/synota_oracle-client.toml`)

- **Animated Lemon-Yellow Smiley Orb (`VerityHudOverlay`):**
  - Renders a crisp supersampled 5-frame sprite sheet (`assets/synota_oracle/textures/gui/verity_sprites.png`: warm smile, happy blink, mid-open talking mouth, wide-open talking mouth, curious thinking expression).
  - **Real-Time Lip-Sync:** Client `VerityAudioPlayer` computes live 50 Hz RMS speech amplitude while playing 16 kHz PCM audio via `javax.sound.sampled.SourceDataLine`, driving mouth openness and a soft golden speaking halo in exact sync with every syllable!
  - **Clean UI Coexistence:** Defaults to **`BOTTOM_RIGHT`** (staying clear of `synota_core`'s top-left Tier Crest/Coins and Diorama's top-right minimap), hides automatically on Pause/Inventory/Quest screens (stays visible on gameplay + ChatScreen), and glides out 4.2s after speaking (`showWhenIdle = false` default, configurable to `true`).
  - **Client Config Keys (`config/synota_oracle-client.toml`, zero secrets):** `enableVerityHud`, `hudCorner` (`BOTTOM_RIGHT` / `TOP_RIGHT` / `BOTTOM_LEFT` / `TOP_LEFT`), `hudXOffset`, `hudYOffset`, `faceSizePx` (`46`), `showWhenIdle` (`false`), `showSubtitleBubble` (`true`), `enableVoice` (`true`), `voiceVolume` (`0.90`, multiplied with Minecraft's Master & Voice sliders).
- **Keybinds (Note for Agent 4):** **None** — no edits to `pack/config/defaultoptions/keybindings.txt` are needed.

---

## 3. Live World Context & Deterministic Diagnostics

- **Player State, Gear, Curios & Status Effects:** Dimension, biome, coordinates, gamemode, health/food, held mainhand/offhand + NBT, equipped armor (4 slots), equipped Curios (via zero-dependency cached reflection into Curios 5.x), active status effects (including Mekanism Radiation), compact hotbar + key `synota:` progression items, and stages (`synota_core_progress` NBT + safe reflection into AStages/KubeJS + entity tags).
- **Entity / Boss Raycast & Nearby Living Entities:** Server-side entity raycast (`16m`) + up to 10 nearby living entities (bosses prioritized, including Wave 4b `deep_aether:eots_controller` / `eots_segment` and `deeperdarker:{stalker,shriek_worm,shattered}`) so players can aim at any boss and ask `/verity how do I beat this?`.
- **Sided BlockEntity Capabilities & Live `RecipeManager`:** `NbtSanitizer` probes `ENERGY`, `FLUID_HANDLER`, and `ITEM_HANDLER` with sided fallback (`null` → `hitFace` → all 6 cardinal directions), and `RecipeLookupHelper` attaches live server `RecipeManager` recipes for held items and looked-at blocks.
- **Non-X-Ray Disguised Ore Masking:** Covers `#synota:tier_1_ores..tier_4_ores` + fallback table for all Tier 1–5 ores (including Aether, Deep Aether `skyjade_ore` & Aether Redux `veridium_ore` disguised as `aether:holystone`, Blood Magic `dungeon_ore`, Occultism, Malum, F&A, all 18 Terramity ores, all 8 Skarrier Mobs ores, and Mekanism Osmium/Uranium/Fluorite).
- **Deterministic Pre-Checks (`DiagnosticEngine`):** Blood Magic (`bloodmagic:altar` & `*rune*` — inspects Blood Altar NBT/FluidHandler LP + Tier 2/3/4 rune rings & Glowstone/Sea Lantern/Bloodstone pillar caps), Hexerei (`hexerei:mixing_cauldron` — checks active vs unlit heat source underneath + fluid contents), Deeper & Darker (`deeperdarker:otherside_portal` / `minecraft:reinforced_deepslate` — scans for clinging `minecraft:sculk_vein` blocks blocking activation & checks `deeperdarker:heart_of_the_deep` readiness), Mekanism (Metallurgic Infuser, Fission Reactor ±8, Industrial Turbine ±8, SPS, Digital Miner, Cardboard Box blacklist including `bloodmagic:altar` & `hexerei:mixing_cauldron`), Tinkers' Construct (Smeltery/Foundry/Melter), Botania (Terra Plate, Runic Altar, Alfheim Portal), Occultism (Pentacle/Chalk/Bowls/Stabilizers), Malum (Spirit Altar/Pedestals), Forbidden & Arcanus (Hephaestus Forge 9×9 floor & pre-transform Smithing Table), Refined Storage (Controller FE, multi-controller conflict, Disk Drive, cables), Ender IO (missing Capacitor, unbound Powered Spawner), Ars Nouveau, equipped Cursed Ring, Mekanism Radiation, unclaimed Boss Trophies, and Stage Locks.
- **Wave 4b Prompt & Sidecar RAG Knowledge:** Both `OracleSystemPrompt.java` and `oracle-service/` (`app/llm.py`, `app/retriever.py`, `app/indexer.py`) cover all Wave 4b expansion mods (`Blood Magic`, `Ars Elemental`, `Hexerei`, `Deep Aether`, `Aether Redux`, `Deeper & Darker`, `End's Delight`, `Supplementaries`, `Chipped`, `Nature's/Explorer's Compass`), indexing `05_compat_expansion.js` (alternate Blood Magic + Ars Elemental `synota:magic_proof_t4`, balanced `explorerscompass`, Teleposer/Cardboard blacklists) and split Market chapters (`market_combat_manuals.snbt`, `market_materials_and_trackers.snbt`). Verified with **18/18** passing tests (`pytest oracle-service/tests/test_oracle_service.py`).

---

## 4. Proxmox / Pelican Deployment & Pluggable Voice TTS

### Security (Zero Client Secret Leakage)
- `config/synota_oracle-server.toml` is registered as `ModConfig.Type.COMMON` (NEVER `SERVER`) so Forge `ConfigSync` **never transmits** brain or TTS keys to clients.
- Voice audio is synthesized server-side (in `oracle-service/` or direct mode) and streamed to only the asking player in compact 20 KB µ-law Forge packets (~16 KB/sec, capped at 35s), requiring **zero client API keys** and **zero exposed Proxmox TTS ports**.
- Never commit or ship `synota_oracle-server.toml` in `pack/config/` or `.env` in `oracle-service/`.

### Quick Singleplayer Test With Voice (Gemini Brain + Gemini Voice, Single Key!)
1. Launch singleplayer (with cheats) and run `/oracle setkey <your-google-ai-studio-key>`.
2. Default voice is already `gemini` / `Leda` — it reuses your Gemini key automatically!
3. Run `/verity hi! What am I holding?` — Verity's yellow smiley face pops up in the bottom-right corner and talks back to you!
4. To test Fish Audio or Cartesia live: `/oracle setvoice fish <reference_id>` + `/oracle setttskey <fish-key>`.

### Proxmox + Pelican Environment Variables
- **Pelican Minecraft Container:** `SYNOTA_ORACLE_SIDECAR_URL=http://<proxmox-sidecar-ip>:8787` (and optional `SYNOTA_ORACLE_API_KEY=<SIDECAR_AUTH_TOKEN>`).
- **Proxmox Sidecar (`oracle-service/.env`):** Set `UPSTREAM_*` for Verity's RAG brain and `TTS_PROVIDER` (`gemini`, `fish`, `cartesia`, `openai` [Kokoro-FastAPI/Piper], or `none`), `TTS_VOICE`, `TTS_API_KEY`. See `oracle-service/.env.example` & `oracle-service/docker-compose.yml` for ready-to-use templates (including an optional self-hosted `kokoro-tts` CPU container).
