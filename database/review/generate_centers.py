"""Generate a new listing migration from the reviewed CSV. No database access."""

import argparse
import csv
import re
from datetime import date
from pathlib import Path


REVIEW = Path(__file__).resolve().parent
FIELDS = (
    "id", "source_number", "name", "type", "town_id", "address", "phone",
    "hours", "schedule", "latitude", "longitude", "expiry", "source_name",
    "source_url", "checked_on", "other_sources",
)


def literal(value):
    if not value:
        return "null"
    if "\\" in value or any(ord(char) < 32 for char in value):
        raise ValueError("unexpected control character or backslash")
    return "'" + value.replace("'", "''") + "'"


def values():
    with (REVIEW / "pangasinan-provider-candidates.csv").open(encoding="utf-8-sig", newline="") as file:
        towns = {row["source_number"]: row["town_id"] for row in csv.DictReader(file)}
    with (REVIEW / "centers.csv").open(encoding="utf-8-sig", newline="") as file:
        rows = csv.DictReader(file, strict=True)
        if tuple(rows.fieldnames) != FIELDS + ("pin_source", "pin_precision"):
            raise ValueError("unexpected centers.csv header")
        ids, names, sources = set(), set(), set()
        for row in rows:
            if None in row or any(v is None or v != v.strip() for v in row.values()):
                raise ValueError(f"invalid CSV fields on line {rows.line_num}")
            key = row["town_id"], row["name"].casefold()
            if row["id"] in ids or key in names:
                raise ValueError(f"duplicate listing on line {rows.line_num}")
            ids.add(row["id"])
            names.add(key)
            number = row["source_number"]
            if number:
                if number in sources or towns.get(number) != row["town_id"]:
                    raise ValueError(f"duplicate or mismatched original source on line {rows.line_num}")
                sources.add(number)
            if not re.fullmatch(r"[0-9]{10}", row["town_id"]):
                raise ValueError(f"invalid town ID on line {rows.line_num}")
            for field in ("checked_on", "expiry"):
                if field == "checked_on" or row[field]:
                    if date.fromisoformat(row[field]).isoformat() != row[field]:
                        raise ValueError(f"invalid date on line {rows.line_num}")
            if bool(row["latitude"]) != bool(row["longitude"]):
                raise ValueError(f"incomplete coordinates on line {rows.line_num}")
            if row["latitude"]:
                if row["pin_precision"] not in {"GATE", "FACILITY_NODE", "FACILITY_GROUNDS"}:
                    raise ValueError(f"unknown pin precision on line {rows.line_num}")
                if not re.fullmatch(r"https://www\.openstreetmap\.org/(node|way|relation)/[0-9]+", row["pin_source"]):
                    raise ValueError(f"missing OSM reference on line {rows.line_num}")
            elif row["pin_source"] or row["pin_precision"]:
                raise ValueError(f"unexpected map metadata on line {rows.line_num}")
            data = [row["id"], "2026-09-30" if number else ""]
            data.extend(row[field] for field in FIELDS[1:-1])
            yield "  (" + ", ".join(map(literal, data)) + ", true)"
        if not ids:
            raise ValueError("empty directory")


def migration():
    columns = ["source_date", *("hours_text" if f == "hours" else f for f in FIELDS[1:-1])]
    names = ", ".join(columns)
    incoming = ", ".join(f"excluded.{c}" for c in columns)
    current = ", ".join(f"l.{c}" for c in columns)
    records = ",\n".join(values())
    return f"""-- Generated from database/review/centers.csv by generate_centers.py.
-- Preserve manual withdrawals, clinic links and newer research.
insert into private.center_listings as l
  (id, {names}, is_published)
values
{records}
on conflict (id) do update set
  ({names}) =
  ({incoming}),
  version = l.version + 1,
  updated_at = statement_timestamp()
where excluded.checked_on >= l.checked_on
  and ({current})
      is distinct from ({incoming});
"""


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="Path to a new, unapplied SQL migration")
    parser.add_argument("--check", action="store_true", help="Check for drift without writing")
    args = parser.parse_args()
    sql = migration()
    if args.check:
        if args.output.read_text(encoding="utf-8") != sql:
            raise SystemExit("Migration differs from centers.csv")
    else:
        with args.output.open("x", encoding="utf-8", newline="\n") as file:
            file.write(sql)
