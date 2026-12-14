"""Collect provisional public KZ quotations for review; never add them to training."""
import csv
import hashlib
import json
from collections import Counter
from pathlib import Path
from urllib.request import Request, urlopen

from import_kz_data import canonical_url, scrub, WORD, UNCERTAIN
from train import evaluate, load_rows

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "ml/data/review"
COMMIT = "85796d387b521ad03f4c3debf4a2e437f92c35b4"
BATCHES = ("negatives-01", "official-01", "official-02", "press-01", "press-02")


def words(text):
    return set(WORD.findall(scrub(text).lower().replace("ё", "е")))


def overlap(candidate, existing):
    """Conservative quarantine: a match is not proof of identical meaning."""
    a = words(candidate["text"])
    for row in existing:
        if canonical_url(candidate["source_url"]) == canonical_url(row["source_url"]):
            return "shared_source", row["id"]
        b = words(row["text"])
        if a and len(a & b) / len(a | b) >= 0.7:
            return "similar_text", row["id"]
    return None, None


def freeze_test(rows, path):
    snapshot = sorted((r for r in rows if r["split"] == "test"), key=lambda r: r["id"])
    encoded = json.dumps(snapshot, ensure_ascii=False, sort_keys=True).encode("utf-8")
    lock = {"count": len(snapshot), "sha256": hashlib.sha256(encoded).hexdigest(),
            "ids": [r["id"] for r in snapshot]}
    if path.exists() and json.loads(path.read_text(encoding="utf-8")) != lock:
        raise ValueError("Frozen test changed; restore the original test before comparing models")
    if not path.exists():
        path.write_text(json.dumps(lock, indent=2) + "\n", encoding="utf-8")
    return lock


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    rows = load_rows(ROOT / "ml/data/real-kz/messages.csv")
    lock = freeze_test(rows, OUT / "test-lock.json")
    sources, candidates = [], []
    for batch in BATCHES:
        url = f"https://raw.githubusercontent.com/InfectedDuck/SaqBol/{COMMIT}/data/corpus/batch-{batch}.json"
        path = OUT / "raw" / (batch + ".json")
        path.parent.mkdir(exist_ok=True)
        if not path.exists():
            with urlopen(Request(url, headers={"User-Agent": "Saq-dataset-audit/1.0"}), timeout=30) as response:
                data = response.read(2_000_001)
            if len(data) > 2_000_000:
                raise ValueError("Source size limit exceeded")
            path.write_bytes(data)
        data = path.read_bytes()
        sources.append({"url": url, "sha256": hashlib.sha256(data).hexdigest()})
        candidates.extend(json.loads(data)["items"])
    manifest_path = OUT / "sources.json"
    if manifest_path.exists() and json.loads(manifest_path.read_text(encoding="utf-8")) != sources:
        raise ValueError("Cached source changed")
    manifest_path.write_text(json.dumps(sources, indent=2) + "\n", encoding="utf-8")
    result = []
    for candidate in candidates:
        reason, match = overlap(candidate, rows)
        if candidate.get("text_kind") != "message":
            reason = "phrase_fragment"
        elif UNCERTAIN.search(candidate.get("notes", "")) or "UNSURE" in candidate.get("notes", ""):
            reason = "illustration_or_uncertain"
        result.append({"id": candidate["id"], "text": scrub(candidate["text"]),
                       "source_url": candidate["source_url"], "language": candidate.get("lang"),
                       "provisional_label": candidate.get("label"),
                       "status": "quarantined" if reason else "pending_source_review",
                       "reason": reason or "unverified_provisional_label", "matched_id": match or "",
                       "notes": candidate.get("notes", ""), "reviewer": "", "evidence": "",
                       "verified_label": "", "country_verified": "", "related_group": ""})
    queue_path = OUT / "candidates.csv"
    if queue_path.exists():
        with queue_path.open(encoding="utf-8-sig", newline="") as handle:
            previous = {r["id"]: r for r in csv.DictReader(handle)}
        for row in result:
            old = previous.get(row["id"], {})
            for key in ("reviewer", "evidence", "verified_label", "country_verified", "related_group"):
                row[key] = old.get(key, "")
    with queue_path.open("w", encoding="utf-8-sig", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=list(result[0]))
        writer.writeheader()
        writer.writerows(result)
    model = json.loads((ROOT / "backend/src/main/resources/ml/model.json").read_text(encoding="utf-8"))
    metrics = evaluate(rows, model["idf"], model["weights"], model["bias"])
    report = {"commit": COMMIT, "frozenTest": lock, "model": model["version"],
              "counts": dict(Counter(r["reason"] for r in result)), "candidates": len(result),
              "newTrainingRows": 0, "baseline": metrics,
              "limitation": "Provisional publisher labels, not independently verified fraud outcomes. Review queue never used by train.py."}
    (OUT / "report.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({k: v for k, v in report.items() if k not in ("baseline", "frozenTest")}, indent=2))


if __name__ == "__main__":
    main()
