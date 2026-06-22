# Brand Logo Images — Design

**Date:** 2026-06-22
**Branch:** `feat/foundation`
**Supersedes the deferred item:** "Real brand-logo IMAGE assets" in `docs/superpowers/plans/2026-06-14-cashew-informed-improvements.md` (New deferred items table) and Chunk 2's logo-image follow-up in `docs/superpowers/plans/2026-06-14-cashew-redesign-build.md`.

## Goal

Upgrade `BrandLogo` from brand-colored monograms to **real logo images** for the merchants/banks that appear in Indian bank SMS, while keeping `:core` a pure resolver, shipping no image-loading library, and respecting trademark/licensing (repo is GPL-3.0).

Today: `BrandRegistry.brandColorArgb(name)` resolves a normalized name → ARGB brand color; `BrandLogo` renders a solid brand-color tile + 1–2 letter monogram, or a soft-tint tile + category emoji. No logo image assets exist.

## Approved decisions

| Decision | Choice |
|---|---|
| Asset source | **simple-icons (CC0)** for marks it covers, **+ individually-audited official-color logos** for high-value gaps. Skip any mark whose terms forbid redistribution (most bank press-kits) → those stay monograms. |
| Module wiring | **App resolves; `:design` stays domain-free.** `:core` returns a stable brand *slug*; `:design` `BrandAssets.drawableForSlug(slug)` maps slug → `R.drawable`; app threads the resolved `logoRes` into the design components. |
| Trademark surface | **New in-app About/Licenses screen** + repo `THIRD-PARTY-NOTICES.md`. |

### Why slug, not `Drawable(resId)`, in `:core`

The task asked for a `Drawable(resId)` variant on `resolve()`. That is **not buildable in pure `:core`**: a drawable id is `com.notjedi.tally.design.R.drawable.*`, and `:core` does not (and must not) depend on `:design` — the dependency runs the other way (app → core, app → design; design ⊥ core). The pure-core equivalent is a stable **slug** (`"zomato"`, `"hdfc"`); the `:design` layer — which owns the assets and the `R` class — maps slug → resId. This keeps `BrandRegistry` a pure, unit-testable resolver with **zero Android-resource coupling** and is the literal intent of "leaves room for a future Drawable variant" from the Chunk 2 plan.

## Architecture

### 1. `:core` — `BrandRegistry` + `BrandLogoSpec`

New sealed type (pure Kotlin, no Android):

```kotlin
sealed interface BrandLogoSpec {
    /** Resolved brand color (ARGB), or null when no brand matched. */
    val colorArgb: Int?

    /** A known brand: render its logo asset (design resolves slug→drawable; monogram if absent). */
    data class Logo(val slug: String, override val colorArgb: Int) : BrandLogoSpec

    /** No brand matched: render initials of the name; colorArgb null so the caller picks a fallback. */
    data class Monogram(override val colorArgb: Int?) : BrandLogoSpec
}
```

`Brand` gains a resource-safe `slug` (lowercase `[a-z0-9_]`; aliases share a slug — `gpay`/`google pay` → `googlepay`, `sbi`/`state bank` → `sbi`). New API:

```kotlin
fun resolve(name: String?): BrandLogoSpec
//  match     -> Logo(slug, argb)
//  no match  -> Monogram(colorArgb = null)
```

`brandColorArgb(name)` is **reimplemented as `resolve(name).colorArgb`** — preserves every existing `BrandRegistryTest` assertion (matched → color, unknown/blank → null) and keeps the cred-vs-"credit" guard and longest-key-first ordering unchanged. All existing app call sites that read `brandColorArgb` keep working untouched.

Semantics note: `resolve` returns `Logo(slug, …)` for **any** matched brand, even one whose art `:design` hasn't shipped yet. "Does an asset exist?" is owned solely by `:design` (the asset truth source); a missing asset degrades gracefully to monogram. `:core` never enumerates filenames.

### 2. `:design` — `BrandAssets` + `BrandLogo`

New `object BrandAssets` (co-located with the drawables, references `R`):

```kotlin
object BrandAssets {
    /** Drawable for a brand slug, or null when no asset is shipped (→ monogram fallback). */
    @DrawableRes fun drawableForSlug(slug: String): Int? = when (slug) {
        "zomato" -> R.drawable.brand_zomato
        "netflix" -> R.drawable.brand_netflix
        // …one arm per shipped asset; unmapped slug -> null
        else -> null
    }
}
```

`BrandLogo` gains one optional param and a third render branch. **Precedence: `logoRes` > `emoji` > `monogram`.** A real logo is the strongest merchant/bank identifier, so it wins over the category emoji for known brands (deliberate behavior change; Roborazzi baselines capture it).

