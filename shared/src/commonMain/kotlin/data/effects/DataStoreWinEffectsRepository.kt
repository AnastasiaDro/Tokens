package data.effects

import androidx.datastore.core.DataStore
import data.persistence.EffectsDocument
import domain.repository.EffectsSettings
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreWinEffectsRepository(
    private val store: DataStore<EffectsDocument>,
) : WinEffectsRepository {
    override val settings = store.data.map { EffectsSettings(it.animation, it.sound, it.keepBoardScreenOn) }.distinctUntilChanged()
    override suspend fun setAnimation(enabled: Boolean) { store.updateData { it.copy(animation = enabled) } }
    override suspend fun setKeepBoardScreenOn(enabled: Boolean) {
        store.updateData { it.copy(keepBoardScreenOn = enabled) }
    }
    override suspend fun setSound(enabled: Boolean) { store.updateData { it.copy(sound = enabled) } }
}

