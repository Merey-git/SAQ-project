import unittest
from train_deals import verify


class DealReviewTests(unittest.TestCase):
    def setUp(self):
        self.sample = dict(schemaVersion=1, listing=dict(title="Телефон", category="GOODS",
                           description="Продаю телефон в отличном состоянии с зарядкой и коробкой.",
                           sourceUrl="https://www.olx.kz/d/obyavlenie/phone-IDabc.html"),
                           review=dict(status="VERIFIED", country="KZ", countryVerified=True,
                           personalDataRemoved=True, language="ru", outcome="не для модели",
                           reviewer="test", evidenceReference="test-file", relatedCaseId="group1",
                           reviewedAt="2026-12-12", label="scam", reportId=1, evidenceKind="documented_incident"))
        self.report = dict(status="CONFIRMED", category="GOODS", moderator={"id": 2},
                           sourceUrl=self.sample["listing"]["sourceUrl"])

    def test_moderation_and_source_required(self):
        row = verify(self.sample, lambda n: self.report)
        self.assertEqual(1, row["label"])
        self.assertNotIn("не для модели", row["text"])
        for change in (dict(status="REJECTED"), dict(status="NEW"), dict(moderator=None),
                       dict(sourceUrl="https://olx.kz/d/obyavlenie/phone-IDother.html")):
            with self.assertRaises(ValueError):
                verify(self.sample, lambda n: self.report | change)

    def test_user_feedback_alone_is_insufficient(self):
        review = self.sample["review"]
        review.update(label="legit", reportId=None, reportedOutcome="completed")
        with self.assertRaises(ValueError):
            verify(self.sample)
        review.update(evidenceKind="completed_transaction")
        self.assertEqual(0, verify(self.sample)["label"])
        review.update(status="PENDING")
        with self.assertRaises(ValueError):
            verify(self.sample)
