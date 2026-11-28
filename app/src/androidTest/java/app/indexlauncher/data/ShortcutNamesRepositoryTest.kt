package app.indexlauncher.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.indexlauncher.model.AppEntry
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShortcutNamesRepositoryTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix = "shortcut-names-test-${UUID.randomUUID()}-"
    private val context = object : ContextWrapper(target) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            target.getSharedPreferences(prefix + name, mode)
    }
    private val app = AppEntry("test.browser", "Main", "Provider name", shortcutId = "site")
    private val names = ShortcutNamesRepository(context)

    @After fun cleanup() {
        target.deleteSharedPreferences(prefix + "shortcut_names")
    }

    @Test fun customNamePersistsAcrossInstancesAndProviderLabelChanges() {
        names.setName(app, "  My site  ")
        assertEquals("My site", ShortcutNamesRepository(context).getName(app.id))
        assertEquals("My site", names.getName(app.copy(label = "Updated by browser", activityName = "Other").id))
    }

    @Test fun namesAreScopedToPackageProfileAndShortcut() {
        names.setName(app, "Personal site")
        val work = app.copy(profileSerial = 42)
        names.setName(work, "Work site")
        assertEquals("Personal site", names.getName(app.id))
        assertEquals("Work site", names.getName(work.id))
        assertNull(names.getName(app.copy(packageName = "another.browser").id))
        assertNull(names.getName(app.copy(shortcutId = "another-site").id))
    }

    @Test fun uneditedNamesStayProviderOwnedAndExplicitRemovalClearsOnlyOneOverride() {
        names.setName(app, app.label)
        assertNull(names.getName(app.id))
        names.setName(app, "Renamed")
        names.setName(app, app.label)
        assertNull(names.getName(app.id))
        names.setName(app, "Renamed")
        val other = app.copy(shortcutId = "other")
        names.setName(other, "Other site")
        names.remove(app.id)
        assertNull(names.getName(app.id))
        assertEquals("Other site", names.getName(other.id))
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankNamesAreRejected() {
        names.setName(app, "  ")
    }
}
