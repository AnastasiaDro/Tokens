package com.cerebus.tokens.reinforcement_photo.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.cerebus.tokens.core.ui.PhotoPreview
import presentation.photo.PhotoAction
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
    SharedPhotoDialog(
        state = state,
        onAction = onAction,
        text = text,
        modifier = modifier,
    ) { uri, position ->
        val preview = photoPreviewText()
        PhotoPreview(uri, text.title, preview.loading, preview.unavailable, position)
    }
}
