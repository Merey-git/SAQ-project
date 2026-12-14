"""Fetch pinned Kazakhstan sources and prepare research data without invented labels."""
import argparse
import csv
import hashlib
import io
import json
import re
from collections import Counter
from pathlib import Path
from urllib.parse import urlsplit, urlunsplit
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "ml/data/real-kz"
COMMIT = "e8b0237642afe3713bae715b4eea2976fcbc28bf"
REVISION = "110e1274cacfe4849dbde892aa7ff7e5826da5a7"
SOURCES = {
    "real_all.jsonl": (f"https://raw.githubusercontent.com/itsaibarr/saq-bol/{COMMIT}/data/processed/real_all.jsonl", "4ce7bee3567db9cc37f098b9b18aafab42887c63b2a6466de938936077508e55"),
    "testB.jsonl": (f"https://raw.githubusercontent.com/itsaibarr/saq-bol/{COMMIT}/data/processed/testB.jsonl", "0f422d1fa69db91a4dfbc7edc76e42d78e9c692930577a4fad81b85abba637f6"),
    "testC.jsonl": (f"https://raw.githubusercontent.com/itsaibarr/saq-bol/{COMMIT}/data/processed/testC.jsonl", "48baba7dce483632ec8d34aa9c8d61791943beec0e861a0bc5ddd2ea5f6ff5a7"),
    "astana.csv": (f"https://huggingface.co/datasets/raimbekovm/astana-real-estate/resolve/{REVISION}/listings.csv", "5dc9525252711aeea72c4269604954ad566c84cfc7fd28122c1fddb491785a6b"),
}
UNCERTAIN = re.compile(
    r"typical|illustrat|paraphras|примерн|образец|пример сообщения|может быть|могут быть|такого характера|"
    r"translated|translation|перевод|synthetic|fragment|condensed|template|reconstruct", re.I)
WORD = re.compile(r"[a-zа-яёәғқңөұүһі0-9]+")


def fetch(name):
    url, expected = SOURCES[name]
    path = OUTPUT / "raw" / name
    if not path.exists():
        path.parent.mkdir(parents=True, exist_ok=True)
        with urlopen(Request(url, headers={"User-Agent": "Saq-research-dataset-import/1.0"}), timeout=60) as response:
            data = response.read(20_000_001)
        if len(data) > 20_000_000 or hashlib.sha256(data).hexdigest() != expected:
            raise ValueError("Download size or SHA-256 mismatch: " + name)
        path.write_bytes(data)
    data = path.read_bytes()
    if hashlib.sha256(data).hexdigest() != expected:
        raise ValueError("Cached SHA-256 mismatch: " + name)
    return data.decode("utf-8-sig")


def canonical_url(url):
    p = urlsplit(url)
    return urlunsplit(("https", (p.hostname or "").removeprefix("www."), p.path.rstrip("/"), "", ""))


def scrub(text):
    text = re.sub(r"https?://\S+|www\.\S+", " [url] ", text, flags=re.I)
    text = re.sub(r"\b[\w.+-]+@[\w.-]+\.[a-z]{2,}\b", " [email] ", text, flags=re.I)
    text = re.sub(r"(?<!\w)\+?\d[\d ()-]{8,}\d(?!\w)", " [number] ", text)
    return re.sub(r"\s+", " ", text).strip()


def exclusion(row):
    url = row.get("source_url") or ""
    host = urlsplit(url).hostname or ""
    country = row.get("country")
    if country not in (None, "KZ") or not (country == "KZ" or host.endswith(".kz")):
        return "country_unverified_or_not_kz"
    if row.get("evidence") not in ("quoted", "reproduced") or UNCERTAIN.search(row.get("notes") or ""):
        return "illustration_paraphrase_or_uncertain"
    if row.get("unit") not in ("message", "notification"):
        return "not_message_or_notification"
    if row.get("language") not in ("ru", "kk", "mixed"):
        return "unsupported_language"
    if row.get("label") not in (0, 1, "scam", "legit"):
        return "unknown_label"
    if not 20 <= len(row.get("text") or "") <= 5000:
        return "text_length"
    return None


