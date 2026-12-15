package presentation.tokens_screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun TokensRoute(
    viewModel: TokensViewModel,
    content: @Composable (TokensUiState, (TokensAction) -> Unit) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    content(state, viewModel::onAction)
}
