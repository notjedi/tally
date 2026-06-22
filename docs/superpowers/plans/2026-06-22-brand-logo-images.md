# Brand Logo Images Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Render real brand logo images (Android vector drawables) for known banks/merchants in `BrandLogo`, falling back to the existing monogram, with a trademark/licensing NOTICE surfaced in a new About screen.

**Architecture:** `:core` `BrandRegistry.resolve(name)` returns a pure sealed `BrandLogoSpec` (`Logo(slug, color)` | `Monogram(color?)`) — a stable **slug**, never a `:design` resId (module graph forbids it). `:design` `BrandAssets.drawableForSlug(slug)` maps slug → bundled `R.drawable` vector (null → monogram). App resolves both color (existing) and `logoRes` (new) composable-side via a `brandLogoRes()` helper and threads `logoRes` into `BrandLogo`/`AccountCard`/`TransactionRow`. Precedence in `BrandLogo`: **logo > emoji > monogram**.

**Tech Stack:** Kotlin, Jetpack Compose, Material3, Roborazzi/Robolectric (screenshot), JUnit4 + Truth (unit). Assets = hand-translated SVG→Android `<vector>` XML (no image-loading lib, no raster tooling). Source: Simple Icons (CC0) + audited permissible gaps.

**Build rules (from the repo's prior plans):** `--console=plain` on gradle calls; commit per task; gate each task on its named test/assemble; **Roborazzi baselines are re-recorded once at the end (Task 6), not inline.**

**Reference spec:** `docs/superpowers/specs/2026-06-22-brand-logo-images-design.md`

---

## File Structure

| File | Module | Responsibility | Task |
|---|---|---|---|
| `core/.../domain/BrandRegistry.kt` | core | Add `BrandLogoSpec` + `resolve()` + per-brand `slug`; reimplement `brandColorArgb` | 1 |
| `core/.../domain/BrandRegistryTest.kt` | core | Tests for `resolve()` / slug / monogram | 1 |
| `design/.../components/BrandLogo.kt` | design | New `logoRes` branch (logo tile) | 2 |
| `design/.../components/BrandAssets.kt` | design | slug → `R.drawable` map (truth source for shipped assets) | 2 |
| `design/src/main/res/drawable/brand_*.xml` | design | Vector logo assets | 2 (netflix), 3 (rest) |
| `design/.../components/BrandLogoTest.kt` | design | Drawable-path test case | 2 |
| `THIRD-PARTY-NOTICES.md` | repo root | Trademark + CC0 + per-mark audit table | 3 |
| `app/.../ui/components/BrandLogoResolve.kt` | app | `brandLogoRes()` bridge helper | 4 |
| `app/.../components/AccountCard.kt`, `TransactionRow.kt` | design | gain `logoRes` param | 4 |
| `app/.../ui/{home,txns,accounts,pickers,edittxn}/*` | app | thread `logoRes` at call sites | 4 |
| `app/.../nav/Routes.kt`, `TallyNavHost.kt`, `ui/more/MoreScreen.kt` | app | About route + nav + More row | 5 |
| `app/.../ui/about/AboutScreen.kt` | app | About / Licenses screen | 5 |
| `app/.../ui/about/AboutScreenshotTest.kt` | app | About screenshot test | 5 |
| `design/.../components/ComponentGalleryScreenshotTest.kt` | design | gallery logo variant | 6 |

---

## Task 1: `:core` — `BrandLogoSpec` + `resolve()` + slugs

**Files:**
- Modify: `core/src/main/java/com/notjedi/tally/core/domain/BrandRegistry.kt` (full rewrite)
- Test: `core/src/test/java/com/notjedi/tally/core/domain/BrandRegistryTest.kt` (append)

- [ ] **Step 1: Write the failing tests** — append to `BrandRegistryTest.kt` (keep all existing tests):

```kotlin
    @Test fun resolveReturnsLogoSpecForKnownBrand() {
        val spec = BrandRegistry.resolve("Zomato")
        assertThat(spec).isInstanceOf(BrandLogoSpec.Logo::class.java)
        assertThat((spec as BrandLogoSpec.Logo).slug).isEqualTo("zomato")
        assertThat(spec.colorArgb).isEqualTo(0xFFE23744.toInt())
    }

    @Test fun resolveSharesSlugAcrossAliases() {
        assertThat((BrandRegistry.resolve("State Bank of India") as BrandLogoSpec.Logo).slug)
            .isEqualTo("sbi")
        assertThat((BrandRegistry.resolve("SBI") as BrandLogoSpec.Logo).slug).isEqualTo("sbi")
        assertThat((BrandRegistry.resolve("Google Pay") as BrandLogoSpec.Logo).slug)
            .isEqualTo("googlepay")
        assertThat((BrandRegistry.resolve("GPay UPI") as BrandLogoSpec.Logo).slug)
            .isEqualTo("googlepay")
    }

    @Test fun resolveReturnsMonogramForUnknown() {
        val spec = BrandRegistry.resolve("Some Local Kirana Store")
        assertThat(spec).isInstanceOf(BrandLogoSpec.Monogram::class.java)
        assertThat(spec.colorArgb).isNull()
    }

    @Test fun resolveCredGuardYieldsMonogramForCreditText() {
        assertThat(BrandRegistry.resolve("Salary credited"))
            .isEqualTo(BrandLogoSpec.Monogram(null))
    }
```

`BrandLogoSpec` is in the same package (`com.notjedi.tally.core.domain`) — no import needed.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :core:testDebugUnitTest --tests "com.notjedi.tally.core.domain.BrandRegistryTest" --console=plain`
Expected: FAIL — `resolve`/`BrandLogoSpec` unresolved reference (compile error).

- [ ] **Step 3: Rewrite `BrandRegistry.kt`** — full file:

```kotlin
package com.notjedi.tally.core.domain

/**
 * Resolves a bank or merchant name to a [BrandLogoSpec]: either a known brand (a stable [slug]
 * + signature color) or a plain monogram. Pure, offline, KISS — a curated alias map matched by
 * normalized substring (longest fragment first so a short key never shadows a specific one).
 *
 * The slug is resolved to a real logo drawable by the `:design` layer (`BrandAssets`); `:core`
 * intentionally holds no Android resource ids (it does not, and must not, depend on `:design`).
 * Brand colors are not trademarks; logo images are nominative-use marks bundled in `:design`.
 */
object BrandRegistry {

    private data class Brand(val key: String, val argb: Int, val slug: String)

    private fun b(key: String, argb: Long, slug: String) = Brand(key, argb.toInt(), slug)

    private val brands: List<Brand> = listOf(
        // Food & delivery
        b("zomato", 0xFFE23744, "zomato"), b("swiggy", 0xFFFC8019, "swiggy"),
        b("blinkit", 0xFFF8CB46, "blinkit"), b("zepto", 0xFF7C3AED, "zepto"),
        b("instamart", 0xFFFC8019, "instamart"), b("dunzo", 0xFF00D085, "dunzo"),
        b("bigbasket", 0xFF84C225, "bigbasket"), b("dominos", 0xFF006491, "dominos"),
        b("mcdonald", 0xFFFFC72C, "mcdonalds"), b("starbucks", 0xFF00704A, "starbucks"),
        b("kfc", 0xFFA8252C, "kfc"),
        // Payments / fintech
        b("phonepe", 0xFF5F259F, "phonepe"), b("paytm", 0xFF00BAF2, "paytm"),
        b("google pay", 0xFF4285F4, "googlepay"), b("gpay", 0xFF4285F4, "googlepay"),
        b("amazon pay", 0xFFFF9900, "amazonpay"), b("cred", 0xFF1F1F1F, "cred"),
        b("razorpay", 0xFF0C2451, "razorpay"), b("mobikwik", 0xFF2D2E83, "mobikwik"),
        b("freecharge", 0xFFF7A800, "freecharge"), b("slice", 0xFF6C5CE7, "slice"),
        b("lazypay", 0xFF22C55E, "lazypay"),
        // Shopping
        b("amazon", 0xFFFF9900, "amazon"), b("flipkart", 0xFF2874F0, "flipkart"),
        b("myntra", 0xFFFF3F6C, "myntra"), b("ajio", 0xFF2C4152, "ajio"),
        b("nykaa", 0xFFE80071, "nykaa"), b("meesho", 0xFF9F2089, "meesho"),
        b("tata cliq", 0xFFD51C29, "tatacliq"), b("jiomart", 0xFF008ECC, "jiomart"),
        b("ikea", 0xFF0058A3, "ikea"), b("decathlon", 0xFF0082C3, "decathlon"),
        // Transport / travel
        b("uber", 0xFF000000, "uber"), b("ola", 0xFF7CB342, "ola"),
        b("rapido", 0xFFFFD200, "rapido"), b("irctc", 0xFF213E80, "irctc"),
        b("makemytrip", 0xFFEB2026, "makemytrip"), b("redbus", 0xFFD84E55, "redbus"),
        b("indigo", 0xFF09206B, "indigo"), b("vistara", 0xFF49216B, "vistara"),
        b("goibibo", 0xFFEB6100, "goibibo"), b("airbnb", 0xFFFF5A5F, "airbnb"),
        b("oyo", 0xFFEE2E24, "oyo"),
        // Investing
        b("groww", 0xFF00D09C, "groww"), b("zerodha", 0xFF387ED1, "zerodha"),
        b("upstox", 0xFF5C2D91, "upstox"), b("coindcx", 0xFF2F80ED, "coindcx"),
        b("wazirx", 0xFF3067F0, "wazirx"),
        // Streaming / subscriptions
        b("netflix", 0xFFE50914, "netflix"), b("spotify", 0xFF1DB954, "spotify"),
        b("youtube", 0xFFFF0000, "youtube"), b("hotstar", 0xFF1F80E0, "hotstar"),
        b("prime video", 0xFF1399FF, "primevideo"), b("jiocinema", 0xFFFF0033, "jiocinema"),
        b("zee5", 0xFF8230C6, "zee5"), b("chatgpt", 0xFF10A37F, "openai"),
        b("openai", 0xFF10A37F, "openai"), b("claude", 0xFFD97757, "claude"),
        // Telecom / utilities
        b("airtel", 0xFFE40000, "airtel"), b("jio", 0xFF0A2885, "jio"),
        b("vodafone", 0xFFE60000, "vodafone"), b("bsnl", 0xFFE9501B, "bsnl"),
        // Banks & cards
        b("hdfc", 0xFF004C8F, "hdfc"), b("icici", 0xFFAE282E, "icici"),
        b("state bank", 0xFF22409A, "sbi"), b("sbi", 0xFF22409A, "sbi"),
        b("axis", 0xFF97144D, "axis"), b("kotak", 0xFF003874, "kotak"),
        b("yes bank", 0xFF00518F, "yesbank"), b("punjab national", 0xFF60116E, "pnb"),
        b("pnb", 0xFF60116E, "pnb"), b("bank of baroda", 0xFFF4811F, "bankofbaroda"),
        b("canara", 0xFF00573F, "canara"), b("idfc", 0xFF9C1D27, "idfc"),
        b("indusind", 0xFF9B1B30, "indusind"), b("federal", 0xFF003366, "federalbank"),
        b("rbl", 0xFFE31837, "rbl"), b("citi", 0xFF003B70, "citi"),
        b("hsbc", 0xFFDB0011, "hsbc"), b("standard chartered", 0xFF00A14B, "standardchartered"),
        b("american express", 0xFF2671B9, "amex"), b("amex", 0xFF2671B9, "amex"),
        b("visa", 0xFF1A1F71, "visa"), b("mastercard", 0xFFEB001B, "mastercard"),
        b("rupay", 0xFF097DC6, "rupay"), b("au small", 0xFF8A1538, "aubank"),
        b("bandhan", 0xFFE5202E, "bandhanbank"),
    ).sortedByDescending { it.key.length }

    /** Resolve [name] to a logo spec. Known brand → [BrandLogoSpec.Logo]; else monogram. */
    fun resolve(name: String?): BrandLogoSpec {
        val normalized = normalize(name) ?: return BrandLogoSpec.Monogram(colorArgb = null)
        val match = brands.firstOrNull { brand ->
            // Don't let "credit"/"credited" in SMS text false-match the "cred" app.
            if (brand.key == "cred" && normalized.contains("credit")) false
            else normalized.contains(brand.key)
        } ?: return BrandLogoSpec.Monogram(colorArgb = null)
        return BrandLogoSpec.Logo(slug = match.slug, colorArgb = match.argb)
    }

    /** Brand signature color (ARGB) if [name] matches a known brand, else null. */
    fun brandColorArgb(name: String?): Int? = resolve(name).colorArgb

    /** Lowercased, de-noised bank/merchant string suitable for substring matching. */
    private fun normalize(name: String?): String? {
        val raw = name?.trim()?.lowercase() ?: return null
        if (raw.isEmpty()) return null
        val cleaned = raw
            .replace(Regex("^(upi|pos|neft|imps|ach)[\\s/-]+"), "")
            .replace(Regex("@\\S+"), " ")            // VPA handles e.g. @okhdfcbank
            .replace(Regex("[*x]\\d{2,}"), " ")      // masked card / reference numbers
            .replace(Regex("\\b(pvt|ltd|limited|inc|llp)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.ifEmpty { null }
    }
}

/** What a name resolves to: a known-brand logo (slug + color) or a plain monogram. */
sealed interface BrandLogoSpec {
    /** Resolved brand color (ARGB), or null when no brand matched. */
    val colorArgb: Int?

    /** A known brand. `:design` maps [slug] → a drawable (monogram fallback if absent). */
    data class Logo(val slug: String, override val colorArgb: Int) : BrandLogoSpec

    /** No brand matched; render initials of the name. colorArgb null → caller picks a fallback. */
    data class Monogram(override val colorArgb: Int?) : BrandLogoSpec
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :core:testDebugUnitTest --tests "com.notjedi.tally.core.domain.BrandRegistryTest" --console=plain`
Expected: PASS — all new tests **and** the 5 pre-existing tests (the `brandColorArgb` reimplementation preserves their behavior).

- [ ] **Step 5: Commit**

```bash
git add core/src/main/java/com/notjedi/tally/core/domain/BrandRegistry.kt \
        core/src/test/java/com/notjedi/tally/core/domain/BrandRegistryTest.kt
git commit -m "feat(core): BrandLogoSpec + resolve() with per-brand slugs"
```

---

## Task 2: `:design` — logo render branch + `BrandAssets` + first asset + test

**Files:**
- Create: `design/src/main/res/drawable/brand_netflix.xml`
- Create: `design/src/main/java/com/notjedi/tally/design/components/BrandAssets.kt`
- Modify: `design/src/main/java/com/notjedi/tally/design/components/BrandLogo.kt`
- Test: `design/src/test/java/com/notjedi/tally/design/components/BrandLogoTest.kt` (append)

- [ ] **Step 1: Create the first vector asset** `design/src/main/res/drawable/brand_netflix.xml` (path data from `simple-icons` netflix.svg; fill = official #E50914):

```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#E50914"
        android:pathData="m5.398 0 8.348 23.602c2.346.059 4.856.398 4.856.398L10.113 0H5.398zm8.489 0v9.172l4.715 13.33V0h-4.715zM5.398 1.5V24c1.873-.225 2.81-.312 4.715-.398V14.83L5.398 1.5z" />
</vector>
```

- [ ] **Step 2: Create `BrandAssets.kt`:**

```kotlin
package com.notjedi.tally.design.components

import androidx.annotation.DrawableRes
import com.notjedi.tally.design.R

/**
 * Maps a [BrandRegistry] slug to a bundled logo drawable, or null when no asset ships for that
 * slug (caller then falls back to the monogram). This is the single source of truth for *which*
 * logos exist — `:core` only emits slugs and never enumerates filenames.
 *
 * All marks are unmodified, official-color trademarks used nominatively for identification only.
 * See THIRD-PARTY-NOTICES.md for sources and per-mark attribution.
 */
object BrandAssets {
    @DrawableRes
    fun drawableForSlug(slug: String): Int? = when (slug) {
        "netflix" -> R.drawable.brand_netflix
        else -> null
    }
}
```

- [ ] **Step 3: Add the logo branch to `BrandLogo.kt`** — full file:

```kotlin
package com.notjedi.tally.design.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A leading tile for an account (bank) or transaction (merchant / category).
 *
 * Three looks, all offline:
 *  - [logoRes] non-null → the real brand logo on a clean light tile (strongest identifier; wins).
 *  - [emoji] non-null → a soft [tint]-washed tile holding the emoji (category look).
 *  - both null → a solid [tint] tile holding the 1–2 letter monogram of [name].
 *
 * [tint] is the resolved brand color (or a category/accent fallback). Name→slug→[logoRes]
 * resolution lives in the caller (`:app`), so `:design` stays domain-free.
 */
@Composable
fun BrandLogo(
    name: String,
    tint: Color,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    @DrawableRes logoRes: Int? = null,
    size: Dp = 40.dp,
) {
    val shape = RoundedCornerShape(size * 0.36f)
    when {
        logoRes != null -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(logoRes),
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size).padding(size * 0.18f),
            )
        }

        emoji != null -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = emoji, fontSize = (size.value * 0.5f).sp)
        }

        else -> Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(tint),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = monogram(name),
                color = if (tint.luminance() < 0.5f) Color.White else Color(0xFF1A1A1A),
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.4f).sp,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

