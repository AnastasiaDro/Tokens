package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.jetbrains.compose.resources.stringResource
import presentation.photo.ImageSource
import presentation.photo.PhotoAction
import presentation.photo.PhotoSelectionState
import presentation.photo.PhotoViewModel
import presentation.photo.PickedPhoto
import tokens.shared.generated.resources.*

@Composable
internal fun IosPhotoRoute(
    viewModel: PhotoViewModel,
    picker: IosPhotoPicker,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnClose by rememberUpdatedState(onClose)
    val callbacks = rememberCoroutineScope()
    DisposableEffect(viewModel.navigator) {
        val binding = viewModel.navigator.bind { currentOnClose() }
        onDispose { binding.close() }
    }
    LaunchedEffect(viewModel, state.saved, state.launch) {
        if (state.saved) {
            currentOnClose()
        } else {
            val request = viewModel.consumeLaunch() ?: return@LaunchedEffect
            picker.open(request.source) { result ->
                callbacks.launch(Dispatchers.Main.immediate) {
                    result.fold(
                        onSuccess = { bytes -> viewModel.onResult(request, bytes?.let(PickedPhoto::Jpeg)) },
                        onFailure = { viewModel.sourceUnavailable(request) },
                    )
                }
            }
        }
    }
    IosPhotoDialog(state, viewModel::onAction)
}

@Composable
private fun IosPhotoDialog(state: PhotoSelectionState, onAction: (PhotoAction) -> Unit) {
    Dialog(onDismissRequest = { onAction(PhotoAction.Close) },
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val compactLayout = maxHeight < COMPACT_HEIGHT_THRESHOLD
            Surface(Modifier.widthIn(max = if (compactLayout) COMPACT_DIALOG_MAX_WIDTH else DIALOG_MAX_WIDTH)
                .fillMaxWidth()
                .heightIn(max = maxHeight * DIALOG_HEIGHT_FRACTION)
                .testTag(IOS_PHOTO_DIALOG_TAG),
                shape = RoundedCornerShape(DIALOG_CORNER_RADIUS),
                color = MaterialTheme.colorScheme.background) {
                Column(Modifier.padding(DIALOG_PADDING)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.reinforcement_photo),
                            style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onAction(PhotoAction.Close) }, enabled = !state.saving) {
                            Text(stringResource(Res.string.close))
                        }
                    }
                    if (compactLayout) {
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(DIALOG_ITEM_SPACING),
                            verticalAlignment = Alignment.CenterVertically) {
                            PhotoPreview(state.photoUri, COMPACT_PREVIEW_SIZE)
                            PhotoActions(state, onAction, fillWidth = false)
                        }
                    } else {
                        Column(Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(DIALOG_ITEM_SPACING)) {
                            PhotoPreview(state.photoUri, PREVIEW_SIZE)
                            PhotoActions(state, onAction, fillWidth = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoPreview(photoPath: String?, size: Dp) {
    Surface(shape = RoundedCornerShape(PREVIEW_CORNER_RADIUS),
        color = MaterialTheme.colorScheme.surfaceVariant) {
        IosPhotoPreview(photoPath, Modifier.size(size))
    }
}

@Composable
private fun PhotoActions(state: PhotoSelectionState, onAction: (PhotoAction) -> Unit,
    fillWidth: Boolean) {
    val widthModifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier
    Column(widthModifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(DIALOG_ITEM_SPACING)) {
        if (state.error != null) {
            TextButton(onClick = { onAction(PhotoAction.Retry) }, enabled = !state.saving) {
                Text(stringResource(when (state.error) {
                    presentation.photo.PhotoError.READ -> Res.string.photo_read_retry
                    presentation.photo.PhotoError.WRITE -> Res.string.photo_save_retry
                    else -> Res.string.photo_source_retry
                }))
            }
        }
        Button(onClick = { onAction(PhotoAction.Choose(ImageSource.GALLERY)) },
            enabled = state.canReselectAfterWriteFailure, modifier = widthModifier) {
            Text(stringResource(Res.string.from_gallery))
        }
        Button(onClick = { onAction(PhotoAction.Choose(ImageSource.CAMERA)) },
            enabled = state.canReselectAfterWriteFailure && state.cameraAvailable,
            modifier = widthModifier) {
            Text(stringResource(Res.string.take_photo))
        }
    }
}

internal const val IOS_PHOTO_DIALOG_TAG = "ios-photo-dialog"
private val DIALOG_MAX_WIDTH = 360.dp
private val COMPACT_DIALOG_MAX_WIDTH = 300.dp
private val DIALOG_PADDING = 16.dp
private val DIALOG_ITEM_SPACING = 12.dp
private val PREVIEW_SIZE = 120.dp
private val COMPACT_PREVIEW_SIZE = 80.dp
private val COMPACT_HEIGHT_THRESHOLD = 480.dp
private val DIALOG_CORNER_RADIUS = 16.dp
private val PREVIEW_CORNER_RADIUS = 12.dp
private const val DIALOG_HEIGHT_FRACTION = 0.9f
