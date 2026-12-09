from __future__ import annotations

import asyncio
import base64
import json
import math
import os
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

SERVICE_DIR = Path(__file__).resolve().parents[1]
REPO_ROOT = SERVICE_DIR.parent
if str(SERVICE_DIR) not in sys.path:
    sys.path.insert(0, str(SERVICE_DIR))

from app.config import (  # noqa: E402
    DEFAULT_CARTESIA_TTS_MODEL,
    DEFAULT_FISH_TTS_MODEL,
    DEFAULT_GEMINI_TTS_VOICE,
    DEFAULT_GROQ_TTS_MODEL,
    DEFAULT_GROQ_TTS_VOICE,
    DEFAULT_KOKORO_TTS_VOICE,
    DEFAULT_PERSONALITY_MODE,
    DEFAULT_TTS_PROVIDER,
    DEFAULT_UPSTREAM_MODEL,
    is_key_mismatched_for_provider,
    load_settings,
)
from app.easter_eggs import (  # noqa: E402
    CAPITAL_OF_FRANCE_EGG,
    COW_SAYS_EGG,
    load_easter_egg_audio,
    match_easter_egg,
)
from app.indexer import build_knowledge_chunks, is_excluded_doc  # noqa: E402
from app.llm import build_rag_system_prompt, is_mushroom_kingdom_context, parse_verity_reply  # noqa: E402
from app.retriever import HybridRagRetriever  # noqa: E402
from app.stt import (  # noqa: E402
    SttValidationError,
    clean_transcript,
    transcribe_wav_audio,
    validate_and_measure_wav,
)
from app.tts import (  # noqa: E402
    GROQ_ORPHEUS_VOICES,
    TARGET_SAMPLE_RATE,
    _linear_to_ulaw_byte,
    _ulaw_byte_to_linear,
    build_fish_tts_payload,
    parse_wav_to_mono_pcm16,
    prepare_for_speech,
    samples_to_ulaw16k,
    samples_to_wav16k,
)


