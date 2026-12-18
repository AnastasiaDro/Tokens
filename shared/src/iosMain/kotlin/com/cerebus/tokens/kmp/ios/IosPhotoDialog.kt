package com.cerebus.tokens.kmp.ios

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch
import presentation.photo.PhotoAction
import presentation.photo.PhotoRoute
import presentation.photo.PhotoViewModel
import presentation.photo.PickedPhoto
import presentation.photo.SharedPhotoDialog
import presentation.photo.photoDialogText

internal val IosPhotoDialogProperties = DialogProperties(
    dismissOnBackPress = false,
    dismissOnClickOutside = false,
    usePlatformDefaultWidth = false,
)

@Composable
internal fun IosPhotoRoute(
    viewModel: PhotoViewModel,
    onClose: () -> Unit,
) {
    val picker = remember(viewModel) { IosPhotoPicker() }
    val callbacks = rememberCoroutineScope()
    DisposableEffect(picker) { onDispose { picker.detach() } }
    PhotoRoute(viewModel, closeDialog = onClose, launchPicker = { request ->
        picker.open(request.source) { result ->
            callbacks.launch {
                result.fold(
                    onSuccess = { bytes -> viewModel.onResult(request, bytes?.let(PickedPhoto::Jpeg)) },
                    onFailure = { viewModel.sourceUnavailable(request) },
                )
            }
        }
    }) { state, onAction ->
        val cancel by rememberUpdatedState { onAction(PhotoAction.Close) }
        NavigationBackHandler(state = rememberNavigationEventState(NavigationEventInfo.None)) { cancel() }
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { cancel() } },
            contentAlignment = Alignment.Center,
        ) {
            SharedPhotoDialog(
                state = state,
                onAction = onAction,
                text = photoDialogText(),
                canReplaceAfterFailure = true,
                modifier = Modifier.padding(DIALOG_WINDOW_PADDING).pointerInput(Unit) { detectTapGestures { /* Keep taps inside. */ } },
                preview = { uri, position -> IosPhotoPreview(uri, position) },
            )
        }
    }
}

private val DIALOG_WINDOW_PADDING = 16.dp
