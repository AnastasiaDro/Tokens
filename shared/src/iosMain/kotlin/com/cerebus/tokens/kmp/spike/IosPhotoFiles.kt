package com.cerebus.tokens.kmp.spike

import data.persistence.IosReinforcementRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSUUID
import presentation.photo.ImageSource
import presentation.photo.PhotoFileAdapter
import presentation.photo.PickedPhoto

internal class IosPhotoFiles(
    private val reinforcement: IosReinforcementRepository,
    override val cameraAvailable: Boolean,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) : PhotoFileAdapter {
    override val keepPreparedForRetry = false

    override suspend fun createCapture(): String? = null

    override suspend fun prepare(source: ImageSource, photo: PickedPhoto): String =
        withContext(Dispatchers.Default) {
            val directory = reinforcement.photoDirectory()
            val path = directory / (NSUUID().UUIDString + PHOTO_EXTENSION)
            val bytes = (photo as PickedPhoto.Jpeg).bytes
            require(bytes.isNotEmpty())
            fileSystem.createDirectories(directory)
            try {
                fileSystem.write(path) { write(bytes) }
            } catch (failure: Exception) {
                discard(path.toString())
                throw failure
            }
            path.toString()
        }

    override fun discard(uri: String) {
        try {
            fileSystem.delete(uri.toPath(), mustExist = false)
        } catch (_: Exception) {
            // Keep the reported save error even if best-effort cleanup fails.
        }
    }

    override fun releaseSource(photo: PickedPhoto) = Unit

    private companion object {
        const val PHOTO_EXTENSION = ".jpg"
    }
}
