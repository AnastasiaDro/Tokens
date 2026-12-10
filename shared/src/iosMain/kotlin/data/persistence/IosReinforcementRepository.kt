package data.persistence

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Required
import kotlinx.serialization.Serializable
import okio.Path
import presentation.tokens_screen.ReinforcementUiState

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
) {
    val settings = store.data.map { document ->
        ReinforcementUiState(document.enabled, document.photoUri?.let { (directory / PHOTO_DIRECTORY / it).toString() })
    }.distinctUntilChanged()

    suspend fun setEnabled(enabled: Boolean) {
        store.updateData { it.copy(enabled = enabled) }
    }

    suspend fun setPhotoName(name: String) {
        require(name.isSafePhotoName())
        store.updateData { it.copy(photoUri = name) }
    }

    fun photoDirectory(): Path = directory / PHOTO_DIRECTORY

}
