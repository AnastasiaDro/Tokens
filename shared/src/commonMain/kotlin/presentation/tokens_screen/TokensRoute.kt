package presentation.tokens_screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun TokensRoute(
    viewModel: TokensViewModel,
    onNavigate: (TokensNavigator.Destination) -> Unit,
    content: @Composable (TokensUiState, (TokensAction) -> Unit) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigate by rememberUpdatedState(onNavigate)
    DisposableEffect(viewModel.navigator) {
        val binding = viewModel.navigator.bind { navigate(it) }
        onDispose { binding.close() }
    }
    content(state, viewModel::onAction)
}
