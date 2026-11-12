#!/usr/bin/env python3
"""Merges merchant drafts into the master list (tools/merchants/merchants-1000.json).

Usage: python3 tools/merchants/merge.py <draft.json>... [pin:<draft.json>...]

Drafts prefixed with "pin:" always ship (banks, investing), whatever their popularity.

- Dedupes by domain, then by name (case-insensitive). The more popular copy wins.
- Ranks by popularity (5 first), Indian brands before global ones on a tie, then draft order.
- Gives every merchant a stable key (lowercase, a-z0-9_) and marks the first 1000 as "app": true.
  Only "app" merchants ship in Tally (see fetch_logos.py); the rest are kept for later.
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "tools/merchants/merchants-1000.json"
APP_COUNT = 1000
CATEGORIES = {
    "cat_investments", "cat_food", "cat_groceries", "cat_transport", "cat_shopping", "cat_bills", "cat_home",
    "cat_entertainment", "cat_health", "cat_travel", "cat_education", "cat_personal",
    "cat_gifts", "cat_fees", "cat_other",
}


def brand_of(name: str) -> str:
    """"Baskin-Robbins" and "Baskin Robbins" are the same brand."""
    return re.sub(r"[^a-z0-9]", "", name.lower())


def key_of(name: str) -> str:
    k = re.sub(r"[^a-z0-9]+", "_", name.lower().replace("&", " and ").replace("'", "")).strip("_")
    return ("m_" + k) if k[:1].isdigit() else k


def main(paths):
    rows = []
    for order, p in enumerate(paths):
        pinned = p.startswith("pin:")
        for i, m in enumerate(json.loads(Path(p.removeprefix("pin:")).read_text())):
            m["_order"] = (order, i)
            m["_pinned"] = pinned
            rows.append(m)
    rows.sort(key=lambda m: (-int(m.get("popularity", 1)), m["_order"]))

    # Same brand listed twice (India site and global site): keep the India one.
    rows.sort(key=lambda m: (-int(m.get("popularity", 1)), 0 if m.get("region") == "IN" else 1, m["_order"]))
    seen_domain, seen_name, out = set(), set(), []
    for m in rows:
        dom = re.sub(r"^(https?://)?(www\.)?", "", m["domain"].lower().strip()).split("/")[0]
        name = m["name"].strip()
        if dom in seen_domain or brand_of(name) in seen_name:
            continue
        seen_domain.add(dom)
        seen_name.add(brand_of(name))
        cat = m.get("category") if m.get("category") in CATEGORIES else "cat_other"
        out.append({
            "name": name,
            "domain": dom,
            "category": cat,
            "region": "IN" if m.get("region") == "IN" else "GLOBAL",
            "aliases": sorted({a.strip() for a in m.get("aliases", []) if a and a.strip()}),
            "popularity": int(m.get("popularity", 1)),
            "domain_unsure": bool(m.get("domain_unsure", False)),
            "_order": m["_order"],
            "_pinned": m["_pinned"],
        })

    out.sort(key=lambda m: (-m["popularity"], 0 if m["region"] == "IN" else 1, m["_order"]))
    room = APP_COUNT - sum(m["_pinned"] for m in out)
    keys = set()
    for rank, m in enumerate(out, 1):
        k, n = key_of(m["name"]), 2
        while k in keys:
            k, n = f"{key_of(m['name'])}_{n}", n + 1
        keys.add(k)
        m["key"], m["rank"] = k, rank
        if m["_pinned"]:
            m["app"] = True
        else:
            m["app"] = room > 0
            room -= 1
        del m["_order"], m["_pinned"]
    out = [{k: m[k] for k in ("key", "rank", "app", "name", "domain", "category", "region", "aliases", "popularity", "domain_unsure")} for m in out]
    OUT.write_text(json.dumps(out, indent=1, ensure_ascii=False) + "\n")
    print(f"{len(out)} merchants ({sum(m['app'] for m in out)} in the app) -> {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main(sys.argv[1:])
