package presentation.settings_screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.jetbrains.compose.resources.stringResource
import presentation.tokens_screen.KEEP_SCREEN_ON_DURATION
import tokens.shared.generated.resources.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SharedKeepScreenOnDialog(state: SettingsUiState, onAction: (SettingsAction) -> Unit) {
    val dismiss = { onAction(SettingsAction.DismissKeepScreenOnDialog) }
    Dialog(onDismissRequest = dismiss) {
        Surface(
            modifier = Modifier.widthIn(max = DIALOG_WIDTH).fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(DIALOG_PADDING),
                verticalArrangement = Arrangement.spacedBy(SECTION_SPACING),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(Res.string.keep_screen_on_dialog_title),
                        Modifier.weight(CONTENT_WEIGHT),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    val close = stringResource(Res.string.close)
                    val iconColor = if (state.saving) MaterialTheme.colorScheme.outline
                        else MaterialTheme.colorScheme.onSurface
                    IconButton(onClick = dismiss, enabled = !state.saving,
                        modifier = Modifier.semantics { contentDescription = close }) {
                        Canvas(Modifier.size(CLOSE_ICON_SIZE)) {
                            drawLine(iconColor, Offset.Zero, Offset(size.width, size.height), CLOSE_STROKE.toPx())
                            drawLine(iconColor, Offset(size.width, 0f), Offset(0f, size.height), CLOSE_STROKE.toPx())
                        }
                    }
                }
                Column(
                    Modifier.weight(CONTENT_WEIGHT, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(SECTION_SPACING),
                ) {
                    Text(stringResource(Res.string.keep_screen_on_dialog_description, KEEP_SCREEN_ON_DURATION.inWholeMinutes))
                    Text(stringResource(Res.string.keep_screen_on_dialog_warning))
                    if (state.keepScreenOnSaveFailed) {
                        Text(stringResource(Res.string.save_error), color = MaterialTheme.colorScheme.error)
                    }
                }
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SECTION_SPACING, Alignment.End),
                ) {
                    TextButton(onClick = dismiss, enabled = !state.saving) { Text(stringResource(Res.string.cancel)) }
                    Button(onClick = { onAction(SettingsAction.ConfirmKeepScreenOn) }, enabled = state.editable) {
                        Text(stringResource(Res.string.enable_keep_screen_on))
                    }
                }
            }
        }
    }
}

private val DIALOG_WIDTH = 440.dp
private val DIALOG_PADDING = 16.dp
private val SECTION_SPACING = 8.dp
private val CLOSE_ICON_SIZE = 14.dp
private val CLOSE_STROKE = 2.dp
private const val CONTENT_WEIGHT = 1f
