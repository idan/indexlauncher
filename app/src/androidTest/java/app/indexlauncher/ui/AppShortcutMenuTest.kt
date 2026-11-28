package app.indexlauncher.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.indexlauncher.R
import app.indexlauncher.data.AppShortcut
import app.indexlauncher.data.AppShortcuts
import app.indexlauncher.data.ShortcutAvailability
import app.indexlauncher.model.AppEntry
import app.indexlauncher.model.IconShape
import app.indexlauncher.ui.theme.IndexLauncherTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShortcutMenuTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app = AppEntry("test.app", "Main", "Test app")
    private var launches = 0

    @Test fun longPressShowsShortcutsAboveAppInfoAndRunsTheSelectedShortcut() {
        val shortcuts = listOf(AppShortcut("compose", "Compose message"), AppShortcut("inbox", "Open inbox"))
        var selected: Pair<AppEntry, AppShortcut>? = null
        showRow(AppMenuActions(
            loadShortcuts = { AppShortcuts(shortcuts) },
            onShortcutClick = { entry, shortcut -> selected = entry to shortcut },
        ))
        hold(app.label)
        val composeTop = compose.onNodeWithText("Compose message").fetchSemanticsNode().boundsInWindow.top
        val inboxTop = compose.onNodeWithText("Open inbox").fetchSemanticsNode().boundsInWindow.top
        val infoTop = compose.onNodeWithText(appInfo).fetchSemanticsNode().boundsInWindow.top
        assertTrue(composeTop < inboxTop && inboxTop < infoTop)
        compose.onNodeWithText("Open inbox").performClick()
        assertEquals(app to shortcuts[1], selected)
        compose.onNodeWithText(appInfo).assertDoesNotExist()
        assertEquals(0, launches)
    }

    @Test fun pinnedShortcutRenameActionPassesTheExactTargetAndDismissesTheMenu() {
        val pinned = app.copy(label = "Pinned website", profileSerial = 42, shortcutId = "website")
        var renamed: AppEntry? = null
        showRow(AppMenuActions(onRenameShortcut = { renamed = it }), pinned)
        hold(pinned.label)
        compose.onNodeWithText(compose.activity.getString(R.string.rename)).performClick()
        assertEquals(pinned, renamed)
        compose.onNodeWithText(appInfo).assertDoesNotExist()
        assertEquals(0, launches)
    }

    @Test fun appWithoutShortcutsStillHasAppInfo() {
        var selected: AppEntry? = null
        showRow(AppMenuActions(onAppInfoClick = { selected = it }))
        hold(app.label)
        compose.onNodeWithText(compose.activity.getString(R.string.rename)).assertDoesNotExist()
        compose.onNodeWithText(appInfo).performClick()
        assertEquals(app, selected)
        compose.onNodeWithText(appInfo).assertDoesNotExist()
        assertEquals(0, launches)
    }

    @Test fun missingHomeRoleExplainsShortcutsButDoesNotDisableAppInfo() {
        var selected: AppEntry? = null
        showRow(AppMenuActions(
            loadShortcuts = { AppShortcuts(availability = ShortcutAvailability.NOT_DEFAULT_LAUNCHER) },
            onAppInfoClick = { selected = it },
        ))
        hold(app.label)
        compose.onNodeWithText(compose.activity.getString(R.string.app_shortcuts_require_default_home)).assertExists()
        compose.onNodeWithText(appInfo).performClick()
        assertEquals(app, selected)
    }

    @Test fun unavailableShortcutsStillAllowAppInfo() {
        showRow(AppMenuActions(loadShortcuts = { AppShortcuts(availability = ShortcutAvailability.UNAVAILABLE) }))
        hold(app.label)
        compose.onNodeWithText(compose.activity.getString(R.string.app_shortcuts_unavailable)).assertExists()
        compose.onNodeWithText(appInfo).assertIsDisplayed()
    }

    @Test fun appInfoWorksWhileShortcutsLoadAndDismissalCancelsTheLoad() {
        val pending = CompletableDeferred<AppShortcuts>()
        var canceled = false
        var selected: AppEntry? = null
        showRow(AppMenuActions(
            loadShortcuts = {
                try { pending.await() } finally { canceled = true }
            },
            onAppInfoClick = { selected = it },
        ))
        hold(app.label)
        compose.onNodeWithText(compose.activity.getString(R.string.loading_app_shortcuts)).assertExists()
        compose.onNodeWithText(appInfo).performClick()
        compose.runOnIdle {
            assertEquals(app, selected)
            assertTrue(canceled)
        }
    }

    @Test fun backDismissesMenuWithoutLaunchingAndAccessibilityCanReopenIt() {
        showRow(AppMenuActions())
        hold(app.label)
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText(appInfo).assertDoesNotExist()
        val action = compose.onNodeWithText(app.label).fetchSemanticsNode().config[SemanticsActions.CustomActions]
            .first { it.label == compose.activity.getString(R.string.show_app_actions) }
        compose.runOnIdle { assertTrue(action.action()) }
        compose.onNodeWithText(appInfo).assertIsDisplayed()
        assertEquals(0, launches)
    }

    @Test fun longShortcutListsAreNotTruncatedAndAppInfoRemainsReachable() {
        showRow(AppMenuActions(loadShortcuts = {
            AppShortcuts(List(20) { AppShortcut("shortcut-$it", "Shortcut $it") })
        }))
        hold(app.label)
        compose.onNodeWithText("Shortcut 19").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(appInfo).performScrollTo().assertIsDisplayed()
    }

    @Test fun searchKeepsPersonalAndWorkTargetsDistinctAndClosesMenuOnCatalogChange() {
        val work = app.copy(label = "Test work app", profileSerial = 42L)
        var version by mutableStateOf(1)
        val loads = mutableListOf<AppEntry>()
        var selected: Pair<AppEntry, AppShortcut>? = null
        val shortcut = AppShortcut("compose", "Compose message")
        val actions = AppMenuActions(
            loadShortcuts = { loads += it; AppShortcuts(listOf(shortcut)) },
            onShortcutClick = { entry, item -> selected = entry to item },
        )
        compose.setContent {
            IndexLauncherTheme {
                SearchScreen(
                    apps = listOf(app, work),
                    favoriteIds = emptyList(),
                    catalogVersion = version,
                    iconShape = IconShape.DeviceDefault,
                    loadIcon = { _, _, _ -> null },
                    onToggleFavorite = {},
                    onAppClick = { launches++ },
                    onDismiss = {},
                    appMenuActions = actions,
                )
            }
        }
        hold(work.label)
        compose.onNodeWithText("Compose message").performClick()
        assertEquals(work to shortcut, selected)
        hold(app.label)
        compose.onNodeWithText("Compose message").assertExists()
        compose.runOnIdle { version++ }
        compose.onNodeWithText(appInfo).assertDoesNotExist()
        assertEquals(listOf(work, app), loads)
        assertEquals(0, launches)
    }

    @Test fun pinnedShortcutMenuOffersRemovalWithoutAffectingOrdinaryAppMenus() {
        val pinned = app.copy(label = "Pinned website", shortcutId = "website")
        var removed: AppEntry? = null
        showRow(AppMenuActions(onRemoveShortcut = { removed = it }), pinned)
        hold(pinned.label)
        compose.onNodeWithText(appInfo).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.remove_shortcut)).performClick()
        assertEquals(pinned, removed)
        compose.onNodeWithText(appInfo).assertDoesNotExist()
        assertEquals(0, launches)
    }

    private val appInfo get() = compose.activity.getString(R.string.app_info)

    private fun hold(label: String) {
        compose.onNodeWithText(label).performTouchInput {
            down(center)
            advanceEventTime(650)
            up()
        }
        compose.waitForIdle()
    }

    private fun showRow(actions: AppMenuActions, entry: AppEntry = app) {
        compose.setContent {
            IndexLauncherTheme {
                val menu = remember { AppMenuState() }
                Column(Modifier.fillMaxSize().padding(top = 48.dp)) {
                    AppRow(
                        app = entry,
                        catalogVersion = 1,
                        iconShape = IconShape.DeviceDefault,
                        loadIcon = { _, _, _ -> null },
                        isFavorite = false,
                        showLabelShadow = false,
                        isOpen = false,
                        onReveal = {},
                        onToggleFavorite = {},
                        onClick = { launches++ },
                        menuState = menu,
                        menuActions = actions,
                    )
                }
            }
        }
    }
}
