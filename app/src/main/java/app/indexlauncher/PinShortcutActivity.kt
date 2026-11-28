package app.indexlauncher

import android.app.Activity
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import android.widget.Toast
import app.indexlauncher.data.isAvailableLauncherProfile

private const val TAG = "PinShortcut"

/** Only the system can deliver pin requests (the manifest requires BIND_APPWIDGET). */
class PinShortcutActivity : Activity() {
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }
    private val userManager by lazy { getSystemService(UserManager::class.java) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            acceptShortcut()
        } finally {
            // Theme.NoDisplay requires finishing before onResume. No UI, Home redirect, or
            // suspension: Android accepts the request once and retains its name/intents/icons.
            finish()
        }
    }

    private fun acceptShortcut() {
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
        val accepted = try {
            request.isValid && request.accept()
        } catch (e: RuntimeException) {
            reject("Could not accept shortcut", e)
            return
        }
        if (!accepted) reject("System rejected shortcut pin")
        // Do not write name overrides or favorites, including when re-pinning an existing item.
        // Home refreshes through LauncherApps callbacks and onResume when the user returns.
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
    }
}