/** First letters of the first two words, uppercased; "?" when blank. */
private fun monogram(name: String): String {
    val words = name.trim().split(' ', '\t', '\n').filter { it.isNotEmpty() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}
```

- [ ] **Step 4: Append the drawable-path test to `BrandLogoTest.kt`** — also add these imports at the top of the file (next to the existing ones):

```kotlin
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.onNodeWithContentDescription
import com.notjedi.tally.design.R
```

Test method:

```kotlin
    @Test fun logoResTakesPrecedenceOverMonogram() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                BrandLogo(
                    name = "Netflix",
                    tint = Color(0xFFE50914),
                    logoRes = R.drawable.brand_netflix,
                )
            }
        }
        compose.onNodeWithContentDescription("Netflix").assertIsDisplayed()
        compose.onNodeWithText("N").assertDoesNotExist()
    }
```

- [ ] **Step 5: Run the test to verify it passes**

Run: `./gradlew :design:testDebugUnitTest --tests "com.notjedi.tally.design.components.BrandLogoTest" --console=plain`
Expected: PASS — 4 tests (3 existing + the new logo case). (Do NOT run the gallery test here; its baseline is re-recorded in Task 6.)

- [ ] **Step 6: Verify the module still assembles** (vector lint runs here)

Run: `./gradlew :design:assembleDebug --console=plain`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 7: Commit**

```bash
git add design/src/main/java/com/notjedi/tally/design/components/BrandLogo.kt \
        design/src/main/java/com/notjedi/tally/design/components/BrandAssets.kt \
        design/src/main/res/drawable/brand_netflix.xml \
        design/src/test/java/com/notjedi/tally/design/components/BrandLogoTest.kt
