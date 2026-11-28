package app.indexlauncher.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.indexlauncher.R
import app.indexlauncher.ui.theme.IndexLauncherSettingsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PinShortcutConfirmationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var accepted: Pair<String, Boolean>? = null
    private var dismissals = 0
    private val nameLabel get() = compose.activity.getString(R.string.shortcut_name)
    private val favoriteLabel get() = compose.activity.getString(R.string.also_add_to_favorites)
    private val addLabel get() = compose.activity.getString(R.string.add_shortcut)

    @Test fun editableNameAndFavoritesOffByDefault() {
        show()
        compose.onNodeWithText("Provider name").assertExists()
        compose.onNodeWithText(favoriteLabel).assertIsOff()
        compose.onNodeWithText(nameLabel).performTextReplacement("  My site  ")
        compose.onNodeWithText(addLabel).performClick()
        assertEquals("My site" to false, accepted)
    }

    @Test fun editedNameAndFavoriteChoiceSurviveSavedStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            IndexLauncherSettingsTheme { confirmation() }
        }
        compose.onNodeWithText(nameLabel).performTextReplacement("My saved name")
        compose.onNodeWithText(favoriteLabel).performClick().assertIsOn()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("My saved name").assertExists()
        compose.onNodeWithText(favoriteLabel).assertIsOn()
        compose.onNodeWithText(addLabel).performClick()
        assertEquals("My saved name" to true, accepted)
    }

    @Test fun blankNamesCannotBeConfirmed() {
        show()
        compose.onNodeWithText(nameLabel).performTextReplacement("   ")
        compose.onNodeWithText(addLabel).assertIsNotEnabled()
        assertNull(accepted)
    }

    @Test fun cancelDoesNotApplyTheEditedNameOrFavoriteChoice() {
        show()
        compose.onNodeWithText(nameLabel).performTextReplacement("Discarded name")
        compose.onNodeWithText(favoriteLabel).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.cancel)).performClick()
        assertEquals(1, dismissals)
        assertNull(accepted)
    }

    private fun show() {
        compose.setContent { IndexLauncherSettingsTheme { confirmation() } }
    }

    @androidx.compose.runtime.Composable
    private fun confirmation() {
        PinShortcutConfirmation(
            initialName = "Provider name",
            providerPackage = "test.browser",
            onConfirm = { name, favorite -> accepted = name to favorite },
            onDismiss = { dismissals++ },
        )
    }
}
