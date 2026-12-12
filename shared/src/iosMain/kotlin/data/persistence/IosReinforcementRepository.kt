package data.persistence

import androidx.datastore.core.DataStore
import domain.repository.ReinforcementRepository
import domain.repository.ReinforcementSettings
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Required
import kotlinx.serialization.Serializable
import okio.Path

@Serializable
internal data class ReinforcementDocument(
    @Required val version: Int = FORMAT_VERSION,
    @Required val migrated: Boolean = false,
    @Required val enabled: Boolean = false,
    @Required val photoUri: String? = null,
)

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
    private val store: DataStore<ReinforcementDocument>,
    private val directory: Path,
) : ReinforcementRepository {
    override val settings = store.data.map { document ->
        ReinforcementSettings(document.enabled, document.photoUri?.let { (directory / PHOTO_DIRECTORY / it).toString() })
    }.distinctUntilChanged()

    override suspend fun setEnabled(enabled: Boolean) {
        store.updateData { it.copy(enabled = enabled) }
    }

    override suspend fun setPhotoUri(uri: String) {
        val name = uri.substringAfterLast('/')
        require(uri == (photoDirectory() / name).toString())
        require(name.isSafePhotoName())
        store.updateData { it.copy(photoUri = name) }
    }

    fun photoDirectory(): Path = directory / PHOTO_DIRECTORY

}
