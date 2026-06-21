package com.notjedi.tally.core.domain

import com.notjedi.tally.core.db.dao.CategoryDao
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.CategoryKind

/**
 * Seeds the default category taxonomy (emoji icon + color) on first launch.
 *
 * The emoji lives in [CategoryEntity.icon] and is rendered as text — no asset bundle, no migration.
 * Every child inherits its parent's [color] so picker tiles / category discs render a solid tint
 * (color defaults to 0/transparent otherwise).
 *
 * The taxonomy is Cashiro's full default set (33 expense groups + Income, ~215 subcategories,
 * India/UAE brands included) faithfully reproduced with per-subcategory emojis. A hidden, archived
 * "Transfer" group is reserved so account transfers can be tagged without polluting spend analytics
 * or the pickers.
 */
class CategorySeeder(private val dao: CategoryDao) {

    /** A top-level category and its children. [color] is shared with every child. */
    private data class Group(
        val name: String,
        val icon: String,
        val color: Long,
        val children: List<Pair<String, String>> = emptyList(),
        val archived: Boolean = false,
    )

    /** First-run seed: inserts the default taxonomy only when no categories exist. */
    suspend fun seedIfEmpty() {
        if (dao.count() > 0) return
        insertAll()
    }

    /**
     * Replaces the default taxonomy (clears all categories, then re-inserts). Called when
     * [SEED_VERSION] increases so existing installs pick up taxonomy changes. Transactions keep
     * their rows (categoryId → SET_NULL); budget category links cascade-clear.
     */
    suspend fun reseed() {
        dao.clear()
        insertAll()
    }

    private suspend fun insertAll() {
        insertGroups(CategoryKind.EXPENSE, expenseGroups)
        insertGroups(CategoryKind.INCOME, incomeGroups)
    }

    private suspend fun insertGroups(kind: CategoryKind, groups: List<Group>) {
        groups.forEachIndexed { groupIndex, group ->
            val parentId = dao.insert(
                CategoryEntity(
                    name = group.name,
                    kind = kind,
                    icon = group.icon,
                    color = group.color.toInt(),
                    sortOrder = groupIndex,
                    archived = group.archived,
                ),
            )
            group.children.forEachIndexed { childIndex, (childName, childIcon) ->
                dao.insert(
                    CategoryEntity(
                        name = childName,
                        kind = kind,
                        parentId = parentId,
                        icon = childIcon,
                        color = group.color.toInt(),
                        sortOrder = childIndex,
                    ),
                )
            }
        }
    }

