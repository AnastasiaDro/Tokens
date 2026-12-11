package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.snapping.SnapLayoutInfoProvider
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import tokens.shared.generated.resources.*
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun IosCountDialog(
    initialCount: Int,
    tokens: TokenBoardRepository,
    scope: CoroutineScope,
    dismiss: () -> Unit,
) {
    var draft by remember(initialCount) { mutableIntStateOf(initialCount) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = { if (!saving) dismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.padding(horizontal = DIALOG_OUTER_PADDING).widthIn(max = DIALOG_MAX_WIDTH)
                .fillMaxWidth(),
            shape = RoundedCornerShape(DIALOG_CORNER_RADIUS),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = DIALOG_ELEVATION,
        ) {
            Column(
                modifier = Modifier.padding(DIALOG_CONTENT_PADDING),
                verticalArrangement = Arrangement.spacedBy(DIALOG_ITEM_SPACING),
            ) {
                Text(stringResource(Res.string.tokens_count), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DIALOG_ROW_SPACING),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TokenCountWheel(draft, !saving, { draft = it })
                    QuickCountSelection(draft, !saving, { draft = it }, Modifier.weight(CONTENT_WEIGHT))
                }
                if (failed) {
                    Text(stringResource(Res.string.save_error),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    DialogAction(stringResource(Res.string.cancel), !saving, dismiss)
                    DialogAction("OK", !saving) {
                        saving = true
                        failed = false
                        scope.launch {
                            try {
                                tokens.resize(draft)
                                dismiss()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                failed = true
                            } finally {
                                saving = false
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TokenCountWheel(
    selectedCount: Int,
    enabled: Boolean,
    onCountChange: (Int) -> Unit,
) {
    val pageCount = MAX_TOKEN_COUNT - MIN_TOKEN_COUNT + RANGE_INCLUSIVE_ITEM_COUNT
    val initialPage = (selectedCount - MIN_TOKEN_COUNT).coerceIn(FIRST_PAGE, pageCount - RANGE_INCLUSIVE_ITEM_COUNT)
    val pagerState = rememberPagerState(initialPage = initialPage) { pageCount }
    val scope = rememberCoroutineScope()
    var synchronizedCount by remember { mutableIntStateOf(selectedCount) }

    LaunchedEffect(selectedCount) {
        synchronizedCount = selectedCount
        val targetPage = selectedCount - MIN_TOKEN_COUNT
        if (pagerState.currentPage != targetPage) pagerState.animateScrollToPage(targetPage)
    }
    LaunchedEffect(pagerState, enabled) {
        snapshotFlow { pagerState.settledPage }.distinctUntilChanged().collect { page ->
            val count = page + MIN_TOKEN_COUNT
            if (enabled && count != synchronizedCount) {
                synchronizedCount = count
                onCountChange(count)
            }
        }
    }

    VerticalPager(
        state = pagerState,
        modifier = Modifier.size(width = WHEEL_WIDTH, height = WHEEL_HEIGHT)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = selectedCount.toFloat(),
                    range = MIN_TOKEN_COUNT.toFloat()..MAX_TOKEN_COUNT.toFloat(),
                    steps = (MAX_TOKEN_COUNT - MIN_TOKEN_COUNT - RANGE_INCLUSIVE_ITEM_COUNT).coerceAtLeast(NO_STEPS),
                )
                if (!enabled) disabled()
                setProgress { requestedValue ->
                    if (!enabled) false else {
                        val requestedCount = requestedValue.roundToInt().coerceIn(MIN_TOKEN_COUNT, MAX_TOKEN_COUNT)
                        synchronizedCount = requestedCount
                        onCountChange(requestedCount)
                        scope.launch { pagerState.animateScrollToPage(requestedCount - MIN_TOKEN_COUNT) }
                        true
                    }
                }
            }.testTag(IOS_COUNT_WHEEL_TAG),
        pageSize = PageSize.Fixed(WHEEL_ITEM_HEIGHT),
        contentPadding = PaddingValues(vertical = WHEEL_ITEM_HEIGHT),
        flingBehavior = rememberCountWheelFlingBehavior(pagerState),
        userScrollEnabled = enabled,
    ) { page ->
        val count = page + MIN_TOKEN_COUNT
        val selected = page == pagerState.currentPage
        Box(
            modifier = Modifier.fillMaxWidth().height(WHEEL_ITEM_HEIGHT)
                .padding(horizontal = WHEEL_ITEM_HORIZONTAL_PADDING),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = MaterialTheme.shapes.medium,
                color = if (selected) SharedTokensColors.WarmActionContainer else Color.Transparent,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = count.toString(),
                        modifier = if (selected) Modifier.testTag(IOS_COUNT_VALUE_TAG) else Modifier,
                        color = if (selected) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = if (selected) SELECTED_COUNT_TEXT_SIZE else NEIGHBOR_COUNT_TEXT_SIZE,
                        lineHeight = if (selected) SELECTED_COUNT_LINE_HEIGHT else NEIGHBOR_COUNT_LINE_HEIGHT,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberCountWheelFlingBehavior(pagerState: PagerState): TargetedFlingBehavior {
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(MAX_PAGES_PER_FLING),
    )
    val nearestNumberSnap = rememberSnapFlingBehavior(remember(pagerState) {
        object : SnapLayoutInfoProvider {
            override fun calculateApproachOffset(velocity: Float, decayOffset: Float) = NO_SNAP_APPROACH_PX

            override fun calculateSnapOffset(velocity: Float): Float =
                -pagerState.currentPageOffsetFraction * (pagerState.layoutInfo.pageSize + pagerState.layoutInfo.pageSpacing)
        }
    })
    val flingThresholdPx = with(LocalDensity.current) { WHEEL_FLING_THRESHOLD.toPx() }
    return remember(flingBehavior, nearestNumberSnap, flingThresholdPx) {
        object : TargetedFlingBehavior {
            override suspend fun ScrollScope.performFling(
                initialVelocity: Float,
                onRemainingDistanceUpdated: (Float) -> Unit,
            ): Float {
                val behavior = if (abs(initialVelocity) < flingThresholdPx) nearestNumberSnap else flingBehavior
                return with(behavior) { performFling(initialVelocity, onRemainingDistanceUpdated) }
            }
        }
    }
}

@Composable
private fun QuickCountSelection(
    selectedCount: Int,
    enabled: Boolean,
    onCountChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(stringResource(Res.string.quick_selection), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().padding(top = QUICK_SELECTION_TOP_PADDING),
            horizontalArrangement = Arrangement.SpaceBetween) {
            TOKEN_COUNT_PRESETS.forEach { count ->
                CountPreset(count, selectedCount == count, enabled) { onCountChange(count) }
            }
        }
        Text(stringResource(Res.string.count_range, MIN_TOKEN_COUNT, MAX_TOKEN_COUNT),
            modifier = Modifier.padding(top = QUICK_SELECTION_CAPTION_PADDING),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CountPreset(count: Int, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.height(PRESET_HEIGHT).widthIn(min = PRESET_MIN_WIDTH)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(PRESET_CORNER_RADIUS),
        color = if (selected) MaterialTheme.colorScheme.primary else SharedTokensColors.WarmActionContainer,
    ) {
        Box(Modifier.padding(horizontal = PRESET_HORIZONTAL_PADDING), contentAlignment = Alignment.Center) {
            Text(count.toString(),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DialogAction(text: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(text,
            color = if (enabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ACTION_ALPHA),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium)
    }
}

internal const val IOS_COUNT_VALUE_TAG = "ios-count-value"
internal const val IOS_COUNT_WHEEL_TAG = "ios-count-wheel"
private const val PRESET_ONE = 1
private const val PRESET_FIVE = 5
private const val PRESET_TEN = 10
private const val PRESET_FIFTEEN = 15
private const val PRESET_TWENTY = 20
private val TOKEN_COUNT_PRESETS = listOf(PRESET_ONE, PRESET_FIVE, PRESET_TEN, PRESET_FIFTEEN, PRESET_TWENTY)
private val DIALOG_OUTER_PADDING = 16.dp
private val DIALOG_MAX_WIDTH = 364.dp
private val DIALOG_CONTENT_PADDING = 16.dp
private val DIALOG_ELEVATION = 8.dp
private val DIALOG_CORNER_RADIUS = 24.dp
private val DIALOG_ITEM_SPACING = 8.dp
private val DIALOG_ROW_SPACING = 16.dp
private const val CONTENT_WEIGHT = 1f
private val WHEEL_WIDTH = 96.dp
private val WHEEL_HEIGHT = 132.dp
private val WHEEL_ITEM_HEIGHT = 44.dp
private val WHEEL_ITEM_HORIZONTAL_PADDING = 4.dp
private val SELECTED_COUNT_TEXT_SIZE = 34.sp
private val SELECTED_COUNT_LINE_HEIGHT = 40.sp
private val NEIGHBOR_COUNT_TEXT_SIZE = 20.sp
private val NEIGHBOR_COUNT_LINE_HEIGHT = 24.sp
private val QUICK_SELECTION_TOP_PADDING = 8.dp
private val QUICK_SELECTION_CAPTION_PADDING = 8.dp
private val PRESET_HEIGHT = 38.dp
private val PRESET_MIN_WIDTH = 38.dp
private val PRESET_HORIZONTAL_PADDING = 12.dp
private val PRESET_CORNER_RADIUS = 12.dp
private val WHEEL_FLING_THRESHOLD = 400.dp
private const val FIRST_PAGE = 0
private const val NO_STEPS = 0
private const val RANGE_INCLUSIVE_ITEM_COUNT = 1
private const val MAX_PAGES_PER_FLING = 1
private const val NO_SNAP_APPROACH_PX = 0f
private const val DISABLED_ACTION_ALPHA = 0.38f
