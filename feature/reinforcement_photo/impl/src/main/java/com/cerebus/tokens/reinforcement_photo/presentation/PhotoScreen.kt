package com.cerebus.tokens.reinforcement_photo.presentation

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.cerebus.tokens.core.ui.PhotoPreview
import com.cerebus.tokens.reinforcement_photo.R
import presentation.photo.PhotoAction
import presentation.photo.PhotoDialogAppearance
import presentation.photo.PhotoDialogText
import presentation.photo.PhotoSelectionState
import presentation.photo.SharedPhotoDialog
import com.cerebus.tokens.core.ui.R as CoreR

@Composable
internal fun PhotoScreen(
    state: PhotoSelectionState,
    onAction: (PhotoAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.photo_title)
    val close = stringResource(R.string.close_photo_dialog)
    SharedPhotoDialog(
        state = state,
        onAction = onAction,
        text = PhotoDialogText(
            title = title,
            gallery = stringResource(R.string.from_gallery),
            camera = stringResource(R.string.make_a_photo),
            close = close,
            readRetry = stringResource(CoreR.string.storage_read_error),
            writeRetry = stringResource(CoreR.string.storage_write_error),
            sourceFailure = stringResource(R.string.photo_source_unavailable),
        ),
        appearance = PhotoDialogAppearance.Android,
        modifier = modifier,
        closeIcon = {
            Icon(painterResource(R.drawable.ic_close), close, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
    ) { uri, position ->
        PhotoPreview(uri, title, position)
    }
}