```kotlin
@Composable
fun BrandLogo(
    name: String,
    tint: Color,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    @DrawableRes logoRes: Int? = null,   // NEW
    size: Dp = 40.dp,
)
```

- `logoRes != null` → logo tile: a `size` rounded-square (same `RoundedCornerShape(size * 0.36f)`) on a **clean light tile** (`Color.White`, hairline `onSurface` α0.08 outline for light-mode separation) with `Image(painterResource(logoRes), contentDescription = name)` centered with ~`size*0.18` inset. The light tile keeps multicolor marks legible in both themes and reads as a recognizable logo chip.
- `emoji != null` → existing soft-tint + emoji tile (unchanged).
- else → existing solid `tint` + monogram (unchanged).

`contentDescription = name` adds accessibility and gives the Roborazzi/Robolectric test a stable node to assert on.

### 3. `:app` — wiring (composable-side, mirroring the existing pattern)

Recon finding: brand **color is already resolved composable-side** (`BrandRegistry.brandColorArgb(name)?.let { Color(it) }` at each call site); the `leadingColor` on the VM UI models is only a neutral-gray fallback. So `logoRes` resolves at **the same spots — no ViewModel / UI-model changes.**

`AccountCard` and `TransactionRow` (`:design`) each gain `@DrawableRes logoRes: Int? = null`, passed straight into their inner `BrandLogo`. A single DRY app-level helper bridges `:core` (resolve) and `:design` (asset map):

```kotlin
// app :: ui/components/BrandLogoResolve.kt  (app depends on both :core and :design)
@DrawableRes
fun brandLogoRes(name: String?): Int? =
    (BrandRegistry.resolve(name) as? BrandLogoSpec.Logo)?.let { BrandAssets.drawableForSlug(it.slug) }
```

Each call site adds one line next to the existing color line, e.g.:
```kotlin
TransactionRow(
    merchant = txn.merchant,
    leadingColor = BrandRegistry.brandColorArgb(txn.merchant)?.let { Color(it) } ?: Color(txn.leadingColor),
    logoRes = brandLogoRes(txn.merchant),   // NEW
    …
)
```

Call sites (from recon): `HomeScreen` (accounts + txns), `TransactionsScreen`, `AccountDetailScreen`, `AccountsScreen` (assets + liabilities), `AccountPickerSheet`, `AddEditTxnScreen`'s `AccountLogo` helper. `CategoryPickerSheet` tiles are categories (no brand) → unchanged, keep emoji.

## Asset sourcing & licensing

**This repo is GPL-3.0. Brand logos are trademarks, usable only nominatively. We do NOT relicense them under the repo license.**

### Sourcing policy (applied per mark)

