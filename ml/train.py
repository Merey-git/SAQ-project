"""Train a small TF-IDF logistic classifier from scratch, using Python's standard library."""
import argparse
import csv
import hashlib
import json
import math
import re
from collections import Counter
from pathlib import Path
from import_kz_data import scrub

ROOT = Path(__file__).resolve().parents[1]
TOKEN = re.compile(r"[a-zа-яёәғқңөұүһі0-9]+")


def words_of(text, prefixes=False):
    words = TOKEN.findall(scrub(text).lower().replace("ё", "е"))
    return [w[:4] for w in words] if prefixes else words


def features(text, prefixes=False):
    words = words_of(text, prefixes)
    return words + [a + " " + b for a, b in zip(words, words[1:])]


def load_rows(path):
    if not path.exists():
        raise ValueError(f"Dataset missing: {path}. Run python ml/import_kz_data.py first.")
    with path.open(encoding="utf-8-sig", newline="") as stream:
        rows = list(csv.DictReader(stream))
    seen, groups, ids = set(), {}, set()
    for row in rows:
        if row["label"] not in ("0", "1") or row["split"] not in ("train", "test"):
            raise ValueError("label must be 0/1 and split must be train/test")
        normalized = " ".join(features(row["text"]))
        if not normalized or normalized in seen:
            raise ValueError("Empty or duplicate text: " + row["id"])
        if not row["id"] or row["id"] in ids or not row["group"] or not row["source"]:
            raise ValueError("Unique id, group and source are required")
        if row["group"] in groups and groups[row["group"]] != row["split"]:
            raise ValueError("A group cannot cross train/test: " + row["group"])
        groups[row["group"]] = row["split"]
        ids.add(row["id"])
        seen.add(normalized)
    for split in ("train", "test"):
        if {r["label"] for r in rows if r["split"] == split} != {"0", "1"}:
            raise ValueError("Both classes required in each split")
    return rows


def vector(text, idf):
    counts = Counter(features(text, "__prefix4__" in idf))
    values = {term: (1 + math.log(count)) * idf[term]
              for term, count in counts.items() if term in idf}
    norm = math.sqrt(sum(value * value for value in values.values())) or 1
    return {term: value / norm for term, value in values.items()}


def probability(values, weights, bias):
    logit = bias + sum(value * weights[term] for term, value in values.items())
    return 1 / (1 + math.exp(-max(-40, min(40, logit))))


def train(rows, balanced=False, prefixes=False):
    training = [r for r in rows if r["split"] == "train"]
    df = Counter(term for row in training for term in set(features(row["text"], prefixes)))
    idf = {term: math.log((1 + len(training)) / (1 + df[term])) + 1 for term in sorted(df)}
    if prefixes:
        idf["__prefix4__"] = 1
    weights = dict.fromkeys(idf, 0.0)
    bias = 0.0
    examples = [(vector(row["text"], idf), int(row["label"])) for row in training]
    counts = Counter(label for _, label in examples)
    factors = {k: len(training) / (2 * n) if balanced else 1 for k, n in counts.items()}
    # Fixed hyperparameters. Test rows are never used for fitting or selecting these.
    for _ in range(800):
        gradient = dict.fromkeys(idf, 0.0)
        bias_gradient = 0.0
        for values, label in examples:
            error = (probability(values, weights, bias) - label) * factors[label]
            bias_gradient += error
            for term, value in values.items():
                gradient[term] += error * value
        for term in weights:
            weights[term] -= 0.8 * (gradient[term] / len(examples) + 0.002 * weights[term])
        bias -= 0.8 * bias_gradient / len(examples)
    return idf, weights, bias


def can_predict(text, idf):
    words = set(words_of(text, "__prefix4__" in idf))
    known = sum(word in idf for word in words)
    return known >= 3 and known / max(1, len(words)) >= 0.2


