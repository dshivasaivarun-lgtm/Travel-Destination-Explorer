"""Builds app/src/main/resources/countries.json from mledoze/countries (ODbL 1.0).

Usage: python -I tools/generate_countries.py <upstream countries.json> <output>
"""
import json
import sys

with open(sys.argv[1], encoding="utf-8") as f:
    source = json.load(f)

countries = [{
    "names": {"common": c["name"]["common"], "official": c["name"]["official"]},
    "codes": {"alpha_2": c["cca2"], "alpha_3": c["cca3"]},
    "capitals": [{"name": n} for n in c.get("capital", []) if n] or None,
    "flag": {"emoji": c["flag"]},
    "region": c["region"],
    "subregion": c.get("subregion") or None,
    "currencies": [
        {"code": code, "name": v.get("name"), "symbol": v.get("symbol")}
        for code, v in (c.get("currencies") or {}).items()
    ] or None,
    "languages": [{"name": n} for n in (c.get("languages") or {}).values()] or None,
} for c in sorted(source, key=lambda c: c["cca3"])]

for key in ("alpha_2", "alpha_3"):
    assert len({c["codes"][key] for c in countries}) == len(countries), "duplicate " + key

with open(sys.argv[2], "w", encoding="utf-8", newline="\n") as f:
    json.dump([{k: v for k, v in c.items() if v is not None} for c in countries], f,
              ensure_ascii=False, separators=(",", ":"))
    f.write("\n")
