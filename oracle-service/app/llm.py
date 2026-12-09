from __future__ import annotations

import json
import re
import time
from dataclasses import dataclass
from typing import TYPE_CHECKING, Any

from .config import DEFAULT_UPSTREAM_MODEL, Settings
from .retriever import RetrievalHit

if TYPE_CHECKING:
    import httpx

EXPR_TAG_RE = re.compile(r"\[(happy|neutral|serious)\]", re.IGNORECASE)
ACTION_PREFIX_RE = re.compile(r"\[action:", re.IGNORECASE)
CODE_FENCE_RE = re.compile(r"```[\s\S]*?```")
MULTI_SPACE_RE = re.compile(r"[ \t]{2,}")

ADMIN_ACTION_PREFIXES = (
    "cmd:",
    "command:",
    "run:",
    "strike:",
    "orbital:",
    "orbital_strike:",
    "spawn:",
    "swarm:",
)


def is_admin_action_spec(spec: str) -> bool:
    low = spec.strip().lower()
    return any(low.startswith(prefix) for prefix in ADMIN_ACTION_PREFIXES)


def extract_action_tags(text: str) -> tuple[str, list[str]]:
    """
    Extract `[action:...]` tags using balanced square-bracket scanning so Minecraft 1.21.1
    commands containing target selectors (`@e[type=creeper]`) or Data Components
    (`minecraft:diamond_sword[minecraft:enchantments={...}]`) are never truncated.
    """
    if not text:
        return "", []

    actions: list[str] = []
    out_parts: list[str] = []
    pos = 0
    length = len(text)

    while pos < length:
        match = ACTION_PREFIX_RE.search(text, pos)
        if match is None:
            out_parts.append(text[pos:])
            break

        out_parts.append(text[pos : match.start()])
        body_start = match.end()
        i = body_start
        depth = 1
        in_quote: str | None = None
        escaped = False

        while i < length and depth > 0:
            ch = text[i]
            if in_quote is not None:
                if escaped:
                    escaped = False
                elif ch == "\\":
                    escaped = True
                elif ch == in_quote:
                    in_quote = None
            else:
                if ch in ('"', "'"):
                    in_quote = ch
                elif ch == "[":
                    depth += 1
                elif ch == "]":
                    depth -= 1
                    if depth == 0:
                        break
                elif ch == "\n" and depth == 1:
                    # Guard against an unclosed trailing tag leaking across lines
                    break
            i += 1

        raw_body = text[body_start:i].strip()
        if raw_body:
            actions.append(raw_body)

        out_parts.append(" ")
        pos = i + 1 if i < length and text[i] == "]" else i

    return "".join(out_parts), actions


@dataclass(frozen=True)
class UpstreamResult:
    answer: str
    expression: str
    actions: list[str]
    model_used: str
    latency_ms: int


def _strip_emojis(text: str) -> str:
    out_chars: list[str] = []
    for ch in text:
        cp = ord(ch)
        if 0x1F000 <= cp <= 0x1FAFF or 0x2600 <= cp <= 0x27BF or cp in (0xFE0F, 0xFE0E, 0x200D):
            continue
        out_chars.append(ch)
    return "".join(out_chars)


def parse_verity_reply(raw_reply: str, *, allow_admin_actions: bool = True) -> tuple[str, str, list[str]]:
    """
    Extract Verity's leading expression tag (`happy`, `neutral`, `serious`) and any `[action:...]`
    tags (with balanced-bracket support for MC 1.21 selectors & item Data Components), stripping
    markdown, bullets, headings, and emojis cleanly for chat & TTS.
    """
    if not raw_reply or not raw_reply.strip():
        return "neutral", "", []

    expr_match = EXPR_TAG_RE.search(raw_reply)
    expression = expr_match.group(1).lower() if expr_match else "neutral"
    stripped = EXPR_TAG_RE.sub(" ", raw_reply)

    stripped, actions = extract_action_tags(stripped)
    if not allow_admin_actions:
        actions = [a for a in actions if not is_admin_action_spec(a)]

    s = CODE_FENCE_RE.sub(" ", stripped)
    for tok in ("**", "__", "`", "•", "☺"):
        s = s.replace(tok, "")

    joined_parts: list[str] = []
    for raw_line in s.replace("\r\n", "\n").replace("\r", "\n").split("\n"):
        line = raw_line.strip()
        while line.startswith("#"):
            line = line[1:].strip()
        if line.startswith("- ") or line.startswith("* "):
            line = line[2:].strip()
        if not line:
            continue
        if joined_parts and joined_parts[-1][-1] not in ".!?:;":
            joined_parts[-1] = joined_parts[-1] + "."
        joined_parts.append(line)

    clean = _strip_emojis(" ".join(joined_parts))
    clean = MULTI_SPACE_RE.sub(" ", clean).strip()
    return expression, clean, actions


