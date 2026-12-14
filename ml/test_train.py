import csv
import tempfile
import unittest
from pathlib import Path

from train import ROOT, features, load_rows, train, vector


class TrainingTests(unittest.TestCase):
    def test_vocabulary_never_uses_test_rows(self):
        rows = load_rows(ROOT / "ml/data/listings.csv")
        for row in rows:
            if row["split"] == "test":
                row["text"] += " unseenholdouttoken"
        idf, _, _ = train(rows)
        self.assertNotIn("unseenholdouttoken", idf)
        self.assertEqual({}, vector("unseenholdouttoken", idf))

    def test_groups_cannot_cross_splits(self):
        rows = load_rows(ROOT / "ml/data/listings.csv")
        next(r for r in rows if r["split"] == "test")["group"] = rows[0]["group"]
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "bad.csv"
            with path.open("w", newline="", encoding="utf-8") as stream:
                writer = csv.DictWriter(stream, fieldnames=list(rows[0]))
                writer.writeheader()
                writer.writerows(rows)
            with self.assertRaisesRegex(ValueError, "cannot cross"):
                load_rows(path)

    def test_russian_kazakh_and_negation(self):
        terms = features("БЕЗ предоплаты! Пәтер, көлік, төлем. Ёлка")
        self.assertIn("без предоплаты", terms)
        self.assertIn("пәтер", terms)
        self.assertIn("елка", terms)


if __name__ == "__main__":
    unittest.main()
