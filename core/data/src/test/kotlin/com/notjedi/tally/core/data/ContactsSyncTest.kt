package com.notjedi.tally.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.notjedi.tally.core.data.contacts.ContactData
import com.notjedi.tally.core.data.contacts.ContactsSource
import com.notjedi.tally.core.data.contacts.ImportContact
import com.notjedi.tally.core.data.contacts.PhotoStore
import com.notjedi.tally.core.data.contacts.SyncContacts
import com.notjedi.tally.core.data.repository.DefaultCounterpartyRepository
import com.notjedi.tally.core.data.repository.DefaultSettingsRepository
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.TallyDatabase
import com.notjedi.tally.core.model.counterparty.AliasKind
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.counterparty.FieldSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ContactsSyncTest {
    @get:Rule val tmp = TemporaryFolder()

    private class FakeSource : ContactsSource {
        val contacts = mutableMapOf<String, ContactData>()
        var permission = true
        override fun hasPermission() = permission
        override suspend fun readPicked(uri: String) = contacts[uri]
        override suspend fun lookup(lookupKey: String, contactId: Long?) = contacts[lookupKey]
        override suspend fun listWithPhones() = contacts.values.filter { it.phones.isNotEmpty() }
    }

    private class FakePhotos : PhotoStore {
        val saved = mutableListOf<String>()
        override suspend fun save(counterpartyId: String, bytes: ByteArray) = "/avatars/$counterpartyId.jpg".also { saved += it }
        override suspend fun delete(path: String) { saved -= path }
        override suspend fun clearAll() = saved.clear()
    }

    private val clock = Clock.fixed(Instant.parse("2026-11-24T10:00:00Z"), ZoneId.of("Asia/Kolkata"))
    private lateinit var db: TallyDatabase
    private lateinit var settings: DefaultSettingsRepository
    private lateinit var people: DefaultCounterpartyRepository
    private val source = FakeSource()
    private val photos = FakePhotos()
    private lateinit var import: ImportContact
    private lateinit var sync: SyncContacts

    @Before
    fun setUp() {
        db = TallyDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        val tx = DatabaseTransactionRunner(db)
        settings = DefaultSettingsRepository(db.settingsDao(), PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { tmp.newFile("p.preferences_pb") }, clock)
        people = DefaultCounterpartyRepository(db.counterpartyDao(), tx, clock)
        import = ImportContact(source, photos, db.counterpartyDao(), settings, tx, clock)
        sync = SyncContacts(source, photos, db.counterpartyDao(), settings, clock)
        source.contacts["k1"] = ContactData("k1", 1, "Arjun Kumar", listOf("98450 12345"), byteArrayOf(1, 2, 3))
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `picking a contact creates a linked person with phone and photo`() = runTest {
        val id = import("k1")!!
        val d = people.observe(id).first()!!
        assertEquals("Arjun Kumar", d.counterparty.name)
        assertEquals(CounterpartyKind.PERSON, d.counterparty.kind)
        assertEquals(FieldSource.CONTACT, d.counterparty.nameSource)
        assertEquals("/avatars/${id.value}.jpg", d.counterparty.photoPath)
        assertEquals(listOf("+919845012345"), d.aliases.map { it.value })
        // Picking the same contact again returns the same person.
        assertEquals(id, import("k1"))
    }

    @Test
    fun `sync keeps your rename, updates contact name otherwise, and skips unchanged photos`() = runTest {
        val id = import("k1")!!
        photos.saved.clear()
        source.contacts["k1"] = ContactData("k1", 1, "Arjun K.", listOf("98450 12345", "+91 90000 00001"), byteArrayOf(1, 2, 3))
        val r1 = sync()
        assertEquals("Arjun K.", people.get(id)!!.name)
        assertEquals(0, r1.newPhotos) // same bytes, same hash
        assertEquals(2, people.observe(id).first()!!.aliases.size)

        people.update(people.get(id)!!.copy(name = "Arjun (college)"))
        source.contacts["k1"] = ContactData("k1", 1, "Arjun Kumar", emptyList(), byteArrayOf(9))
        val r2 = sync()
        assertEquals("Arjun (college)", people.get(id)!!.name)
        assertEquals(1, r2.newPhotos)
    }

    @Test
    fun `phone owned by someone else is a conflict, not a steal`() = runTest {
        val meera = people.create("Meera", CounterpartyKind.PERSON)
        people.addAlias(meera, AliasKind.PHONE, "98450 12345")
        val id = import("k1")!!
        assertEquals(0, people.observe(id).first()!!.aliases.size)
        val r = sync()
        assertEquals(1, r.conflicts.size)
    }

    @Test
    fun `deleted contact unlinks but keeps the person`() = runTest {
        val id = import("k1")!!
        source.contacts.remove("k1")
        val r = sync()
        assertEquals(1, r.unlinked)
        assertFalse(people.get(id)!!.contact!!.linked)
    }

    @Test
    fun `photos off means no photo is copied`() = runTest {
        settings.setShowPersonPhotos(false)
        val id = import("k1")!!
        assertNull(people.get(id)!!.photoPath)
    }

    @Test
    fun `first sync imports every contact that has a phone number`() = runTest {
        source.contacts["k2"] = ContactData("k2", 2, "Meera Shah", listOf("90000 00001"), null)
        source.contacts["k3"] = ContactData("k3", 3, "No Phone", emptyList(), null)
        val r = sync()
        assertEquals(2, r.imported)
        val names = people.observeAll(CounterpartyKind.PERSON).first().map { it.name }.sorted()
        assertEquals(listOf("Arjun Kumar", "Meera Shah"), names)
        // Running again imports nobody new.
        assertEquals(0, sync().imported)
    }

    @Test
    fun `sync links an existing person by phone instead of duplicating`() = runTest {
        val arjun = people.create("Arjun", CounterpartyKind.PERSON)
        people.addAlias(arjun, AliasKind.PHONE, "+91 98450 12345")
        val r = sync()
        assertEquals(0, r.imported)
        assertEquals(1, people.observeAll(CounterpartyKind.PERSON).first().size)
        assertEquals("k1", people.get(arjun)!!.contact!!.lookupKey)
        assertEquals("Arjun", people.get(arjun)!!.name) // your name wins
    }

    @Test
    fun `no permission means sync does nothing`() = runTest {
        import("k1")
        source.permission = false
        assertEquals(0, sync().checked)
    }
}
