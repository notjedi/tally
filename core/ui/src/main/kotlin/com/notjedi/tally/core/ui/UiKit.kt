package com.notjedi.tally.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.notjedi.tally.core.data.format.MoneyFormatter
import com.notjedi.tally.core.data.format.MoneyStyle
import com.notjedi.tally.core.data.format.SignStyle
import com.notjedi.tally.core.designsystem.component.EmptyState
import com.notjedi.tally.core.designsystem.component.IconTile
import com.notjedi.tally.core.designsystem.component.MonogramTile
import com.notjedi.tally.core.designsystem.component.SplitPill
import com.notjedi.tally.core.designsystem.component.TallyAvatar
import com.notjedi.tally.core.designsystem.component.TallyPill
import com.notjedi.tally.core.designsystem.component.TransactionRow
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.motion.TallyMotion
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.designsystem.theme.Tone
import com.notjedi.tally.core.designsystem.theme.tone
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.counterparty.initialsOf
import com.notjedi.tally.core.model.ledger.AccountType
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TransferDirection
import com.notjedi.tally.core.model.money.Money
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------------------------------------------------------------- locals

/** Formatter shared by every screen. The app provides the Hilt instance; previews get a default. */
val LocalMoneyFormatter = staticCompositionLocalOf { MoneyFormatter() }

/** "Show person photos" setting. When false every person shows initials. */
val LocalShowPersonPhotos = compositionLocalOf { true }

// ---------------------------------------------------------------- model → design system

fun ToneKey.toTone(): Tone = when (this) {
    ToneKey.Sun -> Tone.Sun
    ToneKey.Sky -> Tone.Sky
    ToneKey.Tomato -> Tone.Tomato
    ToneKey.Mint -> Tone.Mint
    ToneKey.Lilac -> Tone.Lilac
    ToneKey.Rose -> Tone.Rose
    ToneKey.Neutral -> Tone.Neutral
}

fun Tone.toKey(): ToneKey = ToneKey.valueOf(name)

/** Category icon keys stored in the DB → icons. Order is the picker order. */
val CategoryIcons: List<Pair<String, ImageVector>> = with(TallyIcons) {
    listOf(
        "food" to Food, "groceries" to Groceries, "transport" to Car, "shopping" to Shopping, "bills" to Bills,
        "home" to House, "entertainment" to Tv, "health" to Health, "travel" to Travel, "education" to Education,
        "personal_care" to PersonalCare, "gifts" to Gift, "fees" to Percent, "salary" to Briefcase, "refund" to Undo,
        "interest" to TrendUp, "music" to Music, "cloud" to Cloud, "card" to Card, "investments" to TrendUp,
        "other" to Grid,
    )
}

private val categoryIconMap = CategoryIcons.toMap()

/** An icon key: one of the original keys ("food"), a Lucide glyph ("coffee"), or "emoji:☕" (drawn as text, see [CategoryTile]). */
fun categoryIcon(key: String?): ImageVector =
    categoryIconMap[key] ?: com.notjedi.tally.core.designsystem.icon.CategoryGlyphs.of(key) ?: TallyIcons.Grid

const val EMOJI_PREFIX = "emoji:"

fun emojiOf(key: String?): String? = key?.takeIf { it.startsWith(EMOJI_PREFIX) }?.removePrefix(EMOJI_PREFIX)?.takeIf { it.isNotBlank() }

/** A category's (or group's) tile: its icon on its tone, or its emoji. */
@Composable
fun CategoryTile(
    key: String?,
    tone: com.notjedi.tally.core.designsystem.theme.Tone,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    shape: androidx.compose.ui.graphics.Shape = com.notjedi.tally.core.designsystem.theme.TallyShapes.Tile,
) {
    val emoji = emojiOf(key)
    if (emoji == null) {
        IconTile(categoryIcon(key), tone, modifier, size, iconSize, shape)
    } else {
        Box(modifier.size(size).clip(shape).background(TallyTheme.colors.tone(tone).container), contentAlignment = Alignment.Center) {
            Text(emoji, fontSize = with(androidx.compose.ui.platform.LocalDensity.current) { (iconSize * 1.15f).toSp() })
        }
    }
}

fun accountIcon(type: AccountType): ImageVector = when (type) {
    AccountType.BANK -> TallyIcons.Bank
    AccountType.CARD -> TallyIcons.Card
    AccountType.CASH -> TallyIcons.Cash
    AccountType.WALLET -> TallyIcons.Wallet
}

