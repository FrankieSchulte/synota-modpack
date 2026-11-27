from __future__ import annotations

import sys
import unittest
from pathlib import Path

SERVICE_DIR = Path(__file__).resolve().parents[1]
REPO_ROOT = SERVICE_DIR.parent
if str(SERVICE_DIR) not in sys.path:
    sys.path.insert(0, str(SERVICE_DIR))

from app.indexer import build_knowledge_chunks  # noqa: E402
from app.retriever import HybridRagRetriever  # noqa: E402


class TestPackIndexerAndRetriever(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.report = build_knowledge_chunks(REPO_ROOT)
        cls.retriever = HybridRagRetriever(cls.report.chunks)

    def test_indexes_all_four_categories_from_live_repo(self) -> None:
        self.assertGreater(self.report.file_count, 50)
        self.assertGreater(len(self.report.chunks), 100)
        for cat in ("docs", "quests", "kubejs", "shippingbin"):
            self.assertGreater(
                self.report.counts_by_category.get(cat, 0),
                0,
                f"Expected non-zero chunks for category '{cat}'",
            )

    def test_retrieves_tier2_magic_proof_recipe(self) -> None:
        hits = self.retriever.search("How do I craft synota:magic_proof_t2?")
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:4])
        self.assertIn("magic_proof_t2", combined)
        self.assertIn("terrasteel_ingot", combined)

    def test_retrieves_shipping_bin_invar_payout(self) -> None:
        hits = self.retriever.search("How much does thermal:invar_ingot sell for in the shipping bin?")
        self.assertTrue(hits)
        combined = "\n".join(h.chunk.text for h in hits[:4])
        self.assertIn("thermal:invar_ingot", combined)
        self.assertIn("Silver Coin", combined)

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

    def test_snbt_ampersand_unescaped_cleanly(self) -> None:
        quest_chunks = [c for c in self.report.chunks if c.category == "quests"]
        self.assertTrue(quest_chunks)
        for qc in quest_chunks:
            self.assertNotIn("\\\\&", qc.text, f"Raw SNBT escape leaked in {qc.chunk_id}")


if __name__ == "__main__":
    unittest.main(verbosity=2)
