package com.notjedi.tally.core.domain

import com.notjedi.tally.core.db.dao.CategoryDao
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.CategoryKind

class CategorySeeder(private val dao: CategoryDao) {

    suspend fun seedIfEmpty() {
        if (dao.count() > 0) return
        insertExpenseCategories()
        insertIncomeCategories()
    }

    private suspend fun insertExpenseCategories() {
        val food = dao.insert(CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE, color = 0xFFF44336.toInt(), sortOrder = 0))
        dao.insert(CategoryEntity(name = "Groceries", kind = CategoryKind.EXPENSE, parentId = food, sortOrder = 0))
        dao.insert(CategoryEntity(name = "Dining", kind = CategoryKind.EXPENSE, parentId = food, sortOrder = 1))
        dao.insert(CategoryEntity(name = "Coffee", kind = CategoryKind.EXPENSE, parentId = food, sortOrder = 2))

        val transport = dao.insert(CategoryEntity(name = "Transport", kind = CategoryKind.EXPENSE, color = 0xFF2196F3.toInt(), sortOrder = 1))
        dao.insert(CategoryEntity(name = "Fuel", kind = CategoryKind.EXPENSE, parentId = transport, sortOrder = 0))
        dao.insert(CategoryEntity(name = "Cab", kind = CategoryKind.EXPENSE, parentId = transport, sortOrder = 1))
        dao.insert(CategoryEntity(name = "Public", kind = CategoryKind.EXPENSE, parentId = transport, sortOrder = 2))

        val bills = dao.insert(CategoryEntity(name = "Bills", kind = CategoryKind.EXPENSE, color = 0xFFFF9800.toInt(), sortOrder = 2))
        dao.insert(CategoryEntity(name = "Rent", kind = CategoryKind.EXPENSE, parentId = bills, sortOrder = 0))
        dao.insert(CategoryEntity(name = "Electricity", kind = CategoryKind.EXPENSE, parentId = bills, sortOrder = 1))
        dao.insert(CategoryEntity(name = "Internet", kind = CategoryKind.EXPENSE, parentId = bills, sortOrder = 2))
        dao.insert(CategoryEntity(name = "Phone", kind = CategoryKind.EXPENSE, parentId = bills, sortOrder = 3))

        val shopping = dao.insert(CategoryEntity(name = "Shopping", kind = CategoryKind.EXPENSE, color = 0xFF9C27B0.toInt(), sortOrder = 3))
        dao.insert(CategoryEntity(name = "Clothing", kind = CategoryKind.EXPENSE, parentId = shopping, sortOrder = 0))
        dao.insert(CategoryEntity(name = "Electronics", kind = CategoryKind.EXPENSE, parentId = shopping, sortOrder = 1))

        val health = dao.insert(CategoryEntity(name = "Health", kind = CategoryKind.EXPENSE, color = 0xFF4CAF50.toInt(), sortOrder = 4))
        dao.insert(CategoryEntity(name = "Pharmacy", kind = CategoryKind.EXPENSE, parentId = health, sortOrder = 0))
        dao.insert(CategoryEntity(name = "Doctor", kind = CategoryKind.EXPENSE, parentId = health, sortOrder = 1))

        val entertainment = dao.insert(CategoryEntity(name = "Entertainment", kind = CategoryKind.EXPENSE, color = 0xFFE91E63.toInt(), sortOrder = 5))
        dao.insert(CategoryEntity(name = "Streaming", kind = CategoryKind.EXPENSE, parentId = entertainment, sortOrder = 0))
        dao.insert(CategoryEntity(name = "Movies", kind = CategoryKind.EXPENSE, parentId = entertainment, sortOrder = 1))

        dao.insert(CategoryEntity(name = "Misc", kind = CategoryKind.EXPENSE, color = 0xFF607D8B.toInt(), sortOrder = 6))
    }

    private suspend fun insertIncomeCategories() {
        dao.insert(CategoryEntity(name = "Salary", kind = CategoryKind.INCOME, color = 0xFF4CAF50.toInt(), sortOrder = 0))
        dao.insert(CategoryEntity(name = "Interest", kind = CategoryKind.INCOME, color = 0xFF8BC34A.toInt(), sortOrder = 1))
        dao.insert(CategoryEntity(name = "Refund", kind = CategoryKind.INCOME, color = 0xFF03A9F4.toInt(), sortOrder = 2))
    }
}
