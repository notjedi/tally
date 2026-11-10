package com.notjedi.tally.feature.splits

import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.split.AttributionPlan
import com.notjedi.tally.core.model.split.PersonPending
import com.notjedi.tally.core.model.split.QueueItem
import com.notjedi.tally.core.model.split.ShareLine
import com.notjedi.tally.core.testing.SampleData
import com.notjedi.tally.core.ui.TallyPreview
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h1000dp-xhdpi")
class AttributionScreenshotTest {
    private val s = SampleData

    private fun line(id: String, title: String, group: String?, day: Int, total: String, left: String = total, icon: String = "food", tone: ToneKey = ToneKey.Sun) =
        ShareLine(id, TxnId("t$id"), title, group, s.today.minusDays(day.toLong()), s.rs(total), s.rs(left), s.rs("0"), icon, tone)

    private val shares = listOf(
        line("goa", "Goa villa", "Goa · Dec trip", 20, "1260", icon = "travel", tone = ToneKey.Sky),
        line("cab", "Airport cab", "Goa · Dec trip", 18, "640", icon = "transport", tone = ToneKey.Mint),
        line("toit", "Toit Brewpub", null, 6, "1140"),
    )

    private val plan = AttributionPlan(TxnId("credit"), s.rs("2400"), s.arjun, incoming = true, accountName = "HDFC Savings", date = s.today, shares = shares, state = null)

    @Test
    fun attributeHint() = captureRoboImage("src/test/screenshots/attribute_hint.png") {
        TallyPreview { AttributeScreen(AttributeUiState(plan = plan), {}, {}) }
    }

    @Test
    fun attributePicked() = captureRoboImage("src/test/screenshots/attribute_picked.png") {
        TallyPreview { AttributeScreen(AttributeUiState(plan = plan, picks = mapOf("goa" to 126_000L, "toit" to 114_000L)), {}, {}) }
    }

    @Test
    fun attributeOver() = captureRoboImage("src/test/screenshots/attribute_over_dark.png") {
        TallyPreview(dark = true) {
            AttributeScreen(AttributeUiState(plan = plan, picks = mapOf("goa" to 126_000L, "cab" to 64_000L, "toit" to 114_000L)), {}, {})
        }
    }

    private val queue = listOf(
        QueueItem(TxnId("q1"), s.meera, s.rs("1200"), s.rs("0"), true, s.today, "HDFC Savings", null),
        QueueItem(TxnId("q2"), s.rahul, s.rs("900"), s.rs("300"), true, s.today.minusDays(2), "Cash", null),
    )

    @Test
    fun queueScreen() = captureRoboImage("src/test/screenshots/settlement_queue.png") {
        TallyPreview { SettlementQueueScreen(QueueUiState(queue), {}, {}, {}, {}) }
    }

    @Test
    fun pending() = captureRoboImage("src/test/screenshots/pending_person.png") {
        val p = PersonPending(
            s.arjun, s.rs("2400") + s.rs("640") - s.rs("300"),
            theyOwe = shares,
            youOwe = listOf(line("movie", "PVR Forum", null, 3, "300", icon = "entertainment", tone = ToneKey.Rose)),
            unattributed = listOf(QueueItem(TxnId("u1"), s.arjun, s.rs("500"), s.rs("0"), true, s.today, "HDFC Savings", null)),
            settled = listOf(line("old", "Dinner", null, 40, "450", left = "0")),
        )
        TallyPreview { PendingScreen(PendingUiState(p, loaded = true), {}, {}, {}, {}, {}, {}) }
    }
}
