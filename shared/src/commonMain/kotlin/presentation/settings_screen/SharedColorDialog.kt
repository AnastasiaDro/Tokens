package presentation.settings_screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import domain.models.MAX_RECENT_COLORS
import presentation.state.SaveState

data class ColorDialogText(
    val title: String,
    val brightness: String,
    val palette: String,
    val preview: String,
    val historyTitle: String,
    val emptyHistory: String,
    val presetsTitle: String,
    val readRetry: String,
    val saveError: String,
    val cancel: String,
    val confirm: String,
    val close: String? = null,
    val loading: String? = null,
)

data class ColorPickerSlots(
    val wheel: @Composable (Modifier) -> Unit,
    val brightness: @Composable (Modifier) -> Unit,
)

enum class ColorDialogAppearance { Android, Ios }

@Composable
fun SharedColorDialog(
    state: ColorUiState,
    onAction: (ColorAction) -> Unit,
    text: ColorDialogText,
    appearance: ColorDialogAppearance,
    modifier: Modifier = Modifier,
    dialogTag: String = COLOR_DIALOG_TAG,
    panelModifier: Modifier = Modifier,
    picker: @Composable (ColorUiState, (Int) -> Unit) -> ColorPickerSlots,
) {
    val android = appearance == ColorDialogAppearance.Android
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val widthLimit = if (!android && maxHeight < IOS_COMPACT_HEIGHT_THRESHOLD) {
            IOS_COMPACT_DIALOG_MAX_WIDTH
        } else DIALOG_MAX_WIDTH
        val heightLimit = minOf(maxHeight, DIALOG_MAX_HEIGHT) * DIALOG_SIZE_FRACTION
        val dialogWidth = minOf(maxWidth, widthLimit) * DIALOG_SIZE_FRACTION
        Surface(
            modifier = panelModifier.widthIn(max = widthLimit).fillMaxWidth(DIALOG_SIZE_FRACTION)
                .then(if (android) Modifier.heightIn(max = heightLimit) else Modifier.height(heightLimit))
                .testTag(dialogTag),
            shape = if (android) MaterialTheme.shapes.extraLarge else RoundedCornerShape(IOS_DIALOG_CORNER_RADIUS),
            color = if (android) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background,
        ) {
            Column(
                Modifier.padding(horizontal = DIALOG_PADDING, vertical = if (android) SPACING else DIALOG_PADDING),
                verticalArrangement = Arrangement.spacedBy(if (android) NO_SPACING else SPACING),
            ) {
                ColorDialogHeader(text, state.cancellable) { onAction(ColorAction.Cancel) }
                val actions: @Composable () -> Unit = { ColorDialogActions(state, text, android, onAction) }
                if (state.color != null && !state.loading && !state.readError) {
                    ColorPickerBody(
                        state, onAction, text, android, dialogWidth >= TWO_COLUMN_MIN_WIDTH, picker, actions,
                        Modifier.weight(CONTENT_WEIGHT),
                    )
                    if (!android) actions()
                } else {
                    val alignment = if (android) Alignment.TopStart else Alignment.Center
                    val body = Modifier.weight(CONTENT_WEIGHT).fillMaxWidth()
                    Box(if (android) body.verticalScroll(rememberScrollState()) else body,
                        contentAlignment = alignment) {
                        if (state.readError) {
                            TextButton(onClick = { onAction(ColorAction.RetryRead) }, enabled = state.cancellable,
                                modifier = Modifier.testTag(COLOR_READ_RETRY_TAG)) {
                                if (android) Text(text.readRetry, color = MaterialTheme.colorScheme.error)
                                else Text(text.readRetry)
                            }
                        } else text.loading?.let { Text(it) }
                    }
                    actions()
                }
            }
        }
    }
}

