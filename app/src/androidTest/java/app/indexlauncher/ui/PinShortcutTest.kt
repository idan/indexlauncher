package app.indexlauncher.ui

import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.indexlauncher.MainActivity
import app.indexlauncher.PinShortcutActivity
import app.indexlauncher.R
import app.indexlauncher.SettingsActivity
import app.indexlauncher.data.AppIconRepository
import app.indexlauncher.data.FavoritesRepository
import app.indexlauncher.data.InstalledAppsRepository
import app.indexlauncher.data.PinnedShortcutsRepository
import app.indexlauncher.data.ShortcutNamesRepository
import app.indexlauncher.model.IconShape
import app.indexlauncher.model.searchApps
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Run with Index Launcher (debug) already selected as Home; never changes the user's Home role. */
@RunWith(AndroidJUnit4::class)
class PinShortcutTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val ids = mutableListOf<String>()
    private val context get() = compose.activity.applicationContext
    private val shortcuts get() = context.getSystemService(ShortcutManager::class.java)
    private val launcherApps get() = context.getSystemService(LauncherApps::class.java)

    @Before fun requiresDefaultHome() {
        assumeTrue("Select Index Launcher (debug) as Home for pin-request integration tests.",
            launcherApps.hasShortcutHostPermission())
        assertTrue(shortcuts.isRequestPinShortcutSupported)
    }

    @After fun removeOnlyTestPins() {
        if (ids.isEmpty() || !launcherApps.hasShortcutHostPermission()) return
        launcherApps.pinShortcuts(context.packageName, shortcuts.pinnedShortcuts.map { it.id }.filterNot { it in ids },
            android.os.Process.myUserHandle())
        val favorites = FavoritesRepository(context)
        ids.forEach { id ->
            favorites.remove(entryId(id))
            ShortcutNamesRepository(context).remove(entryId(id))
        }
    }

    @Test fun automaticAcceptanceUsesProviderNameAndDoesNotChangeFavorites() = runBlocking {
        val favorites = FavoritesRepository(context).ids.value
        val id = request("Name chosen in browser")
        assertEquals(favorites, FavoritesRepository(context).ids.value)
        compose.onNodeWithText("Name chosen in browser").assertDoesNotExist() // Home remains favorites-only.
        val entry = InstalledAppsRepository(context).loadApps().first { it.shortcutId == id }
        assertEquals("Name chosen in browser", entry.label)
        assertEquals(listOf(entry), searchApps(listOf(entry), "chosen in browser"))
        assertEquals(null, ShortcutNamesRepository(context).getName(entry.id))
    }

    @Test fun repinningPreservesExistingRenameAndFavoriteOrderWithoutDuplicates() = runBlocking {
        val id = request("Provider name")
        val entry = InstalledAppsRepository(context).loadApps().first { it.shortcutId == id }
        assertTrue(PinnedShortcutsRepository(context).rename(entry, "Local rename"))
        FavoritesRepository(context).add(entry.id)
        val favorites = FavoritesRepository(context).ids.value
        request("Provider name", id)
        assertEquals(1, shortcuts.pinnedShortcuts.count { it.id == id })
        assertEquals(favorites, FavoritesRepository(context).ids.value)
        assertEquals("Local rename", ShortcutNamesRepository(context).getName(entry.id))

        FavoritesRepository(context).remove(entry.id)
        val unstarred = FavoritesRepository(context).ids.value
        request("Provider name", id)
        assertEquals(unstarred, FavoritesRepository(context).ids.value)
        assertEquals("Local rename", InstalledAppsRepository(context).loadApps().first { it.shortcutId == id }.label)
    }

    @Test fun longPressRenamePersistsWithoutChangingFavoritesAndCanRestoreTheProviderName() = runBlocking {
        val providerName = "Provider rename test"
        val id = request(providerName)
        val original = InstalledAppsRepository(context).loadApps().first { it.shortcutId == id }
        assertTrue(PinnedShortcutsRepository(context).rename(original, "Before rename"))
        FavoritesRepository(context).add(entryId(id)) // Starring remains an explicit, later action.
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Before rename").assertIsDisplayed()
        val favorites = FavoritesRepository(context).ids.value

        openRename("Before rename")
        compose.onNodeWithText(context.getString(R.string.shortcut_name)).performTextReplacement("After rename")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("After rename").assertExists()
        compose.onNodeWithText(context.getString(R.string.save)).performClick()
        waitForRenameToClose()
        assertEquals("After rename", ShortcutNamesRepository(context).getName(entryId(id)))
        compose.onNodeWithText("After rename").assertIsDisplayed()
        val item = InstalledAppsRepository(context).loadApps().first { it.shortcutId == id }
        assertEquals(entryId(id), item.id)
        assertEquals("After rename", item.label)
        assertEquals(listOf(item), searchApps(listOf(item), "After rename"))
        assertEquals(favorites, FavoritesRepository(context).ids.value)

        // Saving an existing override unchanged must not accidentally clear it.
        openRename("After rename")
        compose.onNodeWithText(context.getString(R.string.save)).performClick()
        waitForRenameToClose()
        compose.onNodeWithText("After rename").assertIsDisplayed()
        assertEquals("After rename", ShortcutNamesRepository(context).getName(item.id))

        openRename("After rename")
        compose.onNodeWithText(context.getString(R.string.shortcut_name)).performTextReplacement("Discarded rename")
        compose.onNodeWithText(context.getString(R.string.cancel)).performClick()
        assertEquals("After rename", ShortcutNamesRepository(context).getName(item.id))

        openRename("After rename")
        compose.onNodeWithText(context.getString(R.string.shortcut_name)).performTextReplacement("Home discards this")
        compose.runOnIdle {
            context.startActivity(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        waitForRenameToClose()
        assertEquals("After rename", ShortcutNamesRepository(context).getName(item.id))

        openRename("After rename")
        compose.onNodeWithText(context.getString(R.string.shortcut_name)).performTextReplacement(providerName)
        compose.onNodeWithText(context.getString(R.string.save)).performClick()
        waitForRenameToClose()
        assertEquals(null, ShortcutNamesRepository(context).getName(item.id))
        compose.onNodeWithText(providerName).assertIsDisplayed()
        assertEquals(favorites, FavoritesRepository(context).ids.value)
        assertTrue(shortcuts.pinnedShortcuts.any { it.id == id })

        val missing = item.copy(shortcutId = "missing-${UUID.randomUUID()}")
        assertTrue(!PinnedShortcutsRepository(context).rename(missing, "Invalid"))
        assertEquals(null, ShortcutNamesRepository(context).getName(missing.id))
    }

    @Test fun acceptedPinsHaveIconsSurviveRecreationAndCanBeRemovedIndividually() = runBlocking {
        val first = request("Pinned website one")
        val second = request("Pinned website two")
        FavoritesRepository(context).add(entryId(first))
        FavoritesRepository(context).add(entryId(second))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Pinned website one").assertIsDisplayed()
        compose.onNodeWithText("Pinned website two").assertIsDisplayed()
        assertTrue(shortcuts.pinnedShortcuts.map { it.id }.containsAll(listOf(first, second)))
        val saved = FavoritesRepository(context).ids.value
        assertTrue(saved.containsAll(listOf(entryId(first), entryId(second))))
        assertTrue(saved.indexOf(entryId(first)) < saved.indexOf(entryId(second)))

        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Pinned website one").assertIsDisplayed()
        assertEquals(saved, FavoritesRepository(context).ids.value)
        val item = InstalledAppsRepository(context).loadApps().first { it.shortcutId == first }
        assertNotNull(AppIconRepository(context).loadIcon(item, 1, IconShape.DeviceDefault))

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val monitor = instrumentation.addMonitor(SettingsActivity::class.java.name, null, false)
        try {
            compose.onNodeWithText("Pinned website two").performClick()
            val launched = instrumentation.waitForMonitorWithTimeout(monitor, 5_000)
            assertNotNull("Tapping a pinned item should launch its shortcut intent.", launched)
            instrumentation.runOnMainSync { launched.finish() }
        } finally {
            instrumentation.removeMonitor(monitor)
        }
        compose.waitForIdle()

        compose.onNodeWithText("Pinned website one").performTouchInput {
            down(center)
            advanceEventTime(650)
            up()
        }
        compose.onNodeWithText(context.getString(R.string.remove_shortcut)).performClick()
        compose.waitUntil(5_000) { shortcuts.pinnedShortcuts.none { it.id == first } }
        compose.onNodeWithText("Pinned website one").assertDoesNotExist()
        compose.onNodeWithText("Pinned website two").assertIsDisplayed()
        assertTrue(shortcuts.pinnedShortcuts.any { it.id == second })
        assertTrue(entryId(first) !in FavoritesRepository(context).ids.value)
    }

    private fun waitForRenameToClose() {
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(context.getString(R.string.rename_shortcut_title))
                .fetchSemanticsNodes().isEmpty()
        }
    }

    private fun openRename(label: String) {
        compose.onNodeWithText(label).performTouchInput {
            down(center)
            advanceEventTime(650)
            up()
        }
        compose.onNodeWithText(context.getString(R.string.rename)).performClick()
        compose.onNodeWithText(context.getString(R.string.rename_shortcut_title)).assertIsDisplayed()
    }

    private fun entryId(id: String) =
        app.indexlauncher.model.AppEntry(context.packageName, "", "", shortcutId = id).id

    private fun request(label: String, id: String = "pin-test-${UUID.randomUUID()}"): String {
        if (id !in ids) ids += id
        val info = ShortcutInfo.Builder(context, id)
            .setShortLabel(label)
            .setActivity(ComponentName(context, MainActivity::class.java))
            .setIcon(Icon.createWithResource(context, R.drawable.ic_shortcut))
            .setIntent(Intent(context, SettingsActivity::class.java).setAction(Intent.ACTION_VIEW))
            .build()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val monitor = instrumentation.addMonitor(PinShortcutActivity::class.java.name, null, false)
        try {
            compose.runOnIdle { assertTrue(shortcuts.requestPinShortcut(info, null)) }
            val handler = instrumentation.waitForMonitorWithTimeout(monitor, 10_000)
            assertNotNull("The system must deliver the pin request.", handler)
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertTrue("Pinning must finish without a dialog.", handler.isFinishing) }
            compose.waitUntil(10_000) { shortcuts.pinnedShortcuts.any { it.id == id } }
            compose.waitForIdle()
            return id
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }
}