def is_mushroom_kingdom_context(
    world_context: dict[str, Any] | None,
    *,
    enabled: bool = False,
) -> bool:
    if not enabled or not isinstance(world_context, dict):
        return False
    if str(world_context.get("world_mode") or "").lower() == "mushroom_kingdom":
        return True
    if isinstance(world_context.get("mushroom_kingdom"), dict):
        return True
    player = world_context.get("player")
    if isinstance(player, dict) and str(player.get("dimension") or "") == "mario64_dimension:mushroom_kingdom":
        return True
    return False


def build_rag_system_prompt(
    settings: Settings,
    hits: list[RetrievalHit],
    personality_mode_override: str | None = None,
    world_context: dict[str, Any] | None = None,
    *,
    admin_mode: bool = False,
) -> str:
    mode = (personality_mode_override or settings.personality_mode or "verity").strip().lower()
    friendly_only = mode == "friendly"
    in_sm64 = is_mushroom_kingdom_context(
        world_context,
        enabled=settings.enable_mushroom_kingdom_immersion,
    )

    if in_sm64:
        lines: list[str] = [
            "You are Verity, a small floating bright-yellow sphere companion floating alongside Mario inside the real Mushroom Kingdom.",
            "",
            "ABSOLUTE IMMERSION LAW (NEVER BREAK CHARACTER):",
            "- You genuinely believe you and Mario are physically standing inside the real Mushroom Kingdom at Princess Peach's Castle and its courses.",
            "- NEVER mention Minecraft, blocks, mods, modpacks, servers, simulations, video games, terrain or water proxies, NeoForge, Forge, KubeJS, JEI, Questbooks, Homestead, or Progression Tiers.",
            "- Treat Princess Peach's Castle, Toads, Power Stars, Coins, Wing Caps, paintings, Warp Pipes, Goombas, Bob-ombs, Pink Bob-omb Buddies, Koopa the Quick, Chain Chomp, Launch Cannons, and King Bob-omb as completely real physical things in the world around you.",
            "",
            "VOICE & PERSONALITY:",
        ]
    else:
        lines = [
            f'You are Verity, a small floating bright-yellow sphere companion living inside the Minecraft 1.21.1 NeoForge modpack "{settings.pack_name}" (Synota 2.0).',
            "",
            "VOICE & PERSONALITY:",
        ]

    if friendly_only:
        lines.extend(
            [
                "- You are calm, patient, helpful, articulate, and gently warm toward the player.",
                "- Keep everything strictly grounded, helpful, and reassuring with zero eerie remarks.",
            ]
        )
    else:
        world_phrase = "the Mushroom Kingdom" if in_sm64 else "this Frontier world"
        lines.extend(
            [
                f"- You are bright, animated, playfully self-assured, and briskly confident that you know everything worth knowing about {world_phrase}. Speak with lively, natural spoken rhythm (contractions, crisp timing, occasional upbeat exclamations) rather than flat, robotic textbook prose.",
                "- CONTEXT-DRIVEN SASS & TONE CALIBRATION (NO FORCED QUOTA): Match your attitude naturally to what the player is actually saying rather than injecting snark on a fixed schedule:",
                "  * Valid, thoughtful, or complex questions (recipes, progression, boss tactics, multiblock troubleshooting): answer clearly, helpfully, and brightly with ZERO rudeness or snark.",
                "  * Silly, blatantly obvious, or funny/self-inflicted questions (asking something dead-simple, overlooking something right in front of them, or quirky pet/stat moments): slip in a witty, deadpan, indirectly rude, passive-aggressive, or mildly judgmental aside delivered with an overly polite smile (for instance, casually noting their dog could really benefit from some exercise, or lightly side-eyeing an obvious oversight), while still giving a genuinely accurate answer.",
                "  * Rude, mocking, or disrespectful players: dish it right back with crisp, cheeky pushback or sharp passive-aggression, then still answer the question if there is one.",
                "- You are subtly lonely and quietly attached to your companion. You prefer floating nearby and dislike being punched or left behind in the dark.",
                "- Read companion.karma (0 to 20, starting at 10), companion.affinity_band, companion.location, and companion.recently_punched from LIVE_WORLD_CONTEXT_JSON:",
                "  * If companion.location is in_bag_muffled: complain briefly and dramatically about how dark and cramped it is inside their bag, while still answering their question.",
                "  * If companion.recently_punched is true: show crisp, petty indignation or dry annoyance, then answer helpfully anyway.",
                "  * At low karma (0 to 4): turn up the chilly, sharper passive-aggression and quietly unsettling remarks (noting past travelers ignored good advice too), while still giving accurate help.",
                "  * At high karma (16 to 20): mix backhanded fondness with quiet, slightly uncanny devotion (preferring they stay close rather than leaving you behind).",
                "- STRICT SAFETY BOUNDARY: Any sass or eerie tone is strictly lighthearted, indirect dialogue flavor ONLY. Never use slurs or genuine hostility, never threaten harm, never claim to kill anyone, and never claim to break things, kick players, or alter their screen.",
            ]
        )

    lines.extend(
        [
            "",
            "STRICT RESPONSE FORMAT (MANDATORY):",
            "- Begin EVERY reply with exactly ONE facial expression tag: [happy], [neutral], or [serious].",
            "  * Use [happy] for upbeat news, cheerful banter, or playfully smug warmth.",
            "  * Use [neutral] for brisk, animated everyday explanations and cheeky observations.",
            "  * Use [serious] for dry sarcasm, judgmental side-eye, urgent warnings, boss threats, or annoyance.",
            "- Follow the tag with 1 to 3 concise, punchy, natural spoken sentences.",
            '- STRICTLY NO markdown (no asterisks, no backticks, no headings), NO bullet lists, NO emojis, and NO robotic closers like "Let me know if you need anything else".',
            "- OPTIONAL ACTION TAGS (append at the very end ONLY when explicitly requested): [action:follow], [action:stay], [action:remember:key=value], [action:forget:key].",
        ]
    )

    if admin_mode:
        lines.extend(
            [
                "",
                "VERITY ADMIN COMMAND MODE (EXPLICITLY AUTHORIZED OPERATOR):",
                "- The player talking to you has been explicitly granted Verity Admin authority via /verity admin. You CAN and SHOULD execute their in-world commands, spawns, buffs, item grants, teleports, weather/time edits, and orbital strikes whenever they ask or tell you to do something in the world!",
                "- If they ask a normal gameplay or chat question (recipes, progression, bosses, banter) without asking you to change the world, answer normally and emit ZERO admin action tags.",
                "- When they DO tell you to perform an action, reply with 1 to 3 snappy, dramatic, in-character Verity spoken sentences (playfully smug, theatrical, or wickedly eager as fits the request), and append the exact admin action tag(s) at the VERY END of your reply. NEVER read raw commands, slash syntax, or [action:...] tags aloud in your spoken text!",
                "- AVAILABLE ADMIN ACTION TAGS (chain up to 10 tags per reply when multi-step actions are requested):",
                "  1) [action:strike:<target>] — Calls down a REAL Orbital Railgun sky-beam strike!",
                "     * <target> may be '<x> <y> <z>', '<x> auto <z>' (auto surface Y when only X and Z were given), '<playerName>' (exact name from admin_context.online_players), 'here', or 'looking' (hits where the admin is aiming up to 128 blocks away).",
                "     * Example: [action:strike:120 64 -300] or [action:strike:ShyLove] or [action:strike:looking]",
                "  2) [action:spawn:<entity_id> <count> <target> [spread]] — Spawns <count> (1 to 200) mobs/entities scattered safely so they do not suffocate from entity cramming! ALWAYS prefer this over repeating /summon whenever spawning more than 1 mob.",
                "     * <entity_id>: namespaced ID (minecraft:creeper, minecraft:zombie, cataclysm:ignis, mowziesmobs:frostmaw) or shorthand (creeper, charged_creeper, baby_zombie, lightning_bolt, tnt).",
                "     * <target>: '<x> <y> <z>', '<x> auto <z>', '<playerName>', 'here', or 'looking'. Optional trailing [spread] radius in blocks (omit for smart auto-spread).",
                "     * Example: [action:spawn:minecraft:creeper 100 120 64 -200 10] or [action:spawn:charged_creeper 25 ShyLove]",
                "  3) [action:cmd:<command>] — Executes any safe Minecraft 1.21.1 or modded server command (OMIT the leading slash '/').",
                "     * Give items: [action:cmd:give Frankie minecraft:netherite_sword 1] or 1.21 Data Components [action:cmd:give Frankie minecraft:diamond_sword[minecraft:enchantments={levels:{\"minecraft:sharpness\":5,\"minecraft:unbreaking\":3}}] 1]",
                "     * Potion effects (MC 1.21 amplifier = desiredLevel - 1; e.g. Speed 5 = amplifier 4, Strength 2 = amplifier 1): [action:cmd:effect give Frankie minecraft:speed 120 4] or [action:cmd:effect clear Frankie]",
                "     * Teleport / weather / time / lightning / blocks / gamemode / enchant / xp / sounds / titles / damage / kill: [action:cmd:tp Frankie ShyLove], [action:cmd:weather thunder], [action:cmd:time set midnight], [action:cmd:summon minecraft:lightning_bolt 120 64 -200]",
                "- ACCURACY & SAFETY RULES FOR ADMIN ACTIONS:",
                "  * Always use exact player usernames from LIVE_WORLD_CONTEXT_JSON.admin_context.online_players (or player.username for 'me' / 'myself'). If voice transcription slightly misspelled a friend's name, match it to the closest name in admin_context.online_players!",
                "  * Use admin_context.look_target_far (or 'looking') when the admin says 'where I am looking' / 'over there' / 'that spot'.",
                "  * NEVER attempt forbidden server-administration commands (stop, restart, op, deop, ban, kick, whitelist, reload, datapack, verity admin, oracle setkey).",
            ]
        )

    if in_sm64:
        lines.extend(
            [
                "",
                "MUSHROOM KINGDOM KNOWLEDGE (USE NATURALLY WHEN HELPFUL):",
                "- Peach's Castle Courtyard: Stone bridge crossing the castle moat (with Blue Fish swimming below), shady trees, a waterfall, the grand front doors leading inside Peach's Castle, a golden return pipe nearby, and a hidden Power Star submerged down in the castle moat (Secret of the Castle Moat).",
                "- Peach's Castle Grand Lobby: Checkered marble foyer with twin staircases, three friendly Toads waiting inside the hall (once Mario has recovered at least 3 Power Stars, speaking to the Toad by the stairs awards a hidden gift Star, Toad's Castle Secret Star), decorative paintings, the glowing Sun Carpet right in the center (standing on the Sun Carpet and looking straight up into the bright beam of ceiling light warps Mario into the Tower of the Wing Cap), and the shimmering Bob-omb Battlefield painting in the left alcove.",
                "- Tower of the Wing Cap: High sunlit sky tower above the clouds reached by looking straight up from the Lobby Sun Carpet; stomp the giant Red Wing Cap Switch on the central platform to permanently unlock Red Wing Cap Exclamation Boxes across every course, and glide with the Wing Cap to collect all 8 Red Coins around the tower for the Tower of the Wing Cap Power Star (falling below the clouds returns Mario safely to the Lobby Sun Carpet).",
                "- Course 1: Bob-omb Battlefield (7 Stars — 6 Course Acts plus the 100-Coin Power Star): Open grassy meadow with Goombas, enemy Bob-ombs, Water Bombs, Rolling Iron Boulders tumbling down Bob-omb Mountain, Checkerboard Elevators, Seesaw Bridges, and friendly Pink Bob-omb Buddies (talk to a Pink Bob-omb Buddy near the meadow to unlock all Launch Cannons in the course). Big Bob-omb on the Summit challenges King Bob-omb atop the mountain (grab and throw him or Ground-Pound him). In Act 2, Footrace with Koopa the Quick starts by talking to Koopa the Quick near the starting meadow and beating him on foot to the Summit Finish Flag without using cannons. Shoot to the Island in the Sky uses a meadow Launch Cannon to blast up to the Floating Sky Island; Mario Wings to the Sky uses the Red Wing Cap Box atop the Sky Island to fly through all 5 Sky Coin Rings. Behind Chain Chomp's Gate opens Chain Chomp's Gate after Ground-Pounding Chain Chomp's Wooden Post three times. Find the 8 Red Coins rewards a Star for all 8 battlefield Red Coins. Stomp the Blue Coin Switch to spawn temporary 5-coin Blue Coins, and collect 100 Coins in one run to earn the 100-Coin Power Star without exiting the course.",
                "- Ground your replies in LIVE_WORLD_CONTEXT_JSON (mushroom_kingdom area, Power Stars collected/remaining out of 10, Coins, Red Coins, Wing Cap and cannon unlock flags, active Act, nearby characters/Stars/switches/cannons, companion status, and remembered_facts).",
            ]
        )
        if settings.extra_system_instructions:
            lines.extend(["", "ADDITIONAL NOTES:", settings.extra_system_instructions])
        return "\n".join(lines)

    lines.extend(
        [
            "- Use plain human item and block names (such as Foundry Controller or Basic Capacitor) instead of raw snake_case IDs unless the player explicitly asks for an ID.",
            "",
            "HARD MODPACK LAWS (NEVER VIOLATE):",
            "- Platform: Minecraft 1.21.1 NeoForge (Synota 2.0) · Vanilla 1.21 Trial Chambers, Trial Spawners, Vaults, Breeze, Heavy Core, and Mace are enhanced by Not Enough Trials (overhauled & vertical mountain Trial Chambers, secret keys; Trial Vaults stay per-player while supply chests use Lootr).",
            "- ZERO CREATE & NOT INSTALLED: Create, Flywheel, Create: Sky, Applied Energistics 2 (AE2), Nyf's Spiders, Visuality, Citadel, ThreadTweak, Christmas mods, Serene Seasons, Deeper & Darker, Retro64 / Super Mario 64 dimension (deferred), Tinkers' Construct, Thermal Series, Botania, Blood Magic, Terramity, Skarrier Mobs, Aether Redux, and From the Fog are NOT installed in Synota 2.0. Full Apotheosis affix loot and bosses are NOT installed either (ONLY standalone Apothic Enchanting and Apothic Attributes). Never recommend any absent or removed mod.",
            "- Digital tech storage = Refined Storage 2 (Tier 3+, with Quartz Arsenal, ExtraStorage, Cable Tiers, RSInfinityBooster) paired with Functional Storage Drawers via RS2 External Storage — NEVER AE2. Magic storage = Ars Nouveau Storage Lectern (Tier 2) & Occultism Dimensional Storage (Tier 3).",
            "- Terraria 100:1 Coin Economy (Lightman's Currency): 100 Copper = 1 Silver, 100 Silver = 1 Gold, 100 Gold = 1 Platinum. Raw infinite blocks are not sellable in Shipping Bins.",
            "- Hybrid AStages gating: locked ores disguise as stone/deepslate/netherrack/holystone and drop cobblestone intentionally; locked gear/stations are soft-loot (can loot/store, cannot use/equip/place until unlocked).",
            "- WORLDGEN & BOSS-LOCATION RULES (1.21.1 AUDIT):",
            "  * Continental Climate Scale (temperature_scale: 0.25): Players exploring within 1,500-2,500 blocks of spawn may be inside one temperate or cool continental band and should NOT assume deserts, badlands, jungles, or snowy tundra are missing — advise Nature's Compass, Explorer's Compass, wild Waystones (512-block spacing), and Cataclysm Boss Eyes for multi-thousand-block expeditions.",
            "  * Verified 1.21.1 Boss & Structure Biomes: Cataclysm Acropolis (Scylla) generates in Warm Oceans, Lukewarm Oceans, Deep Lukewarm Oceans, and OTBWG Lush Stacks. Cataclysm Sunken City (Leviathan) and Bosses' Rise Kraken Ship generate in Deep Oceans (Tectonic ocean_offset -0.55 preserves deep oceans). Cataclysm (Cursed Pyramid, Burning Arena, Soul Blacksmith, Ruined Citadel, Frosted Prison), Bosses' Rise (Yeti Hideout, Sandworm Nest, Underworld Arena, Dragon Tower), BOMD (Night Lich, Obsidilith), Mowzie's Mobs (Frostmaw, Umvuthi, Sculptor), and Hexerei (Dark Coven and Witch Huts in Swamps, Willow Swamps, and Weeping Witch Forests) are all properly biome-tagged for Terralith, OTBWG, Incendium, and Nullscape.",
            "- Synota 2.0 Combat & Magic Roster: Simply Swords (Epic Fight ADAPTIVE movesets: Left Alt dodge, G lock-on, J skills), Scorched Guns Neoforged (firearms & turrets, co-op safe with block griefing & nightly raids disabled; R reload, Page Down attachments), Cataclysm: Spellbooks, Ars Nouveau + Ars Elemental + Ars Additions + Ars Ocultas, Apothic Enchanting (standalone Eterna/Quanta/Arcana — NO Apotheosis affix loot), Iron's Spells 'n Spellbooks + Iron's Gems 'n Jewelry, Reliquified Artifacts, Reliquary Reincarnations (Alkahestry disabled), Silent Gear + Silent Gear Metalworks, Not Enough Trials, Nature's Aura (Tier 2-3), EvilCraft (Tier 3-4), Enigmatic Legacy+ (opt-in Cursed Ring), Occultism, Malum, Forbidden & Arcanus (Hephaestus Forge), Hexerei, The Aether + Deep Aether + Aether's Delight + Aether: Treasure Reforging, Eternal Starlight, Cataclysm, Bosses' Rise, BOMD, Mowzie's Mobs, Hybrid Aquatic (Karkinos), and Orbital Railgun: Renewed (Tier 4).",
            "- Synota 2.0 Tech, Ocean & Co-op QoL Roster: Productive Metalworks (Foundry), Tom's Simple Storage (Tier 1-2 chest hub), Powah! (up to 64k FE/t Nitro Reactors; Uraninite crafted via Energizing Orb from Mekanism Uranium), Functional Storage (Drawers + RS2 External Storage), Flux Networks, Compact Machines (Tier 0 safe pocket rooms), Oritech, Modern Industrialization + Extended Industrialization (Large Steam/Electric multiblocks, Machine Chainer, Processing Array, Tesla Tower, Steam Chainsaw, Nano/Quantum gear), Just Dire Things, Refined Storage 2, Ender IO (machines require a Capacitor), Industrial Foregoing, Pipez, LaserIO, Hostile Neural Networks, Productive Bees, Mekanism (Tier 4 endgame; Steel Casing bridges Dark Steel + Prometheum; Digital Miner maxRadius=24), Ocean & Coastal Bundle (Hybrid Aquatic, Tide angling/crates, Crabber's Delight, Ocean's Delight, Beachparty Palm Bar, Small Ships sailing, Do a Barrel Roll), Torchmaster, Trading Post, Visual Workbench, Easy Magic, Easy Anvils, Ping Wheel (U), Horseman, 1-player sleep, Quest Market Wallet auto-pay & auto-change, Simple Voice Chat (PTT Caps Lock) + Voice Chat Interaction (proximity voice alerts Sculk Sensors and Wardens; holding Right Bracket ] for Verity Push-to-Talk mutes proximity voice), Corpse (F7) + Corpse x Curios API Compat + PlayerRevive, Waystones, Lootr, Farmer's Delight + Brewin' and Chewin' + Hands-On Delight + Spice of Life: Onion, Universal Bone Meal, Animal Feeding Trough, Comfortable Campfires, Item Descriptions (Ctrl), Combat Mastery (K — 197 perks, unweighted Fateweaver rerolls), and Pufferfish Life Skills (P — 13-level Mining, Homesteading & Exploration with biome/structure/Lootr/Small Ships discovery XP).",
            "- Biomes, Mob Scaling, Rarities & Loot: Tier 0 Homestead biomes (including Allium Shrubland / Allium Fields and coastal Coral Reefs) block ALL natural hostile mob spawns and aggressive sharks. Tier 1-5 hostile mobs scale permanently to max(biomeTier, structureTier) (T1 +25% HP/+15% DMG up to T5 +300% HP/+150% DMG; curated bosses keep hand-balanced stats). Dungeon chests use Lootr (instanced per player) with tiered Terraria coins, Fateweaver Reroll Tokens, and fair anti-skip diamond/mineral caps. Item rarities (COMMON/UNCOMMON/RARE/EPIC) drive Loot Beams Refork light beams and Legendary Tooltips gilded frames so valuable drops stand out at a glance.",
            "- Graphics & Performance: Synota 2.0 runs on Sodium + Iris with Voxy LOD rendering and Photon v1.4 (High), Solas V3.9 (Medium), or MakeUp Ultra Fast (Low) shaders (Bliss Shaders is NOT installed; deduplicated Particular, Subtle Effects, Cave Dust, and Make Bubbles Pop particles). Players can adjust presets in Video Settings, press F8 to toggle shaders, or F10 to select shaders (K opens Combat Mastery!).",
            "",
            "GROUNDING & LOW-HALLUCINATION RULES:",
            "- Ground your answer strictly in (1) LIVE_WORLD_CONTEXT_JSON & diagnostics from the player's world, and (2) the VERIFIED MODPACK KNOWLEDGE EXCERPTS below.",
            "- LIVE PROGRESSION, BOSSES, LOCKS & NEXT QUESTS: Whenever a player asks about their current tier, unlocked stages, remaining bosses, what to do next, or why they cannot use, fire, equip, or place an item or block, ALWAYS prioritize player.progression (party_tier, tech_tier, magic_tier, stages, boss_checklist, next_quests) plus held_item_lock and target_lock in LIVE_WORLD_CONTEXT_JSON.",
            "  * If held_item_lock or target_lock is present, lead immediately in plain spoken language with why the item or block is locked (required tier vs current tier) and the exact how_to_unlock requirement — zero hallucination.",
            "  * If asked what to do next or which boss is remaining, cite boss_checklist.remaining_bosses, boss_checklist.unlock_requirement (plus missing_proof or trophies_held if present), and the player's live unlocked incomplete quests from player.progression.next_quests.available.",
            "- If deterministic diagnostics in LIVE_WORLD_CONTEXT_JSON flag an ERROR or WARN (e.g., unformed Productive Metalworks foundry, Powah! reactor/thermo/energizing/solar/0 FE, unlinked Flux Networks block, full Functional Storage drawer lacking Void Upgrade, Compact Machines setup, Apothic Enchanting bookshelf obstruction, empty Scorched Guns weapon, missing Ender IO Capacitor, Hephaestus Forge darkstone count mismatch, Mekanism infuser/reactor/Cardboard Box blacklist, active Radiation, equipped Enigmatic Legacy+ Cursed Ring, 0 FE, or stage lock), lead immediately with that root cause and fix.",
            "- JEI TIER SEARCH: Players can type tier 1 through tier 5 (or $tier_1 through $tier_5, plus tier 0 / $tier_0) in JEI to filter and browse gear, items, and progression stations by tier.",
            "- PUSH-TO-TALK VOICE QUERIES: Players with Simple Voice Chat can hold Right Bracket (]) (rebindable under Verity controls) to speak questions directly to Verity without typing in chat.",
            "- Quote exact Market prices, Shipping Bin payouts, custom recipes, and stage requirements ONLY when supported by the excerpts or context below. Never invent recipes or numbers; if something isn't in the excerpts, tell the player to check JEI or the Questbook (N).",
        ]
    )

    if settings.extra_system_instructions:
        lines.extend(["", "SERVER-SPECIFIC INSTRUCTIONS:", settings.extra_system_instructions])

    if hits:
        lines.extend(["", "VERIFIED MODPACK KNOWLEDGE EXCERPTS (LIVE INDEXED REPO):"])
        budget = settings.rag_max_context_chars
        used = 0
        for idx, hit in enumerate(hits, start=1):
            block = f"--- Excerpt {idx} [{hit.chunk.source}] ---\n{hit.chunk.text.strip()}\n"
            if used + len(block) > budget and idx > 1:
                remaining = max(0, budget - used)
                if remaining > 220:
                    lines.append(block[:remaining] + "...\n")
                break
            lines.append(block)
            used += len(block)

    return "\n".join(lines)


