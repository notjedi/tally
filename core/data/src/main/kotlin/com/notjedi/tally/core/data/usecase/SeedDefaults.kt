package com.notjedi.tally.core.data.usecase

import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.AccountDao
import com.notjedi.tally.core.database.dao.CategoryDao
import com.notjedi.tally.core.database.dao.CounterpartyDao
import com.notjedi.tally.core.database.dao.SettingsDao
import com.notjedi.tally.core.database.entity.AccountEntity
import com.notjedi.tally.core.database.entity.CategoryEntity
import com.notjedi.tally.core.database.entity.CounterpartyEntity
import com.notjedi.tally.core.database.entity.SettingsEntity
import com.notjedi.tally.core.model.ledger.CategoryKind
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.money.CurrencyUnit
import java.time.Clock
import java.util.Currency
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

/**
 * First run: settings row, the "Me" person, a Cash account and the default categories, in one transaction.
 * Safe to call on every launch: once seeded it only adds default categories that are new in this version.
 */
class SeedDefaults @Inject constructor(
    private val settingsDao: SettingsDao,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val counterpartyDao: CounterpartyDao,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) {
    suspend operator fun invoke(locale: Locale = Locale.getDefault()) = tx {
        if (settingsDao.get()?.seededAt == null) seed(locale) else addNewDefaults()
    }

    /** Default categories added in later versions (e.g. Investments) reach existing installs too. Never touches yours. */
    private suspend fun addNewDefaults() {
        val now = clock.millis()
        // A sub whose main category you deleted isn't brought back.
        val fresh = ALL_DEFAULTS.mapIndexed { i, c -> c.toEntity(i, now) }.filter { categoryDao.byId(it.id) == null }
        categoryDao.insertAll(fresh.filter { it.parentId == null })
        categoryDao.insertAll(fresh.filter { it.parentId != null && categoryDao.byId(it.parentId!!) != null })
    }

    private suspend fun seed(locale: Locale) {
        val now = clock.millis()
        val currency = defaultCurrency(locale)

        categoryDao.insertAll(ALL_DEFAULTS.mapIndexed { i, c -> c.toEntity(i, now) })

        val self = CounterpartyEntity(
            id = UUID.randomUUID().toString(), kind = "PERSON", name = "Me", nameSource = "USER", tone = ToneKey.Lilac.name,
            photoPath = null, photoHash = null, photoSource = null, contactLookupKey = null, contactId = null,
            contactLinked = false, isSelf = true, defaultCategoryId = null, logoKey = null, isBuiltin = false,
            archivedAt = null, createdAt = now, updatedAt = now,
        )
        counterpartyDao.insert(self)

        val cash = AccountEntity(
            id = UUID.randomUUID().toString(), name = "Cash", type = "CASH", currency = currency.code.value,
            openingBalanceMinor = 0, last4 = null, institution = null, tone = ToneKey.Mint.name, sortOrder = 0,
            includeInNetWorth = true, archivedAt = null, createdAt = now, updatedAt = now,
        )
        accountDao.upsert(cash)

        settingsDao.upsert(
            SettingsEntity(
                baseCurrency = currency.code.value,
                monthStartDay = 1,
                weekStart = "MONDAY",
                defaultAccountId = cash.id,
                selfCounterpartyId = self.id,
                displayName = null,
                seededAt = now,
                updatedAt = now,
            ),
        )
    }

    /** The device country's currency, or INR when unknown. */
    private fun defaultCurrency(locale: Locale): CurrencyUnit =
        runCatching { Currency.getInstance(locale).currencyCode }.getOrNull()
            ?.let { runCatching { CurrencyUnit.of(it) }.getOrNull() }
            ?: CurrencyUnit.INR

    data class SeedCategory(
        val id: String,
        val name: String,
        val kind: CategoryKind,
        val icon: String,
        val tone: ToneKey,
        val parentId: String? = null,
    ) {
        fun toEntity(order: Int, now: Long) =
            CategoryEntity(id, name, kind.name, icon, tone.name, parentId, true, order, null, now, now)
    }

    companion object {
        /** Fixed ids so imports and tests can refer to them. Icon keys map to the icon set in core:ui. */
        val DEFAULT_CATEGORIES = listOf(
            SeedCategory("cat_food", "Food & drink", CategoryKind.EXPENSE, "food", ToneKey.Sun),
            SeedCategory("cat_groceries", "Groceries", CategoryKind.EXPENSE, "groceries", ToneKey.Mint),
            SeedCategory("cat_transport", "Transport", CategoryKind.EXPENSE, "transport", ToneKey.Sky),
            SeedCategory("cat_shopping", "Shopping", CategoryKind.EXPENSE, "shopping", ToneKey.Tomato),
            SeedCategory("cat_bills", "Bills & utilities", CategoryKind.EXPENSE, "bills", ToneKey.Sun),
            SeedCategory("cat_home", "Rent & home", CategoryKind.EXPENSE, "home", ToneKey.Lilac),
            SeedCategory("cat_entertainment", "Entertainment", CategoryKind.EXPENSE, "entertainment", ToneKey.Rose),
            SeedCategory("cat_health", "Health", CategoryKind.EXPENSE, "health", ToneKey.Tomato),
            SeedCategory("cat_travel", "Travel", CategoryKind.EXPENSE, "travel", ToneKey.Sky),
            SeedCategory("cat_education", "Education", CategoryKind.EXPENSE, "education", ToneKey.Lilac),
            SeedCategory("cat_personal", "Personal care", CategoryKind.EXPENSE, "personal_care", ToneKey.Rose),
            SeedCategory("cat_gifts", "Gifts & donations", CategoryKind.EXPENSE, "gifts", ToneKey.Mint),
            SeedCategory("cat_fees", "Fees & charges", CategoryKind.EXPENSE, "fees", ToneKey.Neutral),
            SeedCategory("cat_investments", "Investments", CategoryKind.EXPENSE, "investments", ToneKey.Mint),
            SeedCategory("cat_other", "Other", CategoryKind.EXPENSE, "other", ToneKey.Neutral),
            SeedCategory("cat_salary", "Salary", CategoryKind.INCOME, "salary", ToneKey.Mint),
            SeedCategory("cat_refund", "Refund", CategoryKind.INCOME, "refund", ToneKey.Sky),
            SeedCategory("cat_interest", "Interest", CategoryKind.INCOME, "interest", ToneKey.Sun),
            SeedCategory("cat_gift_in", "Gift", CategoryKind.INCOME, "gifts", ToneKey.Rose),
            SeedCategory("cat_cashback", "Cashback", CategoryKind.INCOME, "coins", ToneKey.Sun),
            SeedCategory("cat_dividends", "Dividends", CategoryKind.INCOME, "chart-line", ToneKey.Mint),
            SeedCategory("cat_other_in", "Other income", CategoryKind.INCOME, "other", ToneKey.Neutral),
        )

        /** Default sub-categories (one level), each under a main category above. Same tone as their parent. */
        val DEFAULT_SUBCATEGORIES: List<SeedCategory> = buildList {
            fun sub(parent: String, tone: ToneKey, vararg items: Pair<String, String>) = items.forEach { (name, icon) ->
                val slug = name.lowercase().replace("&", "and").replace(Regex("[^a-z0-9]+"), "_").trim('_')
                add(SeedCategory("${parent}_$slug", name, CategoryKind.EXPENSE, icon, tone, parent))
            }
            sub("cat_food", ToneKey.Sun, "Restaurants" to "utensils-crossed", "Delivery" to "bike", "Coffee & snacks" to "coffee")
            sub("cat_groceries", ToneKey.Mint, "Supermarket" to "store", "Quick commerce" to "shopping-basket", "Meat & dairy" to "milk")
            sub("cat_transport", ToneKey.Sky, "Fuel" to "fuel", "Cabs & autos" to "car-taxi-front", "Metro & bus" to "train-front", "Parking & tolls" to "parking-meter")
            sub("cat_shopping", ToneKey.Tomato, "Clothes" to "shirt", "Electronics" to "smartphone", "Home & kitchen" to "sofa")
            sub(
                "cat_bills", ToneKey.Sun, "Electricity" to "zap", "Mobile" to "phone", "Internet" to "wifi", "Gas" to "flame",
                "Water" to "droplet", "DTH" to "satellite-dish",
            )
            sub("cat_home", ToneKey.Lilac, "Rent" to "key", "Maintenance" to "building", "Repairs" to "wrench")
            sub("cat_entertainment", ToneKey.Rose, "Movies & events" to "clapperboard", "Subscriptions" to "repeat", "Games" to "gamepad-2")
            sub("cat_health", ToneKey.Tomato, "Pharmacy" to "pill", "Doctor" to "stethoscope", "Lab tests" to "syringe", "Fitness" to "dumbbell")
            sub("cat_travel", ToneKey.Sky, "Flights" to "plane", "Trains" to "train-front", "Hotels" to "hotel")
            sub(
                "cat_investments", ToneKey.Mint, "Stocks" to "chart-line", "Mutual funds" to "chart-pie", "Gold" to "gem",
                "Crypto" to "bitcoin", "FDs" to "piggy-bank",
            )
            sub("cat_fees", ToneKey.Neutral, "Bank charges" to "landmark", "Interest paid" to "percent", "Taxes" to "receipt")
        }

        /** Mains first, so every sub's parent exists when it's inserted. */
        val ALL_DEFAULTS: List<SeedCategory> get() = DEFAULT_CATEGORIES + DEFAULT_SUBCATEGORIES
    }
}
