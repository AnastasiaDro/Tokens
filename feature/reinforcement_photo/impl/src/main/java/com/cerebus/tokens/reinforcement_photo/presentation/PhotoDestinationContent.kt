package com.cerebus.tokens.reinforcement_photo.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.core.net.toUri
import com.cerebus.tokens.core.ui.NavigationDialog
import presentation.photo.PhotoAction
import presentation.photo.PhotoRoute
import presentation.photo.PickedPhoto

@Composable
internal fun PhotoDestinationContent(viewModel: ChangePhotoViewModel, onClose: () -> Unit) {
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
    PhotoRoute(viewModel, closeDialog = onClose, launchPicker = { request ->
        try {
            when (request.source) {
                ImageSource.GALLERY -> gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                ImageSource.CAMERA -> camera.launch(requireNotNull(request.captureUri).toUri())
            }
        } catch (_: RuntimeException) {
            viewModel.sourceUnavailable(request)
        }
    }) { state, onAction ->
        NavigationDialog({ onAction(PhotoAction.Close) }) {
            PhotoScreen(state, onAction)
        }
    }
}
