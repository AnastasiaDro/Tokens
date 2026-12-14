package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.window.DialogProperties
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import presentation.photo.PhotoAction
import presentation.photo.PhotoDialogAppearance
import presentation.photo.PhotoDialogText
import presentation.photo.PhotoRoute
import presentation.photo.PhotoViewModel
import presentation.photo.PickedPhoto
import presentation.photo.SharedPhotoDialog
import tokens.shared.generated.resources.*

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
                text = PhotoDialogText(
                    title = stringResource(Res.string.reinforcement_photo),
                    gallery = stringResource(Res.string.from_gallery),
                    camera = stringResource(Res.string.take_photo),
                    close = stringResource(Res.string.close),
                    readRetry = stringResource(Res.string.photo_read_retry),
                    writeRetry = stringResource(Res.string.photo_save_retry),
                    sourceFailure = stringResource(Res.string.photo_source_failure),
                    previousWriteRetry = stringResource(Res.string.photo_previous_write_retry),
                ),
                appearance = PhotoDialogAppearance.Ios,
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { /* Keep taps inside. */ } },
                preview = { uri, position -> IosPhotoPreview(uri, position) },
            )
        }
    }
}
