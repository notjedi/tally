package com.notjedi.tally.core.data.contacts

import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.CounterpartyDao
import com.notjedi.tally.core.database.entity.CounterpartyAliasEntity
import com.notjedi.tally.core.database.entity.CounterpartyEntity
import com.notjedi.tally.core.model.counterparty.AliasKind
import com.notjedi.tally.core.model.counterparty.AliasNormalizer
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.counterparty.FieldSource
import com.notjedi.tally.core.model.counterparty.toneFor
import kotlinx.coroutines.flow.first
import java.security.MessageDigest
import java.time.Clock
import java.util.UUID
import javax.inject.Inject

/** One contact as read from the phone. [photo] is the full-size image bytes, if any. */
class ContactData(
    val lookupKey: String,
    val contactId: Long?,
    val name: String,
    val phones: List<String>,
    val photo: ByteArray?,
)

/** Android contacts, behind an interface so sync logic is testable on the JVM. */
interface ContactsSource {
    /** READ_CONTACTS granted (needed for sync; not for the one-off picker). */
    fun hasPermission(): Boolean

    /** Reads the contact the system picker returned. Works without READ_CONTACTS. */
    suspend fun readPicked(uri: String): ContactData?

    /** Finds a previously linked contact again. Null if it was deleted. Needs READ_CONTACTS. */
    suspend fun lookup(lookupKey: String, contactId: Long?): ContactData?

    /** Every contact that has at least one phone number, with thumbnails. Needs READ_CONTACTS. */
    suspend fun listWithPhones(): List<ContactData>
}

/** App-private avatar files. */
interface PhotoStore {
    /** Downscales and writes the photo; returns its file path. */
    suspend fun save(counterpartyId: String, bytes: ByteArray): String
    suspend fun delete(path: String)

    /** "Remove cached photos": deletes every avatar file. */
    suspend fun clearAll()
}

internal fun ByteArray.sha1(): String =
    MessageDigest.getInstance("SHA-1").digest(this).joinToString("") { "%02x".format(it) }

/**
 * Picks one contact into Tally: returns the person already linked to it, or links it to [linkTo],
 * or creates a new person. Phones become aliases; the photo is copied if photos are on.
 */
class ImportContact @Inject constructor(
    private val source: ContactsSource,
    private val photos: PhotoStore,
    private val dao: CounterpartyDao,
    private val settings: SettingsRepository,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) {
    suspend operator fun invoke(pickedUri: String, linkTo: CounterpartyId? = null): CounterpartyId? {
        val contact = source.readPicked(pickedUri) ?: return null
        val showPhotos = settings.uiPrefs.first().showPersonPhotos
        val existing = dao.byContactLookupKey(contact.lookupKey)
        val now = clock.millis()

        val id = when {
            existing != null -> existing.id
            linkTo != null -> tx {
                val cp = dao.byId(linkTo.value) ?: error("Not found")
                dao.update(cp.copy(contactLookupKey = contact.lookupKey, contactId = contact.contactId, contactLinked = true, updatedAt = now))
                cp.id
            }
            else -> insertPersonFrom(dao, contact, now)
        }
        applyContact(dao, photos, id, contact, showPhotos, now)
        return CounterpartyId(id)
    }
}

data class SyncResult(
    val checked: Int,
    val updated: Int,
    val newPhotos: Int,
    val unlinked: Int,
    val conflicts: List<String>,
    val imported: Int = 0,
)

/**
 * Brings your phone contacts into Tally and keeps them fresh.
 *
 * - Every contact with a phone number becomes a person, unless one of its numbers already belongs to a
 *   person in Tally — then that person gets linked instead of duplicated.
 * - Already-linked people are refreshed. Your edits win: names/photos you changed in Tally (source USER)
 *   are never overwritten.
 * - A linked contact that disappears from the phone is unlinked; the person and their history stay.
 */
