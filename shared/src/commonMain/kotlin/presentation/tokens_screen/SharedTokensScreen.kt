package presentation.tokens_screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import presentation.isTabletBoardWindow
import presentation.state.StorageFailure

data class TokensScreenText(
    val loading: String,
    val readRetry: String,
    val writeRetry: String,
    val token: String,
    val checked: String,
    val unchecked: String,
    val selectCount: String,
    val clear: String,
    val settings: String,
    val photo: String,
)

enum class TokensScreenAppearance { Android, Ios }

@Composable
fun SharedTokensScreen(
    state: TokensUiState,
    onAction: (TokensAction) -> Unit,
    text: TokensScreenText,
    appearance: TokensScreenAppearance,
    baseColor: Color,
    tokenDiameter: Dp,
    menuPopupTag: String,
    modifier: Modifier = Modifier,
    safeDrawingInsets: WindowInsets = WindowInsets.safeDrawing,
    menuButton: @Composable (openMenu: () -> Unit) -> Unit,
    photoPreview: @Composable (uri: String?, onClick: () -> Unit, modifier: Modifier) -> Unit,
) {
    val android = appearance == TokensScreenAppearance.Android
    val enabled = !state.loading && state.board != null && !state.readFailure
    val showPhoto = state.reinforcement?.enabled == true
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(safeDrawingInsets)) {
            val windowWidth = maxWidth
            val landscape = windowWidth > maxHeight
            val tablet = isTabletBoardWindow(windowWidth, maxHeight)
            val androidLandscapeTablet = android && landscape && tablet
            val statusMaxHeight = maxHeight / STATUS_HEIGHT_DIVISOR
            val content = if (android && !androidLandscapeTablet) {
                val designInsets = WindowInsets(left = SCREEN_PADDING, right = SCREEN_PADDING)
                // Align the photo to the visible menu dots, keeping the touch target free.
                val menuEndInset = MENU_TOUCH_TARGET / CENTER_DIVISOR - ANDROID_MENU_DOT_RADIUS
                val menuInsets = if (LocalLayoutDirection.current == LayoutDirection.Ltr) WindowInsets(right = menuEndInset)
                else WindowInsets(left = menuEndInset)
                val safeContent = if (landscape && showPhoto) safeDrawingInsets.add(menuInsets) else safeDrawingInsets
                Modifier.windowInsetsPadding(safeContent.union(designInsets))
            } else Modifier.padding(SCREEN_PADDING)
            Column(Modifier.fillMaxSize().then(content)) {
                if (state.loading || state.error != null) {
                    val statusModifier = if (android) Modifier.padding(end = MENU_TOUCH_TARGET + TOKEN_GAP) else Modifier
                    TextButton(
                        onClick = { onAction(TokensAction.RetryClicked) },
                        enabled = state.error != null && !state.saving,
                        modifier = statusModifier.heightIn(max = statusMaxHeight).verticalScroll(rememberScrollState()),
                    ) {
                        Text(when (state.error) {
                            StorageFailure.READ -> text.readRetry
                            StorageFailure.WRITE -> text.writeRetry
                            null -> text.loading
                        })
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(BOARD_WEIGHT)) {
                    val density = LocalDensity.current
                    val wideLayout = windowWidth >= ANDROID_WIDE_WIDTH && maxHeight >= ANDROID_WIDE_HEIGHT
                    val photoLimit = if (android && landscape) minOf(PHOTO_MAX_SIZE,
                        (maxHeight - MENU_TOUCH_TARGET * CENTER_DIVISOR).coerceAtLeast(NO_SIZE.dp))
                    else PHOTO_MAX_SIZE
                    fun planForWidth(width: Int) = with(density) {
                        val count = state.board?.count ?: NO_SIZE
                        val height = maxHeight.roundToPx()
                        if (!android) return@with planIosBoard(width, height, count, tokenDiameter, showPhoto,
                            tablet, windowBoardWidth = maxWidth.roundToPx())
                        if (androidLandscapeTablet) return@with planTabletBoard(width, height, count, showPhoto,
                            portrait = false)
                        boardContentGeometry(
                            width, height, count,
                            tokenDiameter.roundToPx(), TOKEN_GAP.roundToPx(), MINIMUM_TOUCH_TARGET.roundToPx(),
                            wideLayout, showPhoto, photoLimit.roundToPx(),
                            largePortraitLayout = windowWidth >= ANDROID_TABLET_WIDTH && maxHeight > windowWidth,
                        )
                    }
                    val widthPx = with(density) { maxWidth.roundToPx() }
                    val heightPx = with(density) { maxHeight.roundToPx() }
                    val fullPlan = planForWidth(widthPx)
                    val menuSizePx = with(density) { MENU_TOUCH_TARGET.roundToPx() }
                    // Overlay the menu if the corner is free, otherwise reserve a side strip.
                    val contentWidth = if (fullPlan.overlapsTopEndControl(widthPx, heightPx, menuSizePx)) {
                        (maxWidth - MENU_TOUCH_TARGET - TOKEN_GAP).coerceAtLeast(NO_SIZE.dp)
                    } else maxWidth
                    val plan = if (contentWidth == maxWidth) fullPlan else planForWidth(with(density) { contentWidth.roundToPx() })
                    Box(Modifier.width(contentWidth).fillMaxHeight()) {
                        SharedTokenBoard(
                            tokens = state.board?.tokens.orEmpty(),
                            enabled = enabled,
                            onTokenClick = { onAction(TokensAction.TokenClicked(it)) },
                            onClear = { onAction(TokensAction.ClearClicked) },
                            baseColor = baseColor,
                            preferredDiameter = tokenDiameter,
                            preferredGap = TOKEN_GAP,
                            minimumTouchTarget = MINIMUM_TOUCH_TARGET,
                            description = text.token,
                            checkedDescription = text.checked,
                            uncheckedDescription = text.unchecked,
                            modifier = with(density) {
                                Modifier.offset { IntOffset(plan.boardLeft, plan.boardTop) }
                                    .size(plan.boardWidth.toDp(), plan.boardHeight.toDp())
                            },
                            plannedGeometry = plan.tokens,
                        )
                        if (plan.photoSize > NO_SIZE) {
                            val position = when {
                                plan.photoLeft != null -> Modifier.align(Alignment.TopStart)
                                    .offset { IntOffset(plan.photoLeft, requireNotNull(plan.photoTop)) }
                                plan.photoTop != null -> Modifier.align(Alignment.TopCenter)
                                    .offset(y = with(density) { plan.photoTop.toDp() })
                                plan.photoBelow -> Modifier.align(Alignment.BottomCenter)
                                else -> Modifier.align(Alignment.CenterEnd)
                            }
                            photoPreview(state.reinforcement?.photoUri, { onAction(TokensAction.PhotoClicked) },
                                position.size(with(density) { plan.photoSize.toDp() }))
                        }
                    }
                }
            }
        }
        val menuInset = Modifier.align(Alignment.TopEnd).windowInsetsPadding(safeDrawingInsets)
        val menuPosition = if (android) menuInset else menuInset.padding(SCREEN_PADDING)
        SharedTokensMenu(enabled, showPhoto, text, appearance, menuPopupTag, onAction, menuPosition, menuButton)
    }
}

