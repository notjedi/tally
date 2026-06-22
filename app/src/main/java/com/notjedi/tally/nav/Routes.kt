package com.notjedi.tally.nav

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Savings
import com.notjedi.tally.design.components.NavItem
import kotlinx.serialization.Serializable

@Serializable
data object Home

@Serializable
data object Accounts

@Serializable
data object Budgets

@Serializable
data object More

@Serializable
data class EditTransaction(val id: Long = 0L)  // 0 = new

@Serializable
data object Transactions

@Serializable
data class AccountForm(val id: Long = 0L)  // 0 = new

@Serializable
data class AccountDetail(val id: Long)

@Serializable
data object Categories

@Serializable
data object Tags

@Serializable
data class BudgetForm(val id: Long = 0L)  // 0 = new

/** Route for the Settings screen — distinct name avoids clash with :core Settings data class. */
@Serializable
data object SettingsRoute

/** Route for the About / licenses screen. */
@Serializable
data object AboutRoute

val bottomNavItems = listOf(
    NavItem("home", "Home", Icons.Default.Home),
    NavItem("accounts", "Accounts", Icons.Default.AccountBalance),
    NavItem("budgets", "Budgets", Icons.Default.Savings),
    NavItem("more", "More", Icons.Default.Menu),
)
