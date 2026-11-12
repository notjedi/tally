#!/usr/bin/env python3
"""Fetches merchant logos once and bundles them into the app. Run by hand; never at build time or in the app.

Usage: python3 tools/merchants/fetch_logos.py [--refresh]

Reads tools/merchants/merchants-1000.json (see merge.py) and, for every merchant, picks the first of:
  1. Google's favicon service at up to 256px, if it's at least GOOD_PX;
  2. Simple Icons (CC0 vector logos), drawn on the brand colour, matched by name;
  3. the site's own app icon (apple-touch-icon / web manifest / sized <link rel=icon>), if at least GOOD_PX;
  4. Google's icon at any size down to MIN_PX (slightly soft, still better than no logo).
Everything is cached in tools/merchants/.cache, so re-runs are offline unless --refresh.
For merchants marked "app" it writes a 128x128 WebP to core/ui/src/main/res/drawable-nodpi/merchant_<key>.webp.
Merchants without a usable logo get Tally's letter tile in the app.

Also writes:
  - core/data/src/main/assets/merchants.json  the in-app catalog (app merchants only)
  - core/ui/.../MerchantLogos.kt               key -> drawable lookup, so R8 keeps the images
  - tools/merchants/.cache/sheet.png           every app logo on one page, to eyeball before committing
"""
from __future__ import annotations

import io
import json
import sys
import re
import subprocess
import urllib.error
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
MASTER = ROOT / "tools/merchants/merchants-1000.json"
REJECTS = ROOT / "tools/merchants/rejects.json"
CACHE = ROOT / "tools/merchants/.cache"
RES = ROOT / "core/ui/src/main/res/drawable-nodpi"
CATALOG = ROOT / "core/data/src/main/assets/merchants.json"
LOOKUP = ROOT / "core/ui/src/main/kotlin/com/notjedi/tally/core/ui/MerchantLogos.kt"
GOOD_PX = 96
MIN_PX = 48
OUT_PX = 128
SIMPLE_ICONS = "https://cdn.jsdelivr.net/npm/simple-icons@16.37.0"
UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130 Safari/537.36"


def fetch(domain: str, refresh: bool) -> bytes | None:
    """Raw icon bytes for a domain, or None when Google has nothing for it."""
    cached = CACHE / f"{domain}.bin"
    missing = CACHE / f"{domain}.none"
    if not refresh and cached.exists():
        return cached.read_bytes()
    if not refresh and missing.exists():
        return None
    for host in (domain, "www." + domain):
        url = f"https://www.google.com/s2/favicons?domain={host}&sz=256"
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}), timeout=20) as r:
                if r.status == 200:
                    data = r.read()
                    cached.write_bytes(data)
                    missing.unlink(missing_ok=True)
                    return data
        except urllib.error.HTTPError:
            continue  # 404 = no icon (Google serves its globe with a 404)
        except Exception as e:
            print(f"  ! {domain}: {e}", file=sys.stderr)
    missing.write_text("")
    return None


def get(url: str, timeout: int = 15) -> bytes | None:
    try:
        with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": UA}), timeout=timeout) as r:
            return r.read() if r.status == 200 else None
    except Exception:
        return None


