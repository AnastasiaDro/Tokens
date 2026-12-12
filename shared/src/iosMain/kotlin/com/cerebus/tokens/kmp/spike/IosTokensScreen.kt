package com.cerebus.tokens.kmp.spike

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
import org.jetbrains.compose.resources.stringResource
import presentation.tokens_screen.MENU_TOUCH_TARGET
import presentation.tokens_screen.SharedTokensScreen
import presentation.tokens_screen.TokensAction
import presentation.tokens_screen.TokensScreenAppearance
import presentation.tokens_screen.TokensScreenText
import presentation.tokens_screen.TokensUiState
import tokens.shared.generated.resources.*

@Composable
internal fun IosTokensScreen(state: TokensUiState, onAction: (TokensAction) -> Unit) {
    val menuDescription = stringResource(Res.string.board_menu)
    val photoDescription = stringResource(Res.string.reinforcement_photo)
    Box(Modifier.fillMaxSize()) {
        SharedTokensScreen(
            state = state,
            onAction = onAction,
            text = TokensScreenText(
                loading = stringResource(Res.string.tokens_loading),
                readRetry = stringResource(Res.string.tokens_read_retry),
                writeRetry = stringResource(Res.string.save_retry),
                token = stringResource(Res.string.token_description),
                checked = stringResource(Res.string.token_checked),
                unchecked = stringResource(Res.string.token_unchecked),
                selectCount = stringResource(Res.string.tokens_count),
                clear = stringResource(Res.string.clear_tokens),
                settings = stringResource(Res.string.settings_title),
                photo = photoDescription,
            ),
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
                        .semantics { contentDescription = menuDescription },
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
                        .semantics { contentDescription = photoDescription },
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
