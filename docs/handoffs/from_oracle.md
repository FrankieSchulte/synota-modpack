# Handoff from Agent 6 (`synota_oracle` · `feat/synota-oracle`)

> **In-Game Companion:** **Verity** — 100% original physical 50cm (~0.55 block) floating bright-yellow 3D sphere companion (`synota_oracle:verity`) + pocketable `synota_oracle:verity_orb` item. *(Zero code, textures, sounds, or assets copied from any third-party JAR.)*
> **Internal Mod ID / Version:** `synota_oracle` `1.0.0` (`pack/mods/synota_oracle-1.0.0.jar`)
> **Sidecar Service:** `oracle-service/` (FastAPI + Docker Compose + pure-Python hybrid BM25/TF-IDF RAG + pluggable Verity TTS voice)
> **Build Command:** `./scripts/build_oracle_mod.sh` (Gradle 8.8 + ForgeGradle 6.0 / Forge `1.20.1-47.4.0` / JDK 17 — compiles with **0 errors and 0 warnings** under `-Xlint:deprecation -Xlint:unchecked`).
> **Shader & Client Safety:** **Zero mixins**, standard `EntityRenderer` using `RenderType.entityCutoutNoCull` + `LightTexture.FULL_BRIGHT` (100% Embeddium & Oculus shader-safe), zero shaded dependencies, and **0 keybinds** (no edits needed in `pack/config/defaultoptions/keybindings.txt`).

---

## 1. Wave 6 — Physical 3D Floating Yellow Sphere Companion & Pocketable `Verity Orb`

- **Entity (`synota_oracle:verity` — `VerityEntity` + `VeritySphereRenderer`):**
  - Indestructible, zero-gravity ~55cm unshaded bright-yellow UV sphere floating smoothly near its owner's shoulder (`FollowOwnerHoverGoal` with bobbing, gentle owner-facing tracking, 24-block catch-up teleport, cross-dimension following, and **periodic 20-tick intra-dimension teleport catch-up** via `VerityCompanionManager.tickPlayerFollow` so SM64 Courtyard ↔ Grand Lobby ↔ Bob-omb Battlefield warps and Waystones seamlessly warp Verity beside the player even when the old chunk unloads, with zero duplicates!).
  - **8 Original Minimalist 64×64 Face Expressions** (`textures/entity/verity/`): `happy` (default spawn/resting big classic wide Verity smile!), `happy_talking`, `neutral` (warm classic wide smile), `neutral_talking`, `serious`, `serious_talking`, `curious` (shown while thinking), and `annoyed` (flashes for 3.5s when punched, with a dry reaction and zero damage/griefing). Also refreshed the 5-frame HUD sheet (`verity_sprites.png`) and 16×16 `verity_orb.png` with the bigger iconic smile.
  - **Live 50 Hz Talking Squash-and-Stretch + Lip-Sync:** Driven directly from `VerityAudioPlayer`'s 50 Hz RMS speech amplitude (falls back to server-synced talking cadence for multiplayer observers and muted clients).
- **Pocket / Summon Flow (`synota_oracle:verity_orb` — `VerityOrbItem`):**
  - **Shift+Right-Click** Verity (or run `/verity pocket`) to tuck it into inventory as a `Verity Orb`; **Right-Click** the orb to release Verity back into the world. Plain **Right-Click** on Verity toggles Follow ↔ Stay.
  - Each player has at most one active Verity entity (`VerityCompanionManager`).
- **3D Spatial Stereo Audio & Muffled Bag Filter (`VerityAudioPlayer`):**
  - **Floating in-world:** 16-bit stereo PCM playback with smooth 3D distance attenuation (`1.0` within 3m, smooth inverse-distance rolloff out to 32m+) and equal-power stereo left/right panning relative to the player's camera (`Camera.getLeftVector()`).
  - **Tucked inside inventory (not held):** Passes voice audio through a warm 2-pole low-pass filter (~650 Hz muffled bag tone at `0.58x` gain) and injects `companion.location = "in_bag_muffled"` into `LIVE_WORLD_CONTEXT_JSON` so Verity knows it is inside your bag!
- **Auto-Hiding 2D HUD (`VerityHudOverlay`):**
  - Automatically hides the 2D bottom-right face whenever the player's physical 3D Verity sphere is within 32 blocks (keeping only the optional bottom-center subtitle caption pill if `showSubtitleBubble = true`). Falls back smoothly to the 2D corner face when Verity isn't summoned or is tucked in a bag (`"Verity (in bag)"`).

---

## 2. Commands