def site_icon(domain: str, refresh: bool) -> bytes | None:
    """The site's own largest app icon, from its homepage <link> tags or web manifest."""
    cached, missing = CACHE / f"{domain}.site.bin", CACHE / f"{domain}.site.none"
    if not refresh and cached.exists():
        return cached.read_bytes()
    if not refresh and missing.exists():
        return None
    base = f"https://{domain}/"
    html = (get(base) or get(f"https://www.{domain}/") or b"").decode("utf-8", "replace")
    found = []  # (size, url)
    for tag in re.findall(r"<link\b[^>]*>", html, flags=re.I):
        rel = re.search(r'rel=["\']([^"\']+)', tag, re.I)
        href = re.search(r'href=["\']([^"\']+)', tag, re.I)
        if not rel or not href or "icon" not in rel.group(1).lower():
            continue
        sizes = re.search(r'sizes=["\'](\d+)x\d+', tag, re.I)
        size = int(sizes.group(1)) if sizes else (180 if "apple" in rel.group(1).lower() else 0)
        found.append((size, urllib.parse.urljoin(base, href.group(1))))
        if "manifest" in rel.group(1).lower():
            pass
    man = re.search(r'<link\b[^>]*rel=["\']manifest["\'][^>]*href=["\']([^"\']+)', html, re.I) or \
        re.search(r'<link\b[^>]*href=["\']([^"\']+)["\'][^>]*rel=["\']manifest', html, re.I)
    if man:
        murl = urllib.parse.urljoin(base, man.group(1))
        try:
            for ic in json.loads(get(murl) or b"{}").get("icons", []):
                size = max((int(x.split("x")[0]) for x in str(ic.get("sizes", "0x0")).split() if "x" in x), default=0)
                found.append((size, urllib.parse.urljoin(murl, ic["src"])))
        except Exception:
            pass
    found.append((180, base + "apple-touch-icon.png"))
    for _, url in sorted(found, key=lambda x: -x[0]):
        data = get(url)
        if data and usable(data, GOOD_PX) is not None:
            cached.write_bytes(data)
            return data
    missing.write_text("")
    return None


def usable(data: bytes | None, min_px: int) -> Image.Image | None:
    if not data:
        return None
    if data.lstrip()[:5] in (b"<?xml", b"<svg ") or b"<svg" in data[:300]:
        data = rasterize_svg(data)
        if not data:
            return None
    try:
        im = Image.open(io.BytesIO(data))
        if getattr(im, "n_frames", 1) > 1 and im.format == "ICO":
            im = max((Image.open(io.BytesIO(data)) for _ in [0]), key=lambda i: i.size[0])
        im.load()
    except Exception:
        return None
    if min(im.size) < min_px:
        return None
    return im.convert("RGBA")


def rasterize_svg(data: bytes) -> bytes | None:
    try:
        return subprocess.run(["magick", "-background", "none", "-density", "384", "svg:-", "-resize", "256x256", "png:-"],
                              input=data, capture_output=True, timeout=30, check=True).stdout
    except Exception:
        return None


_SI = None


def simple_icons() -> dict:
    """Normalised title/slug -> icon data, from the Simple Icons package (cached)."""
    global _SI
    if _SI is None:
        path = CACHE / "simple-icons.json"
        if not path.exists():
            path.write_bytes(get(f"{SIMPLE_ICONS}/data/simple-icons.json", 60) or b"[]")
        data = json.loads(path.read_text())
        icons = data["icons"] if isinstance(data, dict) else data
        _SI = {}
        for ic in icons:
            slug = ic.get("slug") or re.sub(r"[^a-z0-9]", "", ic["title"].lower())
            ic["slug"] = slug
            _SI.setdefault(norm(ic["title"]), ic)
            _SI.setdefault(slug, ic)
    return _SI


def norm(s: str) -> str:
    return re.sub(r"[^a-z0-9]", "", s.lower().replace("&", "and"))


def simple_icon(m: dict) -> Image.Image | None:
    si = simple_icons()
    ic = si.get(norm(m["name"])) or si.get(norm(m["key"])) or si.get(norm(m["domain"].split(".")[0]))
    if not ic:
        return None
    svg = CACHE / f"si_{ic['slug']}.svg"
    if not svg.exists():
        data = get(f"{SIMPLE_ICONS}/icons/{ic['slug']}.svg")
        if not data:
            return None
        svg.write_bytes(data)
    path = re.search(r' d="([^"]+)"', svg.read_text())
    if not path:
        return None
    hexc = ic["hex"]
    r, g, b = (int(hexc[i:i + 2], 16) / 255 for i in (0, 2, 4))
    lin = lambda c: c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    ink = "#16150F" if 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b) > 0.45 else "#FFFFFF"
    # Brand colour fills the tile; the glyph sits in the middle ~52%, like the app's monogram tiles.
    tile = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="256" height="256">'
            f'<rect width="24" height="24" fill="#{hexc}"/>'
            f'<g transform="translate(5.76 5.76) scale(0.52)"><path fill="{ink}" d="{path.group(1)}"/></g></svg>')
    return usable(rasterize_svg(tile.encode()), GOOD_PX)


