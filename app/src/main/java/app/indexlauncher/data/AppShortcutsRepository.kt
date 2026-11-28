package app.indexlauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Process
import android.os.UserManager
import android.util.Log
import app.indexlauncher.model.AppEntry
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Menu-only data: never persist shortcut labels or icons. App/profile identity comes from AppEntry. */
data class AppShortcut(val id: String, val label: String, val icon: Bitmap? = null)

enum class ShortcutAvailability { AVAILABLE, NOT_DEFAULT_LAUNCHER, UNAVAILABLE }

data class AppShortcuts(
    val items: List<AppShortcut> = emptyList(),
    val availability: ShortcutAvailability = ShortcutAvailability.AVAILABLE,
)

internal fun shortcutInfosForApp(app: AppEntry, shortcuts: List<ShortcutInfo>): List<ShortcutInfo> {
    val component = ComponentName(app.packageName, app.activityName)
    return shortcuts.filter {
        it.`package` == app.packageName && it.isEnabled && (it.activity == null || it.activity == component)
    }.distinctBy { it.id }.sortedWith(
        compareBy<ShortcutInfo> { if (it.isDeclaredInManifest) 0 else 1 }
            .thenBy { it.rank }.thenBy { it.id },
    )
}

/** LauncherApps requires the default Home role to read/launch another app's shortcuts. */
class AppShortcutsRepository(context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val densityDpi = context.resources.displayMetrics.densityDpi
    private val iconSizePx = (32 * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)

    suspend fun loadShortcuts(app: AppEntry): AppShortcuts = withContext(Dispatchers.IO) {
        try {
            // A pinned item is already a shortcut, not another launcher-activity submenu.
            if (app.shortcutId != null) return@withContext AppShortcuts()
            if (!launcherApps.hasShortcutHostPermission()) {
                return@withContext AppShortcuts(availability = ShortcutAvailability.NOT_DEFAULT_LAUNCHER)
            }
            val user = app.userHandle(userManager)
                ?: return@withContext AppShortcuts(availability = ShortcutAvailability.UNAVAILABLE)
            if (user !in launcherApps.profiles || userManager.isQuietModeEnabled(user) ||
                (user != Process.myUserHandle() &&
                    launcherApps.getLauncherUserInfo(user)?.userType != UserManager.USER_TYPE_PROFILE_MANAGED) ||
                !launcherApps.isActivityEnabled(ComponentName(app.packageName, app.activityName), user)
            ) return@withContext AppShortcuts(availability = ShortcutAvailability.UNAVAILABLE)

            val query = LauncherApps.ShortcutQuery()
                .setPackage(app.packageName)
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
            val shortcuts = shortcutInfosForApp(app, launcherApps.getShortcuts(query, user).orEmpty())
            AppShortcuts(items = shortcuts.map { shortcut ->
                currentCoroutineContext().ensureActive()
                val icon = try {
                    launcherApps.getShortcutBadgedIconDrawable(shortcut, densityDpi)?.let { drawable ->
                        Bitmap.createBitmap(iconSizePx, iconSizePx, Bitmap.Config.ARGB_8888).also { bitmap ->
                            drawable.setBounds(0, 0, iconSizePx, iconSizePx)
                            drawable.draw(Canvas(bitmap))
                        }
                    }
                } catch (e: RuntimeException) {
                    Log.w("AppShortcuts", "Cannot load shortcut icon for ${app.id}/${shortcut.id}", e)
                    null
                }
                AppShortcut(
                    id = shortcut.id,
                    label = shortcut.longLabel?.toString()?.takeIf { it.isNotBlank() }
                        ?: shortcut.shortLabel?.toString()?.takeIf { it.isNotBlank() } ?: shortcut.id,
                    icon = icon,
                )
            })
        } catch (e: CancellationException) {
            throw e
        } catch (e: RuntimeException) {
            Log.w("AppShortcuts", "Cannot query shortcuts for ${app.id}", e)
            AppShortcuts(availability = ShortcutAvailability.UNAVAILABLE)
        }
    }
}
