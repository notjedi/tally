#!/usr/bin/env python3
"""Generates Tally's category icon set from Lucide (ISC licence, lucide.dev).

Usage: python3 tools/icons/gen_category_icons.py <path to lucide-static package>
  (get it with: npm pack lucide-static && tar -xzf lucide-static-*.tgz)

Writes core/designsystem/src/main/kotlin/com/notjedi/tally/core/designsystem/icon/CategoryGlyphs.kt:
every icon in GLYPHS below as an ImageVector in Tally's stroke style, with search words.
Keys are the Lucide names, stored in category.icon. Edit GLYPHS and re-run to change the set.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "core/designsystem/src/main/kotlin/com/notjedi/tally/core/designsystem/icon/CategoryGlyphs.kt"

# (group, lucide names). Order is the order in the icon picker.
GLYPHS = [
    ("Food", "utensils utensils-crossed chef-hat coffee cup-soda beer wine martini pizza sandwich hamburger soup salad "
             "ice-cream-cone cake-slice cookie croissant egg-fried fish drumstick beef apple banana carrot candy popcorn milk"),
    ("Shopping", "shopping-bag shopping-cart shopping-basket store tag gift package shirt footprints glasses watch gem "
                 "sparkles scissors spray-can smartphone laptop headphones monitor camera tv gamepad-2 book"),
    ("Transport", "car car-taxi-front bus train-front tram-front bike motorbike fuel plug-zap parking-meter route "
                  "map-pin navigation truck ship"),
    ("Travel", "plane plane-takeoff luggage hotel bed tent-tree mountain palmtree map ticket globe compass tree-palm"),
    ("Home", "house building sofa lamp bath washing-machine refrigerator hammer wrench paint-roller key "
             "baby dog cat paw-print leaf flower-2 trees"),
    ("Bills", "zap droplet flame wifi phone smartphone-charging receipt file-text calendar-clock repeat cloud server "
              "radio satellite-dish"),
    ("Health", "heart-pulse pill stethoscope syringe hospital toothbrush activity dumbbell brain eye"),
    ("Fun", "film clapperboard music headphones gamepad trophy party-popper drama dice-5 palette camera ferris-wheel"),
    ("Money", "wallet credit-card banknote coins piggy-bank landmark trending-up chart-line chart-pie bitcoin "
              "hand-coins badge-indian-rupee percent receipt-indian-rupee scale briefcase"),
    ("Learning", "graduation-cap school book-open notebook-pen pencil library languages"),
    ("People", "users user baby heart-handshake handshake church hand-heart smile"),
    ("Other", "grid-3x3 circle-dashed star bookmark flag box archive circle-question-mark"),
]


def num(v: float) -> str:
    s = f"{v:.3f}".rstrip("0").rstrip(".")
    return s if s not in ("-0", "") else "0"


def to_path(tag: str, a: dict) -> str:
    f = lambda k, d=0.0: float(a.get(k, d))
    if tag == "path":
        return a["d"]
    if tag == "circle":
        cx, cy, r = f("cx"), f("cy"), f("r")
        return f"M{num(cx - r)} {num(cy)}a{num(r)} {num(r)} 0 1 0 {num(2 * r)} 0a{num(r)} {num(r)} 0 1 0 {num(-2 * r)} 0"
    if tag == "ellipse":
        cx, cy, rx, ry = f("cx"), f("cy"), f("rx"), f("ry")
        return f"M{num(cx - rx)} {num(cy)}a{num(rx)} {num(ry)} 0 1 0 {num(2 * rx)} 0a{num(rx)} {num(ry)} 0 1 0 {num(-2 * rx)} 0"
    if tag == "rect":
        x, y, w, h = f("x"), f("y"), f("width"), f("height")
        rx = min(f("rx", f("ry")), w / 2, h / 2)
        if rx <= 0:
            return f"M{num(x)} {num(y)}h{num(w)}v{num(h)}h{num(-w)}z"
        return (f"M{num(x + rx)} {num(y)}h{num(w - 2 * rx)}a{num(rx)} {num(rx)} 0 0 1 {num(rx)} {num(rx)}"
                f"v{num(h - 2 * rx)}a{num(rx)} {num(rx)} 0 0 1 {num(-rx)} {num(rx)}h{num(-(w - 2 * rx))}"
                f"a{num(rx)} {num(rx)} 0 0 1 {num(-rx)} {num(-rx)}v{num(-(h - 2 * rx))}a{num(rx)} {num(rx)} 0 0 1 {num(rx)} {num(-rx)}z")
    if tag == "line":
        return f"M{num(f('x1'))} {num(f('y1'))}L{num(f('x2'))} {num(f('y2'))}"
    if tag in ("polyline", "polygon"):
        pts = a["points"].replace(",", " ").split()
        xy = [f"{pts[i]} {pts[i + 1]}" for i in range(0, len(pts), 2)]
        return "M" + "L".join(xy) + ("z" if tag == "polygon" else "")
    raise ValueError(tag)


def svg_nodes(pkg: Path, name: str):
    """[(tag, attrs)] for every shape in icons/<name>.svg, or None if Lucide has no such icon."""
    f = pkg / "icons" / f"{name}.svg"
    if not f.exists():
        return None
    out = []
    for tag, attrs in re.findall(r"<(path|circle|ellipse|rect|line|polyline|polygon)\b([^>]*)/?>", f.read_text()):
        out.append((tag, dict(re.findall(r'([\w-]+)="([^"]*)"', attrs))))
    return out


def main(pkg: Path):
    tags = json.loads((pkg / "tags.json").read_text())
    seen, entries, missing = set(), [], []
    for group, names in GLYPHS:
        for name in names.split():
            if name in seen:
                continue
            nodes = svg_nodes(pkg, name)
            if not nodes:
                missing.append(name)
                continue
            seen.add(name)
            paths = [to_path(t, a) for t, a in nodes]
            words = sorted({w.lower() for w in tags.get(name, []) + name.split("-") + [group]})
            entries.append((name, group, words, paths))
    body = []
    for name, group, words, paths in entries:
        ps = ", ".join(json.dumps(p) for p in paths)
        ws = ", ".join(json.dumps(w) for w in words)
        body.append(f'        Glyph("{name}", "{group}", listOf({ws}), listOf({ps})),')
    OUT.write_text(f'''package com.notjedi.tally.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// Generated by tools/icons/gen_category_icons.py from Lucide (ISC licence, lucide.dev). Don't edit by hand.

/** Icons for categories and groups: {len(entries)} Lucide glyphs in Tally's stroke style, searchable by word. */
object CategoryGlyphs {{
    class Glyph internal constructor(val key: String, val group: String, val words: List<String>, private val paths: List<String>) {{
        val vector: ImageVector by lazy(LazyThreadSafetyMode.NONE) {{
            ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {{
                paths.forEach {{ d ->
                    addPath(
                        pathData = addPathNodes(d), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f,
                        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                    )
                }}
            }}.build()
        }}
    }}

    val all: List<Glyph> = listOf(
{chr(10).join(body)}
    )

    private val byKey = all.associateBy {{ it.key }}

    fun of(key: String?): ImageVector? = byKey[key]?.vector

    /** Glyphs whose name or tags start with any word of [query]. Empty query = all. */
    fun search(query: String): List<Glyph> {{
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all
        return all.filter {{ g -> g.words.any {{ it.startsWith(q) }} }}
    }}
}}
''')
    print(f"{len(entries)} icons -> {OUT.relative_to(ROOT)}")
    if missing:
        print("not in this Lucide version:", " ".join(missing))


if __name__ == "__main__":
    main(Path(sys.argv[1]))
