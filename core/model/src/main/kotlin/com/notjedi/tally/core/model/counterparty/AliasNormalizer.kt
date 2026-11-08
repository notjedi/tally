package com.notjedi.tally.core.model.counterparty

/**
 * Turns a raw alias into its lookup key so the same person matches however it's written.
 * Returns null when the input isn't a valid alias of that kind.
 *
 * Phones are normalized without Android APIs so this stays pure and unit-testable. It handles the
 * formats Indian SMS and contacts use; other countries work when entered with a + prefix.
 */
object AliasNormalizer {

    fun normalize(kind: AliasKind, raw: String, defaultCallingCode: String = "91"): String? = when (kind) {
        AliasKind.UPI -> upi(raw)
        AliasKind.PHONE -> phone(raw, defaultCallingCode)
        AliasKind.BANK_ACCOUNT -> bankAccount(raw)
        AliasKind.EMAIL -> email(raw)
        AliasKind.SMS_NAME -> smsName(raw)
    }

    private val upiRegex = Regex("^[a-z0-9.\\-_]{2,256}@[a-z][a-z0-9.\\-]{1,64}$")

    private fun upi(raw: String): String? = raw.trim().lowercase().takeIf { upiRegex.matches(it) }

    private fun phone(raw: String, cc: String): String? {
        val trimmed = raw.trim()
        val digits = trimmed.filter { it.isDigit() }
        val e164 = when {
            trimmed.startsWith("+") -> "+$digits"
            trimmed.startsWith("00") -> "+" + digits.drop(2)
            digits.length == 10 -> "+$cc$digits"
            digits.length == 11 && digits.startsWith("0") -> "+$cc${digits.drop(1)}"
            digits.length == 10 + cc.length && digits.startsWith(cc) -> "+$digits"
            else -> return null
        }
        return e164.takeIf { it.length in 9..16 }
    }

    private val ifscRegex = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")

    /**
     * Stores only IFSC + last 4 digits, never the full account number.
     * Accepts "HDFC0001234:12345678904521", "HDFC0001234 4521", or just "4521".
     */
    private fun bankAccount(raw: String): String? {
        val parts = raw.trim().uppercase().split(Regex("[\\s:/-]+")).filter { it.isNotEmpty() }
        val ifsc = parts.firstOrNull { ifscRegex.matches(it) }
        val digits = parts.filter { it != ifsc }.joinToString("").filter { it.isDigit() } // "XX4521" → "4521"
        if (digits.length < 4) return null
        val last4 = digits.takeLast(4)
        return if (ifsc != null) "$ifsc:$last4" else last4
    }

    private val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    private fun email(raw: String): String? = raw.trim().lowercase().takeIf { emailRegex.matches(it) }

    /** "SWIGGY*BLR" → "SWIGGY", "  Zomato   Ltd " → "ZOMATO LTD". */
    private fun smsName(raw: String): String? =
        raw.uppercase()
            .substringBefore('*')
            .replace(Regex("\\s+"), " ")
            .trim()
            .takeIf { it.isNotEmpty() }
}
