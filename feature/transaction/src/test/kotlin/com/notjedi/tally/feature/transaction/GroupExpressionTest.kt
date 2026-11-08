package com.notjedi.tally.feature.transaction

import org.junit.Assert.assertEquals
import org.junit.Test

class GroupExpressionTest {
    @Test
    fun indian() {
        assertEquals("3,840", groupExpression("3840", true))
        assertEquals("1,24,000+3,840.55", groupExpression("124000+3840.55", true))
        assertEquals("10,00,00,000", groupExpression("100000000", true))
        assertEquals("120×3", groupExpression("120×3", true))
        assertEquals("0.12345", groupExpression("0.12345", true))
    }

    @Test
    fun western() = assertEquals("124,000+3,840", groupExpression("124000+3840", false))
}
