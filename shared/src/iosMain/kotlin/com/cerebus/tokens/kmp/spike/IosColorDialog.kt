package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.DialogProperties
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import org.jetbrains.compose.resources.stringResource
import presentation.settings_screen.ColorAction
import presentation.settings_screen.ColorDialogAppearance
import presentation.settings_screen.ColorDialogRoute
import presentation.settings_screen.ColorDialogText
import presentation.settings_screen.ColorPickerSlots
import presentation.settings_screen.ColorPreview
import presentation.settings_screen.SelectColorViewModel
import presentation.settings_screen.SharedColorDialog
import tokens.shared.generated.resources.*

internal val IosColorDialogProperties = DialogProperties(
    dismissOnBackPress = false,
    dismissOnClickOutside = false,
    usePlatformDefaultWidth = false,
)

@Composable
internal fun IosColorDialog(viewModel: SelectColorViewModel, closeDialog: () -> Unit) {
    ColorDialogRoute(viewModel, closeDialog) { state, onAction ->
        val cancel by rememberUpdatedState { onAction(ColorAction.Cancel) }
        NavigationBackHandler(state = rememberNavigationEventState(NavigationEventInfo.None)) { cancel() }
        val paletteDescription = stringResource(Res.string.color_palette)
        val previewDescription = stringResource(Res.string.selected_color_preview)
        val brightness = stringResource(Res.string.brightness)
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { cancel() } },
            contentAlignment = Alignment.Center,
        ) {
            SharedColorDialog(
                state, onAction,
                text = ColorDialogText(
                    title = stringResource(Res.string.color_title),
                    brightness = brightness,
                    historyTitle = stringResource(Res.string.recent_colors),
                    emptyHistory = stringResource(Res.string.no_recent_colors),
                    presetsTitle = stringResource(Res.string.quick_selection),
                    readRetry = stringResource(Res.string.colors_read_retry),
                    saveError = stringResource(Res.string.save_error),
                    cancel = stringResource(Res.string.cancel),
                    confirm = stringResource(Res.string.select),
                    loading = stringResource(Res.string.colors_loading),
                ),
                appearance = ColorDialogAppearance.Ios,
                dialogTag = IOS_COLOR_DIALOG_TAG,
                panelModifier = Modifier.pointerInput(Unit) { detectTapGestures { /* Keep taps inside. */ } },
            ) { pickerState, onSelect ->
                IosColorPicker(requireNotNull(pickerState.color), pickerState.editable, onSelect,
                    paletteDescription, brightness, previewDescription)
            }
        }
    }
}

@Composable
private fun IosColorPicker(
    color: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    paletteDescription: String,
    brightnessDescription: String,
    previewDescription: String,
): ColorPickerSlots {
    // At zero brightness ARGB contains no hue. Keep the wheel position for the next slider edit.
    var wheelHsv by remember { mutableStateOf(IosColorHsv.fromArgb(color)) }
    val displayed = if (wheelHsv.toArgb() == color) wheelHsv else IosColorHsv.fromArgb(color)
    SideEffect { wheelHsv = displayed }

    val edit: ((IosColorHsv) -> IosColorHsv) -> Unit = { change ->
        val selection = change(wheelHsv)
        wheelHsv = selection
        onSelect(selection.toArgb())
    }
    return ColorPickerSlots(
        wheel = { modifier ->
            IosColorWheel(color, displayed, enabled, paletteDescription, previewDescription, modifier) { point, size ->
                edit { it.atWheelPoint(point, size) }
            }
        },
        brightness = { modifier ->
            Slider(
                value = displayed.brightness,
                onValueChange = { value -> edit { it.copy(brightness = value) } },
                enabled = enabled,
                modifier = modifier.testTag(IOS_COLOR_BRIGHTNESS_TAG)
                    .semantics { contentDescription = brightnessDescription },
            )
        },
    )
}

@Composable
private fun IosColorWheel(
    color: Int,
    hsv: IosColorHsv,
    enabled: Boolean,
    description: String,
    previewDescription: String,
    modifier: Modifier,
    onSelectAt: (Offset, Size) -> Unit,
) {
    val selectAt by rememberUpdatedState(onSelectAt)
    val wheelInput = if (enabled) Modifier
        .pointerInput(Unit) {
            detectTapGestures { selectAt(it, Size(size.width.toFloat(), size.height.toFloat())) }
        }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { selectAt(it, Size(size.width.toFloat(), size.height.toFloat())) },
                onDrag = { change, _ ->
                    selectAt(change.position, Size(size.width.toFloat(), size.height.toFloat()))
                    change.consume()
                },
            )
        } else Modifier
    BoxWithConstraints(modifier.then(wheelInput).testTag(IOS_COLOR_WHEEL_TAG).semantics {
        contentDescription = description
        if (!enabled) disabled()
    }) {
        Canvas(Modifier.matchParentSize()) {
            val radius = size.minDimension / WHEEL_DIAMETER_DIVISOR
            drawCircle(brush = Brush.sweepGradient(WHEEL_COLORS), radius = radius)
            drawCircle(brush = Brush.radialGradient(
                colors = listOf(Color.White, Color.Transparent),
                center = center,
                radius = radius,
            ), radius = radius)
        }
        ColorPreview(color, previewDescription, IOS_COLOR_PREVIEW_TAG) {
            hsv.markerPosition(Size(maxWidth.toPx(), maxHeight.toPx()))
        }
    }
}

internal const val IOS_COLOR_DIALOG_TAG = "ios-color-dialog"
internal const val IOS_COLOR_WHEEL_TAG = "ios-color-wheel"
internal const val IOS_COLOR_BRIGHTNESS_TAG = "ios-color-brightness"
internal const val IOS_COLOR_PREVIEW_TAG = "ios-color-preview"
private val WHEEL_COLORS = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan,
    Color.Blue, Color.Magenta, Color.Red)
