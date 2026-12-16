package presentation.tokens_screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.cerebus.tokens.kmp.ui.SharedTokensColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SharedTokensMenu(
    boardEnabled: Boolean,
    showPhoto: Boolean,
    text: TokensScreenText,
    appearance: TokensScreenAppearance,
    popupTag: String,
    onAction: (TokensAction) -> Unit,
    modifier: Modifier,
    menuButton: @Composable (openMenu: () -> Unit) -> Unit,
) {
    val android = appearance == TokensScreenAppearance.Android
    var expanded by remember { mutableStateOf(false) }
    val select: (TokensAction) -> Unit = {
        expanded = false
        onAction(it)
    }
    val density = LocalDensity.current
    val positionProvider = remember(density, android) {
        with(density) {
            TokenMenuPositionProvider(MENU_WINDOW_MARGIN.roundToPx(),
                if (android) null else IOS_ANCHOR_GAP.roundToPx())
        }
    }
    Box(modifier) {
        val anchor = if (android) Modifier.offset(y = -ANDROID_MENU_VERTICAL_OFFSET) else Modifier
        Box(anchor) {
            menuButton { expanded = true }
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
                            modifier = Modifier.width(MENU_WIDTH).testTag(popupTag).observeBoardInteraction(onAction),
                            shape = RoundedCornerShape(MENU_CORNER_RADIUS),
                            color = SharedTokensColors.MenuSurface,
                            shadowElevation = MENU_ELEVATION,
                        ) {
                            Column(Modifier.padding(vertical = MENU_VERTICAL_PADDING)) {
                                MenuItem(text.selectCount, android, enabled = boardEnabled) {
                                    select(TokensAction.SelectCountClicked)
                                }
                                MenuItem(text.clear, android, enabled = boardEnabled) {
                                    select(TokensAction.ClearClicked)
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = MENU_HORIZONTAL_PADDING).testTag(TOKEN_MENU_DIVIDER_TAG),
                                    thickness = MENU_DIVIDER_THICKNESS,
                                    color = SharedTokensColors.Divider,
                                )
                                MenuItem(text.settings, android) { select(TokensAction.SettingsClicked) }
                                if (showPhoto) MenuItem(text.photo, android) { select(TokensAction.PhotoClicked) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, android: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val body = MaterialTheme.typography.bodyLarge
    DropdownMenuItem(
        text = { Text(text, style = if (android) body.copy(fontWeight = FontWeight.Normal) else body) },
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = MENU_TOUCH_TARGET),
        colors = MenuDefaults.itemColors(textColor = SharedTokensColors.PrimaryText),
        contentPadding = PaddingValues(horizontal = MENU_HORIZONTAL_PADDING),
    )
}

private class TokenMenuPositionProvider(
    private val windowMargin: Int,
    private val outsideAnchorGap: Int?,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val anchorGap = outsideAnchorGap
        val desiredX = if (anchorGap == null) {
            when (layoutDirection) {
                LayoutDirection.Ltr -> anchorBounds.right - popupContentSize.width
                LayoutDirection.Rtl -> anchorBounds.left
            }
        } else {
            when (layoutDirection) {
                LayoutDirection.Ltr -> anchorBounds.left - popupContentSize.width - anchorGap
                LayoutDirection.Rtl -> anchorBounds.right + anchorGap
            }
        }
        return IntOffset(
            x = constrainedPosition(desiredX, popupContentSize.width, windowSize.width),
            y = constrainedPosition(anchorBounds.top, popupContentSize.height, windowSize.height),
        )
    }

    private fun constrainedPosition(desired: Int, contentSize: Int, windowSize: Int): Int {
        val maxPosition = (windowSize - contentSize - windowMargin).coerceAtLeast(NO_POSITION)
        val minPosition = windowMargin.coerceAtMost(maxPosition)
        return desired.coerceIn(minPosition, maxPosition)
    }
}

const val TOKEN_MENU_DIVIDER_TAG = "board-menu-divider"
private val ANDROID_MENU_VERTICAL_OFFSET = 12.dp
private val IOS_ANCHOR_GAP = 8.dp
private val MENU_WIDTH = 196.dp
private val MENU_WINDOW_MARGIN = 8.dp
private val MENU_HORIZONTAL_PADDING = 16.dp
private val MENU_VERTICAL_PADDING = 4.dp
private val MENU_ELEVATION = 8.dp
private val MENU_CORNER_RADIUS = 12.dp
private val MENU_DIVIDER_THICKNESS = 1.dp
private const val NO_POSITION = 0
