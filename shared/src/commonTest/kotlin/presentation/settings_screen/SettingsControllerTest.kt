package presentation.settings_screen

import domain.repository.EffectsSettings
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import presentation.settings_screen.SettingsReducer.observed
import presentation.settings_screen.SettingsReducer.writeFailed
import presentation.settings_screen.SettingsReducer.writeStarted
import presentation.settings_screen.SettingsReducer.writeSucceeded
import presentation.tokens_screen.ReinforcementUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsControllerTest {
    @Test fun savingBlocksAnotherChangeUntilWriteCompletes() = runTest {
        val observations = MutableStateFlow(readyObservation())
        val effects = FakeEffects(observations)
        val gate = CompletableDeferred<Unit>()
        effects.beforeWrite = { gate.await() }
        val controller = controller(observations, effects)

        controller.setSound(false)
        assertTrue(controller.state.value.saving)
        controller.setAnimation(false)
        runCurrent()
        assertEquals(SINGLE_WRITE, effects.attempts)

        gate.complete(Unit)
        runCurrent()
        assertFalse(controller.state.value.saving)
        assertFalse(controller.state.value.effects!!.sound)
        assertTrue(controller.state.value.effects!!.animation)
    }

    @Test fun failedWriteRetriesExactlyOnce() = runTest {
        val observations = MutableStateFlow(readyObservation())
        val effects = FakeEffects(observations)
        val controller = controller(observations, effects)
        effects.failWrite = true

        controller.setAnimation(false)
        runCurrent()
        assertTrue(controller.state.value.writeFailure)
        assertTrue(controller.state.value.effects!!.animation)

        effects.failWrite = false
        controller.retry()
        runCurrent()
        assertFalse(controller.state.value.writeFailure)
        assertFalse(controller.state.value.effects!!.animation)
        assertEquals(RETRY_ATTEMPTS, effects.attempts)
    }

    @Test fun readRecoveryRetriesFailedWriteWithoutDuplicatingPendingWrite() = runTest {
        val observations = MutableStateFlow(readyObservation())
        val effects = FakeEffects(observations)
        val gate = CompletableDeferred<Unit>()
        effects.beforeWrite = { gate.await() }
        var readRetries = NO_RETRIES
        val controller = controller(observations, effects) {
            readRetries++
            observations.value = observations.value.copy(loading = true)
            observations.value
        }

        controller.setSound(false)
        runCurrent()
        observations.value = observations.value.copy(readFailure = true)
        runCurrent()
        effects.failWrite = true
        gate.complete(Unit)
        runCurrent()
        assertTrue(controller.state.value.readFailure)
        assertTrue(controller.state.value.writeFailure)

        effects.failWrite = false
        effects.beforeWrite = {}
        controller.retry()
        runCurrent()
        assertEquals(SINGLE_RETRY, readRetries)
        assertEquals(SINGLE_WRITE, effects.attempts)
        observations.value = readyObservation()
        runCurrent()
        assertEquals(RETRY_ATTEMPTS, effects.attempts)
        assertFalse(controller.state.value.writeFailure)
        assertFalse(controller.state.value.effects!!.sound)
    }

    private fun kotlinx.coroutines.test.TestScope.controller(
        observations: MutableStateFlow<SettingsObservation>,
        effects: FakeEffects,
        retryRead: () -> SettingsObservation = { observations.value },
    ): SettingsController {
        val mutableState = MutableStateFlow(with(SettingsReducer) {
            SettingsUiState().observed(observations.value)
        })
        return SettingsController(
            state = mutableState.asStateFlow(),
            observations = observations,
            applyObservation = { observation ->
                mutableState.update { with(SettingsReducer) { it.observed(observation) } }
            },
            tryStartWrite = {
                val current = mutableState.value
                current.editable && mutableState.compareAndSet(current, with(SettingsReducer) {
                    current.writeStarted()
                })
            },
            onWriteSucceeded = {
                mutableState.update { with(SettingsReducer) { it.writeSucceeded() } }
            },
            onWriteFailed = {
                mutableState.update { with(SettingsReducer) { it.writeFailed() } }
            },
            retryRead = retryRead,
            effects = effects,
            setReinforcementEnabled = {},
            scope = backgroundScope,
        )
    }

    private fun readyObservation(effects: EffectsSettings = EffectsSettings()) = SettingsObservation(
        SettingsSnapshot(TokenSettingsState(TOKEN_COUNT, TOKEN_COLOR), effects,
            ReinforcementUiState(enabled = false, photoUri = null)),
        loading = false,
    )

    private class FakeEffects(
        private val observations: MutableStateFlow<SettingsObservation>,
    ) : WinEffectsRepository {
        override val settings = MutableStateFlow(EffectsSettings())
        var beforeWrite: suspend () -> Unit = {}
        var failWrite = false
        var attempts = NO_WRITES

        override suspend fun setAnimation(enabled: Boolean) = write { it.copy(animation = enabled) }
        override suspend fun setSound(enabled: Boolean) = write { it.copy(sound = enabled) }

        private suspend fun write(change: (EffectsSettings) -> EffectsSettings) {
            attempts++
            beforeWrite()
            if (failWrite) error("Expected write failure")
            val updated = change(settings.value)
            settings.value = updated
            observations.value = observations.value.copy(snapshot = observations.value.snapshot!!.copy(
                effects = updated))
        }
    }

    private companion object {
        const val TOKEN_COUNT = 5
        const val TOKEN_COLOR = -65536
        const val NO_WRITES = 0
        const val NO_RETRIES = 0
        const val SINGLE_WRITE = 1
        const val SINGLE_RETRY = 1
        const val RETRY_ATTEMPTS = 2
    }
}
