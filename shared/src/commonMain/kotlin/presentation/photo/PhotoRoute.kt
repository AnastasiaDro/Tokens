package presentation.photo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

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
    DisposableEffect(viewModel.navigator) {
        val binding = viewModel.navigator.bind { currentClose() }
        onDispose { binding.close() }
    }
    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.state.collect { value ->
                if (value.saved) {
                    currentClose()
                } else {
                    viewModel.consumeLaunch()?.let(currentLaunch)
                }
            }
        }
    }
    content(state, viewModel::onAction)
}
