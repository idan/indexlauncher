package app.indexlauncher.data

import android.content.Context
import app.indexlauncher.model.AppEntry

/** Launcher-local names keyed by stable package/profile/shortcut identity, never by launch intent. */
class ShortcutNamesRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("shortcut_names", Context.MODE_PRIVATE)

    fun getName(appId: String): String? = prefs.getString(appId, null)?.takeIf(String::isNotBlank)

    /** Leave unedited names provider-owned; changing back to the provider name clears an override. */
    fun setName(app: AppEntry, name: String) {
        require(app.shortcutId != null)
        val trimmed = name.trim()
        require(trimmed.isNotBlank())
        val editor = prefs.edit()
        if (trimmed == app.label) editor.remove(app.id) else editor.putString(app.id, trimmed)
        editor.apply()
    }

    fun remove(appId: String) {
        prefs.edit().remove(appId).apply()
    }
}
