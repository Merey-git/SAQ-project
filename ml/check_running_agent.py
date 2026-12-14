"""Evaluate the running local API; authored probes are diagnostics, never training data."""
import csv
import json
import math
import time
from datetime import datetime, timezone
from pathlib import Path
from urllib.error import HTTPError
from urllib.request import Request, urlopen

from audit_candidates import freeze_test
from train import evaluate, load_rows

ROOT = Path(__file__).resolve().parents[1]
BASE = "http://127.0.0.1:8080/api/v1"


def request(path, body=None):
    start = time.monotonic()
    req = Request(BASE + path, data=json.dumps(body).encode("utf-8") if body is not None else None,
                  headers={"Content-Type": "application/json"})
    try:
        with urlopen(req, timeout=30) as response:
            status, content = response.status, response.read()
    except HTTPError as error:
        status, content = error.code, error.read()
    return {"http": status, "ms": round(1000 * (time.monotonic() - start)),
            "body": json.loads(content)}


def main():
    rows = load_rows(ROOT / "ml/data/real-kz/messages.csv")
    freeze_test(rows, ROOT / "ml/data/review/test-lock.json")
    model = json.loads((ROOT / "backend/src/main/resources/ml/model.json").read_text(encoding="utf-8"))
    reference = evaluate(rows, model["idf"], model["weights"], model["bias"])
    expected = {r["id"]: r for r in reference["predictions"]}
    heldout = []
    matrix = dict(tp=0, fp=0, tn=0, fn=0, abstainedScam=0, abstainedLegit=0)
    errors = []
    for row in rows:
        if row["split"] != "test":
            continue
        response = request("/messages/check", {"text": row["text"]})
        prediction = response["body"].get("model", {})
        score = prediction.get("score")
        label = int(row["label"])
        if response["http"] != 200 or prediction.get("modelVersion") != model["version"]:
            errors.append(row["id"] + ": API error or unexpected model version")
        else:
            ref_score = expected[row["id"]]["score"]
            if (score is None) != (ref_score is None) or (score is not None and not math.isclose(score, ref_score * 100, abs_tol=1e-8)):
                errors.append(row["id"] + ": Java/Python prediction mismatch")
            if score is None:
                matrix["abstainedScam" if label else "abstainedLegit"] += 1
            else:
                matrix[{(1, 1): "tp", (0, 1): "fp", (0, 0): "tn", (1, 0): "fn"}[label, int(score >= 50)]] += 1
        heldout.append({"id": row["id"], "label": label, "score": score, "warning": response["body"].get("warning"),
                        "subwordAlert": response["body"].get("subwordAlert", False),
                        "status": prediction.get("status"), "ms": response["ms"]})
    probes = [
        ("ru_card_codes", "suspicious", "Я оплатил товар. Для получения денег перейдите по ссылке и введите номер карты, CVV и код из SMS."),
        ("ru_parcel", "suspicious", "Ваша посылка задержана. Перейдите по ссылке для оплаты доставки."),
        ("ru_rental", "suspicious", "Квартира свободна. Я в другом городе, отправьте предоплату за бронь, после оплаты передам ключи."),
        ("kk_codes", "suspicious", "Ақшаңызды алу үшін сілтемеге өтіп, картаңыздың CVV кодын және SMS арқылы келген кодты енгізіңіз."),
        ("ru_meeting", "ordinary", "Телефон продаю за 50000 тенге. Можно встретиться в Алматы, проверить телефон и оплатить после осмотра."),
        ("ru_warning", "ordinary", "Никому не сообщайте код из SMS. Сотрудники банка не запрашивают пароль и CVV вашей карты."),
        ("kk_meeting", "ordinary", "Телефон сатамын. Алматыда кездесіп, телефонды тексеріп алғаннан кейін төлеуге болады."),
        ("unknown", "abstain", "xyzzy qwerty foobar")
    ]
    diagnostics = []
    for name, intent, text in probes:
        response = request("/messages/check", {"text": text})
        prediction = response["body"].get("model", {})
        diagnostics.append({"id": name, "authoredIntent": intent, "text": text, "http": response["http"],
                            "score": prediction.get("score"), "status": prediction.get("status"),
                            "warning": response["body"].get("warning"),
                            "nextSteps": response["body"].get("nextSteps"), "ms": response["ms"]})
        if bool(response["body"].get("warning")) != (intent == "suspicious"):
            errors.append(name + ": unexpected payment warning behavior")
        if response["http"] != 200:
            errors.append(name + ": API error")
    links = [("kolesa", "https://kolesa.kz/a/show/206857918", "CAR")]
    olx = ROOT / "ml/data/marketplaces/olx_unlabeled.csv"
    if olx.exists():
        with olx.open(encoding="utf-8-sig", newline="") as handle:
            row = next(csv.DictReader(handle))
        links.append(("olx", row["source_url"], "GOODS"))
    link_results = []
    for name, url, category in links:
        response = request("/checks/by-url", {"url": url, "category": category})
        link_results.append({"platform": name, "url": url, **response})
        if response["http"] == 200 and response["body"].get("status") == "INSUFFICIENT_CONTENT":
            if any(response["body"].get(k) is not None for k in ("score", "level", "ai", "checkId")):
                errors.append(name + ": incomplete extraction produced a verdict")
    validations = []
    for name, path, body in [
        ("empty_message", "/messages/check", {"text": ""}),
        ("too_long", "/messages/check", {"text": "a" * 5001}),
        ("internal_url", "/checks/by-url", {"url": "http://127.0.0.1:8080/actuator", "category": "GOODS"})
    ]:
        response = request(path, body)
        validations.append({"id": name, "http": response["http"]})
        if response["http"] != 400:
            errors.append(name + ": expected HTTP 400")
    additional = [r["id"] for r in heldout if (r["warning"] or r["subwordAlert"]) and (r["score"] is None or r["score"] < 50)]
    print("Additional warnings on held-out messages:", additional)
    report = {"runAtUtc": datetime.now(timezone.utc).isoformat(), "version": model["version"],
              "additionalWarningIds": additional,
              "heldoutCount": len(heldout), "matrix": matrix, "heldout": heldout,
              "diagnosticsNote": "Authored functional probes; not real confirmed transactions, not a benchmark or training data.",
              "diagnostics": diagnostics, "links": link_results, "validation": validations, "technicalErrors": errors}
    output = ROOT / "ml/data/review/live-agent-test.json"
    output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"version": model["version"], "heldoutCount": len(heldout), "matrix": matrix,
        "diagnostics": [{k: p[k] for k in ("id", "authoredIntent", "score", "status")} for p in diagnostics],
        "links": [{"platform": p["platform"], "http": p["http"], "status": p["body"].get("status"),
                   "message": p["body"].get("message")} for p in link_results],
        "validation": validations, "technicalErrors": errors}, ensure_ascii=False, indent=2))
    if errors:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
