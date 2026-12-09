package com.cerebus.tokens.kmp.spike

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import presentation.tokens_screen.WinEffectsState
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun IosWinCelebration(state: WinEffectsState, modifier: Modifier = Modifier) {
    if (!state.isAnimationRunning) return
    key(state.celebrationId) {
        Box(modifier.testTag(IOS_CELEBRATION_TAG)) {
            Firework(LEFT_X, LOWER_Y, FIRST_DELAY_MS)
            Firework(RIGHT_X, LOWER_Y, SECOND_DELAY_MS)
            Firework(CENTER_X, CENTER_Y, THIRD_DELAY_MS)
        }
    }
}

@Composable
private fun Firework(xFraction: Float, yFraction: Float, startDelayMillis: Long) {
    val progress = remember { Animatable(START_PROGRESS) }
    LaunchedEffect(Unit) {
        delay(startDelayMillis)
        progress.animateTo(END_PROGRESS, tween(BURST_DURATION_MS, easing = LinearOutSlowInEasing))
    }
    Canvas(Modifier.fillMaxSize()) {
        val fraction = progress.value
        if (fraction <= START_PROGRESS || fraction >= END_PROGRESS) return@Canvas
        val center = Offset(size.width * xFraction, size.height * yFraction)
        val radius = size.minDimension * BURST_RADIUS_FRACTION * fraction
        val opacity = END_PROGRESS - fraction
        repeat(PARTICLE_COUNT) { index ->
            val angle = FULL_CIRCLE_RADIANS * index / PARTICLE_COUNT
            val direction = Offset(cos(angle), sin(angle))
            val color = PARTICLE_COLORS[index % PARTICLE_COLORS.size]
            drawLine(
                color = color,
                start = center + direction * radius * TRAIL_START_FRACTION,
                end = center + direction * radius,
                strokeWidth = TRAIL_WIDTH.toPx(),
                alpha = opacity,
            )
            drawCircle(color, radius = SPARK_RADIUS.toPx(),
                center = center + direction * radius, alpha = opacity)
        }
    }
}

internal const val IOS_CELEBRATION_TAG = "ios-win-celebration"
private const val PARTICLE_COUNT = 24
private const val BURST_DURATION_MS = 1400
private const val FIRST_DELAY_MS = 0L
private const val SECOND_DELAY_MS = 450L
private const val THIRD_DELAY_MS = 900L
private const val START_PROGRESS = 0f
private const val END_PROGRESS = 1f
private const val FULL_CIRCLE_RADIANS = 6.2831855f
private const val BURST_RADIUS_FRACTION = 0.38f
private const val TRAIL_START_FRACTION = 0.7f
private const val LEFT_X = 0.22f
private const val RIGHT_X = 0.78f
private const val CENTER_X = 0.5f
private const val LOWER_Y = 0.65f
private const val CENTER_Y = 0.45f
private const val GOLD_ARGB = 0xFFFFC247
private const val ORANGE_ARGB = 0xFFFF6B35
private const val PINK_ARGB = 0xFFFF5DB1
private const val BLUE_ARGB = 0xFF5CC8FF
private val TRAIL_WIDTH = 3.dp
private val SPARK_RADIUS = 4.dp
private val PARTICLE_COLORS = listOf(Color(GOLD_ARGB), Color(ORANGE_ARGB), Color(PINK_ARGB), Color(BLUE_ARGB))