    companion object {
        /** Bump whenever [expenseGroups]/[incomeGroups] change so installs re-seed on next launch. */
        const val SEED_VERSION = 1

        private val expenseGroups = listOf(
            Group(
                "Food & Drinks", "🫓", 0xFFFC8019,
                listOf(
                    "Eating out" to "🍴", "Take Away" to "🥡", "Tea & Coffee" to "☕",
                    "Fast Food" to "🍔", "Snacks" to "🍪", "Swiggy" to "🛵", "Zomato" to "🍽️",
                    "Sweets" to "🍬", "Liquor" to "🥃", "Beverages" to "🥤", "Date" to "💑",
                    "Pizza" to "🍕", "Tiffin" to "🍱",
                ),
            ),
            Group(
                "Transport", "✈️", 0xFF0066CC,
                listOf(
                    "Uber" to "🚗", "Rapido" to "🛵", "Auto" to "🛺", "Cab" to "🚕",
                    "Train" to "🚆", "Metro" to "🚇", "Bus" to "🚌", "Bike" to "🏍️",
                    "Fuel" to "⛽", "Ev Charge" to "🔌", "Flights" to "🛫", "Parking" to "🅿️",
                    "FASTag" to "🏷️", "Tolls" to "🚧", "Lounge" to "🛋️", "Fine" to "🚨",
                ),
            ),
            Group(
                "Shopping", "🛍️", 0xFF893BBE,
                listOf(
                    "Clothes" to "👕", "Footwear" to "👟", "Electronics" to "📱", "Festival" to "🎉",
                    "Video games" to "🎮", "Books" to "📚", "Plants" to "🪴", "Jewellery" to "💍",
                    "Furniture" to "🛋️", "Appliances" to "🧺", "Utensils" to "🍴", "Vehicle" to "🚗",
                    "Cosmetics" to "💄", "Toys" to "🧸", "Stationery" to "✏️", "Glasses" to "👓",
                    "Devotional" to "🕉️",
                ),
            ),
            Group(
                "Groceries", "🍞", 0xFF9E7155,
                listOf(
                    "Staples" to "🌾", "Vegetables" to "🥦", "Fruits" to "🍎", "Meat" to "🥩",
                    "Eggs" to "🥚", "Bakery" to "🥐", "Dairy" to "🥛", "Zepto" to "🛒",
                ),
            ),
            Group(
                "Home", "🏠", 0xFFFFC107,
                listOf(
                    "Essentials" to "🧺", "Toiletries" to "🧻", "Decor" to "🖼️", "Cleaning" to "🧹",
                    "Upkeep" to "🔧", "Painting" to "🎨", "Renovation" to "🔨", "Pest-control" to "🐜",
                    "Construction" to "🏗️",
                ),
            ),
            Group(
                "Entertainment", "🍿", 0xFFCC1A56,
                listOf("Movies" to "🎬", "Shows" to "🎭", "Bowling" to "🎳", "Tickets" to "🎟️"),
            ),
            Group(
                "Events", "🎉", 0xFF9C27B0,
                listOf("Party" to "🥳", "Birthday" to "🎂", "Spiritual" to "🙏", "Wedding" to "💒"),
            ),
            Group(
                "Travel", "🧳", 0xFF00897B,
                listOf(
                    "Activities" to "🎟️", "Camping" to "⛺", "Hotel" to "🏨", "Commute" to "🚌",
                    "Visa fees" to "🛂", "Hostel" to "🛏️", "Airbnb" to "🏠", "Oyo" to "🏨",
                ),
            ),
            Group(
                "Medical", "💊", 0xFFFF0041,
                listOf(
                    "Medicines" to "💊", "Hospital" to "🏥", "Clinic" to "🩺", "Dentist" to "🦷",
                    "Lab test" to "🧪", "Hygiene" to "🧼",
                ),
            ),
            Group(
                "Personal", "✂️", 0xFF7E57C2,
                listOf(
                    "Self-care" to "🧖", "Grooming" to "💇", "Hobbies" to "🎨", "Vices" to "🚬",
                    "Therapy" to "🛋️",
                ),
            ),
            Group(
                "Fitness", "⚾", 0xFF91CC4D,
                listOf(
                    "Gym" to "🏋️", "Badminton" to "🏸", "Football" to "⚽", "Cricket" to "🏏",
                    "Classes" to "🧘", "Equipment" to "🎽", "Nutrition" to "🥗",
                ),
            ),
            Group(
                "Services", "⚡", 0xFFFF9800,
                listOf(
                    "Laundry" to "🧺", "Tailor" to "🧵", "Courier" to "📦", "Carpenter" to "🪚",
                    "Plumber" to "🔧", "Mechanic" to "🔩", "Photographer" to "📷", "Driver" to "🚗",
                    "Vehicle Wash" to "🚿", "Electrician" to "💡", "Painting" to "🎨", "Xerox" to "🖨️",
                    "Legal" to "⚖️", "Advisor" to "💼", "Repair" to "🛠️", "Logistics" to "🚚",
                ),
            ),
            Group(
                "Bill", "🎫", 0xFFEF5350,
                listOf(
                    "Phone" to "📱", "Rent" to "🏠", "Water" to "💧", "Electricity" to "💡",
                    "Gas" to "🔥", "Internet" to "🌐", "House Help" to "🧹", "Education" to "🎓",
                    "DTH" to "📡", "Cook" to "🍳", "Maintenance" to "🔧",
                ),
            ),
            Group(
                "Subscription", "🎬", 0xFF3F51B5,
                listOf(
                    "Software" to "💻", "News" to "📰", "Netflix" to "🎬", "Prime" to "📦",
                    "Youtube" to "📺", "Youtube Music" to "🎵", "Spotify" to "🎵", "Google" to "🔍",
                    "Learning" to "📚", "Apple Tv" to "📺", "Apple Music" to "🎵", "Bumble" to "💛",
                    "JioCinema" to "🎬", "Google Play" to "📱", "Xbox" to "🎮", "PlayStation" to "🎮",
                    "Disney Plus" to "🏰", "Zee5" to "🎬", "ChatGPT" to "🤖", "Claude" to "🤖",
                    "Grok" to "🤖",
                ),
            ),
            Group(
                "EMI", "🚗", 0xFFD81B60,
                listOf("Electronics" to "📱", "House" to "🏠", "Vehicle" to "🚙", "Education" to "🎓"),
            ),
            Group(
                "Credit Bill", "🗃️", 0xFFFB8C00,
                listOf(
                    "Credit Card" to "💳", "Simpl" to "📲", "Slice" to "🍕", "lazypay" to "⏳",
                    "Amazon Pay" to "🛒",
                ),
            ),
            Group(
                "Investment", "🌿", 0xFF43A047,
                listOf(
                    "Mutual Funds" to "📊", "Stocks" to "📈", "IPO" to "🔔", "PPF" to "🏦",
                    "Fixed Deposit" to "🔒", "Recurring Deposit" to "🔁", "Assets" to "🏠",
                    "Crypto" to "🪙", "Gold" to "🥇",
                ),
            ),
            Group(
                "Support", "🩺", 0xFF673AB7,
                listOf(
                    "Parents" to "👪", "Spouse" to "💑", "Mom" to "👩", "Dad" to "👨",
                    "Pocket Money" to "💵",
                ),
            ),
            Group(
                "Insurance", "❤️‍🩹", 0xFFE53935,
                listOf("Health" to "🏥", "Vehicle" to "🚗", "Life" to "🛡️", "Electronics" to "📱"),
            ),
            Group(
                "Tax", "📉", 0xFFFF5722,
                listOf("Income Tax" to "💵", "GST" to "🧾", "Property Tax" to "🏠"),
            ),
            Group(
                "Top-up", "💰", 0xFF26A69A,
                listOf(
                    "UPI Lite" to "📲", "Paytm" to "💳", "Amazon" to "📦", "PhonePe" to "💸",
                    "Google pay" to "📱",
                ),
            ),
            Group(
                "Children", "🧒", 0xFF8BC34A,
                listOf(
                    "Nutrition" to "🍎", "Necessities" to "🍼", "Toys" to "🧸", "Medical" to "💊",
                    "Care" to "🧷", "Tuition Fee" to "💵", "Classes Fee" to "✏️", "School Fee" to "🏫",
                    "College Fee" to "🎓",
                ),
            ),
            Group(
                "Pet Care", "🐶", 0xFFF4511E,
                listOf("Food" to "🦴", "Toys" to "🧸", "Grooming" to "✂️", "Vet" to "🩺"),
            ),
            Group(
                "Business", "🏛️", 0xFF795548,
                listOf(
                    "Salary" to "💵", "Inventory" to "📦", "Rent" to "🏢", "Logistics" to "🚚",
                    "Software" to "💻", "Marketing" to "📣", "Tax" to "🧾", "Insurance" to "🛡️",
                    "Service" to "🔧",
                ),
            ),
            Group(
                "Miscellaneous", "📋", 0xFF78909C,
                listOf(
                    "Tip" to "💵", "Verification" to "✅", "Forex" to "💱", "Deposit" to "🏦",
                    "Gift Cards" to "🎁",
                ),
            ),
            Group("Self Transfer", "🏦", 0xFF607D8B),
            Group("Savings", "🎯", 0xFF00ACC1),
            Group("Gift", "🎁", 0xFFEC407A),
            Group("Lent", "💸", 0xFF4CAF50),
            Group("Donation", "🩸", 0xFFD4356B),
            Group("Hidden Charges", "👺", 0xFFBF360C),
            Group("Cash Withdrawal", "💵", 0xFF9CCC65),
            Group("Return", "💱", 0xFF29B6F6),
            // Reserved & hidden: tags account transfers out of spend analytics + pickers.
            Group("Transfer", "🔁", 0xFF90A4AE, archived = true),
        )

        private val incomeGroups = listOf(
            Group(
                "Income", "💰", 0xFF4CAF50,
                listOf(
                    "Salary" to "💵", "Freelance" to "💻", "Business" to "🏢", "Bonus" to "🎁",
                    "Gift" to "🎀", "Interest" to "🏦", "Refund" to "↩️", "Other" to "📦",
                ),
            ),
        )
    }
}