All commands run server-side and never block the Minecraft server tick thread.

### Player Commands (`/verity` and `/ask`)
| Command | Permission | Description |
| :--- | :--- | :--- |
| `/verity <question>` or `/ask <question>` | All players (`permissionLevel = 0`) | Captures live world/entity/Curios/multiblock/NBT/recipe/companion context, sets Verity's face to `curious` while thinking, replies in plain spoken sentences, sets `[happy]`/`[neutral]`/`[serious]` on the 3D sphere, executes any requested companion actions, and speaks aloud! |
| `/verity summon` · `/verity pocket` | All players | Summon/teleport your 3D Verity beside you, or tuck it into inventory as `synota_oracle:verity_orb`. |
| `/verity follow` · `/verity stay` | All players | Tell Verity to follow your shoulder or stay hovering in place. |
| `/verity remember <fact>` · `/verity forget <key>` · `/verity memory` | All players | Persist (`key=value` or plain text), remove, or list up to 24 per-player memories stored across sessions & deaths (also shows current Affinity/Karma). |
| `/verity stop` · `/verity mute` | All players | Stop current voice playback or toggle client voice mute locally. |
| `/verity inspect` | All players | Prints your live world/companion/entity/gear/recipe snapshot & deterministic diagnostics locally (**0 AI tokens**). |
| `/verity more` · `/verity clear` · `/verity status` | All players | Show paginated overflow lines, clear short-term chat history, or inspect brain/personality/voice config (warns automatically if an old config still uses retired `gemini-2.5-flash`). |

### OP Live-Testing Commands (Zero-Restart, Private Replies Only)
Works in singleplayer with cheats, for server OPs (`permissionLevel = 2`), or dedicated console. Replies privately via `sendSystemMessage` — NEVER broadcasts or logs secrets.

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/oracle setkey <apiKey>` · `/oracle clearkey` | OP (`level 2`) | Save or clear the brain API key in local `config/synota_oracle-server.toml` immediately (pair with `/oracle setttskey <groq-key>` for the default Groq Orpheus `daniel` voice, or `/oracle setvoice gemini Charon` to reuse your Gemini key). |
| `/oracle models` | OP (`level 2`) | Asynchronously calls `GET <baseUrl>/models` with Bearer auth, strips `models/` prefixes, filters to chat models, and prints clickable `[Use]` pills. |
| `/oracle setmodel <model>` · `/oracle seturl <url\|preset>` | OP (`level 2`) | Switch brain model (`gemini-3.5-flash-lite` [15 RPM default], `gemini-3.8-flash` [5 RPM], `gemini-3.1-flash-lite` [15 RPM]) or URL preset (`gemini`, `ollama`, `groq`, `openai`, `openrouter`). |
| `/oracle setvoice <provider> [voiceId]` | OP (`level 2`) | Switch Verity TTS provider & voice live (auto-resets provider URL/model defaults!): `groq` (`daniel` default / `austin`/`troy`/`autumn`/`diana`/`hannah`), `gemini` (`Charon`), `kokoro`/`openai` (`am_fenrir`), `cartesia` (`sonic-3.5`), `fish`, or `none`. |
| `/oracle setttskey <apiKey>` · `/oracle clearttskey` | OP (`level 2`) | Save or clear the dedicated TTS API key (automatic cross-provider collision guard ignores `gsk_`/`sk-` on Gemini and `AIza`/`AQ.` on Groq, falling back cleanly to `shared-gemini-key` / `shared-groq-key`). |
| `/oracle setttsmodel <model\|default>` · `/oracle setttsurl <url\|preset>` | OP (`level 2`) | Override TTS model (`canopylabs/orpheus-v1-english`, `gemini-3.8-flash-lite-tts`, `gemini-3.8-flash-tts`, `gemini-3.1-flash-tts`, `gemini-2.5-flash-preview-tts`, `sonic-3.5`, `kokoro`) or endpoint preset. |
| `/oracle testvoice` | OP (`level 2`) | Runs a live 1-sentence direct TTS synthesis + playback test and reports exact byte count, duration, model, and latency — or exact HTTP error detail — privately in chat. |
| `/oracle personality <verity\|friendly>` · `/oracle voice <on\|off>` | OP (`level 2`) | Toggle personality mode (`verity` default vs strictly warm `friendly`) or server-side TTS on/off. |

---

## 3. Authentic Calm/Dry Male Voice & Verity Personality

### Voice Backends (`TtsHttpClient.java` & `oracle-service/app/tts.py`)
| Provider | Endpoint / Model | Default Voice | Notes |
| :--- | :--- | :--- | :--- |
| **`groq`** *(Default)* | `https://api.groq.com/openai/v1/audio/speech` · `canopylabs/orpheus-v1-english` | **`daniel`** | Authentic Verity JE cloud voice (`daniel`, `austin`, `troy`, `autumn`, `diana`, `hannah`); set key via `/oracle setttskey <groq-key>` (or reuses Groq brain key if brain is Groq). |
| **`gemini`** | `gemini-2.5-flash-preview-tts` *(auto-falls back on 404 to `gemini-3.8-flash-lite-tts` / `gemini-3.1-flash-tts` / `gemini-3.8-flash-tts`)* | **`Charon`** | Single-key fallback — calm, measured male voice; automatically reuses your Gemini brain key! |
| **`openai` / `kokoro`** | Local `http://127.0.0.1:8880/v1/audio/speech` · `kokoro` | **`am_fenrir`** | 100% free self-hosted Kokoro-FastAPI male voice (or Piper / OpenAI TTS). |
| **`cartesia`** | `https://api.cartesia.ai/tts/bytes` · **`sonic-3.5`** | `<voice_uuid>` | Expressive low-latency cloud TTS. |
| **`fish`** | `https://api.fish.audio/v1/tts` · `s1` | `<reference_id>` | Custom Fish Audio voice reference ID. |

