package app.indexlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.indexlauncher.R
import app.indexlauncher.data.AppShortcut
import app.indexlauncher.data.AppShortcuts
import app.indexlauncher.data.ShortcutAvailability
import app.indexlauncher.model.AppEntry

/** Shared by the rows in a list so only one menu can be open at a time. */
@Stable
class AppMenuState {
    var appId by mutableStateOf<String?>(null)
        private set

    fun open(app: AppEntry) { appId = app.id }
    fun dismiss() { appId = null }
}

class AppMenuActions(
    val loadShortcuts: suspend (AppEntry) -> AppShortcuts = { AppShortcuts() },
    val onShortcutClick: (AppEntry, AppShortcut) -> Unit = { _, _ -> },
    val onAppInfoClick: (AppEntry) -> Unit = {},
    val onRemoveShortcut: (AppEntry) -> Unit = {},
    val onRenameShortcut: (AppEntry) -> Unit = {},
) {
    companion object { val None = AppMenuActions() }
}

/** Anchored inside AppRow; Android's popup handles outside taps and Back before the app page. */
@Composable
internal fun AppShortcutMenu(app: AppEntry, state: AppMenuState, actions: AppMenuActions) {
    if (state.appId != app.id) return
    BackHandler(onBack = state::dismiss)
    // Removing the menu cancels the load and drops the result, including its profile-specific icons.
    var result by remember(app.id) { mutableStateOf<AppShortcuts?>(null) }
    LaunchedEffect(app.id, actions) {
        result = actions.loadShortcuts(app)
    }
    DropdownMenu(
        expanded = true,
        modifier = Modifier.widthIn(min = 200.dp, max = 320.dp),
        onDismissRequest = state::dismiss,
        offset = DpOffset(24.dp, 0.dp),
    ) {
        val message = when (result?.availability) {
            null -> R.string.loading_app_shortcuts
            ShortcutAvailability.NOT_DEFAULT_LAUNCHER -> R.string.app_shortcuts_require_default_home
            ShortcutAvailability.UNAVAILABLE -> R.string.app_shortcuts_unavailable
            ShortcutAvailability.AVAILABLE -> null
        }
        if (message != null) {
            Text(
                text = stringResource(message),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        result?.items?.forEach { shortcut ->
            val image = remember(shortcut.icon) { shortcut.icon?.asImageBitmap() }
            DropdownMenuItem(
                text = { Text(shortcut.label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                leadingIcon = {
                    if (image != null) {
                        Image(image, contentDescription = null, modifier = Modifier.size(32.dp))
                    } else {
                        Icon(painterResource(R.drawable.ic_shortcut), contentDescription = null)
                    }
                },
                onClick = {
                    state.dismiss()
                    actions.onShortcutClick(app, shortcut)
                },
            )
        }
        if (app.shortcutId != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.rename)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_edit), contentDescription = null) },
                onClick = {
                    state.dismiss()
                    actions.onRenameShortcut(app)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.remove_shortcut)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                onClick = {
                    state.dismiss()
                    actions.onRemoveShortcut(app)
                },
            )
        }
        if (app.shortcutId != null || message != null || !result?.items.isNullOrEmpty()) HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.app_info)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_app_info), contentDescription = null) },
            onClick = {
                state.dismiss()
                actions.onAppInfoClick(app)
            },
        )
    }
}