git commit -m "feat(design): BrandLogo logo branch + BrandAssets slug map"
```

---

## Task 3: Bulk vector assets + `BrandAssets` arms + NOTICE

This task is an **acquisition loop**, not a TDD cycle. For each candidate slug: fetch the official SVG, translate to a `<vector>`, add a `BrandAssets` arm, record it in the NOTICE. Skip on any failure gate.

**Per-mark recipe**

1. Fetch the Simple Icons SVG (CC0). The Simple Icons file slug usually equals our slug; verify:
   ```bash
   curl -sL --max-time 15 "https://raw.githubusercontent.com/simple-icons/simple-icons/develop/icons/<si-slug>.svg"
   ```
   - **HTTP body is an `<svg>` with one `<path d="…">`** → translate (step 2).
   - **404 / "Not Found"** → mark is a *gap* (step 3).
2. **Translate** to `design/src/main/res/drawable/brand_<ourslug>.xml`:
   ```xml
   <vector xmlns:android="http://schemas.android.com/apk/res/android"
       android:width="24dp" android:height="24dp"
       android:viewportWidth="24" android:viewportHeight="24">
       <path android:fillColor="#RRGGBB" android:pathData="<the d= value, verbatim>" />
   </vector>
   ```
   `#RRGGBB` = the brand's official color = the low 24 bits of the `argb` in `BrandRegistry` for that slug (e.g. netflix `0xFFE50914` → `#E50914`). Then add an arm to `BrandAssets.drawableForSlug`: `"<ourslug>" -> R.drawable.brand_<ourslug>`.
