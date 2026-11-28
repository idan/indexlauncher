package app.indexlauncher.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PinFavoritesRepositoryTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefix = "pin-favorites-test-${UUID.randomUUID()}-"
    private val context = object : ContextWrapper(target) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            target.getSharedPreferences(prefix + name, mode)
    }

    @After fun cleanup() {
        target.deleteSharedPreferences(prefix + "favorites")
    }

    @Test fun confirmationAppendsToLatestOrderAndRepinningIsIdempotent() {
        val home = FavoritesRepository(context)
        val confirmation = FavoritesRepository(context) // Its initial state will become stale.
        home.add("first/Main")
        home.add("second/Main")
        home.reorder(listOf("second/Main", "first/Main"))
        confirmation.add("shortcut:personal:browser:site")
        confirmation.add("shortcut:personal:browser:site")
        home.refresh()
        assertEquals(listOf("second/Main", "first/Main", "shortcut:personal:browser:site"), home.ids.value)
        assertEquals(home.ids.value, FavoritesRepository(context).ids.value)
    }

    @Test fun removingTheOnlyFavoriteWorksEvenWhenTheRepositoryStartedEmpty() {
        val stale = FavoritesRepository(context)
        FavoritesRepository(context).add("shortcut:personal:browser:site")
        stale.remove("shortcut:personal:browser:site")
        assertEquals(emptyList<String>(), FavoritesRepository(context).ids.value)
    }

    @Test fun repinningRestoresAFavoriteRemovedByAnotherRepository() {
        val confirmation = FavoritesRepository(context)
        confirmation.add("shortcut:personal:browser:site")
        FavoritesRepository(context).remove("shortcut:personal:browser:site")
        confirmation.add("shortcut:personal:browser:site")
        assertEquals(listOf("shortcut:personal:browser:site"), FavoritesRepository(context).ids.value)
    }

    @Test fun removalUsesLatestOrderAndLeavesOtherFavoritesAlone() {
        val stale = FavoritesRepository(context)
        val writer = FavoritesRepository(context)
        writer.add("first/Main")
        writer.add("shortcut:personal:browser:site")
        writer.add("second/Main")
        stale.remove("shortcut:personal:browser:site")
        assertEquals(listOf("first/Main", "second/Main"), FavoritesRepository(context).ids.value)
    }
}
