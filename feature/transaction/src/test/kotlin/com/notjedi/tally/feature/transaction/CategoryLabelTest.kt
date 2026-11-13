package com.notjedi.tally.feature.transaction

import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.Category
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.CategoryKind
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.ledger.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryLabelTest {
    private val food = Category(CategoryId("cat_food"), "Food", CategoryKind.EXPENSE, "food", ToneKey.Sun)
    private val coffee = Category(CategoryId("cat_coffee"), "Coffee", CategoryKind.EXPENSE, "coffee", ToneKey.Sun, parentId = food.id)

    @Test fun `sub reads Main › Sub, main reads its name`() {
        assertEquals("Food › Coffee", categoryLabel(coffee, listOf(food, coffee)))
        assertEquals("Food", categoryLabel(food, listOf(food, coffee)))
        assertNull(categoryLabel(null, listOf(food)))
    }

    private val starbucks = Counterparty(CounterpartyId("sb"), CounterpartyKind.MERCHANT, "Starbucks", tone = ToneKey.Mint, defaultCategoryId = food.id)

    @Test fun `offer to remember only a category you chose for a merchant expense`() {
        assertTrue(shouldOfferDefault(starbucks, coffee.id, fromPayee = false, TransactionType.EXPENSE))
        assertFalse(shouldOfferDefault(starbucks, food.id, fromPayee = false, TransactionType.EXPENSE)) // already its default
        assertFalse(shouldOfferDefault(starbucks, coffee.id, fromPayee = true, TransactionType.EXPENSE))
        assertFalse(shouldOfferDefault(starbucks, coffee.id, fromPayee = false, TransactionType.INCOME))
        assertFalse(shouldOfferDefault(starbucks.copy(kind = CounterpartyKind.PERSON), coffee.id, false, TransactionType.EXPENSE))
    }
}
