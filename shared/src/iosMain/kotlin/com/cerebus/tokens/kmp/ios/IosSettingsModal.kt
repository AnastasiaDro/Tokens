package com.cerebus.tokens.kmp.ios

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlin.math.abs

@Composable
internal fun IosSettingsModal(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val cancel by rememberUpdatedState(onDismiss)
    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    val swipe = remember { BackSwipe() }
    LaunchedEffect(backState) {
        snapshotFlow { backState.transitionState }.collect { transition ->
            if (transition is NavigationEventTransitionState.InProgress) {
                swipe.progress = transition.latestEvent.progress
            }
        }
    }
    NavigationBackHandler(
        state = backState,
        onBackCancelled = { swipe.progress = NO_SWIPE_PROGRESS },
    ) {
        if (swipe.progress >= BACK_SWIPE_FRACTION) cancel()
        swipe.progress = NO_SWIPE_PROGRESS
    }
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = DIALOG_SCRIM_ALPHA)),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.matchParentSize().pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                var moved = false
                do {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    val drag = change.position - down.position
                    moved = moved || drag.getDistance() >= viewConfiguration.touchSlop
                    change.consume()
                    if (!change.pressed) {
                        val tap = !moved && change.uptimeMillis - down.uptimeMillis < TAP_MAX_MILLIS
                        val back = down.position.x <= BACK_SWIPE_EDGE_WIDTH.toPx() &&
                            drag.x >= size.width * BACK_SWIPE_FRACTION && drag.x > abs(drag.y)
                        if (tap || back) cancel()
                        break
                    }
                } while (true)
            }
        })
        content()
    }
}

private val BACK_SWIPE_EDGE_WIDTH = 16.dp
private const val DIALOG_SCRIM_ALPHA = 0.32f
private const val NO_SWIPE_PROGRESS = 0f
private const val BACK_SWIPE_FRACTION = 0.25f
private const val TAP_MAX_MILLIS = 300L

private class BackSwipe {
    var progress = NO_SWIPE_PROGRESS
}