// ---------------------------------------------------------------- money

@Composable
fun AmountText(
    money: Money,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = TallyTheme.colors.content,
    moneyStyle: MoneyStyle = MoneyStyle.Auto,
    sign: SignStyle = SignStyle.Auto,
    rolling: Boolean = false,
) {
    val text = LocalMoneyFormatter.current.format(money, moneyStyle, sign)
    if (rolling) RollingText(text, style, color, modifier)
    else Text(text, style = style, color = color, modifier = modifier, maxLines = 1)
}

/**
 * Text whose characters roll like an odometer when the value changes: a digit going up slides in
 * from below, going down from above. Characters are matched from the right, so ₹9,999 → ₹10,237
 * keeps the units column in place. At rest it is one plain [Text], so kerning matches the design.
 */
@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    var from by remember { mutableStateOf(text) }
    var rolling by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(text) }
    LaunchedEffect(text) {
        if (text == shown) return@LaunchedEffect
        from = shown
        shown = text
        rolling = true
        delay(TallyMotion.DURATION + 60L)
        rolling = false
    }
    if (!rolling) {
        Text(shown, style = style, color = color, modifier = modifier, maxLines = 1)
        return
    }
    Row(modifier.clearAndSetSemantics { contentDescription = shown }) {
        val width = maxOf(from.length, shown.length)
        for (pos in width downTo 1) {
            key(pos) {
                val old = from.getOrNull(from.length - pos) ?: ' '
                val new = shown.getOrNull(shown.length - pos) ?: ' '
                val state = remember { MutableTransitionState(old) }
                state.targetState = new
                rememberTransition(state, label = "digit").AnimatedContent(
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically(TallyMotion.standard()) { if (up) it else -it } + fadeIn(TallyMotion.standard()))
                            .togetherWith(slideOutVertically(TallyMotion.standard()) { if (up) -it else it } + fadeOut(TallyMotion.standard(TallyMotion.DURATION / 2)))
                            .using(SizeTransform(clip = true) { _, _ -> TallyMotion.standard() })
                    },
                ) { c -> if (c != ' ') Text(c.toString(), style = style, color = color, maxLines = 1) }
            }
        }
    }
}

// ---------------------------------------------------------------- avatars

/**
 * People: photo (if allowed and cached) else initials on their tone. Merchants: their bundled
 * catalog logo on a white tile, else a monogram tile. The only place that reads "Show person photos".
 */
@Composable
fun CounterpartyAvatar(
    name: String,
    kind: CounterpartyKind,
    tone: ToneKey,
    photoPath: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    logoKey: String? = null,
) {
    val t = tone.toTone()
    when (kind) {
        CounterpartyKind.MERCHANT -> {
            val logo = MerchantLogos.of(logoKey)
            if (logo != null) MerchantLogoTile(logo, name, modifier, size) else MonogramTile(initialsOf(name), t, modifier, size)
        }
        CounterpartyKind.PERSON -> {
            val showPhoto = LocalShowPersonPhotos.current && photoPath != null && File(photoPath).exists()
            if (showPhoto) {
                AsyncImage(
                    model = File(photoPath!!),
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = modifier.size(size).clip(CircleShape),
                )
            } else {
                TallyAvatar(initialsOf(name), TallyTheme.colors.tone(t).container, modifier, size)
            }
        }
    }
}

@Composable
fun CounterpartyAvatar(cp: com.notjedi.tally.core.model.counterparty.Counterparty, modifier: Modifier = Modifier, size: Dp = 44.dp) =
    CounterpartyAvatar(cp.name, cp.kind, cp.tone, cp.photoPath, modifier, size, cp.logoKey)

@Composable
fun CounterpartyAvatar(cp: com.notjedi.tally.core.model.ledger.CounterpartySummary, modifier: Modifier = Modifier, size: Dp = 44.dp) =
    CounterpartyAvatar(cp.name, cp.kind, cp.tone, cp.photoPath, modifier, size, cp.logoKey)

