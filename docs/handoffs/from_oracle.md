# Handoff from Agent 6 (`synota_oracle` · `feat/synota-oracle`)

> **Mod Version:** `1.0.0` (`pack/mods/synota_oracle-1.0.0.jar`)
> **Build Command:** `./scripts/build_oracle_mod.sh` (Gradle 8.8 + ForgeGradle 6.0 / Forge `1.20.1-47.4.0` / JDK 17, compiles with 0 errors and 0 warnings under `-Xlint:deprecation -Xlint:unchecked`).
> **Compatibility:** Zero hard mod dependencies and zero shaded libraries (uses Java 17 `java.net.http.HttpClient` + Minecraft's bundled Gson). Declares `displayTest="IGNORE_ALL_VERSION"`, so it runs cleanly **server-only** (unmodded/vanilla-protocol clients can join without installing `synota_oracle`), standalone in a debug world, or alongside the full modpack.

---

## 1. Commands

All commands run server-side and never block the Minecraft server tick thread (HTTP calls execute on a bounded background daemon pool and dispatch replies back via `server.execute(...)`).

| Command | Permission | Description |
| :--- | :--- | :--- |
| `/ask <question>` | All players (`permissionLevel = 0` default) | Captures a live server-side world/multiblock/NBT/progression snapshot and queries the configured AI backend with per-player cooldown and sliding conversation memory. |
| `/oracle ask <question>` | All players | Explicit alias for `/ask <question>`. |
| `/oracle inspect` | All players | Prints your live world context snapshot, target blockstate/BlockEntity capabilities, nearby scan summary, and deterministic diagnostics locally (**0 AI tokens spent** — ideal for testing). |
| `/oracle clear` | All players | Clears your per-player sliding conversation memory. |
| `/oracle status` | All players | Displays active mode (`direct` / `sidecar`), endpoint host, model, API key source (`env:` / `config:` / `not set` — never prints the key), cooldown, and memory turns. |
| `/oracle help` | All players | Prints quick in-game command usage. |

---

## 2. Keybinds (Note for Agent 4)

- **Milestone 1:** **None** — Milestone 1 uses clean server-side formatted chat with clickable `[Inspect]` and `[Clear Memory]` buttons, so no changes to `pack/config/defaultoptions/keybindings.txt` are needed yet.
- **Milestone 2 (Planned):** When the optional Client Oracle GUI panel is added, Agent 6 will document a verified non-conflicting default keybind here for Agent 4.

---

## 3. Live World Context & Deterministic Diagnostics

When a player runs `/ask` or `/oracle inspect`, `WorldContextCollector` captures an immutable server-thread snapshot before spawning any async HTTP work:

- **Player State:** Dimension, biome, coordinates, gamemode, health/food, held mainhand & offhand items (ID, durability, enchantments, sanitized/capped NBT).
- **Progression Stages (Zero Hard Dependencies):** Reads `synota_core_progress` (`party_tier`, `tech_tier`, `magic_tier`) from `player.getPersistentData()`, plus safe cached reflection into **AStages** (`AStagesUtil`) and **KubeJS** (`Stages`), plus vanilla scoreboard tags.
- **Non-X-Ray Disguised Ore Protection:** Any ore block in `#synota:tier_1_ores` .. `#synota:tier_4_ores` (or fallback gated ore list) above the player's current Party Tier is masked as `minecraft:stone` / `deepslate` / `netherrack` in both the raycast target and 3D neighborhood scan so `/ask` and `/oracle inspect` cannot be abused as an X-ray ore scanner.
- **Target Block & BlockEntity Inspection:** Server-side raycast (`raycastDistance = 10.0` default) reading block ID, full blockstate properties (e.g., `tconstruct:smeltery_controller[in_structure=false, facing=north]`), mod-agnostic Forge capabilities (`ENERGY` FE, `FLUID_HANDLER` tanks, `ITEM_HANDLER` inventory counts), and sanitized/capped BlockEntity NBT (`maxNbtChars = 1600`, stripping UUIDs/huge blobs).
- **Compact 3D Neighborhood Scan:** `7×5×7` (`scanHorizontalRadius = 3`, `scanVerticalRadius = 2`) histogram of non-terrain blocks plus relative coordinates of notable machines/multiblock blocks.
- **Deterministic Pre-Checks (`DiagnosticEngine`):**
  - **Tinkers' Construct Smeltery / Foundry / Melter:** `in_structure=false`, controller blocked behind or sitting on a corner/misaligned wall, invalid floor blocks (stone/glass/tanks in floor), mixed seared vs. scorched blocks, missing or empty fuel tank, missing drain, missing heat source under Seared Melter, and Foundry 4-corner reminder.
  - **Synota Stage Locks:** Flags held items (`#synota:tier_1_locked` .. `#synota:tier_4_locked` + fallback registry list) or targeted sealed portals/stations (Aether, Nether, End, Smeltery, Foundry, Thermal, Refined Storage, Mekanism, etc.) that require a higher canonical tier, quoting the exact stage ID from `docs/stages_and_tiers.md` and unlock boss/item.
  - **Generic Machines & Mod Checks:** `0 FE` stored on RF receivers, empty fluid tanks, Ars Nouveau `enchanting_apparatus` missing `arcane_core` underneath or nearby `source_jar`, Botania `terra_plate` 3×3 Livingrock/Lapis checkerboard check, and Refined Storage controller proximity note.

---

## 4. Security Architecture & Proxmox / Pelican Setup

### Secret Handling (Zero Client Leakage)
- Config file path: `config/synota_oracle-server.toml` (generated on first launch with `apiKey = ""`).
- **Important Forge Security Detail:** `synota_oracle-server.toml` is intentionally registered as `ModConfig.Type.COMMON` (NOT `ModConfig.Type.SERVER`) so Forge's `ConfigSync` handshake **never transmits** `apiKey` or endpoint URLs to connecting clients.
- **Never commit or ship** `synota_oracle-server.toml` inside `pack/config/` or CurseForge exports.
- API keys are redacted from logs and error messages; `/oracle status` only reports the key source (`env:SYNOTA_ORACLE_API_KEY`, `config:synota_oracle-server.toml`, or `not set`) and endpoint host.

### Environment Variable Overrides (Recommended for Pelican / Proxmox)
Environment variables always take precedence over `config/synota_oracle-server.toml`:

| Env Var | Overrides TOML Key | Description |
| :--- | :--- | :--- |
| `SYNOTA_ORACLE_API_KEY` | `backend.apiKey` | Bearer API key. Required for external cloud APIs; optional for localhost/LAN Ollama or sidecar. |
| `SYNOTA_ORACLE_BASE_URL` | `backend.baseUrl` | OpenAI-compatible base URL (default: Gemini `https://generativelanguage.googleapis.com/v1beta/openai`). |
| `SYNOTA_ORACLE_MODEL` | `backend.model` | Model ID (default: `gemini-2.5-flash`). |
| `SYNOTA_ORACLE_SIDECAR_URL` | `backend.sidecarUrl` | Optional Milestone 2 RAG sidecar base URL (e.g. `http://10.0.0.50:8787`). When set, routes `/ask` to `<sidecarUrl>/v1/ask`. |

### Copy-Paste Pelican / Docker Backend Presets

#### Preset A — Gemini OpenAI-Compatible API (Default · Recommended for Milestone 1)
```bash
SYNOTA_ORACLE_BASE_URL=https://generativelanguage.googleapis.com/v1beta/openai
SYNOTA_ORACLE_MODEL=gemini-2.5-flash
SYNOTA_ORACLE_API_KEY=<your-google-ai-studio-key>
```

#### Preset B — Local Ollama on Proxmox (Self-Hosted · No API Key Required)
```bash
SYNOTA_ORACLE_BASE_URL=http://<proxmox-or-ollama-lan-ip>:11434/v1
SYNOTA_ORACLE_MODEL=qwen2.5:7b
# SYNOTA_ORACLE_API_KEY can remain unset for localhost / LAN IPs
```

#### Preset C — Groq / OpenAI / OpenRouter (Capped Flash/Mini)
```bash
# Groq example:
SYNOTA_ORACLE_BASE_URL=https://api.groq.com/openai/v1
SYNOTA_ORACLE_MODEL=llama-3.3-70b-versatile
SYNOTA_ORACLE_API_KEY=<your-groq-key>

# OpenAI example:
SYNOTA_ORACLE_BASE_URL=https://api.openai.com/v1
SYNOTA_ORACLE_MODEL=gpt-4o-mini
SYNOTA_ORACLE_API_KEY=<your-openai-key>
```

#### Preset D — Milestone 2 Proxmox RAG Sidecar (`oracle-service/`)
```bash
SYNOTA_ORACLE_SIDECAR_URL=http://<sidecar-host>:8787
# Optional shared bearer secret if sidecar auth is enabled:
SYNOTA_ORACLE_API_KEY=<optional-sidecar-token>
```

---

## 5. Sidecar REST Contract (Ready for Milestone 2 `oracle-service/`)

When `SYNOTA_ORACLE_SIDECAR_URL` (or `backend.sidecarUrl`) is set, `synota_oracle` sends:
- `POST <sidecarUrl>/v1/ask`
- Body: `{ "player", "question", "world_context", "history", "model", "max_tokens", "temperature" }`
- Expected JSON response: `{ "answer": "...", "model": "...", "sources": ["docs/PROGRESSION_CONTRACT.md", ...] }`

---

## 6. Key Server Config Defaults (`config/synota_oracle-server.toml`)

- `[backend]`: `enabled = true`, `baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai"`, `model = "gemini-2.5-flash"`, `requestTimeoutSeconds = 30`, `maxOutputTokens = 1024`, `temperature = 0.3`
- `[limits]`: `cooldownSeconds = 10` (ops level 2+ bypass cooldown), `maxQuestionLength = 350`, `memoryTurns = 6`, `memoryTtlMinutes = 30`, `maxConcurrentRequests = 4`, `permissionLevel = 0`
- `[context]`: `raycastDistance = 10.0`, `scanHorizontalRadius = 3`, `scanVerticalRadius = 2`, `maxNbtChars = 1600`, `includeNearbyScan = true`, `includeBlockEntityNbt = true`
- `[prompt]`: `packName`, `extraSystemInstructions`