def evaluate(rows, idf, weights, bias):
    matrix = dict(tp=0, fp=0, tn=0, fn=0)
    predictions = []
    for row in rows:
        if row["split"] != "test":
            continue
        if not can_predict(row["text"], idf):
            predictions.append(dict(id=row["id"], label=int(row["label"]), score=None))
            continue
        score = probability(vector(row["text"], idf), weights, bias)
        label, predicted = int(row["label"]), int(score >= 0.5)
        matrix[{(1, 1): "tp", (0, 1): "fp", (0, 0): "tn", (1, 0): "fn"}[label, predicted]] += 1
        predictions.append(dict(id=row["id"], label=label, score=score))
    tp, fp, tn, fn = (matrix[k] for k in ("tp", "fp", "tn", "fn"))
    precision, recall = tp / max(1, tp + fp), tp / max(1, tp + fn)
    assessed = tp + fp + tn + fn
    return dict(confusionMatrix=matrix, precision=precision, recall=recall,
                f1=2 * precision * recall / (precision + recall) if precision + recall else 0,
                accuracy=(tp + tn) / assessed if assessed else 0,
                total=len(predictions), assessed=assessed, abstained=len(predictions)-assessed,
                coverage=assessed / len(predictions) if predictions else 0, predictions=predictions)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--candidate", action="store_true", help="Train offline prefix model")
    parser.add_argument("--data", type=Path, default=ROOT / "ml/data/real-kz/messages.csv")
    parser.add_argument("--output", type=Path, default=ROOT / "backend/src/main/resources/ml/model.json")
    parser.add_argument("--demo", action="store_true", help="Explicitly allow the old synthetic demo data")
    args = parser.parse_args()
    if args.demo and args.output.resolve() == (ROOT / "backend/src/main/resources/ml/model.json").resolve():
        raise ValueError("Demo data cannot replace the active Kazakhstan model; choose a separate --output.")
    if args.candidate and (args.demo or args.output.resolve() == (ROOT / "backend/src/main/resources/ml/model.json").resolve()):
        raise ValueError("Use a separate --output for offline candidates")
    rows = load_rows(args.data)
    test_lock = ROOT / "ml/data/review/test-lock.json"
    if not args.demo and test_lock.exists():
        # Imported lazily because the audit command also uses evaluation helpers.
        from audit_candidates import freeze_test
        freeze_test(rows, test_lock)
    if not args.demo and any(r.get("source") != "kz_published_quote" or r.get("country") != "KZ"
                            or not r.get("source_url", "").startswith("https://") for r in rows):
        raise ValueError("Real Kazakhstan data with provenance is required (synthetic data needs --demo).")
    idf, weights, bias = train(rows, balanced=args.candidate, prefixes=args.candidate)
    digest = hashlib.sha256(args.data.read_bytes()).hexdigest()
    model = dict(schemaVersion=3 if args.candidate else 2, version=("saq-kz-messages-v3-" if args.candidate else "saq-kz-messages-v2-") + digest[:12],
                 algorithm="TF-IDF + logistic regression" if not args.candidate else "4-character prefixes + TF-IDF + balanced logistic regression", datasetSha256=digest,
                 trainingCodeSha256=hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
                 scope="synthetic_demo" if args.demo else "kz_messages",
                 datasetDescription="Синтетические учебные примеры" if args.demo else
                    "Опубликованные сообщения и уведомления из казахстанских источников; метки составителя корпуса, без независимой проверки всех случаев.",
                 sources=sorted({r["source"] for r in rows}),
                 experimental=True, trainCount=sum(r["split"] == "train" for r in rows),
                 testCount=sum(r["split"] == "test" for r in rows),
                 threshold=0.5, bias=bias, idf=idf, weights=weights,
                 metrics=evaluate(rows, idf, weights, bias))
    model["metrics"]["byLanguage"] = {
        language: evaluate([r for r in rows if r.get("language") == language], idf, weights, bias)
        for language in sorted({r.get("language", "unknown") for r in rows if r["split"] == "test"})}
    model["metrics"]["byCohort"] = {
        cohort: evaluate([r for r in rows if r.get("test_cohort") == cohort], idf, weights, bias)
        for cohort in sorted({r.get("test_cohort", "unknown") for r in rows if r["split"] == "test"})}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(model, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    # Independent Python reference predictions for testing Java preprocessing/inference.
    probes = ["Ваша посылка задержана. Перейдите по ссылке для оплаты доставки.",
              "Пәтер сатылады. Кездесіп құжаттарды тексеріңіз.",
              "Никому не сообщайте код из SMS. Это сообщение банка.",
              "Перейдите по ссылке https://example.test/pay или напишите mail@example.test, телефон +7 (700) 123-45-67."]
    reference = [dict(text=text, score=100 * probability(vector(text, idf), weights, bias)
                      if can_predict(text, idf) else None) for text in probes]
    reference_path = args.output.with_name("python-reference.json")
    reference_path.write_text(json.dumps(reference, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"version":model["version"], "trainCount":model["trainCount"], "testCount":model["testCount"],
                      "metrics":{k:v for k,v in model["metrics"].items() if k not in ("predictions", "byLanguage", "byCohort")}}, indent=2))


if __name__ == "__main__":
    main()
