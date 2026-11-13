#!/usr/bin/env python3
"""Fetches merchant logos once and bundles them into the app. Run by hand; never at build time or in the app.

Usage: python3 tools/merchants/fetch_logos.py [--refresh]

Reads tools/merchants/merchants-1000.json (see merge.py) and, for every merchant, picks the first of:
  1. Google's favicon service (the site's own icon) at 128px or more;
  2. the brand's Android app icon from Google Play (512px), when the app's title matches the brand;
  3. aegis-icons (CC0, full-colour remakes of app icons), matched by name;
  4. Stratum's icon set (GPL-3.0), matched by website;
  5. Google's icon at 96-127px;
  6. the site's own app icon (apple-touch-icon / web manifest / sized <link rel=icon>) at 128px or more.
No match = the letter tile in the app. Nothing below 96px and no black-and-white glyph packs.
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

sys.path.insert(0, str(Path(__file__).resolve().parent))
from subcategories import subcategory_for  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
MASTER = ROOT / "tools/merchants/merchants-1000.json"
REJECTS = ROOT / "tools/merchants/rejects.json"
CACHE = ROOT / "tools/merchants/.cache"
RES = ROOT / "core/ui/src/main/res/drawable-nodpi"
CATALOG = ROOT / "core/data/src/main/assets/merchants.json"
LOOKUP = ROOT / "core/ui/src/main/kotlin/com/notjedi/tally/core/ui/MerchantLogos.kt"
GOOD_PX = 128
MIN_PX = 96
PACKS = CACHE / "packs"
OUT_PX = 128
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


def norm(s: str) -> str:
    return re.sub(r"[^a-z0-9]", "", s.lower().replace("&", "and"))


OVERRIDES = json.loads((ROOT / "tools/merchants/overrides.json").read_text()) if (ROOT / "tools/merchants/overrides.json").exists() else {}


def play_details(app_id: str) -> tuple[str, str, str] | None:
    """(title, developer, icon url) of a Play Store app."""
    page = (get(f"https://play.google.com/store/apps/details?id={app_id}&gl=IN&hl=en", 25) or b"").decode("utf-8", "replace")
    title = re.search(r'<meta property="og:title" content="([^"]+)"', page)
    icon = re.search(r'<meta property="og:image" content="([^"]+)"', page)
    dev = re.search(r'/store/apps/developer\?id=([^"&]+)', page)
    if not title or not icon:
        return None
    return title.group(1), urllib.parse.unquote_plus(dev.group(1)) if dev else "", icon.group(1)


def play_icon(m: dict, refresh: bool) -> bytes | None:
    """The brand's own Android app icon from Google Play: an app titled like the brand or published by it."""
    cached, missing = CACHE / f"play_{m['key']}.bin", CACHE / f"play_{m['key']}.none"
    if not refresh and cached.exists():
        return cached.read_bytes()
    if not refresh and missing.exists():
        return None
    forced = OVERRIDES.get("play", {}).get(m["key"])
    if forced:
        ids = [forced]
    else:
        q = urllib.parse.quote(m["name"])
        page = (get(f"https://play.google.com/store/search?q={q}&c=apps&gl=IN&hl=en", 25) or b"").decode("utf-8", "replace")
        ids = list(dict.fromkeys(re.findall(r"/store/apps/details\?id=([\w.]+)", page)))[:4]
    brand = norm(m["name"])
    dom = norm(m["domain"].split(".")[0])
    for app_id in ids:
        d = play_details(app_id)
        if not d:
            continue
        title, dev, icon = d
        t = norm(title.split(" - ")[0].split(":")[0])
        dv = norm(dev)
        by_title = t.startswith(brand) or (len(dom) >= 3 and t.startswith(dom)) or (brand.startswith(t) and len(t) >= 4)
        # "YONO SBI" is published by "State Bank of India"; long brand names only, so "Ola" doesn't match "Olacabs Fans".
        by_dev = len(brand) >= 5 and (dv.startswith(brand) or brand.startswith(dv) and len(dv) >= 5)
        junk = any(w in title.lower() for w in ("fan", "guide", "unofficial", "tips", "wallpaper", "mock test"))
        if not (forced or ((by_title or by_dev) and not junk)):
            continue
        data = get(re.sub(r"=[swh]\d+.*$", "", icon) + "=s256")
        if data and usable(data, GOOD_PX) is not None:
            cached.write_bytes(data)
            (CACHE / f"play_{m['key']}.id").write_text(app_id)
            return data
    missing.write_text("")
    return None