internal fun Density.planIosBoard(
    width: Int,
    height: Int,
    count: Int,
    tokenDiameter: Dp,
    showPhoto: Boolean,
    tabletLayout: Boolean,
    windowBoardWidth: Int = width,
): BoardContentGeometry {
    val diameter = tokenDiameter.roundToPx()
    val gap = TOKEN_GAP.roundToPx()
    val minimum = MINIMUM_TOUCH_TARGET.roundToPx()
    if (tabletLayout) {
        return planTabletBoard(width, height, count, showPhoto, portrait = height > width)
    }
    val wideLayout = windowBoardWidth >= IOS_WIDE_WIDTH.roundToPx() && height >= IOS_WIDE_HEIGHT.roundToPx()
    return boardContentGeometry(width, height, count, diameter, gap, minimum, wideLayout, showPhoto,
        PHOTO_MAX_SIZE.roundToPx())
}

private fun Density.planTabletBoard(
    width: Int,
    height: Int,
    count: Int,
    showPhoto: Boolean,
    portrait: Boolean,
): BoardContentGeometry {
    val limit = if (portrait) IOS_TABLET_PORTRAIT_PHOTO_LIMIT else TABLET_LANDSCAPE_PHOTO_LIMIT
    return tabletBoardContentGeometry(width, height, count, TABLET_TOKEN_DIAMETER.roundToPx(),
        TABLET_TOKEN_GAP.roundToPx(), MINIMUM_TOUCH_TARGET.roundToPx(), showPhoto,
        limit.roundToPx(), TABLET_PHOTO_GAP.roundToPx(), SCREEN_PADDING.roundToPx(), portrait = portrait,
        portraitHorizontalGap = IOS_TABLET_PORTRAIT_HORIZONTAL_GAP.roundToPx(),
        portraitShift = IOS_TABLET_PORTRAIT_SHIFT.roundToPx())
}

private val SCREEN_PADDING = 16.dp
private val ANDROID_MENU_DOT_RADIUS = 2.dp
private val TOKEN_GAP = 8.dp
private val MINIMUM_TOUCH_TARGET = 48.dp
internal val MENU_TOUCH_TARGET = 48.dp
private val PHOTO_MAX_SIZE = 150.dp
private val ANDROID_TABLET_WIDTH = 600.dp
private val ANDROID_WIDE_WIDTH = 840.dp
private val ANDROID_WIDE_HEIGHT = 480.dp
private val IOS_WIDE_WIDTH = 600.dp
private val IOS_WIDE_HEIGHT = 400.dp
private val TABLET_TOKEN_DIAMETER = 96.dp
private val TABLET_TOKEN_GAP = 14.dp
private val IOS_TABLET_PORTRAIT_HORIZONTAL_GAP = 40.dp
private val IOS_TABLET_PORTRAIT_SHIFT = 28.dp
private val IOS_TABLET_PORTRAIT_PHOTO_LIMIT = 400.dp
private val TABLET_LANDSCAPE_PHOTO_LIMIT = 450.dp
private val TABLET_PHOTO_GAP = 28.dp
private const val NO_SIZE = 0
private const val BOARD_WEIGHT = 1f
private const val CENTER_DIVISOR = 2
private const val STATUS_HEIGHT_DIVISOR = 4
