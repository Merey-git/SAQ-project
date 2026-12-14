"""Offline listing classifier. Only reviewed exports, never complaint narratives."""
import hashlib
import json
import os
from collections import Counter
from datetime import date
from pathlib import Path
from urllib.parse import urlsplit
from urllib.request import Request, urlopen

from train import ROOT, train, evaluate, words_of
from import_kz_data import scrub

DATA = ROOT / "ml/data/deals"


def confirmed(number):
    token = os.environ.get("SAQ_REVIEW_TOKEN")
    if not token or not str(number).isdigit():
        raise ValueError("missing_token_or_report_id")
    request = Request(f"http://127.0.0.1:8080/api/v1/reports/{int(number)}",
                      headers={"Authorization": "Bearer " + token})
    with urlopen(request, timeout=5) as result:
        return json.load(result)


def source(url):
    parsed = urlsplit(url or "")
    host = (parsed.hostname or "").removeprefix("www.").removeprefix("m.")
    path = parsed.path.rstrip("/")
    if host not in {"olx.kz", "krisha.kz", "kolesa.kz"} or not path:
        raise ValueError("missing_marketplace_link")
    if host == "olx.kz":
        if "/obyavlenie/" not in path or "-ID" not in path:
            raise ValueError("missing_listing_id")
        return host + "/" + path.rsplit("-ID", 1)[1].split(".")[0]
    if not path.startswith("/a/show/") or not path[8:].isdigit():
        raise ValueError("missing_listing_id")
    return host + path


def verify(sample, lookup=confirmed):
    review, listing = sample["review"], sample["listing"]
    if sample.get("schemaVersion") != 1 or review.get("status") != "VERIFIED":
        raise ValueError("pending")
    if review.get("country") != "KZ" or review.get("countryVerified") is not True:
        raise ValueError("country")
    if review.get("personalDataRemoved") is not True or review.get("language") not in ("ru", "kk", "mixed"):
        raise ValueError("privacy_or_language")
    for field in ("outcome", "reviewer", "relatedCaseId", "evidenceReference", "reviewedAt"):
        if not isinstance(review.get(field), str) or not review[field].strip():
            raise ValueError("missing_" + field)
    date.fromisoformat(review["reviewedAt"][:10])
    key = source(listing.get("sourceUrl"))
    if not listing.get("title") or len((listing.get("description") or "").strip()) < 40:
        raise ValueError("missing_listing_text")
    label = review.get("label")
    if label == "scam":
        if review["evidenceKind"] not in ("official_case", "documented_incident"):
            raise ValueError("missing_incident_evidence")
        report = lookup(review.get("reportId"))
        if (report.get("status") != "CONFIRMED" or not report.get("moderator")
                or source(report.get("sourceUrl")) != key or report["category"] != listing["category"]):
            raise ValueError("unconfirmed_or_unrelated")
    elif label != "legit" or review["evidenceKind"] != "completed_transaction" or review.get("reportId"):
        raise ValueError("missing_completed_transaction")
    group = review["relatedCaseId"].strip()
    return dict(id=hashlib.sha256(key.encode()).hexdigest(), group=group, label=int(label == "scam"),
                language=review["language"], category=listing["category"], platform=key.split("/")[0],
                text=scrub(listing["title"] + " " + listing["description"]),
                split="test" if int(hashlib.sha256(group.encode()).hexdigest(), 16) % 5 == 0 else "train")


def build(directory, lookup=confirmed):
    rows, rejected = [], Counter()
    for path in sorted(directory.glob("saq-review-*.json")):
        try:
            row = verify(json.loads(path.read_text(encoding="utf-8-sig")), lookup)
        except (ValueError, KeyError, TypeError, AttributeError, OSError) as exc:
            rejected[str(exc) if type(exc) is ValueError and str(exc).isidentifier() else type(exc).__name__] += 1
            continue
        tokens = set(words_of(row["text"]))
        for other in rows:
            existing = set(words_of(other["text"]))
            if row["id"] == other["id"] or len(tokens & existing) >= .7 * len(tokens | existing):
                raise ValueError("Duplicate or near duplicate listing. Resolve before training.")
        rows.append(row)
    return rows, rejected


def main():
    inbox = DATA / "inbox"
    inbox.mkdir(parents=True, exist_ok=True)
    rows, rejected = build(inbox)
    counts = Counter((r["split"], r["label"]) for r in rows)
    print("Accepted:", len(rows), "Excluded:", dict(rejected), "Counts:", dict(counts))
    if rejected or any(not counts[split, label] for split in ("train", "test") for label in (0, 1)):
        print("No new model. Resolve rejected files and supply both labels in independent groups.")
        return
    idf, weights, bias = train(rows, balanced=True)
    model = dict(scope="experimental_kz_listings", algorithm="balanced logistic regression on TF-IDF",
                 idf=idf, weights=weights, bias=bias, metrics=evaluate(rows, idf, weights, bias),
                 datasetSha256=hashlib.sha256(json.dumps(rows, sort_keys=True).encode()).hexdigest())
    for key in ("platform", "language", "category"):
        model[key] = {value: evaluate([r for r in rows if r[key] == value], idf, weights, bias)
                      for value in sorted({r[key] for r in rows if r["split"] == "test"})}
    output = DATA / ("candidate-" + model["datasetSha256"][:12] + ".json")
    output.write_text(json.dumps(model, ensure_ascii=False, indent=2), encoding="utf8")
    print(output)


if __name__ == "__main__":
    main()
