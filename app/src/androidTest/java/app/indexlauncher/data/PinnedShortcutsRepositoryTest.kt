package app.indexlauncher.data

import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.indexlauncher.PinShortcutActivity
import app.indexlauncher.model.AppEntry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PinnedShortcutsRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun pinHandlerIsExportedButOnlyCallableWithTheSystemPermission() {
        val component = ComponentName(context, PinShortcutActivity::class.java)
        val info = context.packageManager.getActivityInfo(component, PackageManager.ComponentInfoFlags.of(0))
        assertTrue(info.exported)
        assertEquals("android.permission.BIND_APPWIDGET", info.permission)
        // System pin requests use NEW_TASK | CLEAR_TASK and must never reuse the Home task.
        assertNull(info.taskAffinity)
        assertEquals(android.R.style.Theme_NoDisplay, info.theme)
        val handlers = context.packageManager.queryIntentActivities(
            Intent(LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT).setPackage(context.packageName),
            PackageManager.ResolveInfoFlags.of(0),
        )
        assertEquals(listOf(PinShortcutActivity::class.java.name), handlers.map { it.activityInfo.name })
    }

    @Test fun shortcutEntriesDoNotRequireALauncherActivityAndKeepTheirOwnLabels() {
        val info = ShortcutInfo.Builder(context, "website")
            .setShortLabel("אתר")
            .setLongLabel("Website long label")
            .setIntent(Intent(Intent.ACTION_VIEW))
            .build()
        val personal = shortcutAppEntry(info, null) { "atr" }
        val work = shortcutAppEntry(info, 42) { "atr" }
        assertEquals("", personal.activityName)
        assertEquals("אתר", personal.label)
        assertEquals("atr", personal.indexLabel)
        assertEquals("website", personal.shortcutId)
        assertTrue(personal.id != work.id)
    }

    @Test fun renameRejectsNativeAppsAndBlankNamesWithoutSavingOverrides() = runBlocking {
        val repository = PinnedShortcutsRepository(context)
        val app = AppEntry(context.packageName, "Main", "Native app")
        assertEquals(false, repository.rename(app, "Renamed"))
        assertEquals(false, repository.rename(app.copy(shortcutId = "website"), "  "))
        assertEquals(null, ShortcutNamesRepository(context).getName(app.id))
    }

    @Test fun pinnedItemsDoNotLoadTheBrowsersAppShortcutSubmenu() = runBlocking {
        val item = AppEntry(context.packageName, "", "Website", shortcutId = "website")
        val result = AppShortcutsRepository(context).loadShortcuts(item)
        assertEquals(ShortcutAvailability.AVAILABLE, result.availability)
        assertTrue(result.items.isEmpty())
    }
}