3. **Gap** (not in Simple Icons): only ship if BOTH hold, else leave a monogram (no arm):
   - **Terms permit** redistribution for identification (NOT a "do not redistribute" bank press-kit). **Banks default to SKIP.**
   - A **flat-fill SVG** is obtainable (no gradients/masks/filters — those don't translate). Multicolor flat SVGs → multiple `<path>` elements, each with its own `android:fillColor`.
   Record source + license verdict in the NOTICE either way.

**Candidate Simple Icons fetch list** (verify each with curl; skip 404s). Fill color = `#` + last 6 hex of the brand's `argb`:

| our slug | si-slug to curl | fill |
|---|---|---|
| spotify | spotify | #1DB954 |
| youtube | youtube | #FF0000 |
| amazon | amazon | #FF9900 |
| amazonpay | amazonpay | #FF9900 |
| flipkart | flipkart | #2874F0 |
| myntra | myntra | #FF3F6C |
| phonepe | phonepe | #5F259F |
| paytm | paytm | #00BAF2 |
| googlepay | googlepay | #4285F4 |
| swiggy | swiggy | #FC8019 |
| zomato | zomato | #E23744 |
| uber | uber | #000000 |
| ola | olacabs | #7CB342 |
| airbnb | airbnb | #FF5A5F |
| ikea | ikea | #0058A3 |
| starbucks | starbucks | #00704A |
| mcdonalds | mcdonalds | #FFC72C |
| dominos | dominos | #006491 |
| kfc | kfc | #A8252C |
| razorpay | razorpay | #0C2451 |
| zerodha | zerodha | #387ED1 |
| upstox | upstox | #5C2D91 |
| wazirx | wazirx | #3067F0 |
| visa | visa | #1A1F71 |
| mastercard | mastercard | #EB001B |
| amex | americanexpress | #2671B9 |
| hsbc | hsbc | #DB0011 |
| openai | openai | #10A37F |
| claude | claude | #D97757 |
| jio | jiocinema (try) / skip | #0A2885 |
| netflix | (already shipped Task 2) | — |

> The list above is a *starting set* — curl is the source of truth. If a `curl` returns 404 or a multi-path/gradient SVG, treat it as a gap (step 3). **Log every slug you SKIP** (and why) in the NOTICE so coverage gaps are explicit, not silent.

- [ ] **Step 1: Acquire + translate** the candidate set (loop the recipe). Add one `BrandAssets` arm per shipped vector. Keep arms alphabetically ordered for readability.

- [ ] **Step 2: Create `THIRD-PARTY-NOTICES.md`** at repo root:

```markdown
# Third-Party Notices

tally is licensed under the GNU General Public License v3.0 (see LICENSE). The notices below
cover third-party assets bundled with the app; they are NOT relicensed under the GPL.

## Trademarks

All trademarks, service marks, trade names, and logos referenced in this app are the property of
their respective owners. They are used solely for **identification (nominative) purposes** — to
help users recognize the bank or merchant associated with an account or transaction — and do not
imply any affiliation with or endorsement by those owners. Marks are reproduced unmodified, in
their owners' official colors.

## Logo icon sources

Brand icons rendered as Android vector drawables under `design/src/main/res/drawable/brand_*.xml`
were translated from the following sources:

- **Simple Icons** (https://simpleicons.org) — released under the **Creative Commons Zero v1.0
  Universal (CC0-1.0)** public-domain dedication. CC0 covers the icon authorship; the underlying
  marks remain trademarks of their owners (see above).

### Per-mark table

| Mark (slug) | Source | License (icon) | Shipped? | Notes |
|---|---|---|---|---|
| netflix | Simple Icons | CC0-1.0 | yes | |
<!-- one row per attempted mark; "Shipped? = no" rows record WHY it was skipped
     (e.g. "404 in Simple Icons; bank press-kit forbids redistribution → monogram") -->
```

- [ ] **Step 3: Footprint check**

Run: `du -sh design/src/main/res/drawable && ls design/src/main/res/drawable | wc -l`
Expected: total well under the **250KB** budget; count = number of shipped vectors. If over budget, drop the most path-heavy marks (and note them skipped in the NOTICE).

- [ ] **Step 4: Verify the module assembles** (vector lint validates every `pathData`)

Run: `./gradlew :design:assembleDebug --console=plain`
Expected: BUILD SUCCESSFUL. A malformed path fails here — fix or skip that mark.

- [ ] **Step 5: Commit**

```bash
git add design/src/main/res/drawable/ \
        design/src/main/java/com/notjedi/tally/design/components/BrandAssets.kt \
        THIRD-PARTY-NOTICES.md
git commit -m "feat(design): bundle CC0 + audited brand logo vectors + trademark NOTICE"
```

---

## Task 4: `:app` — thread `logoRes` through call sites

**Files:**
- Create: `app/src/main/java/com/notjedi/tally/ui/components/BrandLogoResolve.kt`
- Modify: `design/.../components/AccountCard.kt`, `design/.../components/TransactionRow.kt`
- Modify: `app/.../ui/home/HomeScreen.kt`, `ui/txns/TransactionsScreen.kt`, `ui/accounts/AccountDetailScreen.kt`, `ui/accounts/AccountsScreen.kt`, `ui/pickers/AccountPickerSheet.kt`, `ui/edittxn/AddEditTxnScreen.kt`

> No tests for this task (pure composable plumbing; visuals are covered by Task 6 baselines). Gate = `:app:assembleDebug`.

- [ ] **Step 1: Create the bridge helper** `app/src/main/java/com/notjedi/tally/ui/components/BrandLogoResolve.kt`:

```kotlin
package com.notjedi.tally.ui.components

import androidx.annotation.DrawableRes
import com.notjedi.tally.core.domain.BrandLogoSpec
import com.notjedi.tally.core.domain.BrandRegistry
import com.notjedi.tally.design.components.BrandAssets

/**
 * Bridges `:core` name→slug resolution with the `:design` slug→drawable map. Returns the bundled
 * logo drawable for [name]'s brand, or null (→ BrandLogo renders the monogram). App-level because
 * it depends on both `:core` (domain) and `:design` (resources).
 */
@DrawableRes
fun brandLogoRes(name: String?): Int? =
    (BrandRegistry.resolve(name) as? BrandLogoSpec.Logo)?.let { BrandAssets.drawableForSlug(it.slug) }
```

- [ ] **Step 2: Add `logoRes` to `AccountCard.kt`** — change the signature and the inner `BrandLogo` call:

Add import: `import androidx.annotation.DrawableRes`

Signature — add the param after `brandTint`:
```kotlin
    modifier: Modifier = Modifier,
    brandTint: Color? = null,
    @DrawableRes logoRes: Int? = null,
) {
```
Inner call (was `BrandLogo(name = name, tint = brandTint ?: accentColor, size = 40.dp)`):
```kotlin
            BrandLogo(name = name, tint = brandTint ?: accentColor, logoRes = logoRes, size = 40.dp)
```

- [ ] **Step 3: Add `logoRes` to `TransactionRow.kt`** — change the signature and the inner `BrandLogo` call:

Add import: `import androidx.annotation.DrawableRes`

Signature — add after `emoji`:
```kotlin
    emoji: String? = null,
    @DrawableRes logoRes: Int? = null,
) {
```
Inner call (was `BrandLogo(name = merchant, tint = leadingColor, emoji = emoji, size = 40.dp)`):
```kotlin
        BrandLogo(name = merchant, tint = leadingColor, emoji = emoji, logoRes = logoRes, size = 40.dp)
```

- [ ] **Step 4: `HomeScreen.kt`** — add import `import com.notjedi.tally.ui.components.brandLogoRes`. In the `AccountCard(...)` block (~line 115) add after `brandTint = …,`:
```kotlin
        logoRes = brandLogoRes(account.name),
```
In the `TransactionRow(...)` block (~line 160) add after the `leadingColor = …` line:
```kotlin
        logoRes = brandLogoRes(txn.merchant),
```

- [ ] **Step 5: `TransactionsScreen.kt`** — add import `import com.notjedi.tally.ui.components.brandLogoRes`. In the `TransactionRow(...)` block (~line 168) add after `leadingColor = …`:
```kotlin
        logoRes = brandLogoRes(txn.merchant),
```

- [ ] **Step 6: `AccountDetailScreen.kt`** — add import `import com.notjedi.tally.ui.components.brandLogoRes`. In the `TransactionRow(...)` block (~line 202) add after the `leadingColor = …` line:
```kotlin
        logoRes = brandLogoRes(txn.merchant),
```

- [ ] **Step 7: `AccountsScreen.kt`** — add import `import com.notjedi.tally.ui.components.brandLogoRes`. In **both** `AccountCard(...)` blocks (assets ~line 133 and liabilities ~line 156) add after `brandTint = …,`:
```kotlin
            logoRes = brandLogoRes(account.name),
```

- [ ] **Step 8: `AccountPickerSheet.kt`** — add import `import com.notjedi.tally.ui.components.brandLogoRes`. Change the `BrandLogo(...)` call (~line 65) to:
```kotlin
        BrandLogo(
            name = account.issuerBank ?: account.name,
            tint = tint,
            logoRes = brandLogoRes(account.issuerBank ?: account.name),
        )
```

- [ ] **Step 9: `AddEditTxnScreen.kt`** — add import `import com.notjedi.tally.ui.components.brandLogoRes`. Change the `AccountLogo` helper body (~line 356):
```kotlin
@Composable
private fun AccountLogo(accountName: String) {
    val tint = BrandRegistry.brandColorArgb(accountName)?.let { Color(it) }
        ?: MaterialTheme.colorScheme.secondaryContainer
    BrandLogo(
        name = accountName.ifEmpty { "?" },
        tint = tint,
        logoRes = brandLogoRes(accountName),
    )
}
```

- [ ] **Step 10: Verify the app assembles**

Run: `./gradlew :app:assembleDebug --console=plain`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 11: Commit**

```bash
git add app/src/main/java/com/notjedi/tally/ui/components/BrandLogoResolve.kt \
        design/src/main/java/com/notjedi/tally/design/components/AccountCard.kt \
        design/src/main/java/com/notjedi/tally/design/components/TransactionRow.kt \
        app/src/main/java/com/notjedi/tally/ui/home/HomeScreen.kt \
        app/src/main/java/com/notjedi/tally/ui/txns/TransactionsScreen.kt \
        app/src/main/java/com/notjedi/tally/ui/accounts/AccountDetailScreen.kt \
        app/src/main/java/com/notjedi/tally/ui/accounts/AccountsScreen.kt \
        app/src/main/java/com/notjedi/tally/ui/pickers/AccountPickerSheet.kt \
        app/src/main/java/com/notjedi/tally/ui/edittxn/AddEditTxnScreen.kt
git commit -m "feat(app): render brand logos via brandLogoRes at all BrandLogo call sites"
```

---

## Task 5: About / Licenses screen + navigation

**Files:**
- Modify: `app/.../nav/Routes.kt`, `app/.../nav/TallyNavHost.kt`, `app/.../ui/more/MoreScreen.kt`
- Create: `app/.../ui/about/AboutScreen.kt`, `app/src/test/.../ui/about/AboutScreenshotTest.kt`

- [ ] **Step 1: Add the route** to `Routes.kt` (after `SettingsRoute`, ~line 46):

```kotlin
/** Route for the About / licenses screen. */
@Serializable
data object AboutRoute
```

- [ ] **Step 2: Create `AboutScreen.kt`** `app/src/main/java/com/notjedi/tally/ui/about/AboutScreen.kt`:

```kotlin
package com.notjedi.tally.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun AboutRoute(onClose: () -> Unit) {
    AboutScreen(onClose = onClose)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("About") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("tally", style = MaterialTheme.typography.headlineSmall)
            if (version.isNotEmpty()) {
                Text(
                    "Version $version",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider()
            AboutSection(
                title = "License",
                body = "tally is free software, licensed under the GNU General Public License " +
                    "v3.0. See the LICENSE file in the source repository for the full terms.",
            )
            AboutSection(
                title = "Trademarks",
                body = "All trademarks and logos are property of their respective owners and are " +
                    "used for identification (nominative) purposes only.",
            )
            AboutSection(
                title = "Logo assets",
                body = "Brand icons are translated from Simple Icons (simpleicons.org), released " +
                    "under CC0 1.0. See THIRD-PARTY-NOTICES.md for the full list and attribution.",
            )
        }
    }
}

@Composable
private fun AboutSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
```

- [ ] **Step 3: Wire `MoreScreen.kt`** — add the `Info` icon import, the `onAbout` callback to both `MoreRoute` and `MoreScreen`, and an "About" row.

Add import (with the other `material.icons.filled` imports):
```kotlin
import androidx.compose.material.icons.filled.Info
```
`MoreRoute` signature + body — add `onAbout`:
```kotlin
fun MoreRoute(
    onCategories: () -> Unit,
    onTags: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    MoreScreen(
        onCategories = onCategories,
        onTags = onTags,
        onSettings = onSettings,
        onAbout = onAbout,
    )
}
```
`MoreScreen` signature — add `onAbout: () -> Unit,` after `onSettings`. Then add this `item` block immediately after the Settings `item { … }` (before the Export stub `item`):
```kotlin
            item {
                MoreRow(
                    label = "About",
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    onClick = onAbout,
                )
            }
```

- [ ] **Step 4: Register the route in `TallyNavHost.kt`** — add the composable import, wire `onAbout`, register the destination.

Add import (with the other `ui.*` imports):
```kotlin
import com.notjedi.tally.ui.about.AboutRoute
```
In `composable<More> { MoreRoute(...) }` add `onAbout`:
```kotlin
            composable<More> {
                MoreRoute(
                    onCategories = { navController.navigate(Categories) },
                    onTags = { navController.navigate(Tags) },
                    onSettings = { navController.navigate(SettingsRoute) },
                    onAbout = { navController.navigate(AboutRoute) },
                )
            }
```
Add a destination next to the Settings one (the `<AboutRoute>` type resolves to the route object; `AboutRoute(onClose=…)` resolves to the imported composable — same dual-name pattern as `SettingsRoute`):
```kotlin
            composable<AboutRoute> {
                AboutRoute(onClose = { navController.popBackStack() })
            }
```

- [ ] **Step 5: Create `AboutScreenshotTest.kt`** `app/src/test/java/com/notjedi/tally/ui/about/AboutScreenshotTest.kt`:

```kotlin
package com.notjedi.tally.ui.about

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.design.theme.TallyTheme
import com.notjedi.tally.design.theme.ThemeMode
import com.notjedi.tally.design.theme.ThemeOptions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AboutScreenshotTest {

    @get:Rule val compose = createComposeRule()

    @Test fun about_grapeLight() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                AboutScreen(onClose = {})
            }
        }
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/about-grape-light.png")
    }
}
```

> Verify `ThemeOptions(presetId = "grape", …)` matches the constructor used by the other `*ScreenshotTest`s (recon shows this exact form). If `presetId` differs, copy the literal from `HomeScreenScreenshotTest`.

- [ ] **Step 6: Verify the app assembles**

Run: `./gradlew :app:assembleDebug --console=plain`
Expected: BUILD SUCCESSFUL. (The `about-grape-light.png` baseline is recorded in Task 6.)

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/notjedi/tally/nav/Routes.kt \
        app/src/main/java/com/notjedi/tally/nav/TallyNavHost.kt \
        app/src/main/java/com/notjedi/tally/ui/more/MoreScreen.kt \
        app/src/main/java/com/notjedi/tally/ui/about/AboutScreen.kt \
        app/src/test/java/com/notjedi/tally/ui/about/AboutScreenshotTest.kt
git commit -m "feat(app): About/Licenses screen with trademark + CC0 notice"
```

---

## Task 6: Gallery logo variant + re-record Roborazzi baselines

**Files:**
- Modify: `design/.../components/ComponentGalleryScreenshotTest.kt`
- Re-record: `design/src/test/screenshots/*`, `app/src/test/screenshots/*`

- [ ] **Step 1: Add a logo tile to the gallery** — in `ComponentGalleryScreenshotTest.kt`, add `import com.notjedi.tally.design.R`, and change the BrandLogo `Row` (~line 104) to lead with a logo example:

```kotlin
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrandLogo(name = "Netflix", tint = Color(0xFFE50914), logoRes = R.drawable.brand_netflix)
                    BrandLogo(name = "Zomato", tint = Color(0xFFE23744))
                    BrandLogo(name = "HDFC Bank", tint = Color(0xFF004C8F))
                    BrandLogo(name = "Groceries", tint = Color(0xFF66BB6A), emoji = "🛒")
                    BrandLogo(name = "Unknown Merchant", tint = Color(0xFF9E9E9E))
                }
```

- [ ] **Step 2: Re-record all baselines**

Run:
```bash
./gradlew :design:recordRoborazziDebug :app:recordRoborazziDebug --console=plain
```
Expected: BUILD SUCCESSFUL; updated PNGs under `design/src/test/screenshots/` (gallery) and `app/src/test/screenshots/` (home, transactions, accounts, account-detail, add-txn) plus the new `about-grape-light.png`.

- [ ] **Step 3: Eyeball the diffs**

Run: `git status --short design/src/test/screenshots app/src/test/screenshots`
Open the changed PNGs and confirm: Netflix logo renders on a clean tile in the gallery; brand logos appear where known merchants/banks show in home/transactions/accounts/account-detail; unrelated visuals are unchanged. If a screen shows a broken/empty tile, the asset or its `BrandAssets` arm is wrong — fix before committing.

- [ ] **Step 4: Verify (compare passes against the new baselines)**

Run: `./gradlew :design:verifyRoborazziDebug :app:verifyRoborazziDebug --console=plain`
Expected: BUILD SUCCESSFUL (zero diffs vs the just-recorded baselines).

- [ ] **Step 5: Commit**

```bash
git add design/src/test/java/com/notjedi/tally/design/components/ComponentGalleryScreenshotTest.kt \
        design/src/test/screenshots app/src/test/screenshots
git commit -m "test: re-record Roborazzi baselines for brand logos + About screen"
```

---

## Final verification

- [ ] Full gate: `./gradlew :core:testDebugUnitTest :design:testDebugUnitTest :app:assembleDebug --console=plain` → all green.
- [ ] `du -sh design/src/main/res/drawable` under budget; `THIRD-PARTY-NOTICES.md` lists every shipped mark and every skipped one with a reason.
- [ ] About screen reachable: More → About; shows version, GPL line, trademark + CC0 notices.
