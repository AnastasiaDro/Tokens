package presentation.photo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import tokens.shared.generated.resources.Res
import tokens.shared.generated.resources.close
import tokens.shared.generated.resources.from_gallery
import tokens.shared.generated.resources.photo_previous_write_retry
import tokens.shared.generated.resources.photo_read_retry
import tokens.shared.generated.resources.photo_save_retry
import tokens.shared.generated.resources.photo_source_failure
import tokens.shared.generated.resources.reinforcement_photo
import tokens.shared.generated.resources.take_photo

data class PhotoDialogText(
    val title: String,
    val gallery: String,
    val camera: String,
    val close: String,
    val readRetry: String,
    val writeRetry: String,
    val sourceFailure: String,
    val previousWriteRetry: String = writeRetry,
)

@Composable
fun photoDialogText(): PhotoDialogText = PhotoDialogText(
    title = stringResource(Res.string.reinforcement_photo),
    gallery = stringResource(Res.string.from_gallery),
    camera = stringResource(Res.string.take_photo),
    close = stringResource(Res.string.close),
    readRetry = stringResource(Res.string.photo_read_retry),
    writeRetry = stringResource(Res.string.photo_save_retry),
    sourceFailure = stringResource(Res.string.photo_source_failure),
    previousWriteRetry = stringResource(Res.string.photo_previous_write_retry),
)

@Composable
fun SharedPhotoDialog(
    state: PhotoSelectionState,
    onAction: (PhotoAction) -> Unit,
    text: PhotoDialogText,
    modifier: Modifier = Modifier,
    canReplaceAfterFailure: Boolean = false,
    preview: @Composable (String?, Modifier) -> Unit,
) {
    Surface(
        modifier = modifier.widthIn(max = DIALOG_WIDTH).fillMaxWidth(),
        shape = RoundedCornerShape(DIALOG_CORNER_RADIUS),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.padding(DIALOG_PADDING)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text.title, Modifier.weight(FULL_WEIGHT), style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = { onAction(PhotoAction.Close) },
                    enabled = state.cancellable,
                    modifier = Modifier.heightIn(min = CLOSE_TARGET).testTag(PHOTO_CLOSE_TAG),
                ) {
                    Text(text.close)
                }
            }

            BoxWithConstraints(Modifier.weight(FULL_WEIGHT, fill = false).fillMaxWidth()) {
                val previewSize = minOf(
                    MAX_PREVIEW_SIZE, maxHeight,
                    (maxWidth - CONTENT_SPACING).coerceAtLeast(MIN_PREVIEW_SIZE) * PREVIEW_WIDTH_FRACTION,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CONTENT_SPACING),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FramedPreview(state.photoUri, Modifier.size(previewSize), preview)
                    Column(
                        Modifier.weight(FULL_WEIGHT).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(CONTENT_SPACING),
                    ) {
                        PhotoActions(state, onAction, text, canReplaceAfterFailure)
                    }
                }
            }
        }
    }
}

@Composable
private fun FramedPreview(uri: String?, modifier: Modifier, preview: @Composable (String?, Modifier) -> Unit) {
    Surface(shape = RoundedCornerShape(PREVIEW_CORNER_RADIUS), color = MaterialTheme.colorScheme.surfaceVariant) {
        preview(uri, modifier)
    }
}

@Composable
private fun PhotoActions(
    state: PhotoSelectionState,
    onAction: (PhotoAction) -> Unit,
    text: PhotoDialogText,
    canReplaceAfterFailure: Boolean,
) {
    val errors = state.error to state.showSourceFailure
    var idleErrors by remember { mutableStateOf(errors) }
    SideEffect { if (!state.saving) idleErrors = errors }
    // Keep the action positions stable while a retry clears the previous source message.
    val (error, showSource) = if (state.saving) idleErrors else errors
    if (showSource) {
        val visibility = if (state.saving) Modifier.alpha(HIDDEN).clearAndSetSemantics {} else Modifier
        Text(text.sourceFailure, Modifier.testTag(PHOTO_SOURCE_FAILURE_TAG).then(visibility))
    }
    if (error != null) {
        TextButton(
            onClick = { onAction(PhotoAction.Retry) },
            enabled = state.canRetry,
            modifier = Modifier.testTag(PHOTO_RETRY_TAG),
        ) {
            Text(when (error) {
                PhotoError.READ -> text.readRetry
                PhotoError.WRITE -> if (showSource) text.previousWriteRetry else text.writeRetry
            })
        }
    }
    val enabled = state.canSelect || (canReplaceAfterFailure && state.canReselectAfterWriteFailure)
    Button(
        onClick = { onAction(PhotoAction.Choose(ImageSource.GALLERY)) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().testTag(PHOTO_GALLERY_TAG),
    ) {
        Text(text.gallery)
    }
    Button(
        onClick = { onAction(PhotoAction.Choose(ImageSource.CAMERA)) },
        enabled = enabled && state.cameraAvailable,
        modifier = Modifier.fillMaxWidth().testTag(PHOTO_CAMERA_TAG),
    ) {
        Text(text.camera)
    }
}

const val PHOTO_CAMERA_TAG = "photo-camera"
const val PHOTO_GALLERY_TAG = "photo-gallery"
const val PHOTO_CLOSE_TAG = "photo-close"
const val PHOTO_RETRY_TAG = "photo-retry"
const val PHOTO_SOURCE_FAILURE_TAG = "photo-source-failure"
private val DIALOG_WIDTH = 416.dp
private val DIALOG_CORNER_RADIUS = 16.dp
private val DIALOG_PADDING = 16.dp
private val CONTENT_SPACING = 12.dp
private val MIN_PREVIEW_SIZE = 0.dp
private val MAX_PREVIEW_SIZE = 180.dp
private val PREVIEW_CORNER_RADIUS = 12.dp
private val CLOSE_TARGET = 48.dp
private const val PREVIEW_WIDTH_FRACTION = 0.5f
private const val FULL_WEIGHT = 1f
private const val HIDDEN = 0f
