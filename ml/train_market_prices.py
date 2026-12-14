"""Fit an empirical car asking-price model; prices are targets, NOT fraud labels."""
import csv
import hashlib
import json
import math
import re
from collections import defaultdict
from pathlib import Path
from statistics import median

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "ml/data/marketplaces/kolesa_unlabeled.csv"
OUTPUT = ROOT / "backend/src/main/resources/ml/car-prices.json"
MIN_SAMPLES = 8


def slug(text):
    return re.sub(r"[^a-zа-яёәғқңөұүһі0-9]+", "-", text.lower()).strip("-")


def quantile(values, q):
    values = sorted(values)
    index = (len(values)-1)*q
    lower = math.floor(index)
    upper = math.ceil(index)
    return values[lower]*(upper-index) + values[upper]*(index-lower) if upper != lower else values[lower]


def fit(rows):
    groups = defaultdict(list)
    for row in rows:
        groups[slug(row["brand"] + " " + row["model"])].append(row)
    buckets = {}
    for name, samples in sorted(groups.items()):
        for year in range(min(r["year"] for r in samples), max(r["year"] for r in samples)+1):
            neighbors = [r for r in samples if abs(r["year"]-year) <= 2]
            if len(neighbors) < MIN_SAMPLES:
                continue
            prices = [r["price_kzt"] for r in neighbors]
            buckets[f"{name}|{year}"] = dict(brand=samples[0]["brand"], model=samples[0]["model"], year=year,
                samples=len(neighbors), minYear=min(r["year"] for r in neighbors), maxYear=max(r["year"] for r in neighbors),
                medianKzt=round(median(prices)), lowerKzt=round(quantile(prices,0.1)), upperKzt=round(quantile(prices,0.9)))
    return buckets


def evaluate(rows, buckets):
    errors, covered = [], 0
    for row in rows:
        bucket = buckets.get(slug(row["brand"]+" "+row["model"])+"|"+str(row["year"]))
        if not bucket:
            continue
        price = row["price_kzt"]
        errors.append(abs(price-bucket["medianKzt"])/price)
        covered += bucket["lowerKzt"] <= price <= bucket["upperKzt"]
    return dict(testRows=len(rows), assessed=len(errors), unavailable=len(rows)-len(errors),
        coverage=len(errors)/len(rows) if rows else 0,
        medianAbsolutePercentageError=median(errors) if errors else None,
        meanAbsolutePercentageError=sum(errors)/len(errors) if errors else None,
        empiricalBandCoverage=covered/len(errors) if errors else None)


def main():
    if not DATA.exists():
        raise ValueError("Run python ml/import_marketplaces.py first")
    with DATA.open(encoding="utf-8", newline="") as stream:
        source = list(csv.DictReader(stream))
    rows = []
    for row in source:
        price, year = int(row["price_kzt"]), int(row["year"])
        if not 100_000 <= price <= 500_000_000:
            continue
        rows.append({**row, "price_kzt":price, "year":year})
    # Unique listing IDs were deduplicated by the importer. Fixed split, no test-based tuning.
    test = [r for r in rows if int(hashlib.sha256(r["id"].encode()).hexdigest(),16)%5 == 0]
    train = [r for r in rows if int(hashlib.sha256(r["id"].encode()).hexdigest(),16)%5 != 0]
    buckets = fit(train)
    report = dict(schemaVersion=1, version="kolesa-price-v1-"+hashlib.sha256(DATA.read_bytes()).hexdigest()[:12],
        algorithm="Conditional empirical median and 10th/90th percentiles, same make/model, year +/-2",
        source="https://www.kaggle.com/datasets/mutashevdarkhan/kolesa-cars-2025", snapshotYear=2025,
        datasetSha256=hashlib.sha256(DATA.read_bytes()).hexdigest(), inputRows=len(source),
        excludedPriceRows=len(source)-len(rows), trainCount=len(train), testCount=len(test),
        minimumSamples=MIN_SAMPLES, metrics=evaluate(test,buckets), buckets=buckets,
        knownModels=sorted({slug(r["brand"]+" "+r["model"]) for r in train}),
        limitation="Исторические цены предложений Kolesa.kz (снимок 2025 года), не цены сделок и не метки мошенничества. "
            "Сравнение учитывает марку, модель и год ±2; не учитывает пробег, комплектацию, состояние и регион. "
            "Низкая цена сама по себе не доказывает мошенничество.")
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(json.dumps(report,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")
    print(json.dumps({k:v for k,v in report.items() if k not in ("buckets","limitation","knownModels")},indent=2))


if __name__ == "__main__":
    main()
