package com.cerebus.tokens.reinforcement_photo.presentation

import androidx.lifecycle.SavedStateHandle
import com.cerebus.tokens.data.reinforcement.ReinforcementRepository
import com.cerebus.tokens.reinforcement_photo.PhotoFiles
import presentation.photo.ImageSource
import presentation.photo.PhotoFileAdapter
import presentation.photo.PhotoNavigator
import presentation.photo.PhotoViewModel
import presentation.photo.PickedPhoto

// Preserve the default ViewModelProvider key used by existing Android dialog entries.
class ChangePhotoViewModel(
    repository: ReinforcementRepository,
    files: PhotoFiles,
    savedState: SavedStateHandle,
    navigator: PhotoNavigator,
) : PhotoViewModel(repository, AndroidPhotoFileAdapter(files), savedState, navigator)

private class AndroidPhotoFileAdapter(private val files: PhotoFiles) : PhotoFileAdapter {
    override val cameraAvailable = true
    override val keepPreparedForRetry = true

    override suspend fun createCapture() = files.createCapture()

    override suspend fun prepare(source: ImageSource, photo: PickedPhoto): String {
        val uri = (photo as PickedPhoto.Uri).value
        return when (source) {
            ImageSource.CAMERA -> uri.also { files.validateCapture(it) }
            ImageSource.GALLERY -> files.importGallery(uri)
        }
    }

    override fun discard(uri: String) = files.discard(uri)

    override fun releaseSource(photo: PickedPhoto) = files.releaseSource((photo as PickedPhoto.Uri).value)
}
