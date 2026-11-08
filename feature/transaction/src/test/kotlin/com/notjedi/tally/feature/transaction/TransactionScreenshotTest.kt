package com.notjedi.tally.feature.transaction

import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.money.AmountExpression
import com.notjedi.tally.core.model.money.ExpressionKey
import com.notjedi.tally.core.model.money.Operator
import com.notjedi.tally.core.testing.SampleData
import com.notjedi.tally.core.ui.TallyPreview
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class TransactionScreenshotTest {
    private fun expr(vararg keys: ExpressionKey) = keys.fold(AmountExpression.empty(SampleData.inr)) { e, k -> e.input(k) }

    private val expense = run {
        val e = expr(ExpressionKey.Digit(3), ExpressionKey.Digit(8), ExpressionKey.Digit(4), ExpressionKey.Digit(0))
        AddTxnUiState(
            loading = false,
            type = TransactionType.EXPENSE,
            expression = e.text,
            result = e.evaluate(SampleData.inr),
            account = SampleData.accounts[0],
            category = SampleData.food,
            counterparty = SampleData.toit,
            note = "Friday night",
            date = SampleData.today,
            time = LocalTime.of(21, 10),
            accounts = SampleData.accounts,
            categories = SampleData.expenseCategories,
        )
    }

    @Test
    fun addExpense() = captureRoboImage("src/test/screenshots/add_expense.png") { TallyPreview { AddTxnScreen(expense, {}, {}) } }

    @Test
    fun addExpenseDark() = captureRoboImage("src/test/screenshots/add_expense_dark.png") { TallyPreview(dark = true) { AddTxnScreen(expense, {}, {}) } }

    @Test
    fun addTransferWithMaths() = captureRoboImage("src/test/screenshots/add_transfer.png") {
        val e = expr(ExpressionKey.Digit(1), ExpressionKey.Digit(2), ExpressionKey.Digit(0), ExpressionKey.Op(Operator.Times), ExpressionKey.Digit(3), ExpressionKey.Op(Operator.Plus), ExpressionKey.Digit(4), ExpressionKey.Digit(5))
        TallyPreview {
            AddTxnScreen(
                expense.copy(
                    type = TransactionType.TRANSFER, expression = e.text, result = e.evaluate(SampleData.inr),
                    category = null, counterparty = null, note = "", toAccount = SampleData.accounts[1],
                ),
                {}, {},
            )
        }
    }

    @Test
    fun detail() = captureRoboImage("src/test/screenshots/detail.png") {
        TallyPreview { TxnDetailScreen(TxnDetailUiState(loading = false, item = SampleData.items[0]), {}, {}, {}, {}) }
    }

    @Test
    fun detailTransfer() = captureRoboImage("src/test/screenshots/detail_transfer.png") {
        TallyPreview { TxnDetailScreen(TxnDetailUiState(loading = false, item = SampleData.items[4]), {}, {}, {}, {}) }
    }
}
