"""Normalize a captured UniPath listing and generate an offline, idempotent SQL seed."""

import argparse
import hashlib
import json
import re
from pathlib import Path
from urllib.parse import unquote, urlparse

DATABASE = Path(__file__).resolve().parents[1]
RAW = DATABASE / "datasets/unipath-gha.raw.json"
DATASET = DATABASE / "datasets/unipath-gha.json"
SEED = DATABASE / "init/012-seed-unipath-gha.sql"
FIELDS = {
    "Kỹ thuật": "UNIPATH_ENGINEERING",
    "Kinh doanh": "UNIPATH_BUSINESS",
    "Nông nghiệp": "UNIPATH_AGRICULTURE",
    "Sư phạm": "UNIPATH_EDUCATION",
}


def normalize(raw):
    records = raw["records"]
    if raw["card_count"] != 54 or len(records) != 54:
        raise ValueError("Expected all 54 program cards; refusing a partial crawl")
    if len({r["code"] for r in records}) != 54:
        raise ValueError("Duplicate program codes")
    if len({r["detail_url"] for r in records}) != 54:
        raise ValueError("Duplicate program URLs")
    programs = []
    for record in records:
        code, name = record["code"].strip(), record["name"].strip()
        if not re.fullmatch(r"\d{7}(?:[ -].+)?", code) or not name:
            raise ValueError(f"Invalid program identity: {code!r}")
        url = urlparse(record["detail_url"])
        if url.netloc != "unipath.vn" or unquote(url.path) != f"/truong/GHA/{code}":
            raise ValueError(f"Program URL/code mismatch: {code}")
        category = record["metadata_text"].split(" · ")[1].strip()
        quota = re.fullmatch(r"Chỉ tiêu\s+(\d+)", record["quota"])
        if not quota:
            raise ValueError(f"Missing quota: {code}")
        tuition = re.fullmatch(r"Học phí\s+(\d+)[–-](\d+) tr/năm", record["tuition"])
        if record["tuition"] and not tuition:
            raise ValueError(f"Unrecognized tuition: {code}")
        score = re.search(r"Điểm chuẩn\s*(20\d{2})(\d{1,2}(?:,\d+)?)/(\d+)", record["score_text"])
        if not score:
            raise ValueError(f"Unrecognized displayed cutoff: {code}")
        year, value, scale = int(score[1]), float(score[2].replace(",", ".")), int(score[3])
        if year != 2026:
            raise ValueError(f"Snapshot year changed; review dataset version before importing: {year}")
        if not 0 <= value <= scale:
            raise ValueError(f"Cutoff out of range: {code}")
        combinations = record["combination_codes"]
        if any(not re.fullmatch(r"[A-Z]\d{2}", c) for c in combinations):
            raise ValueError(f"Invalid combination codes: {code}")
        score_combinations = next((s.split(":", 1)[1].strip().split(", ")
                                   for s in record["score_tooltips"]
                                   if s.startswith("Các tổ hợp có điểm:")), [])
        programs.append({
            "code": code, "name": name,
            "field_code": FIELDS[category], "field_name": category,
            "entry_year": year, "source_url": record["detail_url"],
            "quota": int(quota[1]),
            "tuition_min_vnd": int(tuition[1]) * 1_000_000 if tuition else None,
            "tuition_max_vnd": int(tuition[2]) * 1_000_000 if tuition else None,
            "admission_methods": record["admission_methods_text"].split(" · "),
            "combination_codes": combinations,
            "metadata": {
                "source_category": category,
                "program_tags": record["metadata_text"].split(" · ")[2:],
                "tuition_text": record["tuition"] or None,
                "displayed_cutoff": {
                    "year": year, "score": value, "scale": scale,
                    "method": "THPT", "combination_codes": score_combinations,
                    "raw_text": record["score_text"],
                    "note": "Displayed listing value only; not individual combination cutoffs.",
                },
            },
        })
    programs.sort(key=lambda p: p["code"])
    return {
        "schema_version": 1, "dataset_id": "unipath-gha-2026",
        "source_provider": "UniPath", "listing_url": raw["source_url"],
        "retrieved_at": raw["retrieved_at"],
        "raw_sha256": hashlib.sha256(json.dumps(raw, ensure_ascii=False, sort_keys=True).encode()).hexdigest(),
        "campus": {"code": "GHA", "name": "Trường Đại học Giao thông vận tải - Hà Nội"},
        "record_count": len(programs),
        "notes": [
            "54 source programs include specialized and high-quality variants; codes are preserved verbatim.",
            "Year, category, tuition and cutoff are observations from UniPath, not independent official verification.",
            "Null tuition means the listing did not provide a value; no curriculum or per-method combinations are inferred.",
        ],
        "programs": programs,
    }


def render_seed(dataset):
    payload = json.dumps(dataset, ensure_ascii=False, separators=(",", ":"))
    if "$dataset$" in payload:
        raise ValueError("Dataset contains reserved SQL delimiter")
    template = (DATABASE / "scripts/unipath-seed.sql.template").read_text(encoding="utf-8")
    return template.replace("__DATASET_JSON__", payload)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Verify committed outputs match the raw capture")
    args = parser.parse_args()
    dataset = normalize(json.loads(RAW.read_text(encoding="utf-8")))
    outputs = {DATASET: json.dumps(dataset, ensure_ascii=False, indent=2) + "\n", SEED: render_seed(dataset)}
    for path, content in outputs.items():
        if args.check:
            if not path.exists() or path.read_text(encoding="utf-8") != content:
                raise SystemExit(f"Outdated generated file: {path}")
        else:
            path.write_text(content, encoding="utf-8", newline="\n")
    print(f"Validated {dataset['record_count']} programs; seed {'is current' if args.check else 'generated'}")


if __name__ == "__main__":
    main()
