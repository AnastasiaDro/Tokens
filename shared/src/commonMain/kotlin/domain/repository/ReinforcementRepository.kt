package domain.repository

import kotlinx.coroutines.flow.Flow

data class ReinforcementSettings(val enabled: Boolean = false, val photoUri: String? = null)

interface ReinforcementRepository {
    val settings: Flow<ReinforcementSettings>
    suspend fun setEnabled(enabled: Boolean)
    suspend fun setPhotoUri(uri: String)
}
