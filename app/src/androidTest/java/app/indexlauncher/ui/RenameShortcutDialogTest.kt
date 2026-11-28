package app.indexlauncher.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.indexlauncher.R
import app.indexlauncher.model.AppEntry
import app.indexlauncher.ui.theme.IndexLauncherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RenameShortcutDialogTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app = AppEntry("test.browser", "Main", "Current custom name", shortcutId = "website")
    private var saved: String? = null
    private var dismissals = 0
    private val saving = mutableStateOf(false)
    private val nameLabel get() = compose.activity.getString(R.string.shortcut_name)
    private val saveLabel get() = compose.activity.getString(R.string.save)
    private val cancelLabel get() = compose.activity.getString(R.string.cancel)

    @Test fun prefilledCurrentNameCanBeSavedUnchangedOrEditedAndTrimmed() {
        show()
        compose.onNodeWithText("Current custom name").assertExists()
        compose.onNodeWithText(saveLabel).performClick()
        assertEquals("Current custom name", saved)
        compose.onNodeWithText(nameLabel).performTextReplacement("  New name  ")
        compose.onNodeWithText(saveLabel).performClick()
        assertEquals("New name", saved)
    }

    @Test fun blankNameCannotBeSavedAndCancelDiscardsTheDraft() {
        show()
        compose.onNodeWithText(nameLabel).performTextReplacement("  ")
        compose.onNodeWithText(saveLabel).assertIsNotEnabled()
        compose.onNodeWithText(cancelLabel).performClick()
        assertEquals(1, dismissals)
        assertNull(saved)
    }

    @Test fun draftSurvivesSavedStateRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { IndexLauncherTheme { dialog() } }
        compose.onNodeWithText(nameLabel).performTextReplacement("Saved draft")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Saved draft").assertExists()
        assertNull(saved)
        compose.onNodeWithText(saveLabel).performClick()
        assertEquals("Saved draft", saved)
    }

    @Test fun savingDisablesDuplicateSubmissionsEditsAndCancel() {
        show()
        compose.runOnIdle { saving.value = true }
        compose.onNodeWithText(nameLabel).assertIsNotEnabled()
        compose.onNodeWithText(saveLabel).assertIsNotEnabled()
        compose.onNodeWithText(cancelLabel).assertIsNotEnabled()
        assertNull(saved)
    }

    private fun show() {
        compose.setContent { IndexLauncherTheme { dialog() } }
    }

    @Composable
    private fun dialog() {
        RenameShortcutDialog(
            app = app,
            saving = saving.value,
            onSave = { saved = it },
            onDismiss = { dismissals++ },
        )
    }
}
