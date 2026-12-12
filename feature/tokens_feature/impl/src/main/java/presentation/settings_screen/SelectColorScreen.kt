package presentation.settings_screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.cerebus.tokens.feature.tokens_feature.R
import com.github.skydoves.colorpicker.compose.BrightnessSlider
import com.github.skydoves.colorpicker.compose.ColorPickerController
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import com.cerebus.tokens.core.ui.R as CoreR

@Composable
internal fun SelectColorScreen(state: ColorUiState, onAction: (ColorAction) -> Unit, modifier: Modifier = Modifier) {
    val brightness = stringResource(R.string.color_brightness)
    val wheelDescription = stringResource(R.string.color_palette)
    val previewDescription = stringResource(R.string.selected_color_preview)
    SharedColorDialog(
        state, onAction,
        text = ColorDialogText(
            title = stringResource(R.string.select_color),
            brightness = brightness,
            historyTitle = stringResource(R.string.recent_colors),
            emptyHistory = stringResource(R.string.no_recent_colors),
            presetsTitle = stringResource(R.string.quick_color_selection),
            readRetry = stringResource(CoreR.string.storage_read_error),
            saveError = stringResource(CoreR.string.storage_save_error),
            cancel = stringResource(CoreR.string.cancel),
            confirm = stringResource(R.string.select_button_text),
            close = stringResource(R.string.close_color_dialog),
        ),
        appearance = ColorDialogAppearance.Android,
        modifier = modifier.safeDrawingPadding(),
    ) { pickerState, onSelect ->
        AndroidColorPicker(pickerState, onSelect, wheelDescription, brightness, previewDescription)
    }
}

@Composable
private fun AndroidColorPicker(
    state: ColorUiState,
    onColorChange: (Int) -> Unit,
    wheelDescription: String,
    brightnessDescription: String,
    previewDescription: String,
): ColorPickerSlots {
    val color = requireNotNull(state.color)
    val controller = rememberColorPickerController()
    val initialColor = remember { Color(color) }
    var controllerColor by remember { mutableIntStateOf(color) }
    val currentColor by rememberUpdatedState(color)
    val currentOnColorChange by rememberUpdatedState(onColorChange)
    val editable by rememberUpdatedState(state.editable)

    LaunchedEffect(color) {
        if (controllerColor != color) {
            // Presets and history provide exact ARGB. This update only positions the controls.
            controller.selectByColor(Color(color), fromUser = false)
            controllerColor = color
        }
    }

    return ColorPickerSlots(
        wheel = { modifier ->
            BlockPickerInput(state.editable, modifier) {
                HsvColorPicker(
                    modifier = Modifier.fillMaxSize().testTag(COLOR_PICKER_TAG).semantics {
                        contentDescription = wheelDescription
                        if (!state.editable) disabled()
                    },
                    controller = controller,
                    initialColor = initialColor,
                    drawDefaultWheelIndicator = false,
                    onColorChanged = { envelope ->
                        if (editable && envelope.fromUser) {
                            val selected = envelope.color.copy(alpha = Color(currentColor).alpha).toArgb()
                            controllerColor = selected
                            currentOnColorChange(selected)
                        }
                    },
                )
                SelectedColorIndicator(color, controller, previewDescription)
            }
        },
        brightness = { modifier ->
            BlockPickerInput(state.editable, modifier.height(COLOR_CONTROL_HEIGHT_DP.dp)) {
                BrightnessSlider(
                    modifier = Modifier.fillMaxSize().testTag(COLOR_BRIGHTNESS_TAG).semantics {
                        contentDescription = brightnessDescription
                        if (!state.editable) disabled()
                    },
                    controller = controller,
                    initialColor = initialColor,
                    borderSize = NO_SLIDER_BORDER_DP.dp,
                    borderRadius = SLIDER_CORNER_RADIUS_DP.dp,
                    wheelImageBitmap = brightnessMarker(color),
                )
            }
        },
    )
}

@Composable
private fun brightnessMarker(color: Int): ImageBitmap {
    val density = LocalDensity.current
    val sizePx = with(density) { MARKER_SIZE_DP.dp.roundToPx() }
    val borderPx = with(density) { MARKER_BORDER_DP.dp.toPx() }
    return remember(color, sizePx, borderPx) {
        ImageBitmap(sizePx, sizePx).also { bitmap ->
            val canvas = GraphicsCanvas(bitmap)
            val radius = sizePx / MARKER_DIAMETER_DIVISOR
            val center = Offset(radius, radius)
            canvas.drawCircle(center, radius, Paint().apply { this.color = Color.White })
            canvas.drawCircle(center, radius - borderPx, Paint().apply { this.color = Color(color) })
        }
    }
}

@Composable
private fun BlockPickerInput(enabled: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    // Semantics.disabled alone does not stop the library's pointer handlers.
    Box(modifier) {
        content()
        if (!enabled) {
            Box(Modifier.matchParentSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            })
        }
    }
}

@Composable
private fun SelectedColorIndicator(color: Int, controller: ColorPickerController, description: String) {
    Canvas(
        modifier = Modifier.absoluteOffset {
            val radius = MARKER_RADIUS_DP.dp.toPx()
            val point = controller.selectedPoint.value
            IntOffset((point.x - radius).roundToInt(), (point.y - radius).roundToInt())
        }.size(MARKER_SIZE_DP.dp).testTag(COLOR_PREVIEW_TAG).semantics {
            contentDescription = description
            stateDescription = colorHex(color)
        },
    ) {
        drawCircle(Color.White)
        drawCircle(Color(color), radius = (MARKER_RADIUS_DP - MARKER_BORDER_DP).dp.toPx())
    }
}

internal const val COLOR_PICKER_TAG = "color-picker"
internal const val COLOR_PREVIEW_TAG = "color-preview"
internal const val COLOR_BRIGHTNESS_TAG = "color-brightness"
private const val MARKER_SIZE_DP = 24
private const val MARKER_RADIUS_DP = 12
private const val MARKER_BORDER_DP = 2
private const val MARKER_DIAMETER_DIVISOR = 2f
private const val COLOR_CONTROL_HEIGHT_DP = 32
private const val NO_SLIDER_BORDER_DP = 0
private const val SLIDER_CORNER_RADIUS_DP = 6
