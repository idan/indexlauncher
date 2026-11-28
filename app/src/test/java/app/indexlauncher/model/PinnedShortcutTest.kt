package app.indexlauncher.model

import java.text.Collator
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PinnedShortcutTest {
    private val app = AppEntry("com.android.chrome", "Main", "Chrome")
    private val shortcut = app.copy(label = "Example site", indexLabel = "Example site", shortcutId = "web:example")

    @Test fun identitiesDistinguishAppsShortcutsPackagesAndProfiles() {
        assertEquals("com.android.chrome/Main", app.id)
        assertEquals("profile:42:com.android.chrome/Main", app.copy(profileSerial = 42).id)
        val targets = listOf(app, shortcut, shortcut.copy(profileSerial = 42),
            shortcut.copy(shortcutId = "another"), shortcut.copy(packageName = "another.browser"))
        assertEquals(targets.size, targets.map { it.id }.distinct().size)
    }

    @Test fun shortcutIdentitySurvivesLabelAndAssociatedActivityChanges() {
        assertEquals(shortcut.id, shortcut.copy(label = "Renamed", activityName = "Other").id)
    }

    @Test fun arbitraryShortcutIdsCannotCorruptFavoritesOrCollide() {
        val ids = listOf("a/b", "a:b", "a\nb", "a\rb", "a b", "שלום", "a_b")
            .map { shortcut.copy(shortcutId = it).id }
        assertEquals(ids.size, ids.distinct().size)
        ids.forEach { assertFalse(it.contains('\n')); assertFalse(it.contains('\r')) }
        assertNotEquals(shortcut.id, shortcut.copy(shortcutId = shortcut.id).id)
    }

    @Test fun customNamesDriveSearchSortAndSectionsWithoutChangingFavoriteOrLaunchIdentity() {
        val renamed = shortcut.withShortcutName("  Zebra  ") { it.lowercase() }
        assertEquals("Zebra", renamed.label)
        assertEquals("zebra", renamed.indexLabel)
        assertEquals(shortcut.id, renamed.id)
        assertEquals(shortcut.shortcutId, renamed.shortcutId)
        assertEquals(shortcut.activityName, renamed.activityName)
        val sorted = sortAppsForIndex(listOf(renamed, app), Collator.getInstance(Locale.ENGLISH))
        assertEquals(listOf('C', 'Z'), groupAppsByLetter(sorted).map { it.letter })
        assertEquals(listOf(renamed), searchApps(sorted, "zebra"))
        assertEquals(emptyList<AppEntry>(), searchApps(sorted, "example"))
        assertEquals(listOf(renamed), favoriteApps(sorted, listOf(shortcut.id)))
    }

    @Test fun nonLatinCustomNamesUseTheirOwnRomanizedIndex() {
        val renamed = shortcut.withShortcutName("אתר") { if (it == "אתר") "atr" else it }
        assertEquals("אתר", renamed.label)
        assertEquals('A', groupAppsByLetter(listOf(renamed)).single().letter)
        assertEquals(listOf(renamed), searchApps(listOf(renamed), "atr"))
        assertEquals(listOf(renamed), searchApps(listOf(renamed), "אתר"))
    }

    @Test fun missingOrBlankOverridesUseProviderLabelAndNativeAppsAreNotRenamed() {
        assertEquals(shortcut, shortcut.withShortcutName(null) { it })
        assertEquals(shortcut, shortcut.withShortcutName("  ") { it })
        assertEquals(app, app.withShortcutName("Changed") { it })
    }

    @Test fun shortcutsUseExistingSearchIndexAndOrderedFavorites() {
        val sorted = sortAppsForIndex(listOf(shortcut, app), Collator.getInstance(Locale.ENGLISH))
        assertEquals(listOf('C', 'E'), groupAppsByLetter(sorted).map { it.letter })
        assertEquals(listOf(shortcut), searchApps(sorted, "example"))
        val saved = listOf(shortcut.id, app.id)
        assertEquals(listOf(shortcut, app), favoriteApps(sorted, saved))
        assertEquals(listOf(app.id), toggleFavorite(saved, shortcut.id))
        // Unstarring a shortcut does not remove it from the catalog.
        assertEquals(listOf(shortcut), searchApps(sorted, "site"))
        assertEquals(listOf(app.id, shortcut.id), reorderFavorites(saved, listOf(app.id, shortcut.id)))
    }
}