/** A catalog logo: the site icon on white, same rounded tile as category and monogram tiles. */
@Composable
fun MerchantLogoTile(@androidx.annotation.DrawableRes logo: Int, name: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val c = TallyTheme.colors
    val shape = com.notjedi.tally.core.designsystem.theme.TallyShapes.Tile
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(logo),
        contentDescription = name,
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(shape).background(androidx.compose.ui.graphics.Color.White)
            .then(if (c.isDark) Modifier else Modifier.border(1.dp, c.border, shape)),
    )
}

// ---------------------------------------------------------------- dates

private val dayLong = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val dayShort = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)

/** "Today · Tue 24", "Yesterday · Mon 23", "Sat 21 Nov". */
fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today · ${date.format(dayShort)}"
    today.minusDays(1) -> "Yesterday · ${date.format(dayShort)}"
    else -> date.format(dayLong)
}

// ---------------------------------------------------------------- transaction row

/**
 * A ledger row with Tally's formatting rules:
 * expense −₹ in ink, income +₹ in mint, transfer unsigned with "HDFC → Cash".
 * People show their avatar, merchants with a catalog logo show it; everything else shows the category tile.
 */
@Composable
fun TransactionItemRow(item: TransactionItem, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val c = TallyTheme.colors
    val fmt = LocalMoneyFormatter.current
    val txn = item.transaction
    val cp = item.counterparty
    val split = item.split
    val settlementIn = txn.type == TransactionType.SETTLEMENT && txn.direction == TransferDirection.IN
    val (amount, color) = when (txn.type) {
        TransactionType.EXPENSE -> fmt.format(-txn.amount) to c.content
        TransactionType.INCOME -> fmt.format(txn.amount, sign = SignStyle.Always) to c.income
        TransactionType.TRANSFER -> fmt.format(txn.amount, sign = SignStyle.Never) to c.contentSecondary
        TransactionType.SETTLEMENT -> fmt.format(if (settlementIn) txn.amount else -txn.amount, sign = SignStyle.Always) to c.splitStrong
    }
    val subtitle = when (txn.type) {
        TransactionType.TRANSFER -> "Transfer"
        TransactionType.SETTLEMENT -> listOfNotNull(if (settlementIn) "Paid you back" else "You paid back", item.accountName).joinToString(" · ")
        else -> listOfNotNull(
            // When the title already is the category, don't repeat it.
            item.category?.label?.takeIf { cp != null },
            item.accountName ?: "Paid by a friend",
        ).joinToString(" · ")
    }
    // Split rows: who still owes what on this bill.
    val (meta, metaColor) = when {
        split == null -> null to c.contentTertiary
        split.open.isPositive -> "${fmt.format(split.open)} owed" to c.splitStrong
        split.open.isNegative -> "You owe ${fmt.format(split.open.abs())}" to c.expense
        else -> "Settled" to c.income
    }
    TransactionRow(
        title = item.title,
        subtitle = subtitle,
        amount = amount,
        amountColor = color,
        meta = meta,
        metaColor = metaColor,
        modifier = modifier,
        onClick = onClick,
        leading = {
            when {
                txn.type == TransactionType.TRANSFER -> IconTile(TallyIcons.Transfer, Tone.Neutral)
                cp != null && cp.kind == CounterpartyKind.PERSON ->
                    CounterpartyAvatar(cp)
                // A merchant with a logo shows it; the category is still in the subtitle.
                cp != null && MerchantLogos.of(cp.logoKey) != null -> CounterpartyAvatar(cp)
                item.category != null -> CategoryTile(item.category!!.icon, item.category!!.tone.toTone())
                cp != null -> CounterpartyAvatar(cp)
                else -> IconTile(TallyIcons.Grid, Tone.Neutral)
            }
        },
        badges = when {
            split != null -> {
                {
                    SplitPill("Split · ${split.people}")
                    TallyPill("Yours ${fmt.format(split.myShare)}", c.background, c.contentSecondary)
                }
            }
            txn.note != null && (cp != null || item.category == null) -> {
                { TallyPill(txn.note!!, c.background, c.contentSecondary) }
            }
            else -> null
        },
    )
}

// ---------------------------------------------------------------- placeholders

/** Splits and Insights tabs until their phases ship. */
@Composable
fun ComingSoonScreen(title: String, body: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EmptyState(title = title, body = body, icon = TallyIcons.Sparkle)
            Text("Coming soon", style = TallyTheme.typography.overline, color = TallyTheme.colors.contentTertiary, textAlign = TextAlign.Center)
        }
    }
}
