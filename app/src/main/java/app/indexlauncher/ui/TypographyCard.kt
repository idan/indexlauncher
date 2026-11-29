package app.indexlauncher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.indexlauncher.R
import app.indexlauncher.model.TypographySettings
import kotlin.math.roundToInt

@Composable
internal fun TypographyCard(
    settings: TypographySettings,
    onChange: (TypographySettings) -> Unit,
    onChangeFinished: () -> Unit,
) {
    var showLicense by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.typography_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.typography_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.typography_preview_index), style = MaterialTheme.typography.labelMedium)
            Text(stringResource(R.string.typography_preview_apps), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.typography_preview_characters), style = MaterialTheme.typography.bodyLarge)
            TypographySlider(
                stringResource(R.string.typography_weight), settings.baseWeight, 100f..900f, 79,
                onChangeFinished = onChangeFinished,
            ) { onChange(settings.copy(baseWeight = it)) }
            Text(
                stringResource(R.string.typography_weight_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TypographySlider(
                stringResource(R.string.typography_roundness), settings.roundness, 0f..100f, 99,
                onChangeFinished = onChangeFinished,
            ) { onChange(settings.copy(roundness = it)) }
            Text(stringResource(R.string.typography_roundness_hint), style = MaterialTheme.typography.bodySmall)
            Row(
                Modifier.fillMaxWidth().toggleable(
                    value = settings.automaticOpticalSize,
                    role = Role.Switch,
                    onValueChange = {
                        onChange(settings.copy(automaticOpticalSize = it))
                        onChangeFinished()
                    },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.typography_optical_auto),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(checked = settings.automaticOpticalSize, onCheckedChange = null)
            }
            TypographySlider(
                stringResource(R.string.typography_optical_size), settings.opticalSize, 9f..32f, 22,
                enabled = !settings.automaticOpticalSize,
                onChangeFinished = onChangeFinished,
            ) { onChange(settings.copy(opticalSize = it)) }
            Text(
                stringResource(R.string.typography_optical_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = {
                onChange(TypographySettings.Default)
                onChangeFinished()
            }) { Text(stringResource(R.string.typography_reset)) }
            TextButton(onClick = { uriHandler.openUri("https://allo.joshpuckett.me/") }) {
                Text(stringResource(R.string.typography_credit))
            }
            TextButton(onClick = { showLicense = true }) {
                Text(stringResource(R.string.typography_license))
            }
        }
    }
    if (showLicense) {
        val context = LocalContext.current
        val license = remember(context) {
            context.assets.open("fonts/OFL.txt").bufferedReader().use { it.readText() }
        }
        AlertDialog(
            onDismissRequest = { showLicense = false },
            title = { Text(stringResource(R.string.typography_license)) },
            text = {
                Text(
                    license,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showLicense = false }) { Text(stringResource(R.string.done)) }
            },
        )
    }
}

@Composable
private fun TypographySlider(
    title: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean = true,
    onChangeFinished: () -> Unit,
    onChange: (Int) -> Unit,
) {
    Text(stringResource(R.string.typography_axis_value, title, value), style = MaterialTheme.typography.bodyLarge)
    Slider(
        value = value.toFloat(),
        onValueChange = { onChange(it.roundToInt()) },
        onValueChangeFinished = onChangeFinished,
        valueRange = range,
        steps = steps,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = title },
    )
}
