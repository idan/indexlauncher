package app.indexlauncher.ui

import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.os.Process
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleCallback
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import app.indexlauncher.MainActivity
import app.indexlauncher.PinShortcutActivity
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Requires Index Launcher (debug) already selected as Home for the real system-request test. */
@RunWith(AndroidJUnit4::class)
class PinShortcutTaskTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test fun automaticPinUsesSeparateTaskWithoutShowingUiOrReplacingHomeAndCannotBeReplayed() {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        assumeTrue(launcherApps.hasShortcutHostPermission())
        val shortcuts = context.getSystemService(ShortcutManager::class.java)
        assertTrue(shortcuts.isRequestPinShortcutSupported)
        val id = "pin-task-test-${UUID.randomUUID()}"
        val shortcut = ShortcutInfo.Builder(context, id)
            .setShortLabel("Task isolation test")
            .setActivity(ComponentName(context, MainActivity::class.java))
            .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW))
            .build()
        val lifecycle = ActivityLifecycleMonitorRegistry.getInstance()
        var pinTask = -1
        var pinResumed = false
        val callback = ActivityLifecycleCallback { activity, stage ->
            if (activity is PinShortcutActivity) {
                // Capture before the NoDisplay activity finishes and getTaskId() becomes -1.
                if (stage == Stage.PRE_ON_CREATE) pinTask = activity.taskId
                if (stage == Stage.RESUMED) pinResumed = true
            }
        }
        instrumentation.runOnMainSync { lifecycle.addLifecycleCallback(callback) }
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
                val handler = instrumentation.waitForMonitorWithTimeout(monitor, 10_000)
                assertNotNull("The system must deliver the pin request.", handler)
                instrumentation.waitForIdleSync()
                instrumentation.runOnMainSync {
                    assertTrue("Must capture the handler's task before it finishes.", pinTask >= 0)
                    assertNotEquals("Pinning must not reuse Home's task.", homeTask, pinTask)
                    assertFalse("Pinning must not clear Home.", home.isFinishing || home.isDestroyed)
                    assertTrue("Pinning must finish immediately.", handler.isFinishing)
                    assertFalse("The NoDisplay handler must not resume/show UI.", pinResumed)
                }
                scenario.onActivity { assertTrue(it === home) }
                assertEquals(1, shortcuts.pinnedShortcuts.count { it.id == id })

                // A consumed system request must not be accepted a second time.
                ActivityScenario.launch<PinShortcutActivity>(Intent(handler.intent)).use {
                    assertEquals(Lifecycle.State.DESTROYED, it.state)
                }
                assertEquals(1, shortcuts.pinnedShortcuts.count { it.id == id })
            }
        } finally {
            instrumentation.removeMonitor(monitor)
            instrumentation.runOnMainSync { lifecycle.removeLifecycleCallback(callback) }
            launcherApps.pinShortcuts(context.packageName,
                shortcuts.pinnedShortcuts.map { it.id }.filterNot { it == id }, Process.myUserHandle())
        }
    }

    @Test fun missingSystemRequestFinishesWithoutUi() {
        assertRejected(Intent(context, PinShortcutActivity::class.java)
            .setAction(LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT))
    }

    @Test fun unrelatedActionFinishesWithoutUi() {
        assertRejected(Intent(context, PinShortcutActivity::class.java).setAction(Intent.ACTION_VIEW))
    }

    private fun assertRejected(intent: Intent) {
        val shortcuts = context.getSystemService(ShortcutManager::class.java)
        val before = shortcuts.pinnedShortcuts.map { it.id }.toSet()
        ActivityScenario.launch<PinShortcutActivity>(intent).use {
            assertEquals(Lifecycle.State.DESTROYED, it.state)
        }
        assertEquals(before, shortcuts.pinnedShortcuts.map { it.id }.toSet())
    }
}