### Personality, Karma (0–20) & Action Tags (`OracleSystemPrompt.java`, `VerityReplyParser.java`, `VerityPlayerData.java`)
- **Clean Spoken Format:** Replies start with `[happy]`, `[neutral]`, or `[serious]` (stripped cleanly before chat/TTS to set Verity's 3D sphere expression), followed by 1–3 concise, plain spoken sentences — zero markdown, zero bullets, zero emojis, zero filler closers.
- **Per-Player Karma/Affinity (`0–20`, starts at `10`, persisted in player NBT & copied across death via `PlayerEvent.Clone`):** Shifts gently (±1) on kind vs rude messages or punching Verity (6s punch cooldown). Adds quiet eerie/attached dialogue quirks at very low (`0–4`) or very high (`16–20`) karma when `personalityMode = "verity"` — **strictly dialogue-only: zero griefing, zero mob/villager killing, zero kicks, zero jumpscares, zero title-screen hijacks.** Set `personalityMode = "friendly"` (or `/oracle personality friendly`) for pure warm-helper mode with zero eerie remarks.
- **Structured Actions:** Supports `[action:follow]`, `[action:stay]`, `[action:remember:key=value]`, and `[action:forget:key]` in both direct and sidecar modes.

---

## 4. Live World Context, Wave 4b Diagnostics & Sidecar RAG

- **Gemini 3.x Default:** `gemini-3.5-flash-lite` (15 RPM free tier) across mod & sidecar (`gemini-3.8-flash` [5 RPM] and `gemini-3.1-flash-lite` [15 RPM] documented; retired `gemini-2.5-flash` detected with warnings + `/oracle models`).
- **Full World & Companion Snapshot:** Companion location (`floating_nearby`, `in_bag_muffled`, `held_in_hand`, `not_summoned`), Karma & remembered facts, player progression/gear/Curios/effects, entity/boss raycast (including Wave 4b `deep_aether:eots_controller`/`eots_segment` and `deeperdarker:{stalker,shriek_worm,shattered}`), sided BlockEntity capabilities, live `RecipeManager` lookups, and non-X-ray ore masking.
- **Deterministic Pre-Checks (`DiagnosticEngine`):** Blood Magic (`bloodmagic:altar` LP/rune tiers), Hexerei (`hexerei:mixing_cauldron` heat/unlit/fluid), Deeper & Darker (`deeperdarker:otherside_portal` / `minecraft:reinforced_deepslate` Sculk Vein scan & `heart_of_the_deep`), Mekanism (Infuser/Reactor/Turbine/SPS/Miner/Cardboard Box blacklist including `bloodmagic:altar` & `hexerei:mixing_cauldron`), Tinkers' Construct, Botania, Occultism, Malum, Forbidden & Arcanus, Refined Storage, Ender IO, Ars Nouveau, Cursed Ring, Radiation, unclaimed Boss Trophies, and Stage Locks.
### Wave 7 & Wave 8 — Super Mario 64 v8 (`mario64_dimension:mushroom_kingdom`) Full 10-Star Immersion, Voice Diagnostics & JEI Tier Search
- **Silent Voice Bug Fixed (Wave 7):** Added `"groq"` to `OracleConfig.ResolvedTts.isReadyForDirectSynthesis()`, added cross-provider TTS key collision protection (`OracleConfig.isKeyMismatchedForProvider` + `oracle-service/app/config.py`), added `/oracle clearttskey`, `/oracle setttsmodel <model>`, and `/oracle testvoice`, added clear `[Verity TTS]` & `[Verity Audio]` logs, and surfaced TTS errors (including Groq Orpheus terms-acceptance URL hints) privately to OPs instead of swallowing them silently.
- **Mushroom Kingdom v8 Immersion (`Sm64ReflectionBridge`, `WorldContextCollector`, `WorldContextSnapshot`, `OracleSystemPrompt`, `oracle-service/app/llm.py`):**
  - Zero-dependency reflection into `com.synota.mario64.dimension.Sm64SavedData` reads live Power Stars (**`X/10`** across all 10 exact `Sm64Stars` IDs: `king_bobomb_summit`, `footrace_with_koopa`, `floating_sky_island`, `eight_red_coins`, `mario_wings_to_sky`, `chain_chomp_freed`, `one_hundred_coins`, `castle_sun_carpet` ["Tower of the Wing Cap"], `courtyard_moat_secret`, `toad_lobby_secret`), per-course Red Coins (`bob` vs `totwc`), Coins, Wing Cap unlock (`isWingCapUnlocked`), Bob-omb Battlefield Cannons unlock (`areCourseCannonsUnlocked`), active Act (`getActiveCourseAct`), Chain Chomp, Sun Carpet, and Red Coin Star state.
  - Resolves all 4 SM64 areas via `resolveAreaName(x, z)` including **Tower of the Wing Cap** (`x >= 256 && z < 256`), `Peach's Castle Courtyard`, `Peach's Castle Grand Lobby`, and `Course 1: Bob-omb Battlefield`.
  - Strips both `mario64_dimension:sm64_terrain_proxy` and `mario64_dimension:sm64_water_proxy` from raycasts & scans; distinguishes Red Wing Cap Boxes vs Yellow Exclamation Boxes; maps all 24 SM64 entities (including v5–v8 `toad`, `bobomb_buddy`, `koopa_quick`, `koopa_flag`, `bowling_ball`, `blue_fish`, `blue_coin_switch`, `blue_coin`, `cap_switch`, `sm64_door`, `water_bomb`, `wooden_post`, `sky_coin_ring`, `checkerboard_platform`, `seesaw_platform`, `chain_chomp_gate`) to clean in-universe names and summarizes Yellow & Blue Coin clusters; omits Synota Tier/Homestead/Minecraft diagnostics and RAG chunks while inside SM64.
  - Updated Mushroom Kingdom roleplay prompts (both mod & sidecar) with full v8 lore: 3 Lobby Toads & Toad's 3-Star gift Star, looking up on the Sun Carpet warping into the Tower of the Wing Cap, the Red Wing Cap Switch, Koopa the Quick's Act 2 footrace, Pink Bob-omb Buddies unlocking cannons, the Blue Coin Switch, and the 100-Coin Power Star.
- **Overworld JEI Tier Search Tip (Wave 8):** Added a concise 1-line JEI tip in both `OracleSystemPrompt.java` and `oracle-service/app/llm.py` noting players can search `tier 1`..`tier 5` (or `$tier_1`..`$tier_5`, plus `tier 0` / `$tier_0`) in JEI to filter gear & progression stations by tier.
- **Proxmox Sidecar (`oracle-service/`):** Indexes live docs, FTB Quests (including split Markets & Wave 6 Armor/Weapons Compendiums boost), KubeJS scripts (`05_compat_expansion.js` etc.), and Shipping Bin trades. Verified **24/24** passing tests (`pytest oracle-service/tests/test_oracle_service.py -v`).

---

## 5. Security & Deployment Hygiene
- `config/synota_oracle-server.toml` remains registered as `ModConfig.Type.COMMON` (NEVER `SERVER`) so Forge `ConfigSync` never transmits API keys to clients.
- Voice audio is synthesized server-side and streamed only to the asking player in compact 20 KB µ-law packets — zero client API keys required.
- Never commit `synota_oracle-server.toml` in `pack/config/` or `.env` in `oracle-service/`.
- **Quick Singleplayer Test:** `/oracle setkey <gemini-key>` → `/oracle setttskey <groq-key>` → `/verity summon` → `/verity hello, what am I holding?` (uses `gemini-3.5-flash-lite` brain + default Groq Orpheus `daniel` voice! For single-key testing without Groq, run `/oracle setvoice gemini Charon`).
