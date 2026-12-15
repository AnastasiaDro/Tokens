package presentation.settings_screen

import domain.repository.ReinforcementRepository
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CancellationException

/** One instance per settings entry. Only the last failed operation can be retried. */
class SettingsWriteDelegate(
    private val effects: WinEffectsRepository,
    private val reinforcement: ReinforcementRepository,
) {
    private var failed: (suspend () -> Unit)? = null
    val canRetry: Boolean get() = failed != null

    suspend fun setAnimation(enabled: Boolean) = save { effects.setAnimation(enabled) }
    suspend fun setKeepBoardScreenOn(enabled: Boolean) = save { effects.setKeepBoardScreenOn(enabled) }
    suspend fun setSound(enabled: Boolean) = save { effects.setSound(enabled) }
    suspend fun setReinforcement(enabled: Boolean) = save { reinforcement.setEnabled(enabled) }
    suspend fun retry() = save(checkNotNull(failed))

    private suspend fun save(operation: suspend () -> Unit): Boolean {
        failed = null
        return try {
            operation()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = operation
            false
        }
    }
}
