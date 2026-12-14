"""Measure combined warnings without persisting message text."""
import csv
import hashlib
import json
from collections import Counter
from audit_candidates import freeze_test
from check_running_agent import request
from import_kz_data import canonical_url
from subwords import margin
from train import ROOT, load_rows


def source_split(source):
    digest = hashlib.sha256(canonical_url(source).encode()).digest()
    return "reserved" if digest[-1] % 2 else "development"


def measure(rows, model):
    counts, languages, partitions = Counter(), {}, {}
    for text, label, language, *source in rows:
        result = request("/messages/check", {"text": text})
        if result["http"] != 200:
            raise RuntimeError(result["http"])
        body = result["body"]
        value = margin(text, model["n"], model["weights"])
        if body["subwordAlert"] != (value is not None and value >= model["threshold"]):
            raise ValueError("Java/Python mismatch")
        score = body["model"].get("score")
        warning = bool(body.get("warning") or body["subwordAlert"])
        flag = warning or (score or 0) >= 50
        buckets = [counts, languages.setdefault(language, Counter())]
        if source:
            split = source_split(source[0])
            buckets.append(partitions.setdefault(split, Counter()))
        for bucket in buckets:
            bucket["scam" if label else "ordinary"] += 1
            if warning or (score or 0) > 60:
                bucket["dealWarningTP" if label else "dealWarningFP"] += 1
            if flag:
                bucket["tp" if label else "fp"] += 1
            elif score is None:
                bucket["abstainedScam" if label else "abstainedOrdinary"] += 1
            else:
                bucket["fn" if label else "tn"] += 1
    result = dict(counts, byLanguage=languages)
    if partitions:
        result["bySourceSplit"] = partitions
    return result


if __name__ == "__main__":
    data = ROOT / "ml/data/review"
    model = json.loads((ROOT / "backend/src/main/resources/ml/subwords.json").read_text(encoding="utf8"))
    rows = load_rows(ROOT / "ml/data/real-kz/messages.csv")
    freeze_test(rows, data / "test-lock.json")
    result = {"heldout": measure([(r["text"], int(r["label"]), r["language"]) for r in rows if r["split"] == "test"], model)}
    if (data / "candidates.csv").exists():
        with (data / "candidates.csv").open(encoding="utf-8-sig", newline="") as handle:
            result["provisional"] = measure([(r["text"], r["provisional_label"] == "scam", r["language"], r["source_url"])
                for r in csv.DictReader(handle) if r["status"] == "pending_source_review"], model)
    result["authoredNeutral"] = measure([(text, False, "combined") for text in [
        "Привет, ты где? Сегодня встретимся?", "Сәлем қалайсың бүгін кездесеміз бе",
        "Сдам квартиру в Алматы на длительный срок", "Я приеду завтра к пяти", "Хорошо, до встречи",
        "Вышли адрес, я уже еду", "Мне нужны размеры дивана, можно замерить?",
        "Могу оплатить при встрече", "Сағат нешеде келесіз?", "Ертең кездесуге бола ма?"]], model)
    (data / "combined-results.json").write_text(json.dumps(result, indent=2), encoding="utf8")
    print(result)
