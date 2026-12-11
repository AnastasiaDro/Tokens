package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import org.jetbrains.compose.resources.stringResource
import tokens.shared.generated.resources.Res
import tokens.shared.generated.resources.photo_unavailable
import tokens.shared.generated.resources.reinforcement_photo
import org.jetbrains.skia.Image as SkiaImage

@Composable
internal fun IosPhotoPreview(path: String?, modifier: Modifier = Modifier) {
    val photoDescription = stringResource(Res.string.reinforcement_photo)
    key(path) {
        val state by produceState<PhotoPreviewState>(
            if (path == null) PhotoPreviewState.Empty else PhotoPreviewState.Loading,
        ) {
            if (path != null) value = loadPhoto(path)?.let(PhotoPreviewState::Ready)
                ?: PhotoPreviewState.Unavailable
        }
        Box(modifier, contentAlignment = Alignment.Center) {
            when (val photo = state) {
                is PhotoPreviewState.Ready -> Image(photo.bitmap, photoDescription,
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                PhotoPreviewState.Unavailable -> Text(stringResource(Res.string.photo_unavailable),
                    style = MaterialTheme.typography.labelLarge)
                PhotoPreviewState.Empty, PhotoPreviewState.Loading -> Text("＋",
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private sealed interface PhotoPreviewState {
    data object Empty : PhotoPreviewState
    data object Loading : PhotoPreviewState
    data object Unavailable : PhotoPreviewState
    data class Ready(val bitmap: ImageBitmap) : PhotoPreviewState
}

private suspend fun loadPhoto(path: String): ImageBitmap? = withContext(Dispatchers.Default) {
    try {
        val bytes = FileSystem.SYSTEM.read(path.toPath()) { readByteArray() }
        SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
    } catch (_: Exception) {
        null
    }
}
