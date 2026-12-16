package com.cerebus.tokens.kmp.ios

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import presentation.settings_screen.ColorAction
import presentation.settings_screen.ColorUiState
import presentation.settings_screen.ColorDialogAppearance
import presentation.settings_screen.colorDialogText
import presentation.settings_screen.ColorPickerSlots
import presentation.settings_screen.ColorPreview
import presentation.settings_screen.SharedColorDialog

@Composable
internal fun IosColorDialog(state: ColorUiState, onAction: (ColorAction) -> Unit) {
    val text = colorDialogText(ColorDialogAppearance.Ios)
    IosSettingsModal(onDismiss = { onAction(ColorAction.Cancel) }) {
        SharedColorDialog(
            state, onAction,
            text = text,
            appearance = ColorDialogAppearance.Ios,
            dialogTag = IOS_COLOR_DIALOG_TAG,
            panelModifier = Modifier.pointerInput(Unit) { detectTapGestures { /* Keep taps inside. */ } },
        ) { pickerState, onSelect ->
            IosColorPicker(requireNotNull(pickerState.color), pickerState.editable, onSelect,
                text.palette, text.brightness, text.preview)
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
