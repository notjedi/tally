package com.notjedi.tally.feature.transaction

import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.TransactionType.EXPENSE
import com.notjedi.tally.core.model.ledger.TransactionType.INCOME
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryAfterPayeeTest {
    private val food = CategoryId("cat_food")
    private val groceries = CategoryId("cat_groceries")
    private val travel = CategoryId("cat_travel")

    @Test fun `empty category takes the merchant's default`() =
        assertEquals(food to true, categoryAfterPayee(null, false, food, EXPENSE))

    @Test fun `switching merchant replaces the category the first one filled`() =
        assertEquals(groceries to true, categoryAfterPayee(food, true, groceries, EXPENSE))

    @Test fun `switching to a merchant with no default clears the filled one`() =
        assertEquals(null to false, categoryAfterPayee(food, true, null, EXPENSE))

    @Test fun `a category you picked is kept`() =
        assertEquals(travel to false, categoryAfterPayee(travel, false, groceries, EXPENSE))

    @Test fun `income never takes a merchant default`() =
        assertEquals(null to false, categoryAfterPayee(null, false, food, INCOME))
}