@Composable
private fun ColorDialogHeader(text: ColorDialogText, cancellable: Boolean, onCancel: () -> Unit) {
    val close = text.close
    if (close == null) {
        Text(text.title, Modifier.testTag(COLOR_TITLE_TAG), style = MaterialTheme.typography.titleMedium)
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text.title, Modifier.weight(CONTENT_WEIGHT).testTag(COLOR_TITLE_TAG), style = MaterialTheme.typography.titleLarge)
        val iconColor = MaterialTheme.colorScheme.onSurfaceVariant
        IconButton(onClick = onCancel, enabled = cancellable,
            modifier = Modifier.size(HEADER_ACTION_SIZE).testTag(COLOR_CLOSE_TAG)) {
            Canvas(Modifier.size(CLOSE_ICON_SIZE).semantics { contentDescription = close }) {
                val start = size.width * CLOSE_ICON_INSET
                val end = size.width - start
                val stroke = CLOSE_ICON_STROKE.toPx()
                drawLine(iconColor, Offset(start, start), Offset(end, end), stroke, StrokeCap.Round)
                drawLine(iconColor, Offset(start, end), Offset(end, start), stroke, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun ColorPickerBody(
    state: ColorUiState,
    onAction: (ColorAction) -> Unit,
    text: ColorDialogText,
    android: Boolean,
    iosTwoColumns: Boolean,
    picker: @Composable (ColorUiState, (Int) -> Unit) -> ColorPickerSlots,
    actions: @Composable () -> Unit,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = if (android) maxWidth >= TWO_COLUMN_MIN_WIDTH else iosTwoColumns
        val compactWheelSize = if (android) {
            minOf(maxWidth, ANDROID_COMPACT_WHEEL_LIMIT) * PALETTE_SIZE_FRACTION
        } else IOS_COMPACT_WHEEL_SIZE
        // Recreate the controller with the current draft when the wheel changes size or layout.
        // On iOS the wheel follows state directly and keeps its hue through a layout change.
        key(android && wide, if (android) maxWidth else null, if (android) maxHeight else null) {
            val slots = picker(state) { onAction(ColorAction.Select(it)) }
            val controls: @Composable () -> Unit = { ColorControls(state, text, slots, android, onAction) }
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(DIALOG_PADDING)) {
                    BoxWithConstraints(
                        Modifier.weight(if (android) ANDROID_PALETTE_WEIGHT else CONTENT_WEIGHT).fillMaxHeight(),
                        contentAlignment = if (android) Alignment.CenterStart else Alignment.Center,
                    ) {
                        val wheelSize = if (android) minOf(maxWidth, maxHeight) * PALETTE_SIZE_FRACTION else IOS_WHEEL_SIZE
                        slots.wheel(Modifier.size(wheelSize))
                    }
                    Column(Modifier.weight(CONTENT_WEIGHT).fillMaxHeight()) {
                        Column(Modifier.weight(CONTENT_WEIGHT).verticalScroll(rememberScrollState())) { controls() }
                        if (android) actions()
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.weight(CONTENT_WEIGHT).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (android) SPACING else NO_SPACING),
                    ) {
                        slots.wheel(Modifier.size(compactWheelSize))
                        controls()
                    }
                    if (android) actions()
                }
            }
        }
    }
}

