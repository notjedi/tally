package com.notjedi.tally.feature.splits

import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.split.Group
import com.notjedi.tally.core.model.split.GroupId
import com.notjedi.tally.core.model.split.NetBalance
import com.notjedi.tally.core.model.split.PersonBalance
import com.notjedi.tally.core.model.split.SplitMethod
import com.notjedi.tally.core.model.split.resolve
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
class SplitsScreenshotTest {
    private val s = SampleData
    private val people = listOf(s.me, s.arjun, s.meera, s.rahul)
    private val goa = Group(GroupId("goa"), "Bangalore wknd", "travel", ToneKey.Sky, members = people.map { it.id })

    private fun editor(method: SplitMethod, exact: Map<String, String> = emptyMap()): SplitEditorUiState {
        val form = SplitForm(
            people = people,
            method = method,
            paidBy = s.me.id,
            groupId = goa.id,
            exact = exact.mapKeys { (k, _) -> people.first { it.id.value == k }.id },
            ready = true,
        )
        val txn = s.items[0]
        return SplitEditorUiState(
            txn = txn.copy(split = null),
            selfId = s.me.id,
            form = form,
            resolution = form.toInput(s.inr).resolve(txn.transaction.amount, s.me.id),
            groups = listOf(goa),
        )
    }

    @Test
    fun editorEqual() = captureRoboImage("src/test/screenshots/split_editor_equal.png") {
        TallyPreview { SplitEditorScreen(editor(SplitMethod.EQUAL), {}, {}) }
    }

    @Test
    fun editorExactUnbalanced() = captureRoboImage("src/test/screenshots/split_editor_exact.png") {
        TallyPreview { SplitEditorScreen(editor(SplitMethod.EXACT, mapOf("me" to "960", "arjun" to "1140", "meera" to "960")), {}, {}) }
    }

    @Test
    fun editorDark() = captureRoboImage("src/test/screenshots/split_editor_dark.png") {
        TallyPreview(dark = true) { SplitEditorScreen(editor(SplitMethod.EQUAL), {}, {}) }
    }

    @Test
    fun hub() = captureRoboImage("src/test/screenshots/splits_hub.png") {
        val balances = listOf(
            PersonBalance(s.meera, s.rs("2150"), 3),
            PersonBalance(s.arjun, s.rs("420"), 1),
            PersonBalance(s.rahul, s.rs("-620"), 1),
        )
        TallyPreview {
            SplitsHubScreen(
                SplitsHubUiState(
                    net = NetBalance(s.rs("2570"), s.rs("620"), 2, 1),
                    people = balances,
                    groups = listOf(goa, Group(GroupId("flat"), "Flat 302", "home", ToneKey.Mint, members = listOf(s.me.id, s.rahul.id))),
                    groupNets = mapOf(goa.id to s.rs("2570"), GroupId("flat") to s.rs("-620")),
                    members = people.associateBy { it.id },
                ),
                {}, {}, {}, {},
            )
        }
    }
}
