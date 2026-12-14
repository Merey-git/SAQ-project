"""Tune a character-based classifier only on grouped training folds."""
from collections import Counter
import hashlib
import json
import math
from train import ROOT, load_rows, words_of


def grams(word, n):
    padded = "^" + word + "$"
    return [padded[i:i+n] for i in range(len(padded)-n+1)]


def encode(text, n):
    return Counter(g for w in words_of(text) for g in grams(w, n))


def fit(rows, n):
    sums = [Counter(), Counter()]
    for row in rows:
        counts = encode(row["text"], n)
        length = math.sqrt(sum(x*x for x in counts.values())) or 1
        sums[int(row["label"])].update({g: x/length for g, x in counts.items()})
    for center in sums:
        norm = math.sqrt(sum(x*x for x in center.values()))
        for g in center:
            center[g] /= norm
    return {g: sums[1][g] - sums[0][g] for g in sorted(set(sums[0]) | set(sums[1]))}


def margin(text, n, weights):
    counts = encode(text, n)
    known = sum(g in weights for g in counts)
    if len(set(words_of(text))) < 3 or known < 6 or known < .25 * len(counts):
        return None
    return sum(x*weights.get(g, 0) for g, x in counts.items()) / math.sqrt(sum(x*x for x in counts.values()))


def tune(rows):
    results = []
    for n in (3, 4, 5):
        scores = []
        for fold in range(5):
            def held(r):
                return int(hashlib.sha256(r["group"].encode()).hexdigest(), 16) % 5 == fold
            weights = fit([r for r in rows if not held(r)], n)
            scores.extend((margin(r["text"], n, weights), int(r["label"])) for r in rows if held(r))
        for i in range(0, 51):
            flags = [label for score, label in scores if score is not None and score >= i/1000]
            if flags.count(0) <= .05 * sum(y == 0 for _, y in scores):
                results.append(dict(n=n, threshold=i/1000, tp=sum(flags), fp=flags.count(0)))
    if not results:
        raise ValueError("No candidate met the training false-alarm limit")
    return max(results, key=lambda r: (r["tp"], -r["fp"], r["threshold"]))


if __name__ == "__main__":
    rows = load_rows(ROOT / "ml/data/real-kz/messages.csv")
    training = [r for r in rows if r["split"] == "train"]
    from audit_candidates import freeze_test
    freeze_test(rows, ROOT / "ml/data/review/test-lock.json")
    if any(r["country"] != "KZ" or r["source"] != "kz_published_quote" for r in training):
        raise ValueError("Unexpected data source")
    params = tune(training)
    print(params)
    weights = fit(training, params["n"])
    digest = hashlib.sha256((ROOT / "ml/data/real-kz/messages.csv").read_bytes()).hexdigest()
    artifact = dict(n=params["n"], threshold=params["threshold"], weights=weights, datasetSha256=digest)
    (ROOT / "backend/src/main/resources/ml/subwords.json").write_text(
        json.dumps(artifact, ensure_ascii=False, indent=2), encoding="utf8")
    def flagged(text):
        value = margin(text, params["n"], weights)
        return value is not None and value >= params["threshold"]
    report_path = ROOT / "ml/data/review/live-agent-test.json"
    if report_path.is_file():
        report = json.loads(report_path.read_text(encoding="utf8"))
        print([(p["id"], flagged(p["text"])) for p in report["diagnostics"]])
    print("neutral controls", [flagged(t) for t in [
        "Привет, ты где? Сегодня встретимся?", "Сәлем қалайсың бүгін кездесеміз бе",
        "Сдам квартиру в Алматы на длительный срок", "Я приеду завтра к пяти", "Хорошо, до встречи"]])
