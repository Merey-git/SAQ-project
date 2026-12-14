import unittest
from unittest.mock import patch

from measure_agent import measure, source_split


class AgentMeasurementTest(unittest.TestCase):
    def test_same_source_stays_together(self):
        self.assertEqual(source_split("https://www.test.kz/1/?lang=kk"),
                         source_split("http://test.kz/1#news"))

    @patch("measure_agent.margin", return_value=None)
    @patch("measure_agent.request")
    def test_ambiguous_scores_and_abstentions_are_separate(self, request, _margin):
        request.side_effect = [
            {"http": 200, "body": {"subwordAlert": False, "model": {"score": score}, "warning": warning}}
            for score, warning in [(55, None), (None, {"weight": 90}), (None, None), (60, None), (61, None)]
        ]
        rows = [("probe", label, "ru", "https://test.kz/1") for label in (1, 1, 1, 0, 0)]
        stats = measure(rows, {"n": 5, "weights": {}})
        self.assertEqual(stats["tp"], 2)
        self.assertEqual(stats["dealWarningTP"], 1)
        self.assertEqual(stats["abstainedScam"], 1)
        self.assertEqual(stats["fp"], 2)
        self.assertEqual(stats["dealWarningFP"], 1)
        self.assertEqual(stats["bySourceSplit"][source_split(rows[0][3])]["scam"], 3)
