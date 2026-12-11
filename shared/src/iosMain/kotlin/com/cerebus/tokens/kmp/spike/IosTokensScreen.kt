package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.jetbrains.compose.resources.stringResource
import presentation.state.StorageFailure
import presentation.tokens_screen.SharedTokenBoard
import presentation.tokens_screen.TokensCommand
import presentation.tokens_screen.TokensController
import presentation.tokens_screen.WinEffectsState
import tokens.shared.generated.resources.Res
import tokens.shared.generated.resources.board_menu
import tokens.shared.generated.resources.clear_tokens
import tokens.shared.generated.resources.reinforcement_photo
import tokens.shared.generated.resources.save_retry
import tokens.shared.generated.resources.settings_title
import tokens.shared.generated.resources.token_checked
import tokens.shared.generated.resources.token_description
import tokens.shared.generated.resources.token_unchecked
import tokens.shared.generated.resources.tokens_count
import tokens.shared.generated.resources.tokens_loading
import tokens.shared.generated.resources.tokens_read_retry

@Composable
internal fun IosTokensScreen(
    controller: TokensController,
    sound: IosWinSoundPlayer,
) {
    val state by controller.state.collectAsState()
    val board = state.board
    val ready = !state.loading && board != null && state.error != StorageFailure.READ
    val showPhoto = state.reinforcement?.enabled == true
    val tokenDescription = stringResource(Res.string.token_description)
    val checkedDescription = stringResource(Res.string.token_checked)
    val uncheckedDescription = stringResource(Res.string.token_unchecked)
    val photoDescription = stringResource(Res.string.reinforcement_photo)
    val effects = state.effects
    var lastCelebration by remember { mutableLongStateOf(WinEffectsState.NO_CELEBRATION_ID) }
    LaunchedEffect(effects.celebrationId, effects.isSoundPlaying) {
        if (effects.celebrationId != lastCelebration) {
            lastCelebration = effects.celebrationId
            if (effects.isSoundPlaying) sound.play()
        }
        if (!effects.isSoundPlaying) sound.stop()
    }
    DisposableEffect(sound) { onDispose { sound.stop() } }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(SCREEN_PADDING)) {
            if (state.loading || state.error != null) {
                TextButton(onClick = { controller.onAction(TokensCommand.RetryClicked) },
                    enabled = state.error != null && !state.saving) {
                    Text(when (state.error) {
                        StorageFailure.READ -> stringResource(Res.string.tokens_read_retry)
                        StorageFailure.WRITE -> stringResource(Res.string.save_retry)
                        null -> stringResource(Res.string.tokens_loading)
                    })
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(BOARD_WEIGHT)) {
                val density = LocalDensity.current
                val widthPx = with(density) { maxWidth.roundToPx() }
                val heightPx = with(density) { maxHeight.roundToPx() }
                val menuSizePx = with(density) { MENU_TOUCH_TARGET.roundToPx() }
                val menuGapPx = with(density) { PHOTO_GAP.roundToPx() }
                fun planForWidth(width: Int) = with(density) {
                    iosBoardContentGeometry(width, heightPx, board?.tokens?.size ?: NO_SIZE,
                        TOKEN_DIAMETER.roundToPx(), TOKEN_GAP.roundToPx(),
                        MINIMUM_TOUCH_TARGET.roundToPx(),
                        maxWidth >= WIDE_WINDOW_MIN_WIDTH && maxHeight >= WIDE_WINDOW_MIN_HEIGHT,
                        showPhoto, PHOTO_MAX_SIZE.roundToPx())
                }
                val fullPlan = planForWidth(widthPx)
                val contentWidthPx = if (fullPlan.overlapsMenu(widthPx, heightPx, menuSizePx)) {
                    (widthPx - menuSizePx - menuGapPx).coerceAtLeast(NO_SIZE)
                } else widthPx
                val plan = if (contentWidthPx == widthPx) fullPlan else planForWidth(contentWidthPx)
                Box(Modifier.width(with(density) { contentWidthPx.toDp() }).fillMaxHeight()) {
                    SharedTokenBoard(
                        tokens = board?.tokens.orEmpty(),
                        enabled = ready,
                        onTokenClick = { controller.onAction(TokensCommand.TokenClicked(it)) },
                        onClear = { controller.onAction(TokensCommand.ClearClicked) },
                        baseColor = Color(BASE_COLOR_ARGB.toInt()),
                        preferredDiameter = TOKEN_DIAMETER,
                        preferredGap = TOKEN_GAP,
                        minimumTouchTarget = MINIMUM_TOUCH_TARGET,
                        description = tokenDescription,
                        checkedDescription = checkedDescription,
                        uncheckedDescription = uncheckedDescription,
                        modifier = with(density) { Modifier.size(plan.boardWidth.toDp(), plan.boardHeight.toDp()) },
                        plannedGeometry = plan.tokens,
                    )
                    if (plan.photoSize > NO_SIZE) {
                        Surface(onClick = { controller.onAction(TokensCommand.PhotoClicked) },
                            modifier = Modifier.align(if (plan.photoBelow) Alignment.BottomCenter else Alignment.CenterEnd)
                                .size(with(density) { plan.photoSize.toDp() })
                                .testTag(IOS_REINFORCEMENT_TAG)
                                .semantics { contentDescription = photoDescription },
                            shape = RoundedCornerShape(PHOTO_CORNER_RADIUS),
                            color = MaterialTheme.colorScheme.surfaceVariant) {
                            IosPhotoPreview(state.reinforcement?.photoUri, Modifier.fillMaxSize())
                        }
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(SCREEN_PADDING)) {
            IosBoardMenu(ready, showPhoto, controller::onAction)
        }
        IosWinCelebration(effects, Modifier.matchParentSize())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IosBoardMenu(
    boardEnabled: Boolean,
    showPhoto: Boolean,
    onAction: (TokensCommand) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val menuDescription = stringResource(Res.string.board_menu)
    val density = LocalDensity.current
    val positionProvider = remember(density) {
        IosMenuPositionProvider(
            windowMargin = with(density) { MENU_WINDOW_MARGIN.roundToPx() },
            anchorGap = with(density) { MENU_ANCHOR_GAP.roundToPx() },
        )
    }
    Box {
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(MENU_TOUCH_TARGET).testTag(IOS_MENU_BUTTON_TAG)
                .semantics { contentDescription = menuDescription },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("⋮", fontSize = MENU_ICON_SIZE, lineHeight = MENU_ICON_SIZE)
            }
        }
        if (expanded) {
            CompositionLocalProvider(
                LocalRippleConfiguration provides RippleConfiguration(color = SharedTokensColors.MenuPressed),
            ) {
                Popup(
                    popupPositionProvider = positionProvider,
                    onDismissRequest = { expanded = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    Surface(
                        modifier = Modifier.width(MENU_WIDTH).testTag(IOS_MENU_POPUP_TAG),
                        shape = RoundedCornerShape(MENU_CORNER_RADIUS),
                        color = SharedTokensColors.MenuSurface,
                        shadowElevation = MENU_POPUP_ELEVATION,
                    ) {
                        Column(Modifier.padding(vertical = MENU_VERTICAL_PADDING)) {
                            IosMenuItem(stringResource(Res.string.tokens_count), enabled = boardEnabled) {
                                expanded = false
                                onAction(TokensCommand.SelectCountClicked)
                            }
                            IosMenuItem(stringResource(Res.string.clear_tokens), enabled = boardEnabled) {
                                expanded = false
                                onAction(TokensCommand.ClearClicked)
                            }
                            HorizontalDivider(Modifier.padding(horizontal = MENU_DIVIDER_PADDING),
                                thickness = MENU_DIVIDER_THICKNESS, color = SharedTokensColors.Divider)
                            IosMenuItem(stringResource(Res.string.settings_title)) {
                                expanded = false
                                onAction(TokensCommand.SettingsClicked)
                            }
                            if (showPhoto) IosMenuItem(stringResource(Res.string.reinforcement_photo)) {
                                expanded = false
                                onAction(TokensCommand.PhotoClicked)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IosMenuItem(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = MENU_ITEM_MIN_HEIGHT),
        colors = MenuDefaults.itemColors(textColor = SharedTokensColors.PrimaryText),
        contentPadding = PaddingValues(horizontal = MENU_DIVIDER_PADDING),
    )
}

private class IosMenuPositionProvider(
    private val windowMargin: Int,
    private val anchorGap: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val desiredX = when (layoutDirection) {
            LayoutDirection.Ltr -> anchorBounds.left - popupContentSize.width - anchorGap
            LayoutDirection.Rtl -> anchorBounds.right + anchorGap
        }
        return IntOffset(
            x = constrainedMenuPosition(desiredX, popupContentSize.width, windowSize.width),
            y = constrainedMenuPosition(anchorBounds.top, popupContentSize.height, windowSize.height),
        )
    }

    private fun constrainedMenuPosition(desired: Int, contentSize: Int, windowSize: Int): Int {
        val maxPosition = (windowSize - contentSize - windowMargin).coerceAtLeast(NO_SIZE)
        val minPosition = windowMargin.coerceAtMost(maxPosition)
        return desired.coerceIn(minPosition, maxPosition)
    }
}

private val SCREEN_PADDING = 16.dp
private val TOKEN_DIAMETER = 68.dp
private val TOKEN_GAP = 8.dp
private val MINIMUM_TOUCH_TARGET = 48.dp
private val WIDE_WINDOW_MIN_WIDTH = 600.dp
private val WIDE_WINDOW_MIN_HEIGHT = 400.dp
private val MENU_TOUCH_TARGET = 48.dp
private val MENU_WIDTH = 196.dp
private val MENU_ITEM_MIN_HEIGHT = 48.dp
private val MENU_DIVIDER_PADDING = 16.dp
private val MENU_POPUP_ELEVATION = 8.dp
private val MENU_CORNER_RADIUS = 12.dp
private val MENU_WINDOW_MARGIN = 8.dp
private val MENU_ANCHOR_GAP = 8.dp
private val MENU_VERTICAL_PADDING = 4.dp
private val MENU_DIVIDER_THICKNESS = 1.dp
private val MENU_ICON_SIZE = 24.sp
private val PHOTO_MAX_SIZE = 150.dp
private val PHOTO_GAP = 8.dp
private val PHOTO_CORNER_RADIUS = 12.dp
private const val NO_SIZE = 0
private const val BASE_COLOR_ARGB = 0xFF808080
private const val BOARD_WEIGHT = 1f
internal const val IOS_MENU_BUTTON_TAG = "ios-board-menu-button"
internal const val IOS_MENU_POPUP_TAG = "ios-board-menu-popup"
internal const val IOS_REINFORCEMENT_TAG = "ios-board-reinforcement"
