package presentation.photo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.first

@Composable
fun PhotoRoute(
    viewModel: PhotoViewModel,
    closeDialog: () -> Unit,
    launchPicker: (PhotoRequest) -> Unit,
    content: @Composable (PhotoSelectionState, (PhotoAction) -> Unit) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentClose by rememberUpdatedState(closeDialog)
    val currentLaunch by rememberUpdatedState(launchPicker)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.state.collect { viewModel.consumeLaunch()?.let(currentLaunch) }
        }
    }
    LaunchedEffect(viewModel, lifecycle) {
        // A floating dialog can stay STARTED under another entry.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.state.first { it.closeRequested }
            currentClose()
        }
    }
    content(state, viewModel::onAction)
}
