import csv
import unittest
from import_kz_data import OUTPUT, exclusion, canonical_url, scrub


class RealDataTests(unittest.TestCase):
    def setUp(self):
        self.row = dict(country="KZ", source_url="https://example.kz/news", evidence="quoted",
                        notes="received message", unit="message", language="ru", label="scam",
                        text="Проверьте сообщение из казахстанского источника.")

    def test_does_not_accept_invented_examples_or_other_countries(self):
        self.assertIsNone(exclusion(self.row))
        for evidence in ("paraphrase", "typical_example", "synthetic"):
            self.assertIsNotNone(exclusion({**self.row, "evidence": evidence}))
        self.assertIsNotNone(exclusion({**self.row, "country": "RU"}))
        self.assertIsNotNone(exclusion({**self.row, "notes": "typical_example from a warning"}))
        self.assertIsNotNone(exclusion({**self.row, "unit": "fragment"}))

    def test_scrubbing_and_source_normalization(self):
        text = scrub("Пишите user@example.kz, +7 (700) 123-45-67, https://example.kz/pay")
        self.assertNotIn("123-45-67", text)
        self.assertNotIn("user@", text)
        self.assertIn("[url]", text)
        self.assertEqual(canonical_url("http://www.example.kz/news/?utm_source=ad#part"),
                         "https://example.kz/news")

    @unittest.skipUnless((OUTPUT / "messages.csv").exists(), "Run importer for real-data checks")
    def test_import_has_no_synthetic_labels_or_group_leakage(self):
        with (OUTPUT / "messages.csv").open(encoding="utf-8", newline="") as stream:
            rows = list(csv.DictReader(stream))
        self.assertTrue(rows)
        train = {r["group"] for r in rows if r["split"] == "train"}
        test = {r["group"] for r in rows if r["split"] == "test"}
        self.assertFalse(train & test)
        self.assertTrue(all(r["country"] == "KZ" and r["source"] == "kz_published_quote" for r in rows))
        with (OUTPUT / "astana_unlabeled.csv").open(encoding="utf-8", newline="") as stream:
            listings = list(csv.DictReader(stream))
        self.assertEqual(18388, len(listings))
        self.assertTrue(all(r["fraud_label"] == "" for r in listings))


if __name__ == "__main__":
    unittest.main()
