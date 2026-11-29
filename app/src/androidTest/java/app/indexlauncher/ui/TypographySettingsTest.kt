package app.indexlauncher.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.indexlauncher.R
import app.indexlauncher.SettingsActivity
import app.indexlauncher.data.TypographySettingsRepository
import app.indexlauncher.model.TypographySettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TypographySettingsTest {
    @get:Rule val compose = createAndroidComposeRule<SettingsActivity>()
    private lateinit var original: TypographySettings
    private val repository get() = TypographySettingsRepository(compose.activity)

    @Before fun reset() {
        original = repository.settings.value
        compose.runOnIdle { repository.setSettings(TypographySettings.Default); repository.flush() }
    }

    @After fun restore() {
        compose.runOnIdle { repository.setSettings(original); repository.flush() }
    }

    private fun slider(resource: Int, value: Float) {
        compose.onNodeWithContentDescription(compose.activity.getString(resource))
            .performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(value) }
    }

    @Test fun axesPersistRecreateAndReset() {
        slider(R.string.typography_weight, 630f)
        slider(R.string.typography_roundness, 83f)
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.typography_optical_size))
            .performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText(compose.activity.getString(R.string.typography_optical_auto))
            .performScrollTo().assertIsOn().performClick().assertIsOff()
        slider(R.string.typography_optical_size, 24f)
        compose.runOnIdle { repository.flush() }
        assertEquals(TypographySettings(630, 83, false, 24), repository.settings.value)

        compose.activityRule.scenario.recreate()
        compose.onNodeWithText(compose.activity.getString(R.string.typography_axis_value,
            compose.activity.getString(R.string.typography_roundness), 83))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.typography_reset))
            .performScrollTo().performClick()
        compose.runOnIdle { assertEquals(TypographySettings.Default, repository.settings.value) }
    }

    @Test fun bundledLicenseIsReadable() {
        compose.onNodeWithText(compose.activity.getString(R.string.typography_license))
            .performScrollTo().performClick()
        compose.onNodeWithText("Copyright 2026 Josh Puckett", substring = true).assertIsDisplayed()
        compose.onNodeWithText("The Inter Project Authors", substring = true).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.done)).performClick()
    }
}
