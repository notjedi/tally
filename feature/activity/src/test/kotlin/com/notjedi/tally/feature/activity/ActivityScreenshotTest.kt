package com.notjedi.tally.feature.activity

import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.testing.SampleData
import com.notjedi.tally.core.ui.TallyPreview
import com.notjedi.tally.core.ui.dayLabel
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class ActivityScreenshotTest {
    private val rows: List<ActivityRow> = buildList {
        var last: java.time.LocalDate? = null
        SampleData.items.forEach { item ->
            val d = item.transaction.localDate
            if (d != last) add(ActivityRow.Header(d, dayLabel(d, SampleData.today)))
            add(ActivityRow.Txn(item))
            last = d
        }
    }

    private val state = ActivityUiState(period = SampleData.period, summary = SampleData.summary, today = SampleData.today)

    @Test
    fun light() = captureRoboImage("src/test/screenshots/activity_light.png") {
        TallyPreview { ActivityScreen(state, flowOf(PagingData.from(rows)).collectAsLazyPagingItems(), {}, {}) }
    }

    @Test
    fun dark() = captureRoboImage("src/test/screenshots/activity_dark.png") {
        TallyPreview(dark = true) { ActivityScreen(state, flowOf(PagingData.from(rows)).collectAsLazyPagingItems(), {}, {}) }
    }
}
