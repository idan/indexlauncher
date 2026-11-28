package app.indexlauncher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import app.indexlauncher.model.AppEntry
import app.indexlauncher.model.withShortcutName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun isAvailableLauncherProfile(
    launcherApps: LauncherApps,
    userManager: UserManager,
    user: UserHandle,
): Boolean = user in launcherApps.profiles && !userManager.isQuietModeEnabled(user) &&
    (user == Process.myUserHandle() ||
        launcherApps.getLauncherUserInfo(user)?.userType == UserManager.USER_TYPE_PROFILE_MANAGED)

internal fun shortcutAppEntry(
    shortcut: ShortcutInfo,
    profileSerial: Long?,
    romanize: (String) -> String = { it },
): AppEntry {
    val label = shortcut.shortLabel?.toString()?.takeIf(String::isNotBlank)
        ?: shortcut.longLabel?.toString()?.takeIf(String::isNotBlank) ?: shortcut.id
    return AppEntry(
        packageName = shortcut.`package`,
        activityName = shortcut.activity?.className.orEmpty(),
        label = label,
        profileSerial = profileSerial,
        indexLabel = romanize(label),
        shortcutId = shortcut.id,
    )
}

/** Android owns pinned shortcut metadata/intents/icons; favorite IDs and name overrides are local. */
class PinnedShortcutsRepository(context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val names = ShortcutNamesRepository(context)

    // Called by InstalledAppsRepository on its IO dispatcher. FLAG_MATCH_PINNED is caller-specific.
    internal fun loadApps(user: UserHandle, serial: Long?, romanize: (String) -> String): List<AppEntry> {
        return try {
            if (!launcherApps.hasShortcutHostPermission() ||
                !isAvailableLauncherProfile(launcherApps, userManager, user)
            ) return emptyList()
            val query = LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            launcherApps.getShortcuts(query, user).orEmpty()
                .filter { it.isPinned && it.isEnabled }
                .map {
                    val entry = shortcutAppEntry(it, serial)
                    entry.withShortcutName(names.getName(entry.id), romanize)
                }
        } catch (e: RuntimeException) {
            Log.w("PinnedShortcuts", "Cannot load pinned shortcuts for $user", e)
            emptyList() // Losing the Home role must not hide ordinary apps.
        }
    }

    /** Validate against current pins, and compare with the provider's name, not an existing override. */
    suspend fun rename(app: AppEntry, name: String): Boolean = withContext(Dispatchers.IO) {
        val id = app.shortcutId ?: return@withContext false
        if (name.isBlank()) return@withContext false
        try {
            val user = app.userHandle(userManager) ?: return@withContext false
            if (!launcherApps.hasShortcutHostPermission() ||
                !isAvailableLauncherProfile(launcherApps, userManager, user)
            ) return@withContext false
            val query = LauncherApps.ShortcutQuery().setPackage(app.packageName)
                .setShortcutIds(listOf(id))
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            val shortcut = launcherApps.getShortcuts(query, user).orEmpty()
                .firstOrNull { it.id == id && it.isPinned && it.isEnabled } ?: return@withContext false
            names.setName(shortcutAppEntry(shortcut, app.profileSerial), name)
            true
        } catch (e: RuntimeException) {
            Log.w("PinnedShortcuts", "Cannot rename ${app.id}", e)
            false
        }
    }

    /** pinShortcuts replaces this launcher's pins for one package/profile; keep every other pin. */
    suspend fun remove(app: AppEntry): Boolean = withContext(Dispatchers.IO) {
        val id = app.shortcutId ?: return@withContext false
        try {
            val user = app.userHandle(userManager) ?: return@withContext false
            if (!launcherApps.hasShortcutHostPermission() ||
                !isAvailableLauncherProfile(launcherApps, userManager, user)
            ) return@withContext false
            val query = LauncherApps.ShortcutQuery().setPackage(app.packageName)
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            val shortcuts = launcherApps.getShortcuts(query, user) ?: return@withContext false
            // Include disabled pins too: removing one item must not silently delete another.
            launcherApps.pinShortcuts(app.packageName, shortcuts.map { it.id }.filterNot { it == id }, user)
            names.remove(app.id)
            true
        } catch (e: RuntimeException) {
            Log.w("PinnedShortcuts", "Cannot remove ${app.id}", e)
            false
        }
    }
}
