package presentation.tokens_screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import domain.repository.MAX_TOKEN_COUNT
import domain.repository.MIN_TOKEN_COUNT
import presentation.SelectTokensNumberAlertData
import presentation.state.SaveState

@Composable
fun CountDialogRoute(
    viewModel: SelectTokensNumberViewModel,
    initialCount: Int,
    closeDialog: () -> Unit,
    content: @Composable (SelectTokensNumberUiState, (SelectTokensNumberAction) -> Unit) -> Unit,
) {
    remember(viewModel) {
        viewModel.initialize(SelectTokensNumberAlertData(MIN_TOKEN_COUNT, MAX_TOKEN_COUNT, initialCount))
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentClose by rememberUpdatedState(closeDialog)
    DisposableEffect(viewModel.navigator) {
        val binding = viewModel.navigator.bind { currentClose() }
        onDispose { binding.close() }
    }
    LaunchedEffect(viewModel, state.save) {
        if (state.save == SaveState.SAVED) currentClose()
    }
    content(state, viewModel::onAction)
}
