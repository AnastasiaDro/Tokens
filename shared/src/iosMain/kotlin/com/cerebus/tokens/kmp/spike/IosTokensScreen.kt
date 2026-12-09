package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import presentation.state.StorageFailure
import presentation.tokens_screen.SharedTokenBoard
import presentation.tokens_screen.TokensCommand
import presentation.tokens_screen.TokensController

@Composable
internal fun IosTokensScreen(
    controller: TokensController,
    tokens: TokenBoardRepository,
    scope: CoroutineScope,
    countDialog: MutableState<Int?>,
) {
    val state by controller.state.collectAsState()
    val board = state.board
    val ready = !state.loading && board != null && state.error != StorageFailure.READ
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(SCREEN_PADDING)) {
            if (state.loading || state.error != null) {
                TextButton(onClick = { controller.onAction(TokensCommand.RetryClicked) },
                    enabled = state.error != null && !state.saving) {
                    Text(when (state.error) {
                        StorageFailure.READ -> "Не удалось прочитать жетоны. Повторить"
                        StorageFailure.WRITE -> "Не удалось сохранить. Повторить"
                        null -> "Загрузка жетонов"
                    })
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(BOARD_WEIGHT)) {
                val wideLayout = maxWidth >= WIDE_WINDOW_MIN_WIDTH && maxHeight >= WIDE_WINDOW_MIN_HEIGHT
                SharedTokenBoard(
                    tokens = board?.tokens.orEmpty(),
                    enabled = ready,
                    onTokenClick = { controller.onAction(TokensCommand.TokenClicked(it)) },
                    onClear = { controller.onAction(TokensCommand.ClearClicked) },
                    baseColor = Color(BASE_COLOR_ARGB.toInt()),
                    preferredDiameter = TOKEN_DIAMETER,
                    preferredGap = TOKEN_GAP,
                    minimumTouchTarget = MINIMUM_TOUCH_TARGET,
                    description = "Жетон",
                    checkedDescription = "Отмечен",
                    uncheckedDescription = "Не отмечен",
                    modifier = Modifier.fillMaxSize(),
                    wideLayout = wideLayout,
                )
            }
        }
        Box(Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(SCREEN_PADDING)) {
            IosBoardMenu(ready, controller::onAction)
        }
    }
    countDialog.value?.let { initialCount ->
        CountDialog(initialCount, tokens, scope) { countDialog.value = null }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IosBoardMenu(
    boardEnabled: Boolean,
    onAction: (TokensCommand) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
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
                .semantics { contentDescription = "Меню жетонов" },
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
                            IosMenuItem("Кол-во жетонов", enabled = boardEnabled) {
                                expanded = false
                                onAction(TokensCommand.SelectCountClicked)
                            }
                            IosMenuItem("Очистить", enabled = boardEnabled) {
                                expanded = false
                                onAction(TokensCommand.ClearClicked)
                            }
                            HorizontalDivider(Modifier.padding(horizontal = MENU_DIVIDER_PADDING),
                                thickness = MENU_DIVIDER_THICKNESS, color = SharedTokensColors.Divider)
                            IosMenuItem("Настройки") {
                                expanded = false
                                onAction(TokensCommand.SettingsClicked)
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

@Composable
private fun CountDialog(
    initialCount: Int,
    tokens: TokenBoardRepository,
    scope: CoroutineScope,
    dismiss: () -> Unit,
) {
    var draft by remember(initialCount) { mutableIntStateOf(initialCount) }
    var saving by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!saving) dismiss() },
        title = { Text("Количество жетонов") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CONTROL_GAP)) {
                    OutlinedButton(onClick = { draft-- }, enabled = !saving && draft > MIN_TOKEN_COUNT) {
                        Text("−")
                    }
                    Text(draft.toString(), style = MaterialTheme.typography.headlineMedium)
                    OutlinedButton(onClick = { draft++ }, enabled = !saving && draft < MAX_TOKEN_COUNT) {
                        Text("+")
                    }
                }
                if (failed) Text("Не удалось сохранить. Попробуйте ещё раз")
            }
        },
        confirmButton = {
            Button(onClick = {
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
            }, enabled = !saving && draft != initialCount) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = dismiss, enabled = !saving) { Text("Отмена") }
        },
    )
}

private val SCREEN_PADDING = 16.dp
private val CONTROL_GAP = 8.dp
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
private const val NO_SIZE = 0
private const val BASE_COLOR_ARGB = 0xFF808080
private const val BOARD_WEIGHT = 1f
internal const val IOS_MENU_BUTTON_TAG = "ios-board-menu-button"
internal const val IOS_MENU_POPUP_TAG = "ios-board-menu-popup"
