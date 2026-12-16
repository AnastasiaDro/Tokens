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
import presentation.photo.PhotoSelectionState
import presentation.photo.SharedPhotoDialog
import presentation.photo.photoDialogText
import presentation.photo.photoPreviewText

@Composable
internal fun PhotoScreen(
    state: PhotoSelectionState,
    onAction: (PhotoAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val text = photoDialogText()
    val close = stringResource(R.string.close_photo_dialog)
    SharedPhotoDialog(
        state = state,
        onAction = onAction,
        text = text,
        appearance = PhotoDialogAppearance.Android,
        modifier = modifier,
        closeIcon = {
            Icon(painterResource(R.drawable.ic_close), close, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
    ) { uri, position ->
        val preview = photoPreviewText()
        PhotoPreview(uri, text.title, preview.loading, preview.unavailable, position)
    }
}
