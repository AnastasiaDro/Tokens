package com.cerebus.tokens.reinforcement_photo.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.cerebus.tokens.core.ui.NavigationDialog
import presentation.photo.PhotoAction
import presentation.photo.PickedPhoto

@Composable
internal fun PhotoDestinationContent(viewModel: ChangePhotoViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        viewModel.awaitingResult(ImageSource.GALLERY)?.let { request ->
            viewModel.onResult(request, uri?.let { PickedPhoto.Uri(it.toString()) })
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        viewModel.awaitingResult(ImageSource.CAMERA)?.let { request ->
            viewModel.onResult(request, request.captureUri?.takeIf { success }?.let(PickedPhoto::Uri))
        }
    }
    DisposableEffect(viewModel.navigator) {
        val binding = viewModel.navigator.bind { close() }
        onDispose { binding.close() }
    }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.state.collect { value ->
                if (value.saved) {
                    close()
                } else {
                    val request = viewModel.consumeLaunch() ?: return@collect
                    try {
                        when (request.source) {
                            ImageSource.GALLERY -> gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            ImageSource.CAMERA -> camera.launch(requireNotNull(request.captureUri).toUri())
                        }
                    } catch (_: RuntimeException) {
                        viewModel.sourceUnavailable(request)
                    }
                }
            }
        }
    }
    val cancel = { viewModel.onAction(PhotoAction.Close) }
    NavigationDialog(cancel) {
        PhotoScreen(
            state,
            { viewModel.onAction(PhotoAction.Choose(ImageSource.CAMERA)) },
            { viewModel.onAction(PhotoAction.Choose(ImageSource.GALLERY)) },
            { viewModel.onAction(PhotoAction.Retry) },
            cancel,
        )
    }
}
