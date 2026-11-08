package com.notjedi.tally.core.model.counterparty

import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.ToneKey
import java.util.UUID

@JvmInline value class CounterpartyId(val value: String) { companion object { fun new() = CounterpartyId(UUID.randomUUID().toString()) } }

@JvmInline value class AliasId(val value: String) { companion object { fun new() = AliasId(UUID.randomUUID().toString()) } }

/** Who money went to or came from. */
enum class CounterpartyKind { PERSON, MERCHANT }

/** Where a field's current value came from. Contacts sync only overwrites [CONTACT] values. */
enum class FieldSource { USER, CONTACT, SMS, BUILTIN }

/** Link to an Android contact. [lookupKey] survives contact edits; [contactId] is a fast path. */
data class ContactLink(val lookupKey: String, val contactId: Long?, val linked: Boolean = true)

data class Counterparty(
    val id: CounterpartyId,
    val kind: CounterpartyKind,
    val name: String,
    val nameSource: FieldSource = FieldSource.USER,
    val tone: ToneKey,
    val photoPath: String? = null,
    val photoHash: String? = null,
    val photoSource: FieldSource? = null,
    val contact: ContactLink? = null,
    val isSelf: Boolean = false,
    /** Merchants: pre-filled category on Add. */
    val defaultCategoryId: CategoryId? = null,
    /** Merchants: future built-in logo asset key. */
    val logoKey: String? = null,
    val isBuiltin: Boolean = false,
    val archived: Boolean = false,
)

enum class AliasKind { UPI, PHONE, BANK_ACCOUNT, EMAIL, SMS_NAME }

/** One way the outside world identifies a counterparty. (kind, value) is unique across all counterparties. */
data class Alias(
    val id: AliasId,
    val counterpartyId: CounterpartyId,
    val kind: AliasKind,
    /** Normalized lookup key, see [AliasNormalizer]. */
    val value: String,
    /** As entered or seen, for display. */
    val displayValue: String,
    val source: FieldSource,
)

data class CounterpartyWithAliases(val counterparty: Counterparty, val aliases: List<Alias>)

/** Tone picked from the name so new people/merchants get a stable, varied colour. */
fun toneFor(name: String): ToneKey {
    val palette = ToneKey.entries.filter { it != ToneKey.Neutral }
    return palette[Math.floorMod(name.trim().lowercase().hashCode(), palette.size)]
}

/** "Arjun Kumar" → "AK", "swiggy" → "S". */
fun initialsOf(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
