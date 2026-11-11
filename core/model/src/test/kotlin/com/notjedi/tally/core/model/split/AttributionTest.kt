package com.notjedi.tally.core.model.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class AttributionTest {
    private fun s(id: String, left: Long) = OpenShareRef(id, left)

    private val goa = s("goa", 126_000)
    private val toit = s("toit", 114_000)
    private val cab = s("cab", 40_000)

    @Test fun `nothing open or nothing left suggests nothing`() {
        assertNull(suggest(100, emptyList()))
        assertNull(suggest(100, listOf(goa), listOf(Pick("x", 100))))
    }

    @Test fun `one exact share wins, oldest first when several match`() {
        val a = s("a", 500); val b = s("b", 500)
        val r = suggest(500, listOf(cab, a, b))!!
        assertEquals(Suggestion.Kind.EXACT_ONE, r.kind)
        assertEquals(listOf(Pick("a", 500)), r.picks)
    }

    @Test fun `two shares adding up exactly`() {
        val r = suggest(240_000, listOf(goa, cab, toit))!!
        assertEquals(Suggestion.Kind.EXACT_COMBO, r.kind)
        assertEquals(listOf("goa", "toit"), r.picks.map { it.shareId })
        assertEquals(0L, r.leftover)
    }

    @Test fun `fewest shares beat older but larger sets`() {
        // 1+2+3 = 6 uses three, 1+5 uses two → pick the pair.
        val open = listOf(s("a", 1), s("b", 2), s("c", 3), s("d", 5))
        assertEquals(listOf("a", "d"), suggest(6, open)!!.picks.map { it.shareId })
    }

    @Test fun `otherwise oldest first, last one partly, with leftover`() {
        val r = suggest(200_000, listOf(goa, toit))!!
        assertEquals(Suggestion.Kind.OLDEST_FIRST, r.kind)
        assertEquals(listOf(Pick("goa", 126_000), Pick("toit", 74_000)), r.picks)
        assertEquals(0L, r.leftover)

        val over = suggest(300_000, listOf(goa, toit))!!
        assertEquals(60_000L, over.leftover)
    }

    @Test fun `suggests for what's left after your picks`() {
        val r = suggest(240_000, listOf(goa, cab, toit), listOf(Pick("goa", 126_000)))!!
        assertEquals(listOf(Pick("toit", 114_000)), r.picks)
        assertEquals(Suggestion.Kind.EXACT_ONE, r.kind)
    }

    @Test fun `combo search stops at the cap`() {
        // The only exact pair uses the 13th share, which is past the cap.
        val open = (1..12).map { s("s$it", 2_000L + it * 10) } + s("late", 7)
        val r = suggest(2_010 + 7, open)!!
        assertEquals(Suggestion.Kind.OLDEST_FIRST, r.kind)
    }

    @Test fun `tick fills what's left`() {
        assertEquals(500L, tickAmount(800, 500))
        assertEquals(800L, tickAmount(800, 2_000))
        assertEquals(0L, tickAmount(800, 0))
        assertEquals(0L, tickAmount(800, -100))
    }

    @Test fun `validation`() {
        val open = mapOf("goa" to 126_000L, "toit" to 114_000L)
        assertNull(validatePicks(240_000, listOf(Pick("goa", 126_000), Pick("toit", 114_000)), open))
        assertEquals(AttributionError.Over(10_000), validatePicks(230_000, listOf(Pick("goa", 126_000), Pick("toit", 114_000)), open))
        assertEquals(AttributionError.ShareOver("goa"), validatePicks(500_000, listOf(Pick("goa", 126_001)), open))
        assertEquals(AttributionError.NotPositive, validatePicks(1, listOf(Pick("goa", 0)), open))
    }

    @Test fun `upi link and whatsapp url`() {
        val link = Remind.upiLink("you@okhdfc", "Krithic K", BigDecimal("1140"), "INR", "Toit Brewpub")
        assertEquals("upi://pay?pa=you%40okhdfc&pn=Krithic%20K&am=1140.00&cu=INR&tn=Toit%20Brewpub", link)
        assertEquals("https://wa.me/919876543210?text=hi%20there", Remind.whatsAppUrl("+91 98765 43210", "hi there"))
        assertEquals("https://wa.me/919876543210?text=x", Remind.whatsAppUrl("98765 43210", "x"))
        assertEquals("https://wa.me/?text=x", Remind.whatsAppUrl(null, "x"))
    }

    @Test fun `message for one and many`() {
        val one = Remind.message("Arjun", listOf(RemindItem("Toit", "₹1,140", "24 Nov")), "₹1,140", "upi://x")
        assertEquals("Hey Arjun, ₹1,140 for Toit (24 Nov).\nPay here: upi://x", one)
        val many = Remind.message("Arjun", listOf(RemindItem("Goa", "₹1,260", null), RemindItem("Toit", "₹1,140", null)), "₹2,400", null)
        assertTrue(many.startsWith("Hey Arjun, ₹2,400 for 2 splits:\n• Goa ₹1,260"))
    }
}