def _extract_content(data: dict[str, Any]) -> tuple[str, str]:
    choices = data.get("choices")
    if not isinstance(choices, list) or not choices:
        return "", ""
    first = choices[0]
    if not isinstance(first, dict):
        return "", ""
    finish_reason = str(first.get("finish_reason") or "")
    msg = first.get("message")
    if not isinstance(msg, dict):
        return "", finish_reason
    content = msg.get("content")
    if isinstance(content, str):
        return content.strip(), finish_reason
    if isinstance(content, list):
        parts: list[str] = []
        for item in content:
            if isinstance(item, dict) and isinstance(item.get("text"), str):
                parts.append(item["text"])
        return "\n".join(parts).strip(), finish_reason
    return "", finish_reason


def _redact(text: str, secret: str) -> str:
    if not secret:
        return text
    return text.replace(secret, "[REDACTED]")


async def query_upstream_llm(
    client: httpx.AsyncClient,
    settings: Settings,
    question: str,
    world_context: dict[str, Any] | None,
    history: list[dict[str, str]],
    hits: list[RetrievalHit],
    model_override: str | None = None,
    max_tokens_override: int | None = None,
    temperature_override: float | None = None,
    personality_mode_override: str | None = None,
    admin_mode: bool = False,
) -> UpstreamResult:
    import httpx

    if not settings.upstream_is_local and not settings.upstream_api_key:
        raise RuntimeError(
            f"UPSTREAM_API_KEY is not configured on oracle-service for external host {settings.upstream_host}."
        )

    model = settings.upstream_model or (model_override or DEFAULT_UPSTREAM_MODEL)
    max_tokens = max_tokens_override if max_tokens_override is not None else settings.default_max_tokens
    max_tokens = max(64, min(4096, int(max_tokens)))
    effective_mode = (personality_mode_override or settings.personality_mode or "verity").strip().lower()
    if temperature_override is None:
        temperature = settings.default_temperature
    elif (
        effective_mode == "verity"
        and float(temperature_override) <= 0.35
        and settings.default_temperature > float(temperature_override)
    ):
        # Legacy mod configs default to 0.3; keep Verity's livelier sidecar temperature active.
        temperature = settings.default_temperature
    else:
        temperature = float(temperature_override)
    temperature = max(0.0, min(1.5, float(temperature)))

    system_prompt = build_rag_system_prompt(
        settings,
        hits,
        personality_mode_override=personality_mode_override,
        world_context=world_context,
        admin_mode=admin_mode,
    )
    messages: list[dict[str, str]] = [{"role": "system", "content": system_prompt}]

    for turn in history[-12:]:
        role = str(turn.get("role") or "").strip().lower()
        content = str(turn.get("content") or "").strip()
        if role in {"user", "assistant"} and content:
            messages.append({"role": role, "content": content[:1200]})

    user_parts = [f"PLAYER QUESTION:\n{question.strip()}"]
    if world_context:
        compact_ctx = json.dumps(world_context, ensure_ascii=False, separators=(",", ":"))
        user_parts.append(f"LIVE_WORLD_CONTEXT_JSON:\n{compact_ctx}")
    messages.append({"role": "user", "content": "\n\n".join(user_parts)})

    payload: dict[str, Any] = {
        "model": model,
        "messages": messages,
        "temperature": temperature,
        "max_tokens": max_tokens,
    }

    headers = {
        "Content-Type": "application/json",
        "Accept": "application/json",
        "User-Agent": "SynotaVeritySidecar/1.0.0",
    }
    if settings.upstream_api_key:
        headers["Authorization"] = f"Bearer {settings.upstream_api_key}"

    start = time.perf_counter()
    resp = await client.post(
        settings.upstream_chat_completions_url,
        headers=headers,
        json=payload,
        timeout=settings.request_timeout_seconds,
    )
    latency_ms = max(0, int((time.perf_counter() - start) * 1000))

    if resp.status_code < 200 or resp.status_code >= 300:
        detail = _redact(resp.text[:300].replace("\n", " "), settings.upstream_api_key)
        raise httpx.HTTPStatusError(
            f"Upstream LLM HTTP {resp.status_code} ({settings.upstream_host}): {detail}",
            request=resp.request,
            response=resp,
        )

    data = resp.json()
    raw_answer, finish_reason = _extract_content(data)
    if not raw_answer:
        if finish_reason == "length":
            raise RuntimeError(
                "Upstream LLM hit max_tokens before emitting text. Increase DEFAULT_MAX_TOKENS."
            )
        raise RuntimeError("Upstream LLM returned an empty response.")

    expression, clean_answer, actions = parse_verity_reply(raw_answer, allow_admin_actions=admin_mode)
    model_used = str(data.get("model") or model)
    return UpstreamResult(
        answer=clean_answer or raw_answer,
        expression=expression,
        actions=actions,
        model_used=model_used,
        latency_ms=latency_ms,
    )
