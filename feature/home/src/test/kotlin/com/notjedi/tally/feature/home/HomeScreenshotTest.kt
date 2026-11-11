package com.notjedi.tally.feature.home

import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.testing.SampleData
import com.notjedi.tally.core.ui.TallyPreview
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class HomeScreenshotTest {
    private val state = HomeUiState(
        loading = false,
        greeting = "Good evening",
        name = "Krithic",
        summary = SampleData.summary,
        today = SampleData.today,
        recent = SampleData.items.take(5),
    )

    @Test
    fun light() = captureRoboImage("src/test/screenshots/home_light.png") { TallyPreview { HomeScreen(state, {}, {}, {}, {}) } }

    @Test
    fun dark() = captureRoboImage("src/test/screenshots/home_dark.png") { TallyPreview(dark = true) { HomeScreen(state, {}, {}, {}, {}) } }

    @Test
    fun empty() = captureRoboImage("src/test/screenshots/home_empty.png") {
        TallyPreview { HomeScreen(state.copy(name = null, recent = emptyList(), summary = SampleData.summary.copy(days = emptyList())), {}, {}, {}, {}) }
    }

    private val nudges = listOf(
        com.notjedi.tally.core.model.split.QueueItem(com.notjedi.tally.core.model.ledger.TxnId("n1"), SampleData.arjun, SampleData.rs("500"), SampleData.rs("0"), true, SampleData.today, "Cash", null),
        com.notjedi.tally.core.model.split.QueueItem(com.notjedi.tally.core.model.ledger.TxnId("n2"), SampleData.meera, SampleData.rs("200"), SampleData.rs("0"), true, SampleData.today, "Cash", null),
        com.notjedi.tally.core.model.split.QueueItem(com.notjedi.tally.core.model.ledger.TxnId("n3"), SampleData.rahul, SampleData.rs("900"), SampleData.rs("0"), true, SampleData.today, "Cash", null),
    )

    @Test
    fun repaymentStack() = captureRoboImage("src/test/screenshots/home_repayment_stack.png") {
        TallyPreview { HomeScreen(state.copy(nudges = nudges.map { Nudge(it) }), {}, {}, {}, {}) }
    }
}
