package app.indexlauncher.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.indexlauncher.model.TypographySettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TypographySettingsRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = TypographySettingsRepository(context)
    private lateinit var original: TypographySettings

    @Before fun saveOriginal() {
        repository.flush()
        repository.refresh()
        original = repository.settings.value
        repository.setSettings(TypographySettings.Default)
        repository.flush()
    }

    @After fun restore() {
        repository.setSettings(original)
        repository.flush()
    }

    @Test fun previewSharedAcrossInstancesAndFlushPersistsAllAxesAtomically() {
        val other = TypographySettingsRepository(context)
        val chosen = TypographySettings(630, 83, false, 24)
        repository.setSettings(chosen)
        assertEquals(chosen, other.settings.value)
        other.refresh()
        assertEquals(chosen, other.settings.value)
        repository.flush()
        val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
        assertEquals(630, prefs.getInt("typography_weight", 0))
        assertEquals(83, prefs.getInt("typography_roundness", 0))
        assertEquals(false, prefs.getBoolean("typography_optical_auto", true))
        assertEquals(24, prefs.getInt("typography_optical_size", 0))
    }

    @Test fun changesPersistWithoutACompletionCallback() {
        repository.setSettings(TypographySettings(baseWeight = 710))
        val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
        val deadline = System.currentTimeMillis() + 3000
        while (prefs.getInt("typography_weight", 0) != 710 && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertEquals(710, prefs.getInt("typography_weight", 0))
    }

    @Test fun resetAndCorruptPreferencesRecoverWithoutChangingOtherAppearanceKeys() {
        val prefs = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
        val otherAppearance = prefs.all.filterKeys { !it.startsWith("typography_") }
        prefs.edit()
            .putString("typography_weight", "bad")
            .putInt("typography_roundness", 900)
            .putInt("typography_optical_size", -9)
            .putString("typography_optical_auto", "bad")
            .apply()
        repository.refresh()
        assertEquals(TypographySettings(400, 100, true, 9), repository.settings.value)
        repository.setSettings(TypographySettings.Default)
        repository.flush()
        assertEquals(TypographySettings.Default, repository.settings.value)
        assertEquals(otherAppearance, prefs.all.filterKeys { !it.startsWith("typography_") })
    }
}