class SyncContacts @Inject constructor(
    private val source: ContactsSource,
    private val photos: PhotoStore,
    private val dao: CounterpartyDao,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(): SyncResult {
        if (!source.hasPermission()) return SyncResult(0, 0, 0, 0, emptyList())
        val showPhotos = settings.uiPrefs.first().showPersonPhotos
        var updated = 0
        var photosAdded = 0
        var unlinked = 0
        var imported = 0
        val conflicts = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        val contacts = source.listWithPhones()
        for (contact in contacts) {
            seen += contact.lookupKey
            val now = clock.millis()
            val linked = dao.byContactLookupKey(contact.lookupKey)
            val id = when {
                linked != null -> linked.id
                else -> {
                    val match = personOwningAPhoneOf(contact)
                    if (match != null) {
                        dao.update(match.copy(contactLookupKey = contact.lookupKey, contactId = contact.contactId, contactLinked = true, updatedAt = now))
                        match.id
                    } else {
                        imported++
                        insertPersonFrom(dao, contact, now)
                    }
                }
            }
            val r = applyContact(dao, photos, id, contact, showPhotos, now)
            if (linked != null && r.changed) updated++
            if (r.newPhoto) photosAdded++
            conflicts += r.conflicts.map { "${contact.name}: $it" }
        }

        // Linked people whose contact wasn't listed: re-resolve (lookup keys can change), else unlink.
        dao.linkedToContacts().filter { it.contactLookupKey !in seen }.forEach { cp ->
            val now = clock.millis()
            val contact = source.lookup(cp.contactLookupKey!!, cp.contactId)
            if (contact == null) {
                if (cp.contactLinked) {
                    dao.update(cp.copy(contactLinked = false, updatedAt = now))
                    unlinked++
                }
            } else {
                val r = applyContact(dao, photos, cp.id, contact, showPhotos, now)
                if (r.changed) updated++
                if (r.newPhoto) photosAdded++
            }
        }

        settings.setContactsLastSynced(clock.millis())
        return SyncResult(contacts.size, updated, photosAdded, unlinked, conflicts, imported)
    }

    /** An unlinked person in Tally who already has one of this contact's numbers. */
    private suspend fun personOwningAPhoneOf(contact: ContactData): CounterpartyEntity? =
        contact.phones
            .mapNotNull { AliasNormalizer.normalize(AliasKind.PHONE, it) }
            .firstNotNullOfOrNull { v -> dao.aliasByValue(AliasKind.PHONE.name, v)?.let { dao.byId(it.counterpartyId) } }
            ?.takeIf { it.kind == CounterpartyKind.PERSON.name && it.contactLookupKey == null && !it.isSelf }
}

/** New person whose name comes from (and keeps following) the contact. */
internal suspend fun insertPersonFrom(dao: CounterpartyDao, contact: ContactData, now: Long): String {
    val newId = UUID.randomUUID().toString()
    dao.insert(
        CounterpartyEntity(
            id = newId, kind = CounterpartyKind.PERSON.name, name = contact.name, nameSource = FieldSource.CONTACT.name,
            tone = toneFor(contact.name).name, photoPath = null, photoHash = null, photoSource = null,
            contactLookupKey = contact.lookupKey, contactId = contact.contactId, contactLinked = true,
            isSelf = false, defaultCategoryId = null, logoKey = null, isBuiltin = false,
            archivedAt = null, createdAt = now, updatedAt = now,
        ),
    )
    return newId
}

internal data class ApplyResult(val changed: Boolean, val newPhoto: Boolean, val conflicts: List<String>)

/** Shared by import and sync: name (if contact-sourced), phones as aliases, photo (if allowed and not user-set). */
internal suspend fun applyContact(
    dao: CounterpartyDao,
    photos: PhotoStore,
    id: String,
    contact: ContactData,
    showPhotos: Boolean,
    now: Long,
): ApplyResult {
    val cp = dao.byId(id) ?: return ApplyResult(false, false, emptyList())
    var next: CounterpartyEntity = cp.copy(contactId = contact.contactId ?: cp.contactId, contactLinked = true)
    var newPhoto = false

    if (cp.nameSource == FieldSource.CONTACT.name && cp.name != contact.name && contact.name.isNotBlank()) {
        next = next.copy(name = contact.name)
    }

    if (showPhotos && cp.photoSource != FieldSource.USER.name) {
        val bytes = contact.photo
        if (bytes == null) {
            val oldPath = cp.photoPath
            if (cp.photoSource == FieldSource.CONTACT.name && oldPath != null) {
                photos.delete(oldPath)
                next = next.copy(photoPath = null, photoHash = null, photoSource = null)
            }
        } else {
            val hash = bytes.sha1()
            if (hash != cp.photoHash) {
                val path = photos.save(id, bytes)
                next = next.copy(photoPath = path, photoHash = hash, photoSource = FieldSource.CONTACT.name)
                newPhoto = true
            }
        }
    }

    val conflicts = mutableListOf<String>()
    contact.phones.forEach { raw ->
        val value = AliasNormalizer.normalize(AliasKind.PHONE, raw) ?: return@forEach
        val owner = dao.aliasByValue(AliasKind.PHONE.name, value)
        when {
            owner == null -> dao.insertAlias(
                CounterpartyAliasEntity(UUID.randomUUID().toString(), id, AliasKind.PHONE.name, value, raw.trim(), FieldSource.CONTACT.name, now),
            )
            owner.counterpartyId != id -> conflicts += "$raw already belongs to someone else"
        }
    }

    val changed = next != cp
    if (changed) dao.update(next.copy(updatedAt = now))
    return ApplyResult(changed, newPhoto, conflicts)
}
