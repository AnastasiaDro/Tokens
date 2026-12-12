package presentation.settings_screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import presentation.state.SaveState

@Composable
fun ColorDialogRoute(
    viewModel: SelectColorViewModel,
    closeDialog: () -> Unit,
    content: @Composable (ColorUiState, (ColorAction) -> Unit) -> Unit,
) {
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
