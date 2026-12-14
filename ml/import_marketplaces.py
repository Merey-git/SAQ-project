"""Import Kolesa's published snapshot and a bounded public OLX.kz sample (no fraud labels)."""
import argparse
import csv
import hashlib
import html
import io
import json
import re
import time
import zipfile
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urlsplit
from urllib.request import Request, urlopen

from import_kz_data import ROOT, canonical_url, scrub

OUT = ROOT / "ml/data/marketplaces"
KOLESA_URL = "https://www.kaggle.com/api/v1/datasets/download/mutashevdarkhan/kolesa-cars-2025?datasetVersionNumber=1"
KOLESA_SHA = "d6cdc8064b7b407a7db5ada9e1d269027a30a9084273752b108f460c0c15ac49"


def download(url):
    with urlopen(Request(url, headers={"User-Agent": "Saq-research/1.0"}), timeout=30) as response:
        data = response.read(12_000_001)
    if len(data) > 12_000_000:
        raise ValueError("Unexpected response size")
    return data


def write_csv(path, rows):
    if not rows:
        raise ValueError("No rows to save")
    with path.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)


def import_kolesa():
    archive = OUT / "raw/kolesa-v1.zip"
    archive.parent.mkdir(parents=True, exist_ok=True)
    data = archive.read_bytes() if archive.exists() else download(KOLESA_URL)
    if hashlib.sha256(data).hexdigest() != KOLESA_SHA:
        raise ValueError("Kolesa archive checksum mismatch")
    archive.write_bytes(data)
    with zipfile.ZipFile(io.BytesIO(data)) as zipped:
        raw = zipped.read("cars_kolesa_parsed.csv").decode("utf-8-sig")
    source = list(csv.DictReader(io.StringIO(raw)))
    rows, seen = [], set()
    invalid, duplicates = 0, 0
    for row in source:
        url = canonical_url(row["link"])
        if urlsplit(url).hostname != "kolesa.kz" or not re.search(r"/a/show/\d+$", url):
            invalid += 1
            continue
        listing_id = url.rsplit("/", 1)[1]
        if listing_id in seen:
            duplicates += 1
            continue
        try:
            price, year = int(float(row["price"])), int(row["year"])
        except (ValueError, TypeError):
            invalid += 1
            continue
        if price <= 0 or not 1950 <= year <= 2026 or not row["brand"] or not row["model"]:
            invalid += 1
            continue
        seen.add(listing_id)
        rows.append(dict(id=listing_id, source="kolesa.kz", source_url=url, country="KZ",
            title=scrub(row["name"]), description=scrub(row["desc"]), brand=row["brand"], model=row["model"],
            year=year, price_kzt=price, condition=row["condition"], mileage_km=row["mileage_km"],
            fuel=row["fuel"], transmission=row["transmission"], fraud_label="", label_status="UNLABELED"))
    write_csv(OUT / "kolesa_unlabeled.csv", rows)
    return dict(source="https://www.kaggle.com/datasets/mutashevdarkhan/kolesa-cars-2025",
        attribution="mutashevdarkhan, Kolesa-Cars-2025, version 1, 2025", licenseDeclaredByPublisher="MIT",
        downloadUrl=KOLESA_URL, sha256=KOLESA_SHA, inputRows=len(source), rows=len(rows),
        duplicateIdsRemoved=duplicates, invalidRowsRemoved=invalid,
        fraudLabels=False, intendedUse="Historical asking-price comparison, not fraud ground truth")


def clean_olx(offer):
    url = offer.get("url", "")
    if (urlsplit(url).hostname or "").removeprefix("www.") != "olx.kz":
        raise ValueError("Non-Kazakhstan listing returned")
    params = {item.get("key"):item.get("value") for item in offer.get("params", [])}
    price = params.get("price") or {}
    price = price if isinstance(price, dict) else {}
    location = offer.get("location") or {}
    text = html.unescape(re.sub(r"<[^>]+>", " ", offer.get("description") or ""))
    return dict(id=str(offer["id"]), source="olx.kz", source_url=canonical_url(url), country="KZ",
        title=scrub(offer.get("title") or ""), description=scrub(text),
        category_id=(offer.get("category") or {}).get("id", ""),
        city=(location.get("city") or {}).get("name", ""),
        price=price.get("value", ""), currency=price.get("currency", ""),
        published_at=offer.get("created_time", ""), fraud_label="", label_status="UNLABELED")


