package data.persistence

import androidx.datastore.core.DataStore
import data.reinforcement.ReinforcementDocument
import data.reinforcement.SharedReinforcementRepository
import domain.repository.ReinforcementRepository
import okio.Path

private const val PHOTO_DIRECTORY = "Photos"
private const val PHOTO_EXTENSION = ".jpg"

internal fun reinforcementDocumentCodec() = JsonDocumentCodec(
    ReinforcementDocument.serializer(), { ReinforcementDocument() },
) { document ->
    document.version == FORMAT_VERSION &&
        (document.photoUri == null || document.photoUri.isSafePhotoName())
}

private fun String.isSafePhotoName() = isNotBlank() && !contains('/') && !contains('\\') &&
    endsWith(PHOTO_EXTENSION)

internal class IosReinforcementRepository(
    store: DataStore<ReinforcementDocument>,
    private val directory: Path,
) : ReinforcementRepository {
    private val delegate = SharedReinforcementRepository(
        store,
        resolvePhotoUri = { name -> name?.let { (photoDirectory() / it).toString() } },
        storedPhotoUri = { uri ->
            val name = uri.substringAfterLast('/')
            require(uri == (photoDirectory() / name).toString())
            require(name.isSafePhotoName())
            name
        },
    )
    override val settings = delegate.settings

    override suspend fun setEnabled(enabled: Boolean) = delegate.setEnabled(enabled)
    override suspend fun setPhotoUri(uri: String) = delegate.setPhotoUri(uri)

    fun photoDirectory(): Path = directory / PHOTO_DIRECTORY

}