class TestPackIndexerAndRetriever(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.report = build_knowledge_chunks(REPO_ROOT)
        cls.retriever = HybridRagRetriever(cls.report.chunks)

    def test_indexes_all_four_categories_from_live_repo(self) -> None:
        self.assertGreater(self.report.file_count, 100)
        self.assertGreater(len(self.report.chunks), 200)
        for cat in ("docs", "quests", "kubejs", "shippingbin"):
            self.assertGreater(
                self.report.counts_by_category.get(cat, 0),
                0,
                f"Expected non-zero chunks for category '{cat}'",
            )

    def test_indexes_wave3_quest_chapters_and_mekanism_script(self) -> None:
        sources = {c.source for c in self.report.chunks}
        self.assertTrue(
            any("tier_4_void_mastery.snbt" in s for s in sources),
            "Expected tier_4_void_mastery.snbt to be indexed",
        )
        self.assertTrue(
            any("tier_5_magitech_convergence.snbt" in s for s in sources),
            "Expected tier_5_magitech_convergence.snbt to be indexed",
        )
        self.assertTrue(
            any("05_compat_mekanism.js" in s for s in sources),
            "Expected 05_compat_mekanism.js to be indexed",
        )
        self.assertTrue(
            any("Tier 4 Shipping Bin Trades" in s for s in sources),
            "Expected Tier 4 Shipping Bin trades to be indexed",
        )
        self.assertTrue(
            any("Tier 5 Shipping Bin Trades" in s for s in sources),
            "Expected Tier 5 Shipping Bin trades to be indexed",
        )

    def test_retrieves_tier2_magic_proof_recipe(self) -> None:
        hits = self.retriever.search("How do I craft synota:magic_proof_t2?")
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:4])
        self.assertIn("magic_proof_t2", combined)
        self.assertIn("naturesaura:infused_iron", combined)
        self.assertIn("naturesaura:sky_ingot", combined)

    def test_retrieves_shipping_bin_oritech_biosteel_payout(self) -> None:
        hits = self.retriever.search("How much does oritech:biosteel_ingot sell for in the shipping bin?")
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:4])
        self.assertIn("oritech:biosteel_ingot", combined)
        self.assertIn("Silver Coin", combined)

    def test_retrieves_tier4_and_tier5_shipping_bin_payouts(self) -> None:
        hits_t4 = self.retriever.search("How much does mekanism:pellet_polonium sell for in the shipping bin?")
        self.assertTrue(hits_t4)
        combined_t4 = "\n".join(h.chunk.text for h in hits_t4[:4])
        self.assertIn("mekanism:pellet_polonium", combined_t4)
        self.assertIn("Gold Coin", combined_t4)

        hits_t5 = self.retriever.search("How much does mekanism:pellet_antimatter sell for in the shipping bin?")
        self.assertTrue(hits_t5)
        combined_t5 = "\n".join(h.chunk.text for h in hits_t5[:4])
        self.assertIn("mekanism:pellet_antimatter", combined_t5)
        self.assertIn("Gold Coin", combined_t5)

    def test_retrieves_mekanism_steel_casing_and_oritech_bridges(self) -> None:
        hits = self.retriever.search(
            "How do I craft mekanism:steel_casing and mekanism:alloy_atomic in Synota 2.0?",
            world_context={
                "target_block": {"id": "mekanism:metallurgic_infuser", "name": "Metallurgic Infuser"},
            },
        )
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:5])
        self.assertIn("mekanism:steel_casing", combined)
        self.assertIn("enderio:dark_steel_ingot", combined)
        self.assertIn("oritech:prometheum_ingot", combined)

    def test_retrieves_tier5_convergence_catalyst_quest_and_recipe(self) -> None:
        hits = self.retriever.search("How do I craft synota:convergence_catalyst in Tier 5?")
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:5])
        self.assertIn("convergence_catalyst", combined)
        self.assertIn("tech_proof_t4", combined)
        self.assertIn("magic_proof_t4", combined)

    def test_retrieves_nether_portal_boss_gate(self) -> None:
        hits = self.retriever.search(
            "Why is my Nether Portal sealed?",
            world_context={
                "target_block": {"id": "minecraft:nether_portal", "name": "Nether Portal"},
                "player": {"progression": {"party_tier": 2, "party_tier_name": "Tier 2: Sky & Steel"}},
                "diagnostics": [{"category": "progression_gate", "message": "requires tier_3_scorched_depths"}],
            },
        )
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:5])
        self.assertIn("tier_3_scorched_depths", combined)
        self.assertIn("Sun Spirit", combined)

    def test_world_context_boosts_vague_question_for_enderio_alloy_smelter(self) -> None:
        hits = self.retriever.search(
            "Why isn't this machine working?",
            world_context={
                "target_block": {"id": "enderio:alloy_smelter", "name": "Alloy Smelter"},
                "diagnostics": [{"category": "enderio_capacitor", "message": "missing enderio:basic_capacitor"}],
            },
        )
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:5])
        self.assertIn("enderio:alloy_smelter", combined)

    def test_world_context_target_entity_boosts_boss_question(self) -> None:
        hits = self.retriever.search(
            "What does this boss drop and unlock?",
            world_context={
                "target_entity": {"id": "aether:sun_spirit", "name": "Sun Spirit", "boss": True},
            },
        )
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:5])
        self.assertIn("synota:sun_spirit_trophy", combined)
        self.assertIn("Tier 3: Scorched Depths", combined)

    def test_snbt_ampersand_unescaped_cleanly(self) -> None:
        quest_chunks = [c for c in self.report.chunks if c.category == "quests"]
        self.assertTrue(quest_chunks)
        for qc in quest_chunks:
            self.assertNotIn("\\\\&", qc.text, f"Raw SNBT escape leaked in {qc.chunk_id}")

    def test_indexes_wave4b_expansion_script_and_split_markets(self) -> None:
        sources = {c.source for c in self.report.chunks}
        self.assertTrue(
            any("05_compat_expansion.js" in s for s in sources),
            "Expected 05_compat_expansion.js to be indexed",
        )
        self.assertTrue(
            any("market_combat_manuals.snbt" in s for s in sources),
            "Expected split market_combat_manuals.snbt to be indexed",
        )

    def test_retrieves_synota_2_0_magic_proof_t4_with_evilcraft_and_natures_aura(self) -> None:
        hits = self.retriever.search("How do I craft synota:magic_proof_t4 using EvilCraft, Nature's Aura, and Ars Elemental?")
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:5])
        self.assertIn("evilcraft:bowl_of_promises_tier3", combined)
        self.assertIn("ars_elemental:mark_of_mastery", combined)
        self.assertIn("naturesaura:depth_ingot", combined)

    def test_retrieves_nf21_handoff_flagships_and_enigmatic_legacy_plus(self) -> None:
        hits = self.retriever.search("What is the 1.21.1 modId for Enigmatic Legacy+ Cursed Ring and Eternal Starlight bosses?")
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:5])
        self.assertIn("enigmaticlegacyplus", combined)
        self.assertIn("eternal_starlight", combined)

    def test_world_audit_1201_to_1211_and_legacy_handoffs_excluded_from_rag(self) -> None:
        # 1. Exclusion predicate strictly rejects raw 1.20.1->1.21.1 audit docs and legacy 1.20.1 handoffs
        self.assertTrue(is_excluded_doc(Path("docs/handoffs/world_audit_1201_to_1211.md")))
        self.assertTrue(is_excluded_doc(Path("docs/handoffs/WORLD_AUDIT_draft.md")))
        self.assertTrue(is_excluded_doc(Path("docs/handoffs/from_mod_integration.md")))
        self.assertTrue(is_excluded_doc(Path("docs/handoffs/from_oracle.md")))
        self.assertFalse(is_excluded_doc(Path("docs/handoffs/from_mod_integration_nf21.md")))
        self.assertFalse(is_excluded_doc(Path("docs/handoffs/from_oracle_nf21.md")))

        # 2. Live repo index must contain ZERO chunks from world_audit or legacy 1.20.1 handoffs
        for chunk in self.report.chunks:
            src_lower = chunk.source.lower()
            self.assertNotIn("world_audit", src_lower)
            self.assertNotIn("from_mod_integration.md", src_lower)
            self.assertNotIn("from_quests_gating.md", src_lower)
            self.assertNotIn("from_skills_economy.md", src_lower)
            self.assertNotIn("from_synota_core.md", src_lower)
            self.assertNotIn("from_oracle.md", src_lower)

        # 3. Synthetic temp repo containing world_audit_1201_to_1211.md with dropped-mod tables produces 0 chunks from it
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            handoffs = root / "docs" / "handoffs"
            handoffs.mkdir(parents=True, exist_ok=True)
            (handoffs / "world_audit_1201_to_1211.md").write_text(
                "# World Audit 1.20.1 to 1.21.1\n\n"
                "Dropped 1.20.1 mods: terramity, skarrier_mobs, fromthefog, deeperdarker, "
                "aether_redux, tconstruct, thermal, botania, bloodmagic.\n" * 4,
                encoding="utf-8",
            )
            (handoffs / "from_mod_integration.md").write_text(
                "# Legacy 1.20.1 Handoff\n\nContains thermal, botania, and terramity tables.\n" * 4,
                encoding="utf-8",
            )
            (handoffs / "from_mod_integration_nf21.md").write_text(
                "# Synota 2.0 NeoForge 1.21.1 Integration\n\n"
                "Cataclysm Acropolis generates in Warm Oceans, Lukewarm Oceans, and OTBWG Lush Stacks.\n",
                encoding="utf-8",
            )
            synth_report = build_knowledge_chunks(root)
            self.assertEqual(synth_report.counts_by_category.get("docs", 0), 1)
            combined = "\n".join(c.text for c in synth_report.chunks)
            self.assertIn("Cataclysm Acropolis", combined)
            for dropped in (
                "terramity",
                "skarrier_mobs",
                "fromthefog",
                "deeperdarker",
                "aether_redux",
                "tconstruct",
                "thermal",
                "botania",
                "bloodmagic",
            ):
                self.assertNotIn(dropped, combined)

    def test_wave4_world_audit_climate_boss_biomes_and_active_mod_roster_in_prompt(self) -> None:
        clean_env = {
            k: v
            for k, v in os.environ.items()
            if k not in {"UPSTREAM_MODEL", "SYNOTA_ORACLE_MODEL"}
        }
        with mock.patch.dict(os.environ, clean_env, clear=True):
            settings = load_settings()
        prompt = build_rag_system_prompt(settings, [])

        # Part A — World Audit climate scale & verified 1.21.1 boss biomes
        for term in (
            "temperature_scale: 0.25",
            "1,500-2,500",
            "Nature's Compass",
            "Explorer's Compass",
            "512-block",
            "Cataclysm Boss Eyes",
            "Cataclysm Acropolis (Scylla)",
            "Warm Oceans",
            "Lukewarm Oceans",
            "Deep Lukewarm Oceans",
            "OTBWG Lush Stacks",
            "Sunken City (Leviathan)",
            "Kraken Ship",
            "ocean_offset -0.55",
            "Cursed Pyramid",
            "Burning Arena",
            "Soul Blacksmith",
            "Ruined Citadel",
            "Frosted Prison",
            "Yeti Hideout",
            "Sandworm Nest",
            "Underworld Arena",
            "Dragon Tower",
            "Night Lich",
            "Obsidilith",
            "Frostmaw",
            "Umvuthi",
            "Sculptor",
            "Dark Coven",
            "Willow Swamps",
            "Weeping Witch Forests",
        ):
            self.assertIn(term, prompt, f"Missing World Audit knowledge term in prompt: {term}")

        # Part B — Wave 4 active Combat, Magic, Tech & Co-op QoL roster + exclusions
        for mod_term in (
            "Simply Swords",
            "Scorched Guns Neoforged",
            "Cataclysm: Spellbooks",
            "Ars Additions",
            "Ars Ocultas",
            "Apothic Enchanting",
            "NO Apotheosis affix loot",
            "Iron's Gems 'n Jewelry",
            "Reliquified Artifacts",
            "Reliquary Reincarnations",
            "Silent Gear Metalworks",
            "Not Enough Trials",
            "Powah!",
            "Functional Storage",
            "Flux Networks",
            "Compact Machines",
            "Torchmaster",
            "Trading Post",
            "Visual Workbench",
            "Easy Magic",
            "Ping Wheel",
            "Horseman",
            "Simple Voice Chat",
            "Corpse x Curios API Compat",
            "Nature's Aura",
            "EvilCraft",
            "Enigmatic Legacy+",
            "Nyf's Spiders",
            "Visuality",
            "Citadel",
            "ThreadTweak",
            "Create: Sky",
            "Christmas mods",
        ):
            self.assertIn(mod_term, prompt, f"Missing Wave 4 roster/exclusion term in prompt: {mod_term}")

    def test_default_model_is_gemini_35_flash_lite_and_prompt_includes_synota_2_0(self) -> None:
        clean_env = {
            k: v
            for k, v in os.environ.items()
            if k not in {"UPSTREAM_MODEL", "SYNOTA_ORACLE_MODEL"}
        }
        with mock.patch.dict(os.environ, clean_env, clear=True):
            settings = load_settings()
        self.assertEqual(DEFAULT_UPSTREAM_MODEL, "gemini-3.5-flash-lite")
        self.assertEqual(settings.upstream_model, "gemini-3.5-flash-lite")
        self.assertFalse(settings.enable_mushroom_kingdom_immersion)
        prompt = build_rag_system_prompt(settings, [])
        self.assertIn("Verity", prompt)
        self.assertIn("Minecraft 1.21.1 NeoForge", prompt)
        for feature in (
            "Voxy",
            "Bliss Shaders",
            "Oritech",
            "Productive Metalworks",
            "Refined Storage 2",
            "Modern Industrialization",
            "Just Dire Things",
            "Trial Chambers",
            "Mace",
        ):
            self.assertIn(feature, prompt)

    def test_indexes_mc_1_21_1_singular_datapack_paths(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            recipe_file = root / "pack" / "kubejs" / "data" / "synota" / "recipe" / "oritech_alloy_core.json"
            recipe_file.parent.mkdir(parents=True, exist_ok=True)
            recipe_file.write_text(
                json.dumps(
                    {
                        "type": "minecraft:crafting_shaped",
                        "key": {
                            "A": {"item": "oritech:adamant_ingot"},
                            "B": {"tag": "c:ingots/steel"},
                        },
                        "result": {"id": "synota:tech_proof_t2", "count": 1},
                    }
                ),
                encoding="utf-8",
            )

            loot_file = root / "pack" / "kubejs" / "data" / "synota" / "loot_table" / "chests" / "trial_vault_bonus.json"
            loot_file.parent.mkdir(parents=True, exist_ok=True)
            loot_file.write_text(
                json.dumps(
                    {
                        "pools": [
                            {
                                "entries": [
                                    {"type": "minecraft:item", "name": "minecraft:heavy_core"},
                                    {"type": "minecraft:item", "name": "justdirethings:ferricore_ingot"},
                                ]
                            }
                        ]
                    }
                ),
                encoding="utf-8",
            )

            tag_file = root / "pack" / "kubejs" / "data" / "synota" / "tags" / "item" / "tier_2_tech.json"
            tag_file.parent.mkdir(parents=True, exist_ok=True)
            tag_file.write_text(
                json.dumps(
                    {
                        "replace": False,
                        "values": [
                            "productivemetalworks:foundry_controller",
                            "oritech:pulverizer_block",
                            "modern_industrialization:steam_blast_furnace",
                        ],
                    }
                ),
                encoding="utf-8",
            )

            report = build_knowledge_chunks(root)
            self.assertEqual(report.counts_by_category.get("datapack", 0), 3)
            retriever = HybridRagRetriever(report.chunks)

            r_hits = retriever.search("How do I craft synota:tech_proof_t2 with oritech:adamant_ingot?")
            self.assertTrue(r_hits)
            self.assertIn("oritech:adamant_ingot", r_hits[0].chunk.text)
            self.assertIn("synota:tech_proof_t2", r_hits[0].chunk.text)

            l_hits = retriever.search("What drops in synota:chests/trial_vault_bonus loot table?")
            self.assertTrue(l_hits)
            self.assertIn("minecraft:heavy_core", l_hits[0].chunk.text)

            t_hits = retriever.search("What items are in #synota:tier_2_tech tag?")
            self.assertTrue(t_hits)
            self.assertIn("productivemetalworks:foundry_controller", t_hits[0].chunk.text)

    def test_wave6b_indexes_modpack_guide_kb_and_excludes_qa_and_world_audits(self) -> None:
        # 1. Exclusion predicate strictly rejects both wave6_qa_audit.md and world_audit_1201_to_1211.md
        self.assertTrue(is_excluded_doc(Path("docs/handoffs/wave6_qa_audit.md")))
        self.assertTrue(is_excluded_doc(Path("docs/handoffs/WAVE7_QA_AUDIT.md")))
        self.assertTrue(is_excluded_doc(Path("docs/handoffs/wave9_balance_audit.md")))
        self.assertTrue(is_excluded_doc(Path("docs/handoffs/world_audit_1201_to_1211.md")))
        self.assertFalse(is_excluded_doc(Path("docs/MODPACK_GUIDE_AND_VERITY_KB.md")))

        # 2. Live repo index MUST contain freshly auto-generated MODPACK_GUIDE_AND_VERITY_KB.md
        kb_chunks = [c for c in self.report.chunks if "MODPACK_GUIDE_AND_VERITY_KB.md" in c.source]
        self.assertGreater(len(kb_chunks), 0, "Expected docs/MODPACK_GUIDE_AND_VERITY_KB.md to be indexed")
        kb_combined = "\n".join(c.text for c in kb_chunks)
        self.assertIn("NeoForge", kb_combined)
        self.assertIn("1.21.1", kb_combined)
        self.assertIn("Synota 2.0", kb_combined)

        # 3. Live repo index MUST contain ZERO chunks from wave6_qa_audit.md or world_audit_1201_to_1211.md
        for chunk in self.report.chunks:
            src_file_lower = chunk.source.split(" (", 1)[0].lower()
            self.assertNotIn("wave6_qa_audit", src_file_lower)
            self.assertNotIn("qa_audit", src_file_lower)
            self.assertNotIn("world_audit", src_file_lower)

        # 4. Synthetic temp repo verifies MODPACK_GUIDE_AND_VERITY_KB.md is indexed while both audit docs yield 0 chunks
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            docs_dir = root / "docs"
            handoffs = docs_dir / "handoffs"
            handoffs.mkdir(parents=True, exist_ok=True)
            (docs_dir / "MODPACK_GUIDE_AND_VERITY_KB.md").write_text(
                "# Synota 2.0 Player Guide & Verity KB\n\n"
                "## Progression\nSoft-Loot Gear Locking uses AStages and synota_core across Tiers 0 to 5.\n",
                encoding="utf-8",
            )
            (handoffs / "wave6_qa_audit.md").write_text(
                "# Wave 6 QA Audit\n\n"
                "INTERNAL_QA_EXPLOIT_SENTINEL: raw_dropped_mod_table_xyz and unpatched_carryon_audit_row.\n" * 4,
                encoding="utf-8",
            )
            (handoffs / "world_audit_1201_to_1211.md").write_text(
                "# World Audit 1.20.1 to 1.21.1\n\n"
                "INTERNAL_WORLD_AUDIT_SENTINEL: terramity, skarrier_mobs, fromthefog.\n" * 4,
                encoding="utf-8",
            )
            synth = build_knowledge_chunks(root)
            self.assertGreater(synth.counts_by_category.get("docs", 0), 0)
            combined = "\n".join(c.text for c in synth.chunks)
            self.assertIn("Soft-Loot Gear Locking", combined)
            self.assertNotIn("INTERNAL_QA_EXPLOIT_SENTINEL", combined)
            self.assertNotIn("INTERNAL_WORLD_AUDIT_SENTINEL", combined)
            self.assertNotIn("wave6_qa_audit", "\n".join(c.source for c in synth.chunks).lower())

    def test_wave6b_live_progression_boss_checklist_held_lock_and_next_quests(self) -> None:
        clean_env = {
            k: v
            for k, v in os.environ.items()
            if k not in {"PERSONALITY_MODE", "SYNOTA_ORACLE_PERSONALITY_MODE"}
        }
        with mock.patch.dict(os.environ, clean_env, clear=True):
            settings = load_settings()

        prompt = build_rag_system_prompt(settings, [])
        for term in (
            "LIVE PROGRESSION, BOSSES, LOCKS & NEXT QUESTS",
            "player.progression",
            "boss_checklist",
            "next_quests",
            "held_item_lock",
            "target_lock",
            "how_to_unlock",
            "remaining_bosses",
        ):
            self.assertIn(term, prompt, f"Missing Wave 6B progression grounding term in prompt: {term}")

        # 1. Vague voice/chat lock query boosted by structured held_item_lock retrieves Tier 2 / Frontier gate info
        lock_hits = self.retriever.search(
            "Why can't I fire this right now?",
            world_context={
                "player": {
                    "progression": {
                        "party_tier": 1,
                        "party_tier_name": "Tier 1: The Frontier & Forges",
                        "tech_tier": 1,
                        "magic_tier": 0,
                    },
                    "mainhand": {"id": "scguns:brass_mask", "name": "Brass Mask"},
                },
                "held_item_lock": {
                    "hand": "mainhand",
                    "item": "scguns:musket",
                    "display_name": "Musket",
                    "required_tier": 2,
                    "stage": "tier_2_sky_and_steel",
                    "current_tier": 1,
                    "how_to_unlock": "Defeat a Tier 1 Frontier Guardian (Ferrous Wroughtnaut, Frostmaw, Umvuthi, or Void Blossom) and claim synota:frontier_boss_trophy.",
                },
            },
        )
        self.assertTrue(lock_hits)
        lock_text = "\n".join(h.chunk.text for h in lock_hits[:5])
        self.assertIn("frontier_boss_trophy", lock_text)

        # 2. Vague "What boss should we fight next?" query boosted by live boss_checklist & next_quests
        boss_hits = self.retriever.search(
            "What boss should we fight next to unlock the next tier?",
            world_context={
                "player": {
                    "progression": {
                        "party_tier": 2,
                        "party_tier_name": "Tier 2: Sky & Steel",
                        "tech_tier": 2,
                        "magic_tier": 1,
                        "boss_checklist": {
                            "slain": ["Tier 1 Frontier Guardian (boss_t1_frontier_slain)"],
                            "next_tier": 3,
                            "next_tier_name": "Tier 3: Scorched Depths",
                            "next_stage": "tier_3_scorched_depths",
                            "remaining_bosses": ["Aether Sun Spirit (Aether Gold Dungeon)"],
                            "unlock_requirement": "Defeat the Aether Sun Spirit for synota:sun_spirit_trophy.",
                        },
                        "next_quests": {
                            "chapter": "Tier 2: Sky & Steel",
                            "completed": 10,
                            "total": 34,
                            "available": ["Conquer the Aether Sun Spirit", "Tech II: Industrial Alloy Seal"],
                        },
                    }
                }
            },
        )
        self.assertTrue(boss_hits)
        boss_text = "\n".join(h.chunk.text for h in boss_hits[:5])
        self.assertIn("sun_spirit_trophy", boss_text)
        self.assertIn("tier_3_scorched_depths", boss_text)


class TestVerityVoiceCodec(unittest.TestCase):
    def test_prepare_for_speech_cleans_markdown_and_ids(self) -> None:
        raw = "**Ooh!** Move your `tconstruct:smeltery_controller` off the corner:\n- Add a `tconstruct:seared_fuel_tank` -> fill with Lava"
        spoken = prepare_for_speech(raw, max_chars=300)
        self.assertNotIn("**", spoken)
        self.assertNotIn("`", spoken)
        self.assertNotIn("tconstruct:", spoken)
        self.assertIn("smeltery controller", spoken)
        self.assertIn("seared fuel tank", spoken)
        self.assertIn("to fill with Lava", spoken)

    def test_ulaw_and_wav_roundtrip(self) -> None:
        samples = [0, 1000, -1000, 12000, -12000, 28000, -28000] * 100
        ulaw = samples_to_ulaw16k(samples, TARGET_SAMPLE_RATE)
        self.assertEqual(len(ulaw), len(samples))
        for orig, enc in zip(samples[:7], ulaw[:7]):
            dec = _ulaw_byte_to_linear(enc)
            # ITU-T G.711 µ-law preserves sign and magnitude within ~4% quantization tolerance
            self.assertLessEqual(abs(dec - orig), max(128, int(abs(orig) * 0.08)))

        wav_bytes = samples_to_wav16k(samples, 24000)
        self.assertEqual(wav_bytes[:4], b"RIFF")
        parsed, rate = parse_wav_to_mono_pcm16(wav_bytes)
        self.assertEqual(rate, TARGET_SAMPLE_RATE)
        self.assertGreater(len(parsed), 0)
        self.assertEqual(_linear_to_ulaw_byte(0), _linear_to_ulaw_byte(0))

    def test_wave6_calm_male_voice_defaults_and_groq_orpheus(self) -> None:
        base_clean = {
            k: v
            for k, v in os.environ.items()
            if not k.startswith(("TTS_", "SYNOTA_ORACLE_TTS_", "PERSONALITY_MODE", "SYNOTA_ORACLE_PERSONALITY_MODE"))
        }
        # Out-of-the-box default is Groq Orpheus (daniel)
        with mock.patch.dict(os.environ, base_clean, clear=True):
            s_default = load_settings()
        self.assertEqual(DEFAULT_TTS_PROVIDER, "groq")
        self.assertEqual(s_default.tts_provider, "groq")
        self.assertEqual(s_default.tts_base_url, "https://api.groq.com/openai/v1/audio/speech")
        self.assertEqual(s_default.tts_model, DEFAULT_GROQ_TTS_MODEL)
        self.assertEqual(s_default.tts_voice, DEFAULT_GROQ_TTS_VOICE)
        self.assertEqual(s_default.tts_model, "canopylabs/orpheus-v1-english")
        self.assertEqual(s_default.tts_voice, "daniel")
        self.assertEqual(DEFAULT_PERSONALITY_MODE, "verity")
        self.assertEqual(s_default.personality_mode, "verity")
        self.assertTrue({"daniel", "austin", "troy", "autumn", "diana", "hannah"}.issubset(GROQ_ORPHEUS_VOICES))

        with mock.patch.dict(os.environ, {**base_clean, "TTS_PROVIDER": "gemini"}, clear=True):
            s_gemini = load_settings()
        self.assertEqual(DEFAULT_GEMINI_TTS_VOICE, "Charon")
        self.assertEqual(s_gemini.tts_provider, "gemini")
        self.assertEqual(s_gemini.tts_voice, "Charon")

        with mock.patch.dict(os.environ, {**base_clean, "TTS_PROVIDER": "kokoro"}, clear=True):
            s_kokoro = load_settings()
        self.assertEqual(s_kokoro.tts_provider, "openai")
        self.assertEqual(s_kokoro.tts_voice, DEFAULT_KOKORO_TTS_VOICE)
        self.assertEqual(s_kokoro.tts_voice, "am_fenrir")

        with mock.patch.dict(os.environ, {**base_clean, "TTS_PROVIDER": "cartesia"}, clear=True):
            s_cartesia = load_settings()
        self.assertEqual(s_cartesia.tts_model, DEFAULT_CARTESIA_TTS_MODEL)
        self.assertEqual(s_cartesia.tts_model, "sonic-3.5")

    def test_wave6_verity_reply_parser_strips_tags_markdown_and_emojis(self) -> None:
        raw = "[serious] Your **Smeltery Controller** is on a corner 🙂. Move it to a flat wall. [action:remember:base=120, 68, -340] [action:stay]"
        expr, clean, actions = parse_verity_reply(raw)
        self.assertEqual(expr, "serious")
        self.assertNotIn("[serious]", clean)
        self.assertNotIn("[action:", clean)
        self.assertNotIn("**", clean)
        self.assertNotIn("🙂", clean)
        self.assertIn("Your Smeltery Controller is on a corner", clean)
        self.assertEqual(actions, ["remember:base=120, 68, -340", "stay"])

        spoken = prepare_for_speech("[happy] Glad you asked. [action:follow]", max_chars=200)
        self.assertEqual(spoken, "Glad you asked.")

    def test_wave6_personality_modes_enforce_dialogue_only_safety(self) -> None:
        clean_env = {k: v for k, v in os.environ.items() if k not in {"PERSONALITY_MODE", "SYNOTA_ORACLE_PERSONALITY_MODE"}}
        with mock.patch.dict(os.environ, clean_env, clear=True):
            settings = load_settings()

        verity_prompt = build_rag_system_prompt(settings, [], personality_mode_override="verity")
        self.assertIn("[happy]", verity_prompt)
        self.assertIn("[neutral]", verity_prompt)
        self.assertIn("[serious]", verity_prompt)
        self.assertIn("[action:follow]", verity_prompt)
        self.assertIn("in_bag_muffled", verity_prompt)
        self.assertIn("STRICT SAFETY BOUNDARY", verity_prompt)

        friendly_prompt = build_rag_system_prompt(settings, [], personality_mode_override="friendly")
        self.assertIn("zero eerie remarks", friendly_prompt)
        self.assertIn("[happy]", friendly_prompt)

    def test_wave7_cross_provider_tts_key_collision_guard(self) -> None:
        self.assertTrue(is_key_mismatched_for_provider("gemini", "https://generativelanguage.googleapis.com/v1beta", "gsk_test123"))
        self.assertTrue(is_key_mismatched_for_provider("groq", "https://api.groq.com/openai/v1/audio/speech", "AIzaTest123"))
        self.assertTrue(is_key_mismatched_for_provider("groq", "https://api.groq.com/openai/v1/audio/speech", "AQ.ATest123"))
        self.assertFalse(is_key_mismatched_for_provider("groq", "https://api.groq.com/openai/v1/audio/speech", "gsk_valid123"))
        self.assertFalse(is_key_mismatched_for_provider("gemini", "https://generativelanguage.googleapis.com/v1beta", "AQ.AValid123"))

        env_gemini_with_groq_tts_key = {
            "UPSTREAM_BASE_URL": "https://generativelanguage.googleapis.com/v1beta/openai",
            "UPSTREAM_API_KEY": "AQ.A_dummy",
            "TTS_PROVIDER": "gemini",
            "TTS_API_KEY": "gsk_dummy",
        }
        with mock.patch.dict(os.environ, env_gemini_with_groq_tts_key, clear=True):
            s = load_settings()
        self.assertEqual(s.tts_provider, "gemini")
        self.assertEqual(s.tts_api_key, "AQ.A_dummy")
        self.assertTrue(s.tts_ready)

        env_groq_with_google_tts_key = {
            "UPSTREAM_BASE_URL": "https://generativelanguage.googleapis.com/v1beta/openai",
            "UPSTREAM_API_KEY": "AQ.A_dummy",
            "TTS_PROVIDER": "groq",
            "TTS_API_KEY": "AIza_dummy",
        }
        with mock.patch.dict(os.environ, env_groq_with_google_tts_key, clear=True):
            s2 = load_settings()
        self.assertEqual(s2.tts_provider, "groq")
        self.assertEqual(s2.tts_api_key, "")
        self.assertFalse(s2.tts_ready)

    def test_wave7_mushroom_kingdom_immersion_guarded_by_default_and_reenableable(self) -> None:
        clean_env = {
            k: v
            for k, v in os.environ.items()
            if k not in {
                "PERSONALITY_MODE",
                "SYNOTA_ORACLE_PERSONALITY_MODE",
                "ENABLE_MUSHROOM_KINGDOM_IMMERSION",
                "SYNOTA_ORACLE_ENABLE_MUSHROOM_KINGDOM_IMMERSION",
            }
        }
        sm64_ctx = {
            "world_mode": "mushroom_kingdom",
            "mushroom_kingdom": {
                "area": "Tower of the Wing Cap",
                "power_stars": "4/10",
                "coins": 42,
                "red_coins": "5/8",
                "wing_cap_unlocked": True,
                "cannons_unlocked": True,
            },
        }

        # Disabled by default in Synota 2.0 (NeoForge 1.21.1): never activates Mushroom Kingdom roleplay
        with mock.patch.dict(os.environ, clean_env, clear=True):
            default_settings = load_settings()
        self.assertFalse(default_settings.enable_mushroom_kingdom_immersion)
        self.assertFalse(is_mushroom_kingdom_context(sm64_ctx, enabled=default_settings.enable_mushroom_kingdom_immersion))
        default_prompt = build_rag_system_prompt(default_settings, [], world_context=sm64_ctx)
        self.assertIn("HARD MODPACK LAWS", default_prompt)
        self.assertIn("Minecraft 1.21.1 NeoForge", default_prompt)

        # Cleanly re-enableable via ENABLE_MUSHROOM_KINGDOM_IMMERSION=true when Mario 64 returns
        with mock.patch.dict(os.environ, {**clean_env, "ENABLE_MUSHROOM_KINGDOM_IMMERSION": "true"}, clear=True):
            enabled_settings = load_settings()
        self.assertTrue(enabled_settings.enable_mushroom_kingdom_immersion)
        self.assertTrue(is_mushroom_kingdom_context(sm64_ctx, enabled=True))
        self.assertFalse(is_mushroom_kingdom_context({"player": {"dimension": "minecraft:overworld"}}, enabled=True))

        prompt = build_rag_system_prompt(enabled_settings, [], world_context=sm64_ctx)
        self.assertIn("Mushroom Kingdom", prompt)
        self.assertIn("Peach's Castle Grand Lobby", prompt)
        self.assertIn("Sun Carpet", prompt)
        self.assertIn("Tower of the Wing Cap", prompt)
        self.assertIn("Red Wing Cap Switch", prompt)
        self.assertIn("Toad's Castle Secret Star", prompt)
        self.assertIn("Koopa the Quick", prompt)
        self.assertIn("Pink Bob-omb Buddies", prompt)
        self.assertIn("Blue Coin Switch", prompt)
        self.assertIn("100-Coin Power Star", prompt)
        self.assertIn("King Bob-omb", prompt)
        self.assertIn("Chain Chomp", prompt)
        self.assertIn("8 Red Coins", prompt)
        self.assertIn("out of 10", prompt)
        self.assertNotIn("HARD MODPACK LAWS", prompt)
        self.assertNotIn("VERIFIED MODPACK KNOWLEDGE EXCERPTS", prompt)

    def test_wave8_overworld_prompt_includes_jei_tier_search_tip(self) -> None:
        clean_env = {k: v for k, v in os.environ.items() if k not in {"PERSONALITY_MODE", "SYNOTA_ORACLE_PERSONALITY_MODE"}}
        with mock.patch.dict(os.environ, clean_env, clear=True):
            settings = load_settings()

        overworld_prompt = build_rag_system_prompt(
            settings,
            [],
            world_context={"player": {"dimension": "minecraft:overworld"}},
        )
        self.assertIn("JEI TIER SEARCH", overworld_prompt)
        self.assertIn("tier 1 through tier 5", overworld_prompt)
        self.assertIn("$tier_1 through $tier_5", overworld_prompt)

    def test_wave5_prompt_includes_brewin_voice_chat_and_ptt_voice_queries(self) -> None:
        clean_env = {k: v for k, v in os.environ.items() if k not in {"PERSONALITY_MODE", "SYNOTA_ORACLE_PERSONALITY_MODE"}}
        with mock.patch.dict(os.environ, clean_env, clear=True):
            settings = load_settings()
        prompt = build_rag_system_prompt(settings, [])
        for term in (
            "Brewin' and Chewin'",
            "Hands-On Delight",
            "Easy Anvils",
            "Voice Chat Interaction",
            "Sculk Sensors",
            "Universal Bone Meal",
            "Animal Feeding Trough",
            "Comfortable Campfires",
            "Item Descriptions",
            "PUSH-TO-TALK VOICE QUERIES",
            "Right Bracket",
        ):
            self.assertIn(term, prompt, f"Missing Wave 5 term in system prompt: {term}")


class _FakeHttpResponse:
    def __init__(self, status_code: int, payload: dict) -> None:
        self.status_code = status_code
        self._payload = payload
        self.text = json.dumps(payload)
        self.request = None

    def json(self) -> dict:
        return self._payload


class _RecordingAsyncClient:
    def __init__(self, response: _FakeHttpResponse) -> None:
        self.response = response
        self.calls: list[dict] = []

    async def post(self, url: str, **kwargs) -> _FakeHttpResponse:
        self.calls.append({"url": url, **kwargs})
        return self.response


class TestPushToTalkSpeechToText(unittest.TestCase):
    @staticmethod
    def _make_tone_wav(duration_sec: float = 1.0, amplitude: int = 8000, sample_rate: int = 16000) -> bytes:
        count = max(1, int(round(duration_sec * sample_rate)))
        samples = [
            int(amplitude * math.sin(2.0 * math.pi * 440.0 * i / sample_rate))
            for i in range(count)
        ]
        return samples_to_wav16k(samples, sample_rate)

    def test_stt_config_auto_inherits_gemini_openai_and_groq_keys(self) -> None:
        # 1. Default Gemini brain -> STT_PROVIDER=auto resolves to gemini and inherits UPSTREAM_API_KEY
        env_gemini = {
            "UPSTREAM_BASE_URL": "https://generativelanguage.googleapis.com/v1beta/openai",
            "UPSTREAM_MODEL": "gemini-3.5-flash-lite",
            "UPSTREAM_API_KEY": "AQ.A_dummy",
        }
        with mock.patch.dict(os.environ, env_gemini, clear=True):
            s = load_settings()
        self.assertTrue(s.stt_enabled)
        self.assertEqual(s.stt_provider, "gemini")
        self.assertEqual(s.stt_model, "gemini-3.5-flash-lite")
        self.assertEqual(s.stt_api_key, "AQ.A_dummy")
        self.assertEqual(s.stt_max_seconds, 15)
        self.assertTrue(s.stt_ready)

        # 2. OpenAI brain -> STT_PROVIDER=auto resolves to openai whisper-1 and inherits UPSTREAM_API_KEY
        env_openai = {
            "UPSTREAM_BASE_URL": "https://api.openai.com/v1",
            "UPSTREAM_MODEL": "gpt-4o-mini",
            "UPSTREAM_API_KEY": "sk-dummy",
        }
        with mock.patch.dict(os.environ, env_openai, clear=True):
            s2 = load_settings()
        self.assertEqual(s2.stt_provider, "openai")
        self.assertEqual(s2.stt_model, "whisper-1")
        self.assertTrue(s2.stt_base_url.endswith("/audio/transcriptions"))
        self.assertEqual(s2.stt_api_key, "sk-dummy")
        self.assertTrue(s2.stt_ready)

        # 3. Explicitly disabling STT sets stt_ready=False
        with mock.patch.dict(os.environ, {**env_gemini, "STT_ENABLED": "false"}, clear=True):
            s3 = load_settings()
        self.assertFalse(s3.stt_enabled)
        self.assertFalse(s3.stt_ready)

    def test_empty_silent_too_short_and_oversized_audio_rejected_before_api_call(self) -> None:
        # Too short (< 0.25s)
        short_wav = self._make_tone_wav(duration_sec=0.1, amplitude=6000)
        with self.assertRaises(SttValidationError):
            validate_and_measure_wav(short_wav, max_seconds=15)

        # Silent audio (all zeros for 1s)
        silent_wav = samples_to_wav16k([0] * 16000, 16000)
        with self.assertRaises(SttValidationError):
            validate_and_measure_wav(silent_wav, max_seconds=15)

        # Too long (> max_seconds + 1s)
        long_wav = self._make_tone_wav(duration_sec=17.0, amplitude=4000)
        with self.assertRaises(SttValidationError):
            validate_and_measure_wav(long_wav, max_seconds=15)

        # Silence / blank transcript markers clean to empty string
        for marker in ("", "   ", "[silence]", "(BLANK AUDIO)", "[inaudible]", '""'):
            self.assertEqual(clean_transcript(marker), "")

    def test_gemini_and_openai_stt_transcription_and_empty_transcript_guard(self) -> None:
        tone_wav = self._make_tone_wav(duration_sec=0.8, amplitude=9000)

        # 1. Gemini multimodal audio transcription
        env_gemini = {
            "UPSTREAM_BASE_URL": "https://generativelanguage.googleapis.com/v1beta/openai",
            "UPSTREAM_MODEL": "gemini-3.5-flash-lite",
            "UPSTREAM_API_KEY": "AQ.A_dummy",
        }
        with mock.patch.dict(os.environ, env_gemini, clear=True):
            s_gem = load_settings()

        gem_client = _RecordingAsyncClient(
            _FakeHttpResponse(
                200,
                {"candidates": [{"content": {"parts": [{"text": "Why isn't my Powah reactor running?"}]}}]},
            )
        )
        res = asyncio.run(transcribe_wav_audio(gem_client, s_gem, tone_wav))
        self.assertEqual(res.transcript, "Why isn't my Powah reactor running?")
        self.assertEqual(res.provider, "gemini")
        self.assertEqual(len(gem_client.calls), 1)
        sent = gem_client.calls[0]
        self.assertIn(":generateContent", sent["url"])
        self.assertEqual(sent["headers"]["x-goog-api-key"], "AQ.A_dummy")
        inline = sent["json"]["contents"][0]["parts"][1]["inlineData"]
        self.assertEqual(inline["mimeType"], "audio/wav")
        self.assertEqual(base64.b64decode(inline["data"]), tone_wav)

        # 2. Gemini returning silence marker rejects gracefully without burning LLM tokens
        silent_resp_client = _RecordingAsyncClient(
            _FakeHttpResponse(200, {"candidates": [{"content": {"parts": [{"text": "[silence]"}]}}]})
        )
        with self.assertRaises(SttValidationError):
            asyncio.run(transcribe_wav_audio(silent_resp_client, s_gem, tone_wav))

        # 3. OpenAI Whisper multipart /audio/transcriptions
        env_openai = {
            "UPSTREAM_BASE_URL": "https://api.openai.com/v1",
            "UPSTREAM_MODEL": "gpt-4o-mini",
            "UPSTREAM_API_KEY": "sk-dummy",
        }
        with mock.patch.dict(os.environ, env_openai, clear=True):
            s_oai = load_settings()
        oai_client = _RecordingAsyncClient(_FakeHttpResponse(200, {"text": "How do I cool a Brewin and Chewin keg?"}))
        res_oai = asyncio.run(transcribe_wav_audio(oai_client, s_oai, tone_wav))
        self.assertEqual(res_oai.transcript, "How do I cool a Brewin and Chewin keg?")
        self.assertEqual(res_oai.provider, "openai")
        self.assertTrue(oai_client.calls[0]["url"].endswith("/audio/transcriptions"))
        self.assertEqual(oai_client.calls[0]["data"]["model"], "whisper-1")
        self.assertEqual(oai_client.calls[0]["files"]["file"][1], tone_wav)

    def test_runtime_env_file_overrides_stale_container_env_and_reports_tts_status(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            env_path = Path(tmpdir) / "runtime.env"
            env_path.write_text(
                "\n".join(
                    [
                        "UPSTREAM_API_KEY=AIzaDummyGeminiKey123",
                        "TTS_PROVIDER=groq",
                        "TTS_VOICE=daniel",
                        "TTS_API_KEY=",
                    ]
                )
                + "\n",
                encoding="utf-8",
            )
            stale_env = {
                "ORACLE_ENV_FILE": str(env_path),
                "UPSTREAM_API_KEY": "",
                "TTS_PROVIDER": "groq",
                "TTS_API_KEY": "",
            }
            with mock.patch.dict(os.environ, stale_env, clear=True):
                s1 = load_settings()
                self.assertEqual(s1.upstream_api_key, "AIzaDummyGeminiKey123")
                self.assertFalse(s1.tts_ready)
                self.assertEqual(s1.tts_status, "missing_tts_api_key_for_groq")

                # Update mounted .env on disk without changing container os.environ (simulates restart/reindex)
                env_path.write_text(
                    "\n".join(
                        [
                            "UPSTREAM_API_KEY=AIzaDummyGeminiKey123",
                            "TTS_PROVIDER=groq",
                            "TTS_VOICE=daniel",
                            "TTS_API_KEY=gsk_DummyGroqKey456",
                        ]
                    )
                    + "\n",
                    encoding="utf-8",
                )
                s2 = load_settings()
                self.assertTrue(s2.tts_ready)
                self.assertEqual(s2.tts_status, "ready")
                self.assertEqual(s2.tts_api_key, "gsk_DummyGroqKey456")

                # Verify mismatched Gemini key in Groq TTS slot is clearly diagnosed
                env_path.write_text(
                    "\n".join(
                        [
                            "UPSTREAM_API_KEY=AIzaDummyGeminiKey123",
                            "TTS_PROVIDER=groq",
                            "TTS_API_KEY=AIzaWrongProviderKey",
                        ]
                    )
                    + "\n",
                    encoding="utf-8",
                )
                s3 = load_settings()
                self.assertFalse(s3.tts_ready)
                self.assertEqual(s3.tts_status, "key_mismatched_for_groq")


class TestVerityEasterEggsAndExpressiveVoice(unittest.TestCase):
    def test_capital_of_france_and_cow_easter_eggs_match_and_load_audio(self) -> None:
        for q in (
            "What's the capital of France?",
            "what is the capital of france",
            "whats france's capital",
            "Hey Verity, do you know the capitol of France?",
            "What is the French capital?",
            "capital of France",
        ):
            egg = match_easter_egg(q)
            self.assertEqual(egg, CAPITAL_OF_FRANCE_EGG, f"Expected France easter egg for {q!r}")
            self.assertEqual(egg.answer, "Oh oui oui oui! It is Paris!")
            self.assertEqual(egg.expression, "happy")

        for q in (
            "What does the cow say?",
            "what does a cow say",
            "what do cows say?",
            "What sound does a cow make?",
            "what noise does the cow make",
            "How does a cow go?",
            "Hey Verity, tell me what the cow says!",
            "Do you speak cow?",
        ):
            egg = match_easter_egg(q)
            self.assertEqual(egg, COW_SAYS_EGG, f"Expected cow easter egg for {q!r}")
            self.assertEqual(egg.answer, "Oh moo moo moo! I speak that too!")
            self.assertEqual(egg.expression, "happy")

        # Gameplay & unrelated questions must NEVER false-trigger easter eggs
        for non_q in (
            "How do I breed cows?",
            "What does a cow drop?",
            "How do I milk a cow?",
            "Where do cows spawn?",
            "How do I make a cow go into my boat?",
            "What's the capital of Germany?",
            "How do I craft French toast?",
            "What does gain mean on my dog?",
        ):
            self.assertIsNone(match_easter_egg(non_q), f"Unexpected easter egg match for {non_q!r}")

        for egg in (CAPITAL_OF_FRANCE_EGG, COW_SAYS_EGG):
            ulaw = load_easter_egg_audio(egg, container="ulaw")
            self.assertIsNotNone(ulaw)
            assert ulaw is not None
            self.assertEqual(ulaw.encoding, "ulaw")
            self.assertEqual(ulaw.sample_rate, TARGET_SAMPLE_RATE)
            raw_ulaw = base64.b64decode(ulaw.audio_b64)
            # Clips are ~3.5s-4.0s at 16 kHz (1 byte/sample) -> > 45,000 bytes
            self.assertGreater(len(raw_ulaw), 45_000)

            wav = load_easter_egg_audio(egg, container="wav")
            self.assertIsNotNone(wav)
            assert wav is not None
            self.assertEqual(wav.encoding, "wav")
            self.assertEqual(base64.b64decode(wav.audio_b64)[:4], b"RIFF")

    def test_fish_tts_payload_uses_s21_defaults_expression_cues_and_prosody(self) -> None:
        env = {
            "TTS_PROVIDER": "fish",
            "TTS_VOICE": "8d21b053e2804e2a890e1cf62f267b6f",
            "TTS_API_KEY": "fish_dummy_key",
        }
        with mock.patch.dict(os.environ, env, clear=True):
            s = load_settings()

        self.assertEqual(s.tts_model, DEFAULT_FISH_TTS_MODEL)
        self.assertEqual(s.tts_model, "s2.1-pro-free")
        self.assertAlmostEqual(s.default_temperature, 0.65, places=2)

        model_h, pay_h = build_fish_tts_payload(s, "Hello there!", expression="happy")
        self.assertEqual(model_h, "s2.1-pro-free")
        self.assertTrue(pay_h["text"].startswith("[cheerful"))
        self.assertIn("Hello there!", pay_h["text"])
        self.assertEqual(pay_h["reference_id"], "8d21b053e2804e2a890e1cf62f267b6f")
        self.assertGreaterEqual(pay_h["temperature"], 0.85)
        self.assertAlmostEqual(pay_h["prosody"]["speed"], 1.35, places=2)

        _, pay_s = build_fish_tts_payload(s, "Move it to a flat wall.", expression="serious")
        self.assertIn("sarcastic", pay_s["text"])

        # Legacy s1 model uses parenthetical cue syntax
        _, pay_s1 = build_fish_tts_payload(s, "Test line.", expression="happy", model_override="s1")
        self.assertTrue(pay_s1["text"].startswith("(joyful) "))

    def test_verity_prompt_includes_occasional_sass_and_lively_delivery(self) -> None:
        clean_env = {k: v for k, v in os.environ.items() if k not in {"PERSONALITY_MODE", "SYNOTA_ORACLE_PERSONALITY_MODE"}}
        with mock.patch.dict(os.environ, clean_env, clear=True):
            settings = load_settings()
        prompt = build_rag_system_prompt(settings, [], personality_mode_override="verity")
        self.assertIn("CONTEXT-DRIVEN SASS & TONE CALIBRATION", prompt)
        self.assertIn("ZERO rudeness or snark", prompt)
        self.assertIn("benefit from some exercise", prompt)
        self.assertIn("STRICT SAFETY BOUNDARY", prompt)
        self.assertNotIn("VERITY ADMIN COMMAND MODE", prompt)

    def test_admin_mode_prompt_and_balanced_action_parsing(self) -> None:
        clean_env = {k: v for k, v in os.environ.items() if k not in {"PERSONALITY_MODE", "SYNOTA_ORACLE_PERSONALITY_MODE"}}
        with mock.patch.dict(os.environ, clean_env, clear=True):
            settings = load_settings()

        # Standard mode must omit admin command instructions and filter out admin actions
        std_prompt = build_rag_system_prompt(settings, [], admin_mode=False)
        self.assertNotIn("VERITY ADMIN COMMAND MODE", std_prompt)

        # Admin mode includes orbital strike, swarm spawn, and command execution tools
        admin_prompt = build_rag_system_prompt(settings, [], admin_mode=True)
        self.assertIn("VERITY ADMIN COMMAND MODE", admin_prompt)
        self.assertIn("[action:strike:<target>]", admin_prompt)
        self.assertIn("[action:spawn:<entity_id> <count> <target> [spread]]", admin_prompt)
        self.assertIn("[action:cmd:<command>]", admin_prompt)

        # Balanced-bracket parsing handles nested MC 1.21 selectors & Data Components cleanly
        raw = (
            "[happy] Locking orbital coordinates and preparing your enchanted blade! "
            "[action:strike:120 64 -300] "
            "[action:spawn:minecraft:creeper 100 ShyLove 10] "
            '[action:cmd:give Frankie minecraft:diamond_sword[minecraft:enchantments={levels:{"minecraft:sharpness":5}}] 1] '
            "[action:cmd:effect give @a[distance=..20] minecraft:speed 120 4] "
            "[action:follow]"
        )
        expr, clean, actions = parse_verity_reply(raw, allow_admin_actions=True)
        self.assertEqual(expr, "happy")
        self.assertEqual(clean, "Locking orbital coordinates and preparing your enchanted blade!")
        self.assertEqual(
            actions,
            [
                "strike:120 64 -300",
                "spawn:minecraft:creeper 100 ShyLove 10",
                'cmd:give Frankie minecraft:diamond_sword[minecraft:enchantments={levels:{"minecraft:sharpness":5}}] 1',
                "cmd:effect give @a[distance=..20] minecraft:speed 120 4",
                "follow",
            ],
        )

        # Non-admin parse strips all admin actions while preserving safe companion actions
        expr_std, clean_std, std_actions = parse_verity_reply(raw, allow_admin_actions=False)
        self.assertEqual(expr_std, "happy")
        self.assertEqual(clean_std, "Locking orbital coordinates and preparing your enchanted blade!")
        self.assertEqual(std_actions, ["follow"])


if __name__ == "__main__":
    unittest.main(verbosity=2)
