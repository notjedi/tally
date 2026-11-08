package com.notjedi.tally.core.model.counterparty

import com.notjedi.tally.core.model.counterparty.AliasKind.BANK_ACCOUNT
import com.notjedi.tally.core.model.counterparty.AliasKind.EMAIL
import com.notjedi.tally.core.model.counterparty.AliasKind.PHONE
import com.notjedi.tally.core.model.counterparty.AliasKind.SMS_NAME
import com.notjedi.tally.core.model.counterparty.AliasKind.UPI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AliasNormalizerTest {
    private fun n(kind: AliasKind, raw: String) = AliasNormalizer.normalize(kind, raw)

    @Test
    fun upi() {
        assertEquals("arjun.k@okhdfc", n(UPI, "  Arjun.K@OKHDFC "))
        assertNull(n(UPI, "arjun"))
        assertNull(n(UPI, "@okhdfc"))
    }

    @Test
    fun phone() {
        assertEquals("+919845012345", n(PHONE, "98450 12345"))
        assertEquals("+919845012345", n(PHONE, "098450-12345"))
        assertEquals("+919845012345", n(PHONE, "+91 98450 12345"))
        assertEquals("+919845012345", n(PHONE, "919845012345"))
        assertEquals("+14155550123", n(PHONE, "+1 (415) 555-0123"))
        assertEquals("+14155550123", n(PHONE, "001 415 555 0123"))
        assertNull(n(PHONE, "12345"))
    }

    @Test
    fun `bank account keeps only ifsc and last four`() {
        assertEquals("HDFC0001234:4521", n(BANK_ACCOUNT, "hdfc0001234:50100012344521"))
        assertEquals("HDFC0001234:4521", n(BANK_ACCOUNT, "HDFC0001234 4521"))
        assertEquals("4521", n(BANK_ACCOUNT, "XX4521"))
        assertNull(n(BANK_ACCOUNT, "HDFC0001234"))
    }

    @Test
    fun email() {
        assertEquals("a@b.co", n(EMAIL, " A@B.co "))
        assertNull(n(EMAIL, "nope"))
    }

    @Test
    fun smsName() {
        assertEquals("SWIGGY", n(SMS_NAME, "Swiggy*BLR"))
        assertEquals("ZOMATO LTD", n(SMS_NAME, "  Zomato   Ltd "))
        assertNull(n(SMS_NAME, "  "))
    }

    @Test
    fun initials() {
        assertEquals("AK", initialsOf("Arjun Kumar"))
        assertEquals("S", initialsOf("swiggy"))
        assertEquals("?", initialsOf(" "))
    }
}
