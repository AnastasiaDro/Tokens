package presentation.tokens_screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.tooling.preview.Preview
import com.cerebus.tokens.core.ui.theme.TokensDimensions
import com.cerebus.tokens.core.ui.theme.TokensTheme
import com.cerebus.tokens.feature.tokens_feature.R
import presentation.state.TokenShape
import presentation.state.TokenState

@Composable
internal fun Token(
    state: TokenState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val text = tokensScreenText()
    SharedToken(
        state = state,
        onClick = onClick,
        baseColor = colorResource(R.color.baseColor),
        diameter = dimensionResource(R.dimen.token_width),
        minimumTouchTarget = TokensDimensions.MinimumTouchTarget,
        description = text.token,
        checkedDescription = text.checked,
        uncheckedDescription = text.unchecked,
        modifier = modifier,
        enabled = enabled,
    )
}

@Preview(showBackground = true)
@Composable
private fun TokenPreview() {
    TokensTheme {
        Surface {
            Row(
                modifier = Modifier.padding(TokensDimensions.ContentPadding),
                horizontalArrangement = Arrangement.spacedBy(TokensDimensions.SmallSpacing),
            ) {
                val state = TokenState(
                    id = "preview-token",
                    shape = TokenShape.CIRCLE,
                    color = colorResource(R.color.checkedColor).toArgb(),
                    checked = false,
                )
                Token(state = state, onClick = {})
                Token(state = state.copy(id = "preview-checked-token", checked = true), onClick = {})
            }
        }
    }
}
