package com.cerebus.tokens.kmp.ios

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import presentation.tokens_screen.MENU_TOUCH_TARGET
import presentation.tokens_screen.SharedTokensScreen
import presentation.tokens_screen.TokensAction
import presentation.tokens_screen.TokensScreenAppearance
import presentation.tokens_screen.tokensScreenText
import presentation.tokens_screen.TokensUiState

@Composable
internal fun IosTokensScreen(state: TokensUiState, onAction: (TokensAction) -> Unit) {
    val text = tokensScreenText()
    Box(Modifier.fillMaxSize()) {
        SharedTokensScreen(
            state = state,
            onAction = onAction,
            text = text,
            appearance = TokensScreenAppearance.Ios,
            baseColor = Color(BASE_COLOR_ARGB),
            tokenDiameter = TOKEN_DIAMETER,
            menuPopupTag = IOS_MENU_POPUP_TAG,
            menuButton = { openMenu ->
                Surface(
                    onClick = openMenu,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(MENU_TOUCH_TARGET).testTag(IOS_MENU_BUTTON_TAG)
                        .semantics { contentDescription = text.menu },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("⋮", fontSize = MENU_ICON_SIZE, lineHeight = MENU_ICON_SIZE)
                    }
                }
            },
            photoPreview = { uri, onClick, position ->
                Surface(
                    onClick = onClick,
                    modifier = position.testTag(IOS_REINFORCEMENT_TAG)
                        .semantics { contentDescription = text.photo },
                    shape = RoundedCornerShape(PHOTO_CORNER_RADIUS),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    IosPhotoPreview(uri, Modifier.fillMaxSize())
                }
            },
        )
        IosWinCelebration(state.effects, Modifier.matchParentSize())
    }
}

private val TOKEN_DIAMETER = 68.dp
private val MENU_ICON_SIZE = 24.sp
private val PHOTO_CORNER_RADIUS = 12.dp
private const val BASE_COLOR_ARGB = 0xFF808080
internal const val IOS_MENU_BUTTON_TAG = "ios-board-menu-button"
internal const val IOS_MENU_POPUP_TAG = "ios-board-menu-popup"
internal const val IOS_REINFORCEMENT_TAG = "ios-board-reinforcement"
