package app.indexlauncher.data

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ShortcutInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.indexlauncher.model.AppEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShortcutsRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = AppEntry(context.packageName, "${context.packageName}.MainActivity", "Test")

    @Test fun onlyTheRequestedLauncherActivityAndPackageAreIncluded() {
        val own = shortcut("own", activity = ComponentName(app.packageName, app.activityName))
        val other = shortcut("other", activity = ComponentName(app.packageName, "${app.packageName}.OtherActivity"))
        val unassigned = shortcut("unassigned")
        assertEquals(listOf(own, unassigned), shortcutInfosForApp(app, listOf(other, unassigned, own)))
        assertEquals(emptyList<ShortcutInfo>(), shortcutInfosForApp(app.copy(packageName = "another.package"), listOf(own)))
    }

    @Test fun allShortcutsAreKeptInRankOrderWithDeterministicTiesAndUniqueIds() {
        val first = shortcut("a", rank = 0)
        val tied = shortcut("b", rank = 0)
        val last = shortcut("last", rank = 3)
        val duplicate = shortcut("a", rank = 2)
        assertEquals(listOf(first, tied, last), shortcutInfosForApp(app, listOf(last, tied, first, duplicate)))
        val many = List(20) { shortcut("shortcut-$it", rank = it) }
        assertEquals(many, shortcutInfosForApp(app, many.reversed()))
    }

    private fun shortcut(id: String, rank: Int = 0, activity: ComponentName? = null): ShortcutInfo =
        ShortcutInfo.Builder(context, id)
            .setShortLabel(id)
            .setIntent(Intent(Intent.ACTION_VIEW))
            .setRank(rank)
            .apply { if (activity != null) setActivity(activity) }
            .build()
}