def best(m: dict, refresh: bool) -> tuple[Image.Image | None, str]:
    g = fetch(m["domain"], refresh)
    im = usable(g, GOOD_PX)
    if im is not None:
        return im, "google"
    im = simple_icon(m)
    if im is not None:
        return im, "simple-icons"
    im = usable(site_icon(m["domain"], refresh), GOOD_PX)
    if im is not None:
        return im, "site"
    im = usable(g, MIN_PX)
    return (im, "google-small") if im is not None else (None, "none")


def main(refresh: bool):
    CACHE.mkdir(parents=True, exist_ok=True)
    RES.mkdir(parents=True, exist_ok=True)
    CATALOG.parent.mkdir(parents=True, exist_ok=True)
    merchants = json.loads(MASTER.read_text())

    rejects = set(json.loads(REJECTS.read_text())["keys"]) if REJECTS.exists() else set()
    with ThreadPoolExecutor(8) as pool:
        results = list(pool.map(lambda m: (None, "rejected") if m["key"] in rejects else best(m, refresh), merchants))
    images = [im for im, _ in results]

    for old in RES.glob("merchant_*.webp"):
        old.unlink()
    catalog, keys, sheet = [], [], []
    for m, im, (_, src) in zip(merchants, images, results):
        m["logo"] = im is not None
        m["logo_source"] = src
        if not m["app"]:
            continue
        if im is not None:
            im.resize((OUT_PX, OUT_PX), Image.LANCZOS).save(RES / f"merchant_{m['key']}.webp", "WEBP", quality=90, method=6)
            keys.append(m["key"])
            sheet.append((m["name"], im))
        catalog.append({k: m[k] for k in ("key", "name", "domain", "category", "region", "aliases", "logo")})

    CATALOG.write_text(json.dumps(catalog, indent=1, ensure_ascii=False) + "\n")
    MASTER.write_text(json.dumps(merchants, indent=1, ensure_ascii=False) + "\n")
    write_lookup(keys)
    write_sheet(sheet)
    app = [m for m in merchants if m["app"]]
    print(f"app: {sum(m['logo'] for m in app)}/{len(app)} with logos · all: {sum(m['logo'] for m in merchants)}/{len(merchants)}")
    from collections import Counter
    print("app logo sources:", dict(Counter(m["logo_source"] for m in app)))
    print("no logo (letter tile):", ", ".join(m["name"] for m in app if not m["logo"]))


def write_lookup(keys):
    entries = "\n".join(f'        "{k}" -> R.drawable.merchant_{k}' for k in sorted(keys))
    LOOKUP.write_text(f'''package com.notjedi.tally.core.ui

import androidx.annotation.DrawableRes

// Generated by tools/merchants/fetch_logos.py. Don't edit by hand.

/** Bundled logos for catalog merchants, by catalog key. Null = no logo; use the letter tile. */
object MerchantLogos {{
    @DrawableRes
    fun of(key: String?): Int? = when (key) {{
{entries}
        else -> null
    }}

    const val COUNT = {len(keys)}
}}
''')


def write_sheet(items, cols=20, cell=96):
    rows = (len(items) + cols - 1) // cols
    page = Image.new("RGB", (cols * cell, rows * (cell + 18)), "#F3F0E8")
    draw = ImageDraw.Draw(page)
    for i, (name, im) in enumerate(items):
        x, y = (i % cols) * cell, (i // cols) * (cell + 18)
        tile = Image.new("RGBA", (72, 72), "white")
        tile.alpha_composite(im.resize((72, 72), Image.LANCZOS))
        mask = Image.new("L", (72, 72), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, 71, 71), radius=20, fill=255)
        page.paste(tile.convert("RGB"), (x + 12, y + 6), mask)
        draw.text((x + 4, y + 82), name[:15], fill="#16150F")
    page.save(CACHE / "sheet.png")


if __name__ == "__main__":
    main("--refresh" in sys.argv)
