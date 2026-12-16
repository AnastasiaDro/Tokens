package presentation.tokens_screen

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cerebus.tokens.core.ui.PhotoPreview
import com.cerebus.tokens.core.ui.theme.TokensDimensions
import com.cerebus.tokens.feature.tokens_feature.R
import presentation.photo.photoPreviewText

@Composable
internal fun AndroidTokensContent(
    state: TokensUiState,
    onAction: (TokensAction) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        TokensScreen(state, onAction)
        WinCelebration(state.effects, Modifier.matchParentSize())
    }
}

@Composable
internal fun TokensScreen(
    state: TokensUiState,
    onAction: (TokensAction) -> Unit,
    modifier: Modifier = Modifier,
    safeDrawingInsets: WindowInsets = WindowInsets.safeDrawing,
) {
    val text = tokensScreenText()
    SharedTokensScreen(
        state = state,
        onAction = onAction,
        text = text,
        appearance = TokensScreenAppearance.Android,
        baseColor = colorResource(R.color.baseColor),
        tokenDiameter = dimensionResource(R.dimen.token_width),
        menuPopupTag = TOKEN_MENU_POPUP_TAG,
        modifier = modifier,
        safeDrawingInsets = safeDrawingInsets,
        menuButton = { openMenu ->
            IconButton(onClick = openMenu, modifier = Modifier.size(TokensDimensions.MinimumTouchTarget)
                .semantics { contentDescription = text.menu }) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(MENU_ICON_SIZE).testTag(TOKEN_MENU_ICON_TAG),
                )
            }
        },
        photoPreview = { uri, onClick, position ->
            Card(onClick = onClick, modifier = position.testTag(REINFORCEMENT_TAG)
                .semantics { contentDescription = text.photo }) {
                val preview = photoPreviewText()
                PhotoPreview(uri, text.photo, preview.loading, preview.unavailable, Modifier.fillMaxSize())
            }
        },
    )
}

internal fun tokenTag(id: String) = sharedTokenTag(id)
internal const val TOKEN_BOARD_TAG = SHARED_TOKEN_BOARD_TAG
internal const val REINFORCEMENT_TAG = "board-reinforcement"
internal const val TOKEN_MENU_ICON_TAG = "board-menu-icon"
internal const val TOKEN_MENU_POPUP_TAG = "board-menu-popup"
private val MENU_ICON_SIZE = 24.dp
