package data.reinforcement

import androidx.datastore.core.DataStore
import data.persistence.FORMAT_VERSION
import domain.repository.ReinforcementRepository
import domain.repository.ReinforcementSettings
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Required
import kotlinx.serialization.Serializable

@Serializable
data class ReinforcementDocument(
    @Required val version: Int = FORMAT_VERSION,
    @Required val migrated: Boolean = false,
    @Required val enabled: Boolean = false,
    @Required val photoUri: String? = null,
)

class SharedReinforcementRepository(
    private val store: DataStore<ReinforcementDocument>,
    private val resolvePhotoUri: (String?) -> String? = { it },
    private val storedPhotoUri: (String) -> String = { it },
) : ReinforcementRepository {
    override val settings = store.data.map { document ->
        ReinforcementSettings(document.enabled, resolvePhotoUri(document.photoUri))
    }.distinctUntilChanged()

    override suspend fun setEnabled(enabled: Boolean) {
        store.updateData { it.copy(enabled = enabled) }
    }

    override suspend fun setPhotoUri(uri: String) {
        val stored = storedPhotoUri(uri)
        store.updateData { it.copy(photoUri = stored) }
    }
}