def prepare_messages():
    candidates, audit = [], []
    for name in ("real_all.jsonl", "testB.jsonl", "testC.jsonl"):
        for line in fetch(name).splitlines():
            if not line.strip():
                continue
            row = json.loads(line)
            reason = exclusion(row)
            entry = dict(id=row["id"], upstreamFile=name, source_url=row.get("source_url"), exclusion=reason)
            audit.append(entry)
            if reason:
                continue
            text = scrub(row["text"])
            candidates.append(dict(id=row["id"], text=text, label=str(int(row["label"] in (1, "scam"))),
                split="test" if name == "testC.jsonl" else "train", source="kz_published_quote",
                source_url=row["source_url"], publisher=row.get("publisher", ""), country="KZ", upstream_file=name,
                language=row["language"], unit=row["unit"], evidence=row["evidence"],
                notes=row.get("notes") or "", published_date=row.get("published_date") or "",
                _keys=["page:" + canonical_url(row["source_url"])]
                    + ([f"upstream:{name}:{row['group']}"] if row.get("group") is not None else [])
                    + ["pair:" + str(row[k]) for k in ("pair_id", "parallel_group") if row.get(k)],
                _audit=entry, _tokens=set(WORD.findall(text.lower().replace("ё", "е")))))
    # Connected components keep sources, translations and near-duplicate messages together.
    parents = list(range(len(candidates)))
    def root(i):
        while parents[i] != i:
            parents[i] = parents[parents[i]]
            i = parents[i]
        return i
    keys = {}
    for i, row in enumerate(candidates):
        for key in row["_keys"]:
            if key in keys:
                parents[root(i)] = root(keys[key])
            else:
                keys[key] = i
        for j in range(i):
            a, b = row["_tokens"], candidates[j]["_tokens"]
            if a and b and len(a & b) / len(a | b) >= 0.7:
                parents[root(i)] = root(j)
    test_groups = {root(i) for i, r in enumerate(candidates) if r["split"] == "test"}
    texts = {}
    for row in candidates:
        key = " ".join(WORD.findall(row["text"].lower().replace("ё", "е")))
        texts.setdefault(key, set()).add(row["label"])
    kept, seen = [], set()
    for i, row in enumerate(candidates):
        key = " ".join(WORD.findall(row["text"].lower().replace("ё", "е")))
        reason = None
        if len(texts[key]) > 1:
            reason = "conflicting_duplicate_labels"
        elif row["split"] == "train" and root(i) in test_groups:
            reason = "training_overlap_with_holdout_group"
        elif key in seen:
            reason = "duplicate_text"
        if reason:
            row["_audit"]["exclusion"] = reason
            continue
        seen.add(key)
        row["group"] = "kz-" + candidates[root(i)]["id"]
        # Freeze an additional source-group holdout before any fitting. The external C
        # subset has almost no legitimate notifications after strict provenance filtering.
        row["test_cohort"] = "external_c" if row["split"] == "test" else ""
        if row["split"] == "train" and int(hashlib.sha256(row["group"].encode()).hexdigest(), 16) % 5 == 0:
            row["split"] = "test"
            row["test_cohort"] = "source_group_holdout"
        kept.append({k:v for k,v in row.items() if not k.startswith("_")})
    for split in ("train", "test"):
        if {r["label"] for r in kept if r["split"] == split} != {"0", "1"}:
            raise ValueError("Insufficient classes after filtering: " + split)
    write_csv(OUTPUT / "messages.csv", kept)
    (OUTPUT / "audit.json").write_text(json.dumps(audit, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return dict(total=len(kept), bySplit=dict(Counter(r["split"] for r in kept)),
                byLabelAndSplit=dict(Counter(r["split"] + ":" + r["label"] for r in kept)),
                byLanguage=dict(Counter(r["language"] for r in kept)),
                sourceGroups=len({r["group"] for r in kept}),
                exclusions=dict(Counter(r["exclusion"] for r in audit if r["exclusion"])),
                labelBasis="Upstream publisher-based labels, not independent adjudication; source quotations, not a private-message export")


def write_csv(path, rows):
    with path.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)


def prepare_listings():
    rows = list(csv.DictReader(io.StringIO(fetch("astana.csv"))))
    fields = ("listing_id", "url", "city", "price_kzt", "rooms", "total_area_m2", "floor",
              "total_floors", "building_type", "year_built", "condition", "district", "parsed_at")
    output, seen = [], set()
    for row in rows:
        if row["listing_id"] in seen:
            continue
        if (urlsplit(row["url"]).hostname or "").removeprefix("www.") != "krisha.kz":
            raise ValueError("Unexpected listing source")
        seen.add(row["listing_id"])
        output.append({**{k: row.get(k, "") for k in fields}, "country": "KZ",
                       "fraud_label": "", "label_status": "UNLABELED"})
    write_csv(OUTPUT / "astana_unlabeled.csv", output)
    return dict(rows=len(output), usedForFraudTraining=False, originalTextAvailable=False,
                license="CC-BY-4.0 (as declared by dataset publisher)",
                attribution="raimbekovm, Astana Real Estate Dataset, Hugging Face, 2025/2026",
                removedColumns="street address, coordinates, complex name and other unused fields")


def main():
    OUTPUT.mkdir(parents=True, exist_ok=True)
    report = dict(sources={name:dict(url=url, sha256=sha) for name,(url,sha) in SOURCES.items()},
                  messages=prepare_messages(), listings=prepare_listings(),
                  syntheticRowsIncluded=0,
                  messageReuse="Local research quotations with per-row attribution; upstream does not provide a general dataset licence. No claim of unrestricted redistribution.")
    (OUTPUT / "manifest.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, ensure_ascii=True, indent=2))


if __name__ == "__main__":
    main()