def import_olx(limit, refresh, captured=None):
    path = OUT / "olx_unlabeled.csv"
    manifest_path = OUT / "olx_snapshot.json"
    if captured:
        payload = json.loads(captured.read_text(encoding="utf-8-sig"))
        if not isinstance(payload.get("data"), list):
            raise ValueError("Captured response is not an OLX listing response")
        rows = list({str(item["id"]):clean_olx(item) for item in payload["data"]}.values())[:limit]
        write_csv(path, rows)
        report = dict(source="https://www.olx.kz/api/v1/offers/?offset=0&limit=10", rows=len(rows),
            capturedFileModifiedAtUtc=datetime.fromtimestamp(captured.stat().st_mtime, timezone.utc).isoformat(),
            sha256=hashlib.sha256(path.read_bytes()).hexdigest(), fraudLabels=False,
            status="limited_public_sample", furtherCollection="Subsequent request returned HTTP 403; no bypass attempted.",
            reuse="Local research sample; no open redistribution licence asserted.",
            privacy="Seller profiles, contacts, maps and photos discarded; public title/description regex-masked.")
        manifest_path.write_text(json.dumps(report, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
        return report
    if path.exists() and manifest_path.exists() and not refresh:
        saved = json.loads(manifest_path.read_text(encoding="utf-8"))
        if hashlib.sha256(path.read_bytes()).hexdigest() != saved["sha256"]:
            raise ValueError("OLX snapshot was modified; review before refreshing")
        return saved
    rows, seen, requests = [], set(), []
    error = None
    for offset in range(0, 1000, 40):
        url = f"https://www.olx.kz/api/v1/offers/?offset={offset}&limit=40"
        try:
            payload = json.loads(download(url))
            if not isinstance(payload.get("data"), list):
                raise ValueError("Unexpected OLX response")
            requests.append(url)
            if not payload["data"]:
                break
            for item in payload["data"]:
                if str(item["id"]) in seen:
                    continue
                row = clean_olx(item)
                seen.add(row["id"])
                rows.append(row)
                if len(rows) >= limit:
                    break
        except Exception as exc:
            error = f"{type(exc).__name__}: {exc}"
            break  # Never bypass denials or replace failures with fixtures.
        if len(rows) >= limit:
            break
        time.sleep(1)
    if not rows:
        raise RuntimeError("OLX sample unavailable: " + str(error))
    write_csv(path, rows)
    report = dict(source="https://www.olx.kz/", collectedAtUtc=datetime.now(timezone.utc).isoformat(),
        rows=len(rows), requestedMaximum=limit, requests=requests, stopError=error,
        sha256=hashlib.sha256(path.read_bytes()).hexdigest(), fraudLabels=False,
        privacy="Only public listing text, category, price, city and source URL; seller profiles, contacts, maps and photos are not saved. Regex masking is not complete anonymisation.",
        reuse="Local research snapshot; no open redistribution licence asserted.",
        sampling="First pages of public search including promoted items, deduplicated by ID; not a representative market sample.")
    manifest_path.write_text(json.dumps(report, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--olx-limit", type=int, default=500)
    parser.add_argument("--refresh-olx", action="store_true")
    parser.add_argument("--olx-input", type=Path, help="An already obtained public OLX JSON response")
    args = parser.parse_args()
    if not 1 <= args.olx_limit <= 1000:
        parser.error("--olx-limit must be 1..1000")
    OUT.mkdir(parents=True, exist_ok=True)
    report = dict(kolesa=import_kolesa())
    try:
        report["olx"] = import_olx(args.olx_limit, args.refresh_olx, args.olx_input)
    except Exception as exc:
        report["olx"] = dict(status="unavailable", error=str(exc))
    (OUT / "manifest.json").write_text(json.dumps(report, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
    print(json.dumps(report, ensure_ascii=True, indent=2))


if __name__ == "__main__":
    main()
