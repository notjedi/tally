package com.notjedi.tally.core.domain

import com.notjedi.tally.core.db.dao.CategoryDao
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.CategoryKind

/**
 * Seeds the default category taxonomy (emoji icon + color) on first launch.
 *
 * The emoji lives in [CategoryEntity.icon] and is rendered as text — no asset bundle, no migration.
 * Every child inherits its parent's [color] so picker tiles / category discs render a solid tint
 * (color defaults to 0/transparent otherwise). The taxonomy merges Cashew's universal spine with
 * Cashiro's subcategory depth; India/UAE brand subcategories are intentionally deferred to an
 * optional locale pack. A hidden, archived "Transfer" category is reserved so account transfers can
 * be tagged without polluting spend analytics or the category pickers.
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

    suspend fun seedIfEmpty() {
        if (dao.count() > 0) return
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

    private companion object {
        val expenseGroups = listOf(
            Group(
                "Food & Dining", "🍽️", 0xFFEF5350,
                listOf(
                    "Restaurants" to "🍴", "Fast Food" to "🍔", "Coffee & Tea" to "☕",
                    "Bars & Drinks" to "🍻", "Takeout & Delivery" to "🥡", "Snacks" to "🍪",
                ),
            ),
            Group(
                "Groceries", "🛒", 0xFF66BB6A,
                listOf(
                    "Supermarket" to "🛒", "Fruits & Vegetables" to "🥦", "Meat & Seafood" to "🥩",
                    "Bakery" to "🥖", "Dairy" to "🥛", "Household" to "🧴",
                ),
            ),
            Group(
                "Transport", "🚌", 0xFF42A5F5,
                listOf(
                    "Fuel" to "⛽", "Public Transit" to "🚆", "Taxi & Rideshare" to "🚕",
                    "Parking" to "🅿️", "Tolls" to "🛣️", "Maintenance" to "🔧",
                ),
            ),
            Group(
                "Shopping", "🛍️", 0xFFAB47BC,
                listOf(
                    "Clothing" to "👕", "Electronics" to "📱", "Home & Furniture" to "🛋️",
                    "Books & Media" to "📚", "Cosmetics" to "💄", "Online" to "📦",
                ),
            ),
            Group(
                "Bills & Utilities", "🧾", 0xFFFFA726,
                listOf(
                    "Rent" to "🏠", "Electricity" to "💡", "Water" to "🚰", "Gas" to "🔥",
                    "Internet" to "🌐", "Phone" to "📞", "Subscriptions" to "🎬", "Bank Fees" to "🏦",
                ),
            ),
            Group(
                "Entertainment", "🍿", 0xFFEC407A,
                listOf(
                    "Movies & Shows" to "🎬", "Games" to "🎮", "Music" to "🎵",
                    "Events" to "🎫", "Hobbies" to "🎨", "Sports" to "⚽",
                ),
            ),
            Group(
                "Health & Medical", "💊", 0xFF26A69A,
                listOf(
                    "Pharmacy" to "💊", "Doctor" to "🩺", "Hospital" to "🏥",
                    "Dental" to "🦷", "Lab Tests" to "🧪", "Insurance" to "🛡️",
                ),
            ),
            Group(
                "Personal Care", "💇", 0xFF8D6E63,
                listOf(
                    "Haircut" to "💇", "Skincare" to "🧴", "Spa & Salon" to "💅", "Grooming" to "🪒",
                ),
            ),
            Group(
                "Fitness", "🏋️", 0xFF7E57C2,
                listOf(
                    "Gym" to "🏋️", "Sports" to "⚽", "Classes" to "🧘",
                    "Equipment" to "🏀", "Nutrition" to "🥗",
                ),
            ),
            Group(
                "Travel", "✈️", 0xFF29B6F6,
                listOf(
                    "Flights" to "✈️", "Hotels" to "🏨", "Activities" to "🎡",
                    "Local Transport" to "🚖", "Visas" to "🛂",
                ),
            ),
            Group(
                "Education", "🎓", 0xFF5C6BC0,
                listOf(
                    "Tuition" to "🎓", "Courses" to "📖", "Books" to "📚", "Fees" to "🏫",
                ),
            ),
            Group(
                "Gifts & Donations", "🎁", 0xFFFF7043,
                listOf(
                    "Gifts" to "🎁", "Charity" to "🤝", "Donations" to "💝",
                ),
            ),
            Group(
                "Miscellaneous", "📋", 0xFF78909C,
                listOf(
                    "Other" to "📋", "Fees" to "💳", "Cash Withdrawal" to "💵",
                ),
            ),
            // Reserved & hidden: tags account transfers out of spend analytics + pickers.
            Group("Transfer", "🔁", 0xFF90A4AE, archived = true),
        )

        val incomeGroups = listOf(
            Group(
                "Income", "💰", 0xFF9CCC65,
                listOf(
                    "Salary" to "💵", "Freelance" to "💻", "Business" to "🏢", "Bonus" to "🎉",
                    "Interest" to "🏦", "Investments" to "📈", "Refunds" to "↩️",
                    "Gifts Received" to "🎁", "Other" to "📋",
                ),
            ),
        )
    }
}
