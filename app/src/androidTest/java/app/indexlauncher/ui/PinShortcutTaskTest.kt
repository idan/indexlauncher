package app.indexlauncher.ui

import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.indexlauncher.MainActivity
import app.indexlauncher.PinShortcutActivity
import java.util.UUID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Requires Index Launcher (debug) already selected as Home; never changes the device's role. */
@RunWith(AndroidJUnit4::class)
class PinShortcutTaskTest {
    @Test fun systemPinConfirmationDoesNotClearOrReplaceTheHomeTask() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assumeTrue(context.getSystemService(LauncherApps::class.java).hasShortcutHostPermission())
        val shortcuts = context.getSystemService(ShortcutManager::class.java)
        assertTrue(shortcuts.isRequestPinShortcutSupported)
        val id = "pin-task-test-${UUID.randomUUID()}"
        val shortcut = ShortcutInfo.Builder(context, id)
            .setShortLabel("Task isolation test")
            .setActivity(ComponentName(context, MainActivity::class.java))
            .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW))
            .build()
        val monitor = instrumentation.addMonitor(PinShortcutActivity::class.java.name, null, false)
        try {
            ActivityScenario.launch<MainActivity>(
                Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            ).use { scenario ->
                lateinit var home: MainActivity
                var homeTask = -1
                scenario.onActivity {
                    home = it
                    homeTask = it.taskId
                    assertTrue(shortcuts.requestPinShortcut(shortcut, null))
                }
                val confirmation = instrumentation.waitForMonitorWithTimeout(monitor, 10_000)
                assertNotNull("The system must deliver the pin confirmation.", confirmation)
                try {
                    instrumentation.waitForIdleSync()
                    instrumentation.runOnMainSync {
                        assertNotEquals("Pin confirmation must not reuse Home's task.", homeTask, confirmation.taskId)
                        assertFalse("The system must not clear Home to show confirmation.", home.isFinishing || home.isDestroyed)
                        assertFalse(confirmation.isFinishing || confirmation.isDestroyed)
                    }
                } finally {
                    instrumentation.runOnMainSync { confirmation.finish() }
                }
                scenario.onActivity { assertTrue(it === home) }
                assertTrue(shortcuts.pinnedShortcuts.none { it.id == id })
            }
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }
}