1. **simple-icons (CC0-1.0)** — primary source. Fetch real single-path SVG data from the simple-icons CDN/repo, convert to an Android `<vector>` (one `<path>`, `android:fillColor` = the mark's **official brand hex**, viewport 24×24). CC0 covers the icon authorship; nominative use covers the trademark. Covers (verify at build): Netflix, Spotify, YouTube, Uber, Amazon, Amazon Pay, Flipkart, Myntra, PhonePe, Paytm, Google Pay, Swiggy, Zomato, Ola, IRCTC?, Visa, Mastercard, American Express, HSBC, Citi, Standard Chartered, ChatGPT/OpenAI, Claude, Airbnb, IKEA, Decathlon, Starbucks, McDonald's, Domino's, KFC — final list confirmed against the live index during implementation.
2. **Audited gaps** — for high-value marks simple-icons lacks (e.g. Nykaa, Hotstar, Zepto, Blinkit, Instamart, Rapido, BigBasket, Groww, Zerodha, Meesho, RuPay), source the official mark **as SVG** and hand-translate its path data to an Android `<vector>` (multi-`<path>` with per-path `fillColor` for multicolor marks), **only when (a) its brand-asset terms permit redistribution for identification and (b) the SVG is flat-fill (no gradients/masks/filters — those don't translate to a clean vector)**. Record the source + terms verdict per mark in `THIRD-PARTY-NOTICES.md`. Marks failing either gate stay monograms.
3. **Skip** — any mark whose terms forbid redistribution (most **bank press-kits**: HDFC, ICICI, SBI, Axis, Kotak, etc.) stays a **monogram**. No slug arm is added in `BrandAssets`, so `resolve` → `Logo(slug,…)` → `drawableForSlug` → null → monogram with the brand color. This is the intended, safe default for restricted marks.
4. Use **unmodified, official-color** marks only (strongest nominative-use position) — no recoloring beyond simple-icons' documented single brand color, no stylizing.

### Honest constraints (flagged for the plan)

- **Vectors only — no raster:** the build host has **no `cwebp`/ImageMagick/rsvg/inkscape** (verified). So all assets are Android `<vector>` XML, authored by translating fetched SVG path data. No WebP/PNG bundling, no image tooling needed.
- **Network:** asset acquisition uses `curl` (verified working) to fetch exact SVG bytes from the simple-icons raw repo / brand SVG sources — `curl`, not `WebFetch`, so path data is byte-exact (not LLM-reformatted). If network is unavailable mid-build, ship whatever vectors landed; remaining slugs degrade to monogram.
- **No hand-drawn paths:** logo path data is fetched from real sources, never reconstructed from memory (would yield wrong marks).
- Realistic outcome: **~40–60 marks shipped** as flat-fill vectors (CC0 + permissive gaps), banks and restricted/gradient marks remain monograms. Not a hard 100.

### Footprint budget

Flat-fill vectors ~0.5–4KB each → target **~80–250KB total** under `design/src/main/res/drawable/`. Verified with `du -sh` before commit.

## About/Licenses screen + NOTICE

- **`THIRD-PARTY-NOTICES.md`** (repo root): trademark statement — *"All trademarks and logos are property of their respective owners and are used for identification (nominative) purposes only."* — plus simple-icons CC0-1.0 attribution + license pointer, and the per-mark sourcing/audit table.
- **New `:app` `ui/about/AboutScreen.kt`**: app name/version, GPL-3.0 line (links to `LICENSE`), the trademark statement, and the simple-icons CC0 attribution. Reachable via a new **"About" row in `MoreScreen`** + a nav destination. Long-form notice text loaded from `res/raw` (or rendered inline) — KISS, no extra deps.

## Testing & Roborazzi

- **`:core` `BrandRegistryTest`** (extend): `resolve("Zomato")` → `Logo("zomato", 0xFFE23744)`; `resolve("Some Local Kirana")` → `Monogram(null)`; cred-guard still yields `Monogram(null)` for "Salary credited"; `brandColorArgb` parity assertions stay green.
- **`:design` `BrandLogoTest`** (add the drawable-path case): render `BrandLogo(name="Netflix", tint=…, logoRes=R.drawable.brand_netflix)`; assert `onNodeWithContentDescription("Netflix").assertIsDisplayed()` **and** the monogram text ("N") is **not** displayed (logo wins). Keep the 3 existing monogram/emoji cases.
- **`:design` `ComponentGalleryScreenshotTest`**: add a logo-tile variant to the gallery row so it appears in the gallery baselines.
- **Re-record Roborazzi baselines** (controller runs after, per build rules — not inline): `:design` (gallery) and `:app` (home, transactions, accounts, account-detail, add-txn). Command: `./gradlew :design:recordRoborazzi :app:recordRoborazzi --console=plain`. Eyeball a few diffs to confirm logos render and unrelated screens are untouched.

## Build sequence (detail belongs in the plan)

1. `:core` — `BrandLogoSpec` + `resolve()` + slugs; reimplement `brandColorArgb`; extend `BrandRegistryTest`. Gate: `:core:test`.
2. `:design` — `BrandAssets` stub (empty `when`), `BrandLogo` logo branch, `BrandLogoTest` drawable case (against the first asset), gallery variant. Gate: `:design:test` (assemble only until assets land).
3. Assets — `curl` CC0 SVGs + permissible-gap SVGs, translate each to `<vector>` → `drawable/`; fill `BrandAssets.drawableForSlug` arms; write `THIRD-PARTY-NOTICES.md`. Gate: footprint `du -sh` + `:design:assembleDebug` (lint catches malformed vectors).
4. `:app` — `brandLogoRes` helper + thread `logoRes` through the ~6 composable call sites; `AboutScreen` + `MoreScreen` row + nav. Gate: `:app:assembleDebug` + touched tests.
5. Re-record Roborazzi baselines (`:design` + `:app`); commit per task.

## Out of scope

- Coil / any image-loading library (KISS — `painterResource` only).
- Logos for redistribution-restricted banks (stay monograms).
- Category-emoji-on-`TransactionRow` join (separate deferred item).
- India/UAE locale category pack (separate deferred item).
- Animating the logo tile / shared-element transitions.

## Risks & fallbacks

| Risk | Mitigation |
|---|---|
| Network unavailable | Ship the vectors that landed; unmapped slugs → monogram (no fabricated assets). |
| A mark's terms ambiguous, or SVG uses gradients/masks | Default to **skip** (monogram). Record the verdict in the NOTICE. |
| Logo precedence surprises (logo over emoji) | Intentional; captured in re-recorded baselines and called out in the PR. |
| SVG path → `<vector>` mistranslation | `:design:assembleDebug` (vector lint) + the gallery/Roborazzi baseline visually catch broken paths before merge. |
| Footprint creep | `du -sh` gate before commit; flat-fill vectors only; skip path-heavy marks. |
| `brandColorArgb` regressions | `resolve().colorArgb` parity covered by the unchanged existing tests. |
