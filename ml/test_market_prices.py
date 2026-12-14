import unittest
from train_market_prices import fit, evaluate, quantile
from import_marketplaces import clean_olx


class MarketPriceTests(unittest.TestCase):
    def test_price_fit_needs_enough_same_model_neighbors(self):
        rows = [dict(brand="Toyota", model="Camry", year=2018, price_kzt=10_000_000+i*100_000)
                for i in range(8)]
        self.assertEqual({}, fit(rows[:7]))
        buckets = fit(rows)
        self.assertEqual(10_350_000, buckets["toyota-camry|2018"]["medianKzt"])
        test = [dict(brand="Unknown", model="Unknown", year=2018, price_kzt=1_000_000)]
        self.assertEqual(1, evaluate(test, buckets)["unavailable"])
        self.assertNotIn("unknown-unknown|2018", buckets)

    def test_percentile_interpolation(self):
        self.assertEqual(15, quantile([10, 20], 0.5))
        self.assertEqual(10, quantile([10], 0.1))

    def test_olx_import_does_not_invent_labels_or_save_contacts(self):
        row = clean_olx(dict(id=1, url="https://www.olx.kz/d/obyavlenie/test.html", title="Товар",
                            description="Телефон +7 (700) 123-45-67", params=[],
                            user={"name":"private"}, contact={"phone":"secret"}, map={"lat":1}))
        self.assertEqual("", row["fraud_label"])
        self.assertEqual("UNLABELED", row["label_status"])
        self.assertNotIn("contact", row)
        self.assertNotIn("user", row)
        self.assertNotIn("map", row)
        self.assertNotIn("123-45-67", row["description"])


if __name__ == "__main__":
    unittest.main()
