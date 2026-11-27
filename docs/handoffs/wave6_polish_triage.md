# Wave 6 Pre-Playtest Polish Triage — Clean Spawn, Complete Gear Compendiums & Hard Tier Locks, and 1:1 Verity Overhaul

> **Prepared by:** Main / Integrator  
> **Baseline Release:** `0.8.1-wave5-mario64` (`main` @ `9a0d810`)  
> **Active Agents for Wave 6:** **Agent 1** (`synota_core`), **Agent 2** (`quests-and-gating`), **Agent 4** (`mod-integration`), **Agent 6** (`synota_oracle`). *(Agents 3, 5, and 7 are idle/complete for this wave!)*  
> **Master Gear Reference:** `docs/GEAR_TIER_BALANCE.md` *(Single Source of Truth for Agents 1 & 2!)*

---

## Executive Summary of Wave 6 Deliverables

| # | User Goal | Owner(s) | Key Technical Deliverable |
| :-: | :--- | :---: | :--- |
| **1** | **100% Empty First-Join Inventory** (no Terramity/Ars/Botania/Tinkers'/Enigmatic starter books!) | **Agent 4** + **Agent 2** | **Agent 4** sets `spawnBook = false` (`ars_nouveau-common.toml`), `spawnWithLexicon = false` (`botania-common.toml`), `shouldSpawnWithTinkersBook = false` (`tconstruct-common.toml`), and silences Terramity's auto-join `[Terramity]` advancement if needed. **Agent 2** adds a first-join-only (tick +5 & +20) sweep in `01_welcome_and_stages.js` stripping any hardcoded starter books/items (`patchouli:guide_book` [Terramity/Enigmatic/etc.], `tconstruct:materials_and_you`, `enigmaticlegacy:{the_acknowledgment,enigmatic_amulet,cursed_ring}`) while keeping all recipes craftable in JEI! |
| **2** | **Two Complete Dedicated Questbook Tabs: Armor Compendium & Weapons Compendium** | **Agent 2** | Replace `side_weapons_and_armors.snbt` with **`side_armors_compendium.snbt`** (*Armor Compendium*, `order_index: 4`) and **`side_weapons_compendium.snbt`** (*Weapons Compendium*, `order_index: 5`), listing **every single obtainable armor set and weapon** across Tiers `0` → `5` per `docs/GEAR_TIER_BALANCE.md` (100% JAR-verified item IDs, zero `? Missing Item` icons!). |
| **3** | **Hard Tier-Gating of EVERY Armor Set & Weapon (Even in Epic Fight Battle Mode!)** | **Agent 1** + **Agent 2** | **Agent 2** fixes 2 typos in `02c_gating_tier3.js` (`mynethersdelight:nether_bricks_stove`, Blood Magic sentient bow), tightens `02_astages_gating.js` helpers with explicit `.setCanAttack(false).setCanItemBeLeftClicked(false).setCanItemBeRightClicked(false).setCanBeEquipped(false)`, and creates `02e_gear_tier_gating.js` covering **100%** of Tiers 1–5 armor & weapons from `docs/GEAR_TIER_BALANCE.md`. **Agent 1** adds `#synota:tier_5_locked`, populates `#synota:tier_1..5_locked` item tags from `docs/GEAR_TIER_BALANCE.md`, and adds hard server-side combat/use/armor-equip cancellation in `LockedContentHandler.java` (cancels `AttackEntityEvent`, `LivingAttackEvent`, `PlayerInteractEvent`, and bounces locked armor out of `HEAD/CHEST/LEGS/FEET` on `LivingEquipmentChangeEvent`) so **even Epic Fight Battle Mode cannot swing locked weapons or wear locked armor!** |
| **4** | **1:1 Verity Companion Overhaul (Original Clean Implementation Matching CurseForge `verity-je` Look, Voice & Personality)** | **Agent 6** | Transform `synota_oracle` Verity into an **in-world floating 50cm unshaded yellow 3D sphere entity** (`synota_oracle:verity`) + pocketable `Verity Orb` item (muffled low-pass audio in bag, 3D spatial volume/panning in world), expressive minimalist face-switching (`[happy]`/`[neutral]`/`[serious]` + live lip-sync squash-stretch), authentic calm/dry **male voice** (default Gemini **`Charon`** + first-class **Groq Orpheus `daniel`** + **Kokoro `am_fenrir`** + **Cartesia `sonic-3.5`**), and authentic **calm, patient, dryly articulate, subtly attached Verity personality with subtle eerie karma/dialogue quirks** (zero griefing, no server kicks, no demon jumpscares, no title-screen hijacks) — powered by our full Synota live world/multiblock/recipe/stage/RAG brain! |

---

## Strict Wave 6 File Ownership (Zero Merge Conflicts)

| Agent | Worktree / Branch | Exclusive Wave 6 Ownership | MUST NOT Touch |
| :---: | :--- | :--- | :--- |
| **Agent 1** | `synota-wt-core` (`feat/synota-core`) | `companion-mod/**`, `pack/mods/synota_core-1.0.0.jar`, `docs/handoffs/from_synota_core.md` | `pack/config/**`, `pack/kubejs/**`, `oracle-mod/**`, `pack/mods/*.pw.toml` |
| **Agent 2** | `synota-wt-quests` (`feat/quests-and-gating`) | `pack/config/ftbquests/quests/chapters/side_weapons_and_armors.snbt` *(delete)*, `side_armors_compendium.snbt` *(new)*, `side_weapons_compendium.snbt` *(new)*, `pack/kubejs/server_scripts/01_welcome_and_stages.js`, `02_astages_gating.js`, `02c_gating_tier3.js`, `02e_gear_tier_gating.js` *(new)*, `docs/handoffs/from_quests_gating.md` | `pack/config/*.toml`, `pack/kubejs/data/**`, `companion-mod/**`, `oracle-mod/**`, `pack/mods/**` |
| **Agent 4** | `synota-wt-mods` (`feat/mod-integration`) | `pack/config/ars_nouveau-common.toml`, `pack/config/botania-common.toml`, `pack/config/tconstruct-common.toml`, `pack/kubejs/data/terramity/advancements/**` *(if silencing root join advancement)*, `docs/handoffs/from_mod_integration.md` | `pack/kubejs/server_scripts/01*`, `02*`, `pack/config/ftbquests/**`, `companion-mod/**`, `oracle-mod/**` |
| **Agent 6** | `synota-wt-oracle` (`feat/synota-oracle`) | `oracle-mod/**`, `oracle-service/**`, `pack/mods/synota_oracle-1.0.0.jar`, `docs/handoffs/from_oracle.md` | `pack/config/**`, `pack/kubejs/**`, `companion-mod/**`, `verity-6.0.0.jar` *(DO NOT copy/commit anything from `verity-6.0.0.jar`!)* |

---

## Detailed Agent-by-Agent Wave 6 Work Orders

### Agent 1 — `synota_core` (`synota-wt-core`)
1. **[P0] Complete Canonical Gear Lock Tags (`companion-mod/src/main/resources/data/synota/tags/items/tier_{1,2,3,4,5}_locked.json`):**
   - Create/update all 5 item tags (`tier_1_locked.json` through `tier_5_locked.json`) directly from **`docs/GEAR_TIER_BALANCE.md`** covering EVERY Tier 1–5 armor piece & weapon (use `{ "id": "...", "required": false }` for mod items so the tag loads cleanly even if a mod changes).
   - Add `TIER_5_LOCKED_ITEMS` (`synota:tier_5_locked`) in `LockedContentHandler.java` and update `getRequiredTierForItem(ItemStack)` to check Tiers `5 → 4 → 3 → 2 → 1`.
2. **[P0] Hard Server-Side Weapon & Armor Enforcement in `LockedContentHandler.java` (Epic Fight Battle Mode Safe!):**
   - For any `ServerPlayer` who is NOT in Creative or Spectator (`!player.isCreative() && !player.isSpectator()`):
     - **Combat Lock (`AttackEntityEvent` AND `LivingAttackEvent` at `EventPriority.HIGHEST`):** If the attacking player's held weapon (`mainHandItem`, or `offHandItem` if main is empty) has `requiredTier > ProgressionSyncHandler.getPartyTier(player)`, **cancel the event** so 0 damage is dealt (even in Epic Fight Battle Mode!) and send a throttled (1.5s cooldown) `ShowToastPacket.Kind.LOCKED` toast + lock pulse sound!
     - **Item Use / Bow / Firearm / Staff / Right-Click Equip Lock (`PlayerInteractEvent.RightClickItem` & `RightClickBlock` at `EventPriority.HIGHEST`):** If the used hand item has `requiredTier > partyTier`, cancel interaction + throttled lock toast!
     - **Armor Slot Hard Lock (`LivingEquipmentChangeEvent`):** Whenever `event.getEntity() instanceof ServerPlayer player` and `event.getSlot().isArmor()` (`HEAD`, `CHEST`, `LEGS`, `FEET`) and `getRequiredTierForItem(event.getTo()) > partyTier`, immediately revert the slot (`player.setItemSlot(slot, ItemStack.EMPTY)`), return the locked armor piece safely to `player.getInventory().add(copy)` (or drop at feet if full — NEVER delete items!), and send a throttled lock toast (*"✖ Locked · Requires Tier X to equip"*).
     - Also check armor on player login (`PlayerEvent.PlayerLoggedInEvent`) so pre-equipped gear can't sneak past.
   - Verify `SynotaHudOverlays.renderLockedItemPill` works smoothly for Tiers `1..5` (including Tier 5!) and never triggers in Creative mode.
3. Rebuild `pack/mods/synota_core-1.0.0.jar` (`./gradlew build`), verify 0 errors/warnings, update `docs/handoffs/from_synota_core.md`, and commit cleanly on `feat/synota-core`.

---

### Agent 2 — Quests, Bosses & Gating (`synota-wt-quests`)
1. **[P0] Empty-Inventory First-Join Book Sweep (`pack/kubejs/server_scripts/01_welcome_and_stages.js`):**
   - In `PlayerEvents.loggedIn`, ONLY on brand-new player first join (`!player.persistentData.getBoolean('synota_initialized')`), schedule clean sweeps at **5 ticks** and **25 ticks** (`server.scheduleInTicks(...)`) removing auto-granted starter guidebooks/items injected by mods (`patchouli:guide_book`, `tconstruct:materials_and_you`, `ars_nouveau:worn_notebook`, `botania:lexicon`, `enigmaticlegacy:the_acknowledgment`, `enigmaticlegacy:enigmatic_amulet`, `enigmaticlegacy:cursed_ring`, `aether:book_of_lore`, `hexerei:book_of_shadows`). Mark `synota_starter_swept = true` after the 25-tick sweep so crafted/bought books later are NEVER touched!
2. **[P0] Complete 100% Armor & Weapon AStages Gating (`02_astages_gating.js`, `02c_gating_tier3.js`, & new `02e_gear_tier_gating.js`):**
   - In `02_astages_gating.js`: update `synotaRestrictItemsSoftLoot` to explicitly enforce `.setCanAttack(false).setCanItemBeLeftClicked(false).setCanItemBeRightClicked(false).setCanBeEquipped(false)` (while keeping `.allowPickup().allowInventoryStorage().allowContainerStorage().showInRecipeViewer().showName().showTooltip()`), and update `synotaRestrictArmorSoftLoot` to explicitly enforce `.setCanBeEquipped(false).setCanItemBeRightClicked(false)`.
   - In `02c_gating_tier3.js`: fix the 2 logged unknown item IDs (`mynethersdelight:nether_stove` → `mynethersdelight:nether_bricks_stove`, and fix/remove unknown `bloodmagic:sentient_bow`).
   - Create **`pack/kubejs/server_scripts/02e_gear_tier_gating.js`** (`// priority: 760`) covering **every Tier 1–5 armor set and weapon** from **`docs/GEAR_TIER_BALANCE.md`** that wasn't already registered in `02`–`02d` (track a `global._synotaGatedItems` set in `synotaRestrictItemsSoftLoot` / `synotaRestrictArmorSoftLoot` so there are **ZERO duplicate AStages restrictions** across files!). Verify 0 unknown item ID warnings!
3. **[P0] Replace `side_weapons_and_armors.snbt` with TWO Exhaustive, Clean Compendium Tabs:**
   - **Delete** `pack/config/ftbquests/quests/chapters/side_weapons_and_armors.snbt`.
   - **Create `pack/config/ftbquests/quests/chapters/side_armors_compendium.snbt`** (`title: "Armor Compendium"`, `group: "3B8D4F129C60A7E5"`, `order_index: 4`, `icon: "cataclysm:ignitium_chestplate"`):
     - 6 crystal-clear horizontal rows (**Tier 0** at `y: 0.0`, **Tier 1** at `y: 2.5`, **Tier 2** at `y: 5.0`, **Tier 3** at `y: 7.5`, **Tier 4** at `y: 10.0`, **Tier 5** at `y: 12.5`), with a Hexagon Tier Header node on the left (`x: 0.0`) followed by every single obtainable armor set in `docs/GEAR_TIER_BALANCE.md` spaced cleanly across each row!
     - Each armor set node: `optional: true`, chestplate (or signature piece) as `icon`, clear title (e.g. `"Aether: Gravitite Armor"`), subtitle (`"Tier 2 · Full 4-Piece Set"`), concise description listing exact crafting/drop source + set perks, and optional checkmark/inspect task (OR item showcase icons if clean — remember every quest icon lets players hover/press `R` in JEI, AND adding optional non-consuming item tasks or clean descriptions lets players inspect every piece!). **Keep `optional: true` and `rewards: []`** so it's a pure zero-pressure reference compendium!
   - **Create `pack/config/ftbquests/quests/chapters/side_weapons_compendium.snbt`** (`title: "Weapons Compendium"`, `group: "3B8D4F129C60A7E5"`, `order_index: 5`, `icon: "terramity:excalibur"`):
     - Same clean 6-row Tier `0` → `5` layout covering **every single obtainable weapon family & signature weapon** in `docs/GEAR_TIER_BALANCE.md` (grouping closely related variants like `"Epic Fight: Iron Blades (5 Types)"` or `"Terramity: Tier 2 Firearms"` cleanly while showcasing every signature boss/unique weapon — `Excalibur`, `Murasama`, `Guiding Moonlight`, `The Incinerator`, `The Annihilator`, `Void Forge`, `Meka-Tool`, `Terra Blade`, `Agony`, `Solar`, `Moonless`, `Wrought Axe`, `Valkyrie Lance`, `Storm Sword`, `Warden Sword`, `Etherium Sword`, etc. — so every weapon in the game is easy to browse without clutter!).
   - **MANDATORY:** Verify 100% of item IDs across both new chapters against the installed CurseForge JARs (`0` missing items!) and verify strict FTB Quests `\\& ` escaping + unique 16-hex quest/task IDs!
4. Update `docs/handoffs/from_quests_gating.md` and commit cleanly on `feat/quests-and-gating`.

---

### Agent 4 — Mod Integration & Configs (`synota-wt-mods`)
1. **[P0] Disable All Native Mod Starter-Book Configs (`pack/config/`):**
   - Inspect live CurseForge defaults and commit clean configs into `pack/config/`:
     - `pack/config/ars_nouveau-common.toml`: `spawnBook = false`
     - `pack/config/botania-common.toml`: `spawnWithLexicon = false`
     - `pack/config/tconstruct-common.toml`: `shouldSpawnWithTinkersBook = false`
2. **[P0] Silence Terramity Auto-Join Advancement Spam:**
   - Inspect `terramity-0.9.8-forge-1.20.1.jar` (`data/terramity/advancements/`) for the `[Terramity]` advancement that fires immediately on first join (`Ninjazzzzzz has made the advancement [Terramity]`).
   - Override it under `pack/kubejs/data/terramity/advancements/...` setting `"show_toast": false`, `"announce_to_chat": false`, `"hidden": true` (keeping exact criteria intact — same clean pattern used for Dusty Decorations!).
3. Update `docs/handoffs/from_mod_integration.md` and commit cleanly on `feat/mod-integration`. *(Do NOT touch `pack/kubejs/server_scripts/01*` or `02*`!)*

---

### Agent 6 — `synota_oracle` / Verity 1:1 Overhaul (`synota-wt-oracle`)
> **CRITICAL LICENSE RULE:** Do NOT copy, extract, or reuse ANY code, textures, sounds, or XML files from `verity-6.0.0.jar` (`All Rights Reserved`). Write 100% original Java, original crisp textures, and original prompt text!

1. **[P0] Physical Floating 3D Yellow Sphere Companion Entity (`synota_oracle:verity`) + Pocketable `Verity Orb` Item (`synota_oracle:verity_orb`):**
   - **3D Entity Look & Animation (`VerityEntity`, `VeritySphereRenderer`):**
     - Indestructible 50cm (~0.55 block diameter) **unshaded bright-yellow 3D sphere** floating at eye/shoulder height near its owner (`FollowOwnerGoal` with smooth hover/bobbing, turning gently to face the player!).
     - Zero mixins, 100% Embeddium & Oculus shader-safe (`EntityRenderer` rendering a clean UV-mapped low-poly 3D sphere mesh with fullbright lightmap `LightTexture.FULL_BRIGHT` so the yellow sphere stays vividly lit!).
     - **Original Minimalist Iconic Face Expressions** (clean crisp 64×64 original textures on the front hemisphere of the yellow sphere):
       - `happy`, `happy_talking`
       - `neutral`, `neutral_talking`
       - `serious`, `serious_talking`
       - `curious` (while thinking/generating reply)
       - `annoyed` (briefly when punched/hit!)
     - **Live Talking Squash-and-Stretch + Lip-Sync:** Driven by `VerityAudioPlayer`'s 50 Hz RMS speech amplitude — gently squashes/stretches Y/XZ and alternates open-mouth talking frames while speaking!
   - **Pocketable Item & Muffled Audio (`VerityOrbItem`):**
     - Shift+Right-Click Verity to pick it up as `synota_oracle:verity_orb` (Right-Click ground/air to release it back into the world).
     - Players can also run `/verity summon` (spawns/teleports their Verity beside them), `/verity follow`, `/verity stay`, `/verity pocket` (tucks Verity into inventory), `/verity remember <fact>`, `/verity forget <key>`.
     - When `Verity Orb` is sitting inside the player's inventory (not held in hand), Verity's voice audio runs through a **warm low-pass muffled filter** and the world context tells Verity *"You are inside the player's bag; it is dark and muffled."*
     - When floating in the world, Verity's voice plays with **3D spatial volume attenuation + stereo left/right panning** based on Verity's position relative to the player's camera!
   - **Minimal HUD Coexistence:** Disable the old bottom-right 2D smiley HUD automatically whenever the player's 3D Verity entity is present nearby in the world (only showing the subtle subtitle/caption pill if enabled in `OracleClientConfig`, or falling back to the 2D corner face if Verity isn't summoned!).

