package presentation.tokens_screen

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cerebus.tokens.kmp.spike.SharedTokensColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import presentation.state.SaveState
import kotlin.math.abs
import kotlin.math.roundToInt

data class CountDialogText(
    val title: String,
    val quickSelection: String,
    val range: String,
    val saveError: String,
    val cancel: String,
    val confirm: String,
)

@Composable
fun SharedCountDialog(
    state: SelectTokensNumberUiState,
    onAction: (SelectTokensNumberAction) -> Unit,
    text: CountDialogText,
    modifier: Modifier = Modifier,
    wheelTag: String = COUNT_WHEEL_TAG,
    valueTag: String = COUNT_VALUE_TAG,
) {
    val selectedCount = state.count ?: state.minimum
    val onCountChange: (Int) -> Unit = { onAction(SelectTokensNumberAction.Select(it)) }
    Surface(
        modifier = modifier.widthIn(max = DIALOG_MAX_WIDTH_DP.dp).fillMaxWidth(),
        shape = RoundedCornerShape(DIALOG_CORNER_RADIUS_DP.dp),
        color = MaterialTheme.colorScheme.background,
        tonalElevation = DIALOG_ELEVATION_DP.dp,
    ) {
        Column(
            modifier = Modifier.padding(DIALOG_CONTENT_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(DIALOG_ITEM_SPACING_DP.dp),
        ) {
            Text(
                text = text.title,
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DIALOG_ROW_SPACING_DP.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TokenCountWheel(
                    selectedCount = selectedCount,
                    minimum = state.minimum,
                    maximum = state.maximum,
                    enabled = state.editable,
                    onCountChange = onCountChange,
                    wheelTag = wheelTag,
                    valueTag = valueTag,
                )
                QuickCountSelection(
                    selectedCount = selectedCount,
                    enabled = state.editable,
                    onCountChange = onCountChange,
                    range = state.minimum..state.maximum,
                    text = text,
                    modifier = Modifier.weight(DIALOG_CONTENT_WEIGHT),
                )
            }
            if (state.save == SaveState.ERROR || state.reserveErrorSpace) {
                val errorModifier = if (state.save == SaveState.ERROR) Modifier else {
                    Modifier.alpha(HIDDEN_ERROR_ALPHA).clearAndSetSemantics {}
                }
                Text(
                    text = text.saveError,
                    modifier = errorModifier,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                DialogAction(
                    text = text.cancel,
                    enabled = state.editable,
                    onClick = { onAction(SelectTokensNumberAction.Cancel) },
                )
                DialogAction(
                    text = text.confirm,
                    enabled = state.editable,
                    onClick = { onAction(SelectTokensNumberAction.Confirm) },
                )
            }
        }
    }
}

@Composable
private fun TokenCountWheel(
    selectedCount: Int,
    minimum: Int,
    maximum: Int,
    enabled: Boolean,
    onCountChange: (Int) -> Unit,
    wheelTag: String,
    valueTag: String,
) {
    val pageCount = maximum - minimum + RANGE_INCLUSIVE_ITEM_COUNT
    val targetPage = selectedCount - minimum
    val initialPage = targetPage.coerceIn(FIRST_PAGE, pageCount - RANGE_INCLUSIVE_ITEM_COUNT)
    val pagerState = rememberPagerState(initialPage = initialPage) { pageCount }
    val currentOnCountChange by rememberUpdatedState(onCountChange)

    LaunchedEffect(pagerState, selectedCount, minimum, enabled) {
        // Start observing only after alignment, so a preset or SetProgress cannot emit intermediate pages.
        if (pagerState.currentPage != targetPage || pagerState.isScrollInProgress) {
            coroutineScope { launch { pagerState.animateScrollToPage(targetPage) }.join() }
        }
        if (enabled) {
            snapshotFlow { pagerState.settledPage.takeUnless { pagerState.isScrollInProgress } }
                .filterNotNull()
                .collect { page ->
                    val count = page + minimum
                    if (count != selectedCount) currentOnCountChange(count)
                }
        }
    }

    VerticalPager(
        state = pagerState,
        modifier = Modifier
            .size(width = WHEEL_WIDTH_DP.dp, height = WHEEL_HEIGHT_DP.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = selectedCount.toFloat(),
                    range = minimum.toFloat()..maximum.toFloat(),
                    steps = (maximum - minimum - RANGE_INCLUSIVE_ITEM_COUNT).coerceAtLeast(NO_STEPS),
                )
                if (!enabled) disabled()
                setProgress { requestedValue ->
                    if (!enabled) {
                        false
                    } else {
                        val requestedCount = requestedValue.roundToInt().coerceIn(minimum, maximum)
                        onCountChange(requestedCount)
                        true
                    }
                }
            }
            .testTag(wheelTag),
        pageSize = PageSize.Fixed(WHEEL_ITEM_HEIGHT_DP.dp),
        contentPadding = PaddingValues(vertical = WHEEL_ITEM_HEIGHT_DP.dp),
        flingBehavior = rememberCountWheelFlingBehavior(pagerState),
        userScrollEnabled = enabled,
    ) { page ->
        val count = page + minimum
        val selected = page == pagerState.currentPage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WHEEL_ITEM_HEIGHT_DP.dp)
                .padding(horizontal = WHEEL_ITEM_HORIZONTAL_PADDING_DP.dp),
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
                        modifier = if (selected) Modifier.testTag(valueTag) else Modifier,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontSize = if (selected) SELECTED_COUNT_TEXT_SIZE_SP.sp else NEIGHBOR_COUNT_TEXT_SIZE_SP.sp,
                        lineHeight = if (selected) SELECTED_COUNT_LINE_HEIGHT_SP.sp else NEIGHBOR_COUNT_LINE_HEIGHT_SP.sp,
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

            // Match the highlighted page using its actual position, not the gesture distance
            // (which also includes touch slop and can send Pager's default snap one page back).
            override fun calculateSnapOffset(velocity: Float): Float =
                -pagerState.currentPageOffsetFraction * (pagerState.layoutInfo.pageSize + pagerState.layoutInfo.pageSpacing)
        }
    })
    val flingThresholdPx = with(LocalDensity.current) { WHEEL_FLING_THRESHOLD_DP.dp.toPx() }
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
    range: IntRange,
    text: CountDialogText,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = text.quickSelection,
            style = MaterialTheme.typography.titleSmall,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = QUICK_SELECTION_TOP_PADDING_DP.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TOKEN_COUNT_PRESETS.filter { it in range }.forEach { count ->
                CountPreset(
                    count = count,
                    selected = selectedCount == count,
                    enabled = enabled,
                    onClick = { onCountChange(count) },
                )
            }
        }
        Text(
            text = text.range,
            modifier = Modifier.padding(top = QUICK_SELECTION_CAPTION_PADDING_DP.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun CountPreset(
    count: Int,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .height(PRESET_HEIGHT_DP.dp)
            .widthIn(min = PRESET_MIN_WIDTH_DP.dp)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .testTag(countPresetTag(count)),
        shape = RoundedCornerShape(PRESET_CORNER_RADIUS_DP.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else SharedTokensColors.WarmActionContainer,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = PRESET_HORIZONTAL_PADDING_DP.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = count.toString(),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun DialogAction(text: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(
            text = text,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(
                alpha = DISABLED_ACTION_ALPHA,
            ),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

const val COUNT_VALUE_TAG = "tokens-count-value"
const val COUNT_WHEEL_TAG = "tokens-count-wheel"
fun countPresetTag(count: Int) = "tokens-count-preset-$count"

private val TOKEN_COUNT_PRESETS = listOf(
    PRESET_ONE,
    PRESET_FIVE,
    PRESET_TEN,
    PRESET_FIFTEEN,
    PRESET_TWENTY,
)

private const val PRESET_ONE = 1
private const val PRESET_FIVE = 5
private const val PRESET_TEN = 10
private const val PRESET_FIFTEEN = 15
private const val PRESET_TWENTY = 20
private const val DIALOG_MAX_WIDTH_DP = 364
private const val DIALOG_CONTENT_PADDING_DP = 16
private const val DIALOG_ITEM_SPACING_DP = 8
private const val DIALOG_ROW_SPACING_DP = 16
private const val DIALOG_ELEVATION_DP = 8
private const val DIALOG_CORNER_RADIUS_DP = 24
private const val DIALOG_CONTENT_WEIGHT = 1f
private const val WHEEL_WIDTH_DP = 96
private const val WHEEL_HEIGHT_DP = 132
private const val WHEEL_ITEM_HEIGHT_DP = 44
private const val WHEEL_ITEM_HORIZONTAL_PADDING_DP = 4
private const val SELECTED_COUNT_TEXT_SIZE_SP = 34
private const val SELECTED_COUNT_LINE_HEIGHT_SP = 40
private const val NEIGHBOR_COUNT_TEXT_SIZE_SP = 20
private const val NEIGHBOR_COUNT_LINE_HEIGHT_SP = 24
private const val QUICK_SELECTION_TOP_PADDING_DP = 8
private const val QUICK_SELECTION_CAPTION_PADDING_DP = 8
private const val PRESET_HEIGHT_DP = 38
private const val PRESET_MIN_WIDTH_DP = 38
private const val PRESET_HORIZONTAL_PADDING_DP = 12
private const val PRESET_CORNER_RADIUS_DP = 12
private const val FIRST_PAGE = 0
private const val NO_STEPS = 0
private const val RANGE_INCLUSIVE_ITEM_COUNT = 1
private const val MAX_PAGES_PER_FLING = 1
// Match Compose's distinction between a slow release and a directional fling.
private const val WHEEL_FLING_THRESHOLD_DP = 400
private const val NO_SNAP_APPROACH_PX = 0f
private const val DISABLED_ACTION_ALPHA = 0.38f
private const val HIDDEN_ERROR_ALPHA = 0f
