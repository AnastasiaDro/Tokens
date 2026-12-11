package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import domain.models.TokenColorSettings
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import tokens.shared.generated.resources.*
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
internal fun IosColorDialog(tokens: TokenBoardRepository, dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf<TokenColorSettings?>(null) }
    var draft by remember { mutableStateOf<Int?>(null) }
    var readFailed by remember { mutableStateOf(false) }
    var writeFailed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var readAttempt by remember { mutableIntStateOf(INITIAL_READ_ATTEMPT) }

    LaunchedEffect(tokens, readAttempt) {
        readFailed = false
        try {
            tokens.colorSettings.collect {
                settings = it
                if (draft == null) draft = it.color
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            readFailed = true
        }
    }

    val editable = settings != null && draft != null && !readFailed && !saving
    Dialog(onDismissRequest = { if (!saving) dismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val dialogHeight = minOf(maxHeight, DIALOG_MAX_HEIGHT) * DIALOG_SIZE_FRACTION
            val dialogMaxWidth = if (maxHeight < COMPACT_HEIGHT_THRESHOLD) COMPACT_DIALOG_MAX_WIDTH
                else DIALOG_MAX_WIDTH
            val dialogWidth = minOf(maxWidth, dialogMaxWidth) * DIALOG_SIZE_FRACTION
            val twoColumns = dialogWidth >= TWO_COLUMN_MIN_WIDTH
            Surface(
                modifier = Modifier.widthIn(max = dialogMaxWidth).fillMaxWidth(DIALOG_SIZE_FRACTION)
                    .height(dialogHeight)
                    .testTag(IOS_COLOR_DIALOG_TAG),
                shape = RoundedCornerShape(DIALOG_CORNER_RADIUS),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(Modifier.padding(DIALOG_PADDING),
                    verticalArrangement = Arrangement.spacedBy(CONTROL_SPACING)) {
                    Text(stringResource(Res.string.color_title), style = MaterialTheme.typography.titleMedium)
                    if (draft != null && settings != null && !readFailed) {
                        if (twoColumns) {
                            Row(Modifier.weight(CONTENT_WEIGHT),
                                horizontalArrangement = Arrangement.spacedBy(DIALOG_PADDING)) {
                                Box(Modifier.weight(CONTENT_WEIGHT).fillMaxSize(),
                                    contentAlignment = Alignment.Center) {
                                    ColorWheel(requireNotNull(draft), editable, { draft = it },
                                        Modifier.size(WHEEL_SIZE))
                                }
                                Column(Modifier.weight(CONTENT_WEIGHT).verticalScroll(rememberScrollState())) {
                                    ColorControls(requireNotNull(draft), requireNotNull(settings), editable,
                                        { draft = it }, writeFailed)
                                }
                            }
                        } else {
                            Column(Modifier.weight(CONTENT_WEIGHT).verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                ColorWheel(requireNotNull(draft), editable, { draft = it },
                                    Modifier.size(COMPACT_WHEEL_SIZE))
                                ColorControls(requireNotNull(draft), requireNotNull(settings), editable,
                                    { draft = it }, writeFailed)
                            }
                        }
                    } else {
                        Box(Modifier.weight(CONTENT_WEIGHT), contentAlignment = Alignment.Center) {
                            if (readFailed) {
                                TextButton(onClick = { readAttempt++ }) {
                                    Text(stringResource(Res.string.colors_read_retry))
                                }
                            } else Text(stringResource(Res.string.colors_loading))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = dismiss, enabled = !saving) {
                            Text(stringResource(Res.string.cancel))
                        }
                        Button(onClick = {
                            val selectedColor = draft ?: return@Button
                            saving = true
                            writeFailed = false
                            scope.launch {
                                try {
                                    tokens.setColor(selectedColor)
                                    dismiss()
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    writeFailed = true
                                } finally {
                                    saving = false
                                }
                            }
                        }, enabled = editable) { Text(stringResource(Res.string.select)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorWheel(color: Int, enabled: Boolean, onColorChange: (Int) -> Unit, modifier: Modifier) {
    val hsv = remember(color) { colorToHsv(color) }
    val pointerModifier = if (enabled) Modifier
        .pointerInput(hsv.value) {
            detectTapGestures { onColorChange(colorAt(it, size.width.toFloat(), size.height.toFloat(), hsv.value)) }
        }
        .pointerInput(hsv.value) {
            detectDragGestures(
                onDragStart = { onColorChange(colorAt(it, size.width.toFloat(), size.height.toFloat(), hsv.value)) },
                onDrag = { change, _ ->
                    onColorChange(colorAt(change.position, size.width.toFloat(), size.height.toFloat(), hsv.value))
                    change.consume()
                },
            )
        } else Modifier
    Canvas(modifier.then(pointerModifier).testTag(IOS_COLOR_WHEEL_TAG)) {
        val radius = size.minDimension / RADIUS_DIVISOR
        drawCircle(brush = Brush.sweepGradient(WHEEL_COLORS), radius = radius)
        drawCircle(brush = Brush.radialGradient(
            colors = listOf(Color.White, Color.Transparent),
            center = center,
            radius = radius,
        ), radius = radius)
        val radians = hsv.hue * PI.toFloat() / HALF_TURN_DEGREES
        val marker = Offset(
            center.x + cos(radians) * hsv.saturation * radius,
            center.y + sin(radians) * hsv.saturation * radius,
        )
        val markerRadius = MARKER_RADIUS.dp.toPx()
        drawCircle(Color.White, radius = markerRadius, center = marker)
        drawCircle(Color(color), radius = markerRadius - MARKER_BORDER.dp.toPx(), center = marker)
    }
}

@Composable
private fun ColorControls(
    color: Int,
    settings: TokenColorSettings,
    enabled: Boolean,
    onColorChange: (Int) -> Unit,
    writeFailed: Boolean,
) {
    val hsv = remember(color) { colorToHsv(color) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CONTROL_SPACING)) {
        Text(stringResource(Res.string.brightness), style = MaterialTheme.typography.titleSmall)
        Slider(value = hsv.value, onValueChange = {
            onColorChange(Color.hsv(hsv.hue, hsv.saturation, it).toArgb())
        }, enabled = enabled, modifier = Modifier.testTag(IOS_COLOR_BRIGHTNESS_TAG))
        Text(stringResource(Res.string.recent_colors), style = MaterialTheme.typography.titleSmall)
        if (settings.recentColors.isEmpty()) {
            Text(stringResource(Res.string.no_recent_colors), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else ColorSwatches(settings.recentColors, color, enabled, onColorChange)
        Text(stringResource(Res.string.quick_selection), style = MaterialTheme.typography.titleSmall)
        ColorSwatches(QUICK_COLORS, color, enabled, onColorChange)
        if (writeFailed) Text(stringResource(Res.string.save_error),
            color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun ColorSwatches(colors: List<Int>, selectedColor: Int, enabled: Boolean, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        colors.forEach { color ->
            Surface(
                modifier = Modifier.size(SWATCH_TOUCH_TARGET)
                    .selectable(selected = selectedColor == color, enabled = enabled,
                        role = Role.RadioButton, onClick = { onSelect(color) }),
                shape = CircleShape,
                color = Color(color),
                border = BorderStroke(SWATCH_BORDER,
                    if (selectedColor == color) Color.White else MaterialTheme.colorScheme.outlineVariant),
            ) {}
        }
    }
}

private data class Hsv(val hue: Float, val saturation: Float, val value: Float)

private fun colorToHsv(argb: Int): Hsv {
    val color = Color(argb)
    val red = color.red
    val green = color.green
    val blue = color.blue
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val delta = max - min
    val hue = when {
        delta == ZERO -> ZERO
        max == red -> ((green - blue) / delta) % HUE_SECTOR_COUNT
        max == green -> (blue - red) / delta + GREEN_SECTOR_OFFSET
        else -> (red - green) / delta + BLUE_SECTOR_OFFSET
    } * HUE_SECTOR_DEGREES
    return Hsv(
        hue = if (hue < ZERO) hue + FULL_TURN_DEGREES else hue,
        saturation = if (max == ZERO) ZERO else delta / max,
        value = max,
    )
}

private fun colorAt(point: Offset, width: Float, height: Float, value: Float): Int {
    val radius = minOf(width, height) / RADIUS_DIVISOR
    val dx = point.x - width / RADIUS_DIVISOR
    val dy = point.y - height / RADIUS_DIVISOR
    val hue = ((atan2(dy, dx) * HALF_TURN_DEGREES / PI.toFloat()) + FULL_TURN_DEGREES) % FULL_TURN_DEGREES
    val saturation = (hypot(dx, dy) / radius).coerceIn(ZERO, ONE)
    return Color.hsv(hue, saturation, value).toArgb()
}

internal const val IOS_COLOR_DIALOG_TAG = "ios-color-dialog"
internal const val IOS_COLOR_WHEEL_TAG = "ios-color-wheel"
internal const val IOS_COLOR_BRIGHTNESS_TAG = "ios-color-brightness"
private const val INITIAL_READ_ATTEMPT = 0
private const val CONTENT_WEIGHT = 1f
private const val DIALOG_SIZE_FRACTION = 0.95f
private const val RADIUS_DIVISOR = 2f
private const val ZERO = 0f
private const val ONE = 1f
private const val HUE_SECTOR_COUNT = 6f
private const val HUE_SECTOR_DEGREES = 60f
private const val GREEN_SECTOR_OFFSET = 2f
private const val BLUE_SECTOR_OFFSET = 4f
private const val HALF_TURN_DEGREES = 180f
private const val FULL_TURN_DEGREES = 360f
private val DIALOG_MAX_HEIGHT = 440.dp
private val DIALOG_MAX_WIDTH = 720.dp
private val COMPACT_DIALOG_MAX_WIDTH = 600.dp
private val COMPACT_HEIGHT_THRESHOLD = 480.dp
private val DIALOG_CORNER_RADIUS = 24.dp
private val DIALOG_PADDING = 12.dp
private val CONTROL_SPACING = 8.dp
private val TWO_COLUMN_MIN_WIDTH = 520.dp
private val WHEEL_SIZE = 220.dp
private val COMPACT_WHEEL_SIZE = 180.dp
private val SWATCH_TOUCH_TARGET = 32.dp
private val SWATCH_BORDER = 2.dp
private const val MARKER_RADIUS = 12
private const val MARKER_BORDER = 2
private val WHEEL_COLORS = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan,
    Color.Blue, Color.Magenta, Color.Red)
private val QUICK_COLORS = listOf(Color.Red, Color(ORANGE_ARGB), Color.Yellow,
    Color.Green, Color.Blue, Color(VIOLET_ARGB)).map(Color::toArgb)
private const val ORANGE_ARGB = 0xFFFF9800
private const val VIOLET_ARGB = 0xFF673AB7