2. **[P0] Authentic Calm/Dry Male Voice Matching Verity JE (`TtsHttpClient.java` & `oracle-service/app/tts.py`):**
   - **Gemini Single-Key Default:** Change default Gemini TTS voice from female `Leda` → calm, measured male **`Charon`** (closest single-key Gemini match to Verity JE's Daniel/Ryan!).
   - **Add First-Class Groq Orpheus TTS (`groq`):** `POST https://api.groq.com/openai/v1/audio/speech` with `model: "canopylabs/orpheus-v1-english"`, default voice **`daniel`** (supporting `daniel`, `austin`, `troy`, `autumn`, `diana`, `hannah`) — `/oracle setvoice groq daniel` + `/oracle setttskey <groq-key>`!
   - **Update Kokoro Default Voice:** Change default Kokoro voice to **`am_fenrir`** (`/oracle setvoice kokoro am_fenrir`) — matching Verity JE's Kokoro voice!
   - **Update Cartesia Model:** Update Cartesia default model to `sonic-3.5` (`/oracle setvoice cartesia <voice_uuid>`).
   - Keep zero-client-key server-side audio streaming (`VerityAudioChunkPacket` 16 kHz µ-law) so multiplayer friends hear Verity cleanly with zero client API keys!

3. **[P0] Authentic Verity Personality + Subtle Eerie Karma/Dialogue Quirks (Zero Griefing!):**
   - Rewrite `OracleSystemPrompt.java` & `oracle-service/app/llm.py`:
     - **Output Format:** Every reply starts with exactly one expression tag `[happy]`, `[neutral]`, or `[serious]` (stripped cleanly before chat/TTS playback, used to set Verity's 3D face!), followed by **1–3 concise, plain spoken sentences**. Strictly **NO markdown**, **NO bullet lists**, **NO emojis**, **NO robotic *"Let me know if you need anything else!"* closers**.
     - **Voice & Demeanor:** Calm, patient, helpful, dryly articulate, a little lonely, and quietly attached to the player. Believes it knows everything about this Frontier world. Likes staying close, dislikes being left behind or punched (reacts with dry annoyance, never threatens harm).
     - **Subtle Karma / Affinity (`0–20`, starts at `10`, persisted per-player in NBT):**
       - Increases gently when the player chats kindly, says thank you, or keeps Verity close; dips slightly if the player punches Verity or insults/abandons it.
       - Adds subtle eerie/dryly attached flavor hints at very low or very high affinity (e.g., quiet remarks about having watched past travelers, preferring the player stay nearby, or knowing what's behind the sealed portals) — **strictly dialogue-only: ZERO griefing, ZERO killing villagers/mobs, ZERO server kicks, ZERO demon jumpscares, ZERO title-screen hijacks!**
       - Include `personalityMode` config (`"verity"` default = calm/dry/attached + subtle eerie quirks; `"friendly"` = strictly warm/helpful with zero eerie hints).
     - **Simple Companion Actions & Permanent Memory:** Support lightweight structured action tags (or natural phrasing) for `[action:follow]`, `[action:stay]`, `[action:remember:key=value]`, `[action:forget:key]` so Verity can follow, stay, and remember player base coords/facts across sessions!
     - **Full Synota Modpack Intelligence Retained:** Keep 100% of live world/entity/Curios/stage/multiblock/recipe inspection, Wave 4b Blood Magic/Hexerei/Otherside diagnostics, Gemini `3.5-flash-lite` (15 RPM) default, `/oracle models`, and Proxmox RAG sidecar!

4. Rebuild `pack/mods/synota_oracle-1.0.0.jar` (`./gradlew build`), update & run `pytest oracle-service/tests/test_oracle_service.py`, verify zero secrets committed, update `docs/handoffs/from_oracle.md`, and commit cleanly on `feat/synota-oracle`.