@Composable
private fun ColorControls(
    state: ColorUiState,
    text: ColorDialogText,
    slots: ColorPickerSlots,
    android: Boolean,
    onAction: (ColorAction) -> Unit,
) {
    val recent = state.recentColors.distinct().take(MAX_RECENT_COLORS)
    val labelSpacing = Arrangement.spacedBy(if (android) NO_SPACING else SPACING)
    val onSelect: (Int) -> Unit = { onAction(ColorAction.Select(it)) }
    Column(Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (android) ANDROID_GROUP_SPACING else SPACING)) {
        Column(verticalArrangement = labelSpacing) {
            Text(text.brightness, style = MaterialTheme.typography.titleSmall)
            slots.brightness(Modifier.fillMaxWidth())
        }
        Column(verticalArrangement = labelSpacing) {
            Text(text.historyTitle, style = MaterialTheme.typography.titleSmall)
            if (recent.isEmpty()) {
                Text(text.emptyHistory, Modifier.testTag(COLOR_EMPTY_HISTORY_TAG)
                    .then(if (android) Modifier.heightIn(min = SWATCH_TOUCH_TARGET) else Modifier),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else ColorSwatches(recent, state, RECENT_COLOR_SWATCHES_TAG, android, onSelect)
        }
        Column(verticalArrangement = labelSpacing) {
            Text(text.presetsTitle, style = MaterialTheme.typography.titleSmall)
            ColorSwatches(QUICK_COLORS, state, QUICK_COLOR_SWATCHES_TAG, android, onSelect)
        }
        if (state.save == SaveState.ERROR || state.reserveErrorSpace) {
            val errorModifier = if (state.save == SaveState.ERROR) Modifier else {
                Modifier.alpha(HIDDEN_ERROR_ALPHA).clearAndSetSemantics {}
            }
            Text(text.saveError, modifier = errorModifier, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ColorSwatches(colors: List<Int>, state: ColorUiState, tag: String, android: Boolean, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().testTag(tag).selectableGroup(),
        horizontalArrangement = if (android) Arrangement.Start else Arrangement.SpaceBetween,
    ) {
        colors.forEachIndexed { index, color ->
            val selected = color == state.color
            val hitTarget = if (android) Modifier.weight(CONTENT_WEIGHT).height(SWATCH_TOUCH_TARGET) else {
                Modifier.size(SWATCH_TOUCH_TARGET)
            }
            Box(
                modifier = hitTarget.testTag(swatchTag(tag, index))
                    .selectable(selected, enabled = state.editable, role = Role.RadioButton, onClick = { onSelect(color) })
                    .semantics { contentDescription = colorHex(color) },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.size(if (android) ANDROID_SWATCH_SIZE else SWATCH_TOUCH_TARGET).then(
                        if (android && selected) Modifier.shadow(
                            elevation = SELECTED_SWATCH_SHADOW, shape = CircleShape, clip = false,
                            ambientColor = Color.Gray, spotColor = Color.Gray,
                        ) else Modifier,
                    ),
                    shape = CircleShape,
                    color = Color(color),
                    border = if (selected) BorderStroke(SELECTED_BORDER, Color.White) else {
                        BorderStroke(if (android) ANDROID_UNSELECTED_BORDER else SELECTED_BORDER,
                            MaterialTheme.colorScheme.outlineVariant)
                    },
                ) {}
            }
        }
        if (android) repeat(MAX_RECENT_COLORS - colors.size) { Spacer(Modifier.weight(CONTENT_WEIGHT)) }
    }
}

@Composable
private fun ColorDialogActions(state: ColorUiState, text: ColorDialogText, android: Boolean, onAction: (ColorAction) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().testTag(COLOR_ACTIONS_TAG),
        horizontalArrangement = Arrangement.spacedBy(if (android) SPACING else NO_SPACING, Alignment.End),
    ) {
        TextButton(onClick = { onAction(ColorAction.Cancel) }, enabled = state.cancellable) { Text(text.cancel) }
        Button(onClick = { onAction(ColorAction.Confirm) }, enabled = state.editable,
            modifier = Modifier.testTag(COLOR_CONFIRM_TAG)) { Text(text.confirm) }
    }
}

const val COLOR_READ_RETRY_TAG = "color-read-retry"
const val COLOR_EMPTY_HISTORY_TAG = "color-empty-history"
const val COLOR_DIALOG_TAG = "color-dialog"
const val COLOR_TITLE_TAG = "color-title"
const val COLOR_ACTIONS_TAG = "color-actions"
const val COLOR_CLOSE_TAG = "color-close"
const val COLOR_CONFIRM_TAG = "color-confirm"
const val QUICK_COLOR_SWATCHES_TAG = "quick-color-swatches"
const val RECENT_COLOR_SWATCHES_TAG = "recent-color-swatches"
fun quickColorTag(index: Int) = swatchTag(QUICK_COLOR_SWATCHES_TAG, index)
fun recentColorTag(index: Int) = swatchTag(RECENT_COLOR_SWATCHES_TAG, index)
private fun swatchTag(group: String, index: Int) = "$group-$index"
fun colorHex(color: Int) = "#" + color.toUInt().toString(HEX_RADIX).uppercase()

private val QUICK_COLORS = listOf(Color.Red, Color(ORANGE_COLOR), Color.Yellow, Color.Green, Color.Blue, Color(VIOLET_COLOR))
    .map(Color::toArgb)
private val DIALOG_MAX_WIDTH = 720.dp
private val DIALOG_MAX_HEIGHT = 440.dp
private val DIALOG_PADDING = 12.dp
private val IOS_COMPACT_DIALOG_MAX_WIDTH = 600.dp
private val IOS_COMPACT_HEIGHT_THRESHOLD = 480.dp
private val IOS_DIALOG_CORNER_RADIUS = 24.dp
private val SPACING = 8.dp
private val NO_SPACING = 0.dp
private val TWO_COLUMN_MIN_WIDTH = 520.dp
private val ANDROID_COMPACT_WHEEL_LIMIT = 220.dp
private val IOS_WHEEL_SIZE = 220.dp
private val IOS_COMPACT_WHEEL_SIZE = 180.dp
private val HEADER_ACTION_SIZE = 40.dp
private val CLOSE_ICON_SIZE = 24.dp
private val CLOSE_ICON_STROKE = 2.dp
private val ANDROID_SWATCH_SIZE = 28.dp
private val SWATCH_TOUCH_TARGET = 32.dp
private val ANDROID_GROUP_SPACING = 3.dp
private val SELECTED_BORDER = 2.dp
private val SELECTED_SWATCH_SHADOW = 2.dp
private val ANDROID_UNSELECTED_BORDER = 1.dp
private const val DIALOG_SIZE_FRACTION = 0.95f
private const val PALETTE_SIZE_FRACTION = 0.95f
private const val CLOSE_ICON_INSET = 0.2f
private const val ANDROID_PALETTE_WEIGHT = 0.75f
private const val CONTENT_WEIGHT = 1f
private const val HIDDEN_ERROR_ALPHA = 0f
private const val HEX_RADIX = 16
private const val ORANGE_COLOR = 0xFFFF9800
private const val VIOLET_COLOR = 0xFF673AB7
