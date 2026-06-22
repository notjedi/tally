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

### 3. `:app` — wiring (8 call sites + 2 design wrapper params)

`AccountCard` and `TransactionRow` (`:design`) each gain `@DrawableRes logoRes: Int? = null`, passed straight into their inner `BrandLogo`. App screens/VMs resolve it once next to the existing color resolution:

```kotlin
val spec = BrandRegistry.resolve(name)
val tint = spec.colorArgb?.let { Color(it) } ?: fallbackColor          // unchanged behavior
val logoRes = (spec as? BrandLogoSpec.Logo)?.let { BrandAssets.drawableForSlug(it.slug) }
```

Call sites to update (from recon): `HomeScreen` (accounts + txns), `TransactionsScreen`, `AccountDetailScreen`, `AccountsScreen` (assets + liabilities), `AddEditTxnScreen` (`AccountLogo` helper + category disc), `AccountPickerSheet`, `CategoryPickerSheet`. Where the existing flow goes through a ViewModel UI model (`AccountRowUi`, `TxnRowUi`/`AccountTxnRowUi`), add a `logoRes: Int?` field and populate it in the VM mapper alongside the existing tint, rather than calling the registry from the composable. Category-disc usages (no brand) pass `logoRes = null` and keep emoji behavior.

## Asset sourcing & licensing

**This repo is GPL-3.0. Brand logos are trademarks, usable only nominatively. We do NOT relicense them under the repo license.**

### Sourcing policy (applied per mark)

1. **simple-icons (CC0-1.0)** — primary source. Fetch real single-path SVG data from the simple-icons CDN/repo, convert to an Android `<vector>` (one `<path>`, `android:fillColor` = the mark's **official brand hex**, viewport 24×24). CC0 covers the icon authorship; nominative use covers the trademark. Covers (verify at build): Netflix, Spotify, YouTube, Uber, Amazon, Amazon Pay, Flipkart, Myntra, PhonePe, Paytm, Google Pay, Swiggy, Zomato, Ola, IRCTC?, Visa, Mastercard, American Express, HSBC, Citi, Standard Chartered, ChatGPT/OpenAI, Claude, Airbnb, IKEA, Decathlon, Starbucks, McDonald's, Domino's, KFC — final list confirmed against the live index during implementation.
2. **Audited gaps** — for high-value marks simple-icons lacks (e.g. Nykaa, Hotstar, Zepto, Blinkit, Instamart, Rapido, BigBasket, Groww, Zerodha, Meesho, RuPay), source the official mark, downscale to **WebP 48–64dp (~2–6KB)** in `drawable-nodpi`, **only when its brand-asset terms permit redistribution for identification**. Record the source + terms verdict per mark in `THIRD-PARTY-NOTICES.md`.
3. **Skip** — any mark whose terms forbid redistribution (most **bank press-kits**: HDFC, ICICI, SBI, Axis, Kotak, etc.) stays a **monogram**. No slug arm is added in `BrandAssets`, so `resolve` → `Logo(slug,…)` → `drawableForSlug` → null → monogram with the brand color. This is the intended, safe default for restricted marks.
4. Use **unmodified, official-color** marks only (strongest nominative-use position) — no recoloring beyond simple-icons' documented single brand color, no stylizing.

### Honest constraints (flagged for the plan)

- **Network required:** implementation needs `WebFetch`/`WebSearch` to fetch and audit assets. If unavailable, fall back to the CC0 subset only.
- **WebP tooling:** downscaling gap rasters needs `cwebp`/ImageMagick on the build host. If absent, gap marks that have no usable vector stay monograms (no fabricated binaries).
- **No hand-drawn paths:** logo path data is fetched from real sources, never reconstructed from memory (would yield wrong marks).
- Realistic outcome: **~40–60 marks shipped** as logos (CC0 + permissive gaps), banks and restricted marks remain monograms. Not a hard 100.

### Footprint budget

Vectors ~1–3KB each, WebP ~2–6KB each → target **~150–350KB total** across `design/src/main/res/drawable/` (vectors) and `drawable-nodpi/` (WebP). Verified with `du -sh` before commit.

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
3. Assets — fetch/convert CC0 vectors → `drawable/`; audit + downscale permissible gaps → `drawable-nodpi/`; fill `BrandAssets.drawableForSlug` arms; write `THIRD-PARTY-NOTICES.md`. Gate: footprint check + `:design:assembleDebug`.
4. `:app` — thread `logoRes` through the 8 call sites + VM UI models; `AboutScreen` + `MoreScreen` row + nav. Gate: `:app:assembleDebug` + touched VM tests.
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
| Network/tooling unavailable | Degrade to CC0-vector subset; missing → monogram (no fabricated assets). |
| A mark's terms ambiguous | Default to **skip** (monogram). Record the verdict in the NOTICE. |
| Logo precedence surprises (logo over emoji) | Intentional; captured in re-recorded baselines and called out in the PR. |
| Footprint creep | `du -sh` gate before commit; prefer vectors; cap WebP at 48–64dp. |
| `brandColorArgb` regressions | `resolve().colorArgb` parity covered by the unchanged existing tests. |
