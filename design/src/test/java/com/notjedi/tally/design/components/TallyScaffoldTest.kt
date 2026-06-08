package com.notjedi.tally.design.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.design.theme.TallyTheme
import com.notjedi.tally.design.theme.ThemeMode
import com.notjedi.tally.design.theme.ThemeOptions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class TallyScaffoldTest {

    @get:Rule val compose = createComposeRule()

    private val navItems = listOf(
        NavItem(route = "home", label = "Home", icon = Icons.Default.Home),
        NavItem(route = "accounts", label = "Accounts", icon = Icons.Default.AccountCircle),
        NavItem(route = "budgets", label = "Budgets", icon = Icons.Default.Star),
        NavItem(route = "more", label = "More", icon = Icons.Default.Settings),
    )

    @Test fun clickNavItemFiresOnSelect() {
        val selected = mutableListOf<String>()
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                TallyScaffold(
                    items = navItems,
                    selectedRoute = "home",
                    onSelect = { selected += it },
                    onFab = {},
                ) {}
            }
        }
        compose.onNodeWithText("Budgets").performClick()
        assertThat(selected).containsExactly("budgets")
    }

    @Test fun clickFabFiresOnFab() {
        var fabClicked = false
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                TallyScaffold(
                    items = navItems,
                    selectedRoute = "home",
                    onSelect = {},
                    onFab = { fabClicked = true },
                ) {}
            }
        }
        compose.onNodeWithContentDescription("Add transaction").performClick()
        assertThat(fabClicked).isTrue()
    }

    @Test fun allNavItemsAreRendered() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                TallyScaffold(
                    items = navItems,
                    selectedRoute = "home",
                    onSelect = {},
                    onFab = {},
                ) {}
            }
        }
        navItems.forEach { item ->
            compose.onNodeWithText(item.label).assertExists()
        }
    }

    /** showFab defaults to true — FAB node must be present. */
    @Test fun showFabTrueDefaultRendersFab() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                TallyScaffold(
                    items = navItems,
                    selectedRoute = "home",
                    onSelect = {},
                    onFab = {},
                    showFab = true,
                ) {}
            }
        }
        compose.onNodeWithContentDescription("Add transaction").assertExists()
    }

    /** showFab = false must suppress the FAB node entirely. */
    @Test fun showFabFalseHidesFab() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                TallyScaffold(
                    items = navItems,
                    selectedRoute = "home",
                    onSelect = {},
                    onFab = {},
                    showFab = false,
                ) {}
            }
        }
        compose.onNodeWithContentDescription("Add transaction").assertDoesNotExist()
    }
}
