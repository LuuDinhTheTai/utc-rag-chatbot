"""Validate the admissions dataset and regenerate the SQL used by Docker."""

import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    rows = json.loads((ROOT / "datasets/utc-gha-2026-admissions.json").read_text(encoding="utf-8"))
    catalog = json.loads((ROOT / "datasets/unipath-gha.json").read_text(encoding="utf-8"))
    codes = {row["program_code"] for row in rows}
    if len(rows) != 54 or len({row["admission_code"] for row in rows}) != 54:
        raise ValueError("Expected 54 distinct application codes")
    if len(codes) != len(rows) or codes != {program["code"] for program in catalog["programs"]}:
        raise ValueError("Official application codes must map one-to-one to the GHA offerings")
    for row in rows:
        if row["quota"] <= 0 or not row["methods"] or not set(row["methods"]) <= {"PT1", "PT2", "PT3", "PT4"}:
            raise ValueError(f"Invalid admission fields for {row['admission_code']}")
        if not row["combinations"] or not set(row["combinations"]) <= {
            "A00", "A01", "B00", "C01", "D01", "D03", "D07", "D09", "D10", "V00", "V01", "X06"
        }:
            raise ValueError(f"Invalid subject combinations for {row['admission_code']}")
    payload = json.dumps(rows, ensure_ascii=False, indent=2)
    if "$data$" in payload:
        raise ValueError("Reserved SQL delimiter in admissions dataset")
    sql = (ROOT / "scripts/utc-gha-2026.sql.template").read_text(encoding="utf-8")
    sql = sql.replace("__ADMISSIONS__", payload)
    output = ROOT / "init/013-seed-utc-modules.sql"
    if args.check:
        if output.read_text(encoding="utf-8") != sql:
            raise SystemExit("Generated seed is stale")
    else:
        output.write_text(sql, encoding="utf-8", newline="\n")
    print("Validated 54 official admissions rows and six-module seed.")


if __name__ == "__main__":
    main()
