package presentation.tokens_screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import presentation.state.TokenShape
import presentation.state.TokenState

/** Platform resources are supplied by the screen; token state remains the single source of truth. */
@Composable
fun SharedToken(
    state: TokenState,
    onClick: () -> Unit,
    baseColor: Color,
    diameter: Dp,
    minimumTouchTarget: Dp,
    description: String,
    checkedDescription: String,
    uncheckedDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = remember { Animatable(DEFAULT_SCALE) }
    LaunchedEffect(interactionSource) {
        var increase: Job? = null
        var decrease: Job? = null
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    decrease?.cancel()
                    increase?.cancel()
                    increase = launch {
                        scale.animateTo(PRESSED_SCALE,
                            tween(PRESS_ANIMATION_DURATION_MILLIS, easing = LinearOutSlowInEasing))
                    }
                }
                is PressInteraction.Release -> {
                    val pendingIncrease = increase
                    decrease = launch {
                        pendingIncrease?.join()
                        scale.animateTo(DEFAULT_SCALE, tween(RELEASE_ANIMATION_DURATION_MILLIS))
                    }
                }
                is PressInteraction.Cancel -> {
                    increase?.cancel()
                    decrease?.cancel()
                    decrease = launch {
                        scale.animateTo(DEFAULT_SCALE, tween(RELEASE_ANIMATION_DURATION_MILLIS))
                    }
                }
            }
        }
    }
    Box(
        modifier = modifier.sizeIn(minWidth = minimumTouchTarget, minHeight = minimumTouchTarget)
            .semantics {
                contentDescription = description
                stateDescription = if (state.checked) checkedDescription else uncheckedDescription
            }
            .toggleable(value = state.checked, enabled = enabled, role = Role.Checkbox,
                interactionSource = interactionSource, indication = null,
                onValueChange = { onClick() }),
        propagateMinConstraints = true,
    ) {
        Canvas(Modifier.size(diameter).graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }) {
            when (state.shape) {
                TokenShape.CIRCLE -> drawCircle(color = if (state.checked) Color(state.color) else baseColor)
            }
        }
    }
}

@Composable
fun SharedTokenBoard(
    tokens: List<TokenState>,
    enabled: Boolean,
    onTokenClick: (String) -> Unit,
    onClear: () -> Unit,
    baseColor: Color,
    preferredDiameter: Dp,
    preferredGap: Dp,
    minimumTouchTarget: Dp,
    description: String,
    checkedDescription: String,
    uncheckedDescription: String,
    modifier: Modifier = Modifier,
    plannedGeometry: TokenBoardGeometry? = null,
    wideLayout: Boolean = false,
) {
    val currentClear = rememberUpdatedState(onClear)
    Layout(
        modifier = modifier.clipToBounds().testTag(SHARED_TOKEN_BOARD_TAG).pointerInput(enabled) {
            if (!enabled) return@pointerInput
            var drag = NO_DRAG
            detectHorizontalDragGestures(
                onDragStart = { drag = NO_DRAG },
                onHorizontalDrag = { _, amount -> drag += amount },
                onDragEnd = { if (drag < -size.width / CLEAR_SWIPE_DIVISOR) currentClear.value() },
                onDragCancel = { drag = NO_DRAG },
            )
        },
        content = {
            tokens.forEach { token ->
                key(token.id) {
                    SharedToken(token, { onTokenClick(token.id) }, baseColor, preferredDiameter,
                        minimumTouchTarget, description, checkedDescription, uncheckedDescription,
                        Modifier.testTag(sharedTokenTag(token.id)), enabled)
                }
            }
        },
    ) { measurables, constraints ->
        val geometry = plannedGeometry ?: calculateTokenBoardGeometry(constraints.maxWidth, constraints.maxHeight,
            tokens.size, preferredDiameter.roundToPx(), preferredGap.roundToPx(),
            minimumTouchTarget.roundToPx(), wideLayout)
        val children = measurables.map { it.measure(Constraints.fixed(geometry.diameter, geometry.diameter)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            children.forEachIndexed { index, child ->
                val row = index / geometry.columns
                val column = index % geometry.columns
                val itemsInRow = minOf(geometry.columns, children.size - row * geometry.columns)
                val x = (constraints.maxWidth - geometry.rowWidth(itemsInRow)) / CENTER_DIVISOR +
                    column * (geometry.diameter + geometry.horizontalGap)
                val y = (constraints.maxHeight - geometry.height) / CENTER_DIVISOR +
                    row * (geometry.diameter + geometry.gap)
                child.placeRelative(x, y)
            }
        }
    }
}

fun sharedTokenTag(id: String) = "board-token-$id"
const val SHARED_TOKEN_BOARD_TAG = "token-board"
private const val DEFAULT_SCALE = 1f
private const val PRESSED_SCALE = 1.08f
private const val PRESS_ANIMATION_DURATION_MILLIS = 100
private const val RELEASE_ANIMATION_DURATION_MILLIS = 180
private const val NO_DRAG = 0f
private const val CLEAR_SWIPE_DIVISOR = 3f
private const val CENTER_DIVISOR = 2
