import tempfile
import unittest
from pathlib import Path

from audit_candidates import freeze_test, overlap


class CandidateAuditTest(unittest.TestCase):
    def test_test_mutation_is_rejected_but_training_changes_allowed(self):
        rows = [dict(id="a", split="test", text="original", label="1"),
                dict(id="b", split="train", text="training", label="0")]
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "lock.json"
            freeze_test(rows, path)
            rows[1]["text"] = "new training example"
            freeze_test(rows, path)
            rows[0]["label"] = "0"
            with self.assertRaises(ValueError):
                freeze_test(rows, path)

    def test_shared_source_is_quarantined_even_with_different_text(self):
        candidate = dict(text="новый текст", source_url="https://www.example.kz/article?tracking=1")
        existing = [dict(id="test1", text="другие слова", source_url="https://example.kz/article")]
        self.assertEqual(overlap(candidate, existing), ("shared_source", "test1"))

    def test_near_duplicate_from_another_source_is_quarantined(self):
        candidate = dict(text="Ваша посылка задержана оплатите доставку", source_url="https://a.kz/1")
        existing = [dict(id="train1", text="Ваша посылка задержана оплатите доставку сейчас", source_url="https://b.kz/2")]
        self.assertEqual(overlap(candidate, existing), ("similar_text", "train1"))
