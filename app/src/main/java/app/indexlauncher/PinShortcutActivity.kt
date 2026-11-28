package app.indexlauncher

import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.indexlauncher.data.FavoritesRepository
import app.indexlauncher.data.ShortcutNamesRepository
import app.indexlauncher.data.isAvailableLauncherProfile
import app.indexlauncher.data.shortcutAppEntry
import app.indexlauncher.ui.PinShortcutConfirmation
import app.indexlauncher.ui.theme.IndexLauncherSettingsTheme

private const val TAG = "PinShortcut"

/** Only the system can deliver pin requests (the manifest requires BIND_APPWIDGET). */
class PinShortcutActivity : ComponentActivity() {
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }
    private val userManager by lazy { getSystemService(UserManager::class.java) }
    private var completed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState?.getBoolean("completed") == true) {
            finish()
            return
        }
        if (intent.action != LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT) {
            reject("Unexpected confirmation action")
            return
        }
        val request = try {
            launcherApps.getPinItemRequest(intent)
        } catch (e: RuntimeException) {
            reject("Cannot read system pin request", e)
            return
        }
        if (request == null || request.requestType != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
            reject("Missing shortcut pin request")
            return
        }
        val shortcut = try {
            if (!request.isValid) {
                reject("Shortcut pin request is no longer valid")
                return
            }
            request.shortcutInfo
        } catch (e: RuntimeException) {
            reject("Cannot read requested shortcut", e)
            return
        }
        if (shortcut == null || !canPin(shortcut.userHandle)) {
            reject("Requested shortcut or launcher profile is unavailable")
            return
        }
        val serial = if (shortcut.userHandle == Process.myUserHandle()) {
            null
        } else {
            userManager.getSerialNumberForUser(shortcut.userHandle).takeIf { it >= 0L }
                ?: run { reject("Shortcut profile has no serial number"); return }
        }
        val entry = shortcutAppEntry(shortcut, serial)
        val names = ShortcutNamesRepository(applicationContext)
        val initialName = names.getName(entry.id) ?: entry.label
        enableEdgeToEdge()
        setContent {
            IndexLauncherSettingsTheme {
                PinShortcutConfirmation(
                    initialName = initialName,
                    providerPackage = entry.packageName,
                    onDismiss = ::finish,
                    onConfirm = { name, alsoAddToFavorites ->
                        // Synchronous, one-shot acceptance: no coroutine/rotation can replay the request.
                        if (!completed) {
                            completed = true
                            val accepted = try {
                                canPin(shortcut.userHandle) && request.isValid && request.accept()
                            } catch (e: RuntimeException) {
                                Log.w(TAG, "Could not accept shortcut", e)
                                false
                            }
                            if (accepted) {
                                names.setName(entry, name)
                                if (alsoAddToFavorites) FavoritesRepository(applicationContext).add(entry.id)
                                startActivity(Intent(this@PinShortcutActivity, MainActivity::class.java)
                                    .setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK))
                            } else {
                                Toast.makeText(this@PinShortcutActivity, R.string.pin_shortcut_error, Toast.LENGTH_SHORT).show()
                            }
                            finish()
                        }
                    },
                )
            }
        }
    }

    private fun canPin(user: UserHandle): Boolean = try {
        when {
            !launcherApps.hasShortcutHostPermission() -> {
                Log.w(TAG, "Launcher no longer has shortcut host permission")
                false
            }
            !isAvailableLauncherProfile(launcherApps, userManager, user) -> {
                Log.w(TAG, "Shortcut profile is unavailable")
                false
            }
            else -> true
        }
    } catch (e: RuntimeException) {
        Log.w(TAG, "Cannot check shortcut host/profile access", e)
        false
    }

    private fun reject(reason: String, error: RuntimeException? = null) {
        Log.w(TAG, reason, error)
        Toast.makeText(this, R.string.pin_shortcut_error, Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("completed", completed)
        super.onSaveInstanceState(outState)
    }
}
