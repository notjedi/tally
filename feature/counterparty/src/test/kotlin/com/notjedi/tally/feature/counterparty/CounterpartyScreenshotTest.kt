package com.notjedi.tally.feature.counterparty

import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.data.repository.CounterpartyTotals
import com.notjedi.tally.core.model.counterparty.Alias
import com.notjedi.tally.core.model.counterparty.AliasId
import com.notjedi.tally.core.model.counterparty.AliasKind
import com.notjedi.tally.core.model.counterparty.ContactLink
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.counterparty.CounterpartyWithAliases
import com.notjedi.tally.core.model.counterparty.FieldSource
import com.notjedi.tally.core.testing.SampleData
import com.notjedi.tally.core.ui.TallyPreview
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h1200dp-xhdpi")
class CounterpartyScreenshotTest {
    private object NoList : CounterpartyListActions {
        override fun setKind(k: CounterpartyKind) = Unit
        override fun search(q: String) = Unit
        override fun create(name: String) = Unit
    }

    private object NoDetail : CounterpartyDetailActions {
        override fun save(updated: Counterparty) = Unit
        override fun archive() = Unit
        override fun addAlias(kind: AliasKind, raw: String) = Unit
        override fun removeAlias(alias: Alias) = Unit
        override fun moveTakenAlias(p: Prompt.AliasTaken) = Unit
        override fun askMerge(otherId: CounterpartyId) = Unit
        override fun confirmMerge(p: Prompt.ConfirmMerge) = Unit
        override fun dismissPrompt() = Unit
        override fun clearPhoto() = Unit
    }

    private val arjun = SampleData.arjun.copy(contact = ContactLink("k1", 1))
    private val people = listOf(
        arjun,
        Counterparty(CounterpartyId("meera"), CounterpartyKind.PERSON, "Meera Shah", tone = com.notjedi.tally.core.model.ledger.ToneKey.Sun),
        Counterparty(CounterpartyId("rahul"), CounterpartyKind.PERSON, "Rahul V", tone = com.notjedi.tally.core.model.ledger.ToneKey.Mint, contact = ContactLink("k3", 3, linked = false)),
    )

    @Test
    fun list() = captureRoboImage("src/test/screenshots/people.png") {
        TallyPreview { CounterpartyListScreen(CounterpartyListUiState(items = people), NoList, {}, {}) }
    }

    @Test
    fun detail() = captureRoboImage("src/test/screenshots/person_detail.png") {
        val aliases = listOf(
            Alias(AliasId("a1"), arjun.id, AliasKind.UPI, "arjun.k@okhdfc", "arjun.k@okhdfc", FieldSource.USER),
            Alias(AliasId("a2"), arjun.id, AliasKind.PHONE, "+919845012345", "98450 12345", FieldSource.CONTACT),
        )
        TallyPreview {
            CounterpartyDetailScreen(
                CounterpartyDetailUiState(
                    detail = CounterpartyWithAliases(arjun, aliases),
                    month = CounterpartyTotals(SampleData.rs("960"), SampleData.rs("2400"), 3),
                    allTime = CounterpartyTotals(SampleData.rs("8450"), SampleData.rs("6200"), 21),
                    recent = SampleData.items.filter { it.counterparty?.id == SampleData.arjun.id },
                ),
                NoDetail, {}, {}, {},
            )
        }
    }
}