def clone_packs():
    """Shallow copies of the two icon packs, once."""
    PACKS.mkdir(parents=True, exist_ok=True)
    if not (PACKS / "aegis").exists():
        subprocess.run(["git", "clone", "-q", "--depth", "1", "https://github.com/aegis-icons/aegis-icons.git", str(PACKS / "aegis")], check=True)
    if not (PACKS / "stratum").exists():
        subprocess.run(["git", "clone", "-q", "--depth", "1", "--filter=blob:none", "--sparse",
                        "https://github.com/stratumauth/app.git", str(PACKS / "stratum")], check=True)
        subprocess.run(["git", "-C", str(PACKS / "stratum"), "sparse-checkout", "set", "--skip-checks", "icons", "extraicons", "icons.csv"], check=True)


_AEGIS, _STRATUM = None, None


def aegis_index() -> dict:
    global _AEGIS
    if _AEGIS is None:
        _AEGIS = {}
        for f in sorted((PACKS / "aegis/icons/1_Primary").glob("*.svg")):
            _AEGIS.setdefault(norm(f.stem), f)
    return _AEGIS


def stratum_index() -> dict:
    """Website domain -> icon file, from Stratum's icons.csv (light-theme icons only)."""
    global _STRATUM
    if _STRATUM is None:
        import csv
        _STRATUM = {}
        with open(PACKS / "stratum/icons.csv", newline="", encoding="utf-8") as fh:
            for row in csv.DictReader(fh):
                host = urllib.parse.urlparse(row["url"]).netloc.lower().removeprefix("www.")
                f = PACKS / "stratum/icons" / f"{row['icon']}.png"
                if host and f.exists():
                    _STRATUM.setdefault(host, f)
    return _STRATUM


def aegis_icon(m: dict) -> Image.Image | None:
    f = aegis_index().get(norm(m["name"])) or aegis_index().get(norm(m["domain"].split(".")[0]))
    return usable(f.read_bytes(), GOOD_PX) if f else None


def stratum_icon(m: dict) -> Image.Image | None:
    f = stratum_index().get(m["domain"])
    return usable(f.read_bytes(), GOOD_PX) if f else None


def best(m: dict, refresh: bool, skip: set = frozenset()) -> tuple[Image.Image | None, str]:
    g = fetch(m["domain"], refresh)
    for name, get_im in (
        ("google", lambda: usable(g, GOOD_PX)),
        ("play", lambda: usable(play_icon(m, refresh), GOOD_PX)),
        ("aegis", lambda: aegis_icon(m)),
        ("stratum", lambda: stratum_icon(m)),
        ("google-96", lambda: usable(g, MIN_PX)),
        ("site", lambda: usable(site_icon(m["domain"], refresh), GOOD_PX)),
    ):
        if name in skip:
            continue
        im = get_im()
        if im is not None:
            return im, name
    return None, "none"


def main(refresh: bool):
    CACHE.mkdir(parents=True, exist_ok=True)
    RES.mkdir(parents=True, exist_ok=True)
    CATALOG.parent.mkdir(parents=True, exist_ok=True)
    merchants = json.loads(MASTER.read_text())

    clone_packs()
    rejects = set(json.loads(REJECTS.read_text())["keys"]) if REJECTS.exists() else set()
    with ThreadPoolExecutor(8) as pool:
        results = list(pool.map(lambda m: (None, "rejected") if m["key"] in rejects
                                else best(m, refresh, {r.split(":")[1] for r in rejects if r.startswith(m["key"] + ":")}), merchants))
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
        entry = {k: m[k] for k in ("key", "name", "domain", "category", "region", "aliases", "logo")}
        entry["category"] = subcategory_for(m)
        catalog.append(entry)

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
