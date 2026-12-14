"""Compare class weighting by out-of-group predictions on training data only."""
from train import ROOT, load_rows, train, evaluate
import hashlib
import json


def compare(rows, balanced, prefixes=False):
    predictions = []
    for fold in range(5):
        sample = [dict(r, split="test" if int(hashlib.sha256(r["group"].encode()).hexdigest(), 16) % 5 == fold
                       else "train") for r in rows if r["split"] == "train"]
        predictions.extend(evaluate(sample, *train(sample, balanced, prefixes))["predictions"])
    result = {}
    for label in (0, 1):
        scores = [p["score"] for p in predictions if p["label"] == label]
        result[str(label)] = dict(total=len(scores), flagged=sum(s is not None and s >= .5 for s in scores),
                                  abstained=scores.count(None))
    return result


if __name__ == "__main__":
    data = load_rows(ROOT / "ml/data/real-kz/messages.csv")
    results = {name: compare(data, flag, short) for name, flag, short in (
        ("baseline", False, False), ("balanced", True, False), ("prefix", False, True), ("prefixBalanced", True, True))}
    print(json.dumps(results))
    (ROOT / "ml/data/review/cross-validation.json").write_text(json.dumps(results, indent=2), encoding="utf8")
