package com.notjedi.tally.core.contacts

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import com.notjedi.tally.core.data.contacts.ContactData
import com.notjedi.tally.core.data.contacts.ContactsSource
import com.notjedi.tally.core.data.contacts.PhotoStore
import com.notjedi.tally.core.data.di.IoDispatcher
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import kotlin.math.max

/**
 * Reads contacts through ContactsContract.
 * - The system picker grants temporary access to one contact URI: no READ_CONTACTS needed.
 * - Sync looks linked contacts up again by LOOKUP_KEY, which survives edits, and needs READ_CONTACTS.
 */
class AndroidContactsSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : ContactsSource {

    private val resolver get() = context.contentResolver

    override fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    override suspend fun readPicked(uri: String): ContactData? = withContext(io) { read(Uri.parse(uri)) }

    override suspend fun lookup(lookupKey: String, contactId: Long?): ContactData? = withContext(io) {
        val lookupUri = Contacts.getLookupUri(contactId ?: 0L, lookupKey)
        val resolved = Contacts.lookupContact(resolver, lookupUri) ?: return@withContext null
        read(resolved)
    }

    /**
     * Two bulk queries (all phone rows, then all contacts with a number) instead of one query per contact.
     * Photos are read only for contacts that have one, using the same full photo as the picker so the
     * stored hash matches and unchanged photos are skipped.
     */
    override suspend fun listWithPhones(): List<ContactData> = withContext(io) {
        val phonesById = HashMap<Long, MutableList<String>>()
        resolver.query(Phone.CONTENT_URI, arrayOf(Phone.CONTACT_ID, Phone.NUMBER), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val number = c.getString(1) ?: continue
                phonesById.getOrPut(c.getLong(0)) { mutableListOf() } += number
            }
        }
        val projection = arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY, Contacts.PHOTO_ID)
        resolver.query(Contacts.CONTENT_URI, projection, "${Contacts.HAS_PHONE_NUMBER} = 1", null, null)?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val key = c.getString(1) ?: continue
                    val phones = phonesById[id]?.distinct().orEmpty()
                    if (phones.isEmpty()) continue
                    val hasPhoto = !c.isNull(3) && c.getLong(3) > 0
                    add(ContactData(key, id, c.getString(2).orEmpty(), phones, if (hasPhoto) photo(id) else null))
                }
            }
        }.orEmpty()
    }

    private fun read(contactUri: Uri): ContactData? {
        val projection = arrayOf(Contacts._ID, Contacts.LOOKUP_KEY, Contacts.DISPLAY_NAME_PRIMARY)
        val (id, key, name) = resolver.query(contactUri, projection, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return null
            Triple(c.getLong(0), c.getString(1), c.getString(2).orEmpty())
        } ?: return null
        return ContactData(lookupKey = key, contactId = id, name = name, phones = phones(id), photo = photo(id))
    }

    private fun phones(contactId: Long): List<String> = runCatching {
        resolver.query(Phone.CONTENT_URI, arrayOf(Phone.NUMBER), "${Phone.CONTACT_ID} = ?", arrayOf(contactId.toString()), null)?.use { c ->
            buildList { while (c.moveToNext()) c.getString(0)?.let(::add) }
        }.orEmpty().distinct()
    }.getOrDefault(emptyList()) // Picker URIs may not grant access to the phone table on every OEM.

    private fun photo(contactId: Long): ByteArray? = runCatching {
        val uri = ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId)
        Contacts.openContactPhotoInputStream(resolver, uri, true)?.use { it.readBytes() }
    }.getOrNull()
}

/** Avatars in app-private storage (`files/avatars/<id>.jpg`), downscaled to 256 px. */
class FilePhotoStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : PhotoStore {

    private val dir get() = File(context.filesDir, "avatars").apply { mkdirs() }

    override suspend fun save(counterpartyId: String, bytes: ByteArray): String = withContext(io) {
        val file = File(dir, "$counterpartyId.jpg")
        file.writeBytes(downscale(bytes))
        file.absolutePath
    }

    override suspend fun delete(path: String) {
        withContext(io) { File(path).takeIf { it.parentFile == dir }?.delete() }
    }

    override suspend fun clearAll() {
        withContext(io) { dir.listFiles()?.forEach { it.delete() } }
    }

    private fun downscale(bytes: ByteArray): ByteArray {
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        val scale = MAX_PX.toFloat() / max(src.width, src.height)
        val bmp = if (scale < 1f) Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true) else src
        return ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
            out.toByteArray()
        }
    }

    private companion object {
        const val MAX_PX = 256
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface ContactsModule {
    @Binds fun source(impl: AndroidContactsSource): ContactsSource
    @Binds fun photos(impl: FilePhotoStore): PhotoStore
}
