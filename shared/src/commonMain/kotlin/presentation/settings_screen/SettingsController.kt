package presentation.settings_screen

import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Shared settings state, writes and retry policy. Platform ViewModels own actions and navigation. */
class SettingsController(
    val state: StateFlow<SettingsUiState>,
    observations: Flow<SettingsObservation>,
    private val applyObservation: (SettingsObservation) -> Unit,
    private val tryStartWrite: () -> Boolean,
    private val onWriteSucceeded: () -> Unit,
    private val onWriteFailed: () -> Unit,
    private val retryRead: () -> SettingsObservation,
    private val effects: WinEffectsRepository,
    private val setReinforcementEnabled: suspend (Boolean) -> Unit,
    private val scope: CoroutineScope,
) {
    private val writes = Mutex()
    private var retryWrite: (suspend () -> Unit)? = null
    private var retryWriteAfterRead = false

    init { scope.launch { observations.collect(::onObservation) } }

    fun setAnimation(enabled: Boolean) = save { effects.setAnimation(enabled) }
    fun setSound(enabled: Boolean) = save { effects.setSound(enabled) }
    fun setReinforcement(enabled: Boolean) = save { setReinforcementEnabled(enabled) }

    fun retry() {
        val current = state.value
        if (current.loading) return
        when {
            current.readFailure -> {
                retryWriteAfterRead = current.writeFailure && retryWrite != null
                onObservation(retryRead())
            }
            current.writeFailure && !current.saving -> retryFailedWrite()
        }
    }

    private fun onObservation(observation: SettingsObservation) {
        applyObservation(observation)
        if (!observation.loading && !observation.readFailure && observation.snapshot != null &&
            retryWriteAfterRead) {
            retryWriteAfterRead = false
            retryFailedWrite()
        }
    }

    private fun retryFailedWrite() {
        val write = retryWrite ?: return
        retryWrite = null
        save(write)
    }

    private fun save(write: suspend () -> Unit) {
        if (!tryStartWrite()) return
        retryWrite = null
        scope.launch {
            writes.withLock {
                try {
                    write()
                    onWriteSucceeded()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    retryWrite = write
                    onWriteFailed()
                }
            }
        }
    }
}
