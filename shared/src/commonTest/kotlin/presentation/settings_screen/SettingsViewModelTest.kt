package presentation.settings_screen

import presentation.tokens_screen.CountDialogDelegate
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import domain.repository.EffectsSettings
import domain.repository.TokenBoardRepository
import domain.models.TokenColorSettings
import kotlinx.coroutines.flow.flowOf
import domain.repository.ReinforcementRepository
import domain.repository.ReinforcementSettings
import domain.repository.WinEffectsRepository
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import presentation.tokens_screen.ReinforcementUiState

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val store = ViewModelStore()

    @AfterTest fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    @Test fun keepScreenOnRequiresConfirmationEvenAfterRestoringTheDialog() = runTest {
        val observations = MutableStateFlow(readyObservation())
        val effects = FakeEffects(observations)
        val handle = SavedStateHandle()
        val first = viewModel(observations, effects, handle = handle)
        first.onAction(SettingsAction.KeepBoardScreenOnChanged(true))
        assertTrue(first.state.value.keepScreenOnDialogOpen)
        assertFalse(first.state.value.effects!!.keepBoardScreenOn)
        assertEquals(NO_WRITES, effects.attempts)

        store.clear()
        val restored = viewModel(observations, effects, handle = handle)
        assertTrue(restored.state.value.keepScreenOnDialogOpen)
        restored.onAction(SettingsAction.DismissKeepScreenOnDialog)
        restored.onAction(SettingsAction.ConfirmKeepScreenOn)
        runCurrent()
        assertFalse(restored.state.value.keepScreenOnDialogOpen)
        assertEquals(NO_WRITES, effects.attempts)

        restored.onAction(SettingsAction.KeepBoardScreenOnChanged(true))
        effects.failWrite = true
        restored.onAction(SettingsAction.ConfirmKeepScreenOn)
        restored.onAction(SettingsAction.ConfirmKeepScreenOn)
        restored.onAction(SettingsAction.DismissKeepScreenOnDialog)
        runCurrent()
        assertTrue(restored.state.value.keepScreenOnDialogOpen)
        assertTrue(restored.state.value.keepScreenOnSaveFailed)
        assertEquals(SINGLE_WRITE, effects.attempts)

        effects.failWrite = false
        restored.onAction(SettingsAction.ConfirmKeepScreenOn)
        runCurrent()
        assertFalse(restored.state.value.keepScreenOnDialogOpen)
        assertTrue(restored.state.value.effects!!.keepBoardScreenOn)
        restored.onAction(SettingsAction.KeepBoardScreenOnChanged(false))
        runCurrent()
        assertFalse(restored.state.value.keepScreenOnDialogOpen)
        assertFalse(restored.state.value.effects!!.keepBoardScreenOn)
    }

    @Test fun clearingOwnerCancelsObservationAndReopeningUsesFreshNavigator() = runTest {
        val observations = MutableStateFlow(readyObservation())
        val effects = FakeEffects(observations)
        val first = viewModel(observations, effects)
        runCurrent()
        assertEquals(SINGLE_SUBSCRIPTION, observations.subscriptionCount.value)
        store.clear()
        runCurrent()
        assertEquals(NO_SUBSCRIPTIONS, observations.subscriptionCount.value)
        val reopened = viewModel(observations, effects)
        runCurrent()
        assertTrue(first !== reopened && first.navigator !== reopened.navigator)
        assertEquals(SINGLE_SUBSCRIPTION, observations.subscriptionCount.value)
    }

    @Test fun savingBlocksAnotherChangeUntilWriteCompletes() = runTest {
        val observations = MutableStateFlow(readyObservation())
        val effects = FakeEffects(observations)
        val gate = CompletableDeferred<Unit>()
        effects.beforeWrite = { gate.await() }
        val viewModel = viewModel(observations, effects)

        viewModel.onAction(SettingsAction.SoundChanged(false))
        assertTrue(viewModel.state.value.saving)
        viewModel.onAction(SettingsAction.AnimationChanged(false))
        runCurrent()
        assertEquals(SINGLE_WRITE, effects.attempts)

        gate.complete(Unit)
        runCurrent()
        assertFalse(viewModel.state.value.saving)
        assertFalse(viewModel.state.value.effects!!.sound)
        assertTrue(viewModel.state.value.effects!!.animation)
    }

    @Test fun failedWriteRetriesExactlyOnce() = runTest {
        val observations = MutableStateFlow(readyObservation())
        val effects = FakeEffects(observations)
        val viewModel = viewModel(observations, effects)
        effects.failWrite = true

        viewModel.onAction(SettingsAction.AnimationChanged(false))
        runCurrent()
        assertTrue(viewModel.state.value.writeFailure)
        assertTrue(viewModel.state.value.effects!!.animation)

        effects.failWrite = false
        viewModel.onAction(SettingsAction.RetryClicked)
        runCurrent()
        assertFalse(viewModel.state.value.writeFailure)
        assertFalse(viewModel.state.value.effects!!.animation)
        assertEquals(RETRY_ATTEMPTS, effects.attempts)
    }

    @Test fun readRecoveryRetriesFailedWriteWithoutDuplicatingPendingWrite() = runTest {
        val observations = MutableStateFlow(readyObservation())
        val effects = FakeEffects(observations)
        val gate = CompletableDeferred<Unit>()
        effects.beforeWrite = { gate.await() }
        var readRetries = NO_RETRIES
        val viewModel = viewModel(observations, effects) {
            readRetries++
            observations.value = observations.value.copy(loading = true)
        }

        viewModel.onAction(SettingsAction.SoundChanged(false))
        runCurrent()
        observations.value = observations.value.copy(readFailure = true)
        runCurrent()
        effects.failWrite = true
        gate.complete(Unit)
        runCurrent()
        assertTrue(viewModel.state.value.readFailure)
        assertTrue(viewModel.state.value.writeFailure)

        effects.failWrite = false
        effects.beforeWrite = {}
        viewModel.onAction(SettingsAction.RetryClicked)
        runCurrent()
        assertEquals(SINGLE_RETRY, readRetries)
        assertEquals(SINGLE_WRITE, effects.attempts)
        observations.value = readyObservation()
        runCurrent()
        assertEquals(RETRY_ATTEMPTS, effects.attempts)
        assertFalse(viewModel.state.value.writeFailure)
        assertFalse(viewModel.state.value.effects!!.sound)
    }

    private fun kotlinx.coroutines.test.TestScope.viewModel(
        observations: MutableStateFlow<SettingsObservation>,
        effects: FakeEffects,
        handle: SavedStateHandle = SavedStateHandle(),
        retryRead: () -> Unit = {},
    ): SettingsViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val source = SettingsSource({ observations.value }, observations, retryRead)
        val factory = viewModelFactory {
            initializer {
                SettingsViewModel(source, SettingsWriteDelegate(effects, FakeReinforcement), RecordingSettingsNavigator(), CountDialogDelegate(SavedStateHandle()) { error("Unexpected resize") }, ColorDialogDelegate(ReadOnlyBoard, SavedStateHandle()), handle)
            }
        }
        return ViewModelProvider.create(store, factory)[SettingsViewModel::class]
    }

    private object ReadOnlyBoard : TokenBoardRepository {
        override val board get() = error("Unused")
        override val colorSettings = flowOf(TokenColorSettings(color = COLOR))
        override suspend fun toggle(id: String) = error("Unused")
        override suspend fun setChecked(id: String, checked: Boolean) = error("Unused")
        override suspend fun setColor(color: Int) = error("Unused")
        override suspend fun resize(count: Int) = error("Unused")
        override suspend fun clear() = error("Unused")
    }

    private object FakeReinforcement : ReinforcementRepository {
        override val settings = MutableStateFlow(ReinforcementSettings())
        override suspend fun setEnabled(enabled: Boolean) = error("Unexpected photo change")
        override suspend fun setPhotoUri(uri: String) = error("Unexpected photo change")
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
        override suspend fun setKeepBoardScreenOn(enabled: Boolean) = write { it.copy(keepBoardScreenOn = enabled) }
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
        const val COLOR = -1
        const val NO_SUBSCRIPTIONS = 0
        const val SINGLE_SUBSCRIPTION = 1
        const val TOKEN_COUNT = 5
        const val TOKEN_COLOR = -65536
        const val NO_WRITES = 0
        const val NO_RETRIES = 0
        const val SINGLE_WRITE = 1
        const val SINGLE_RETRY = 1
        const val RETRY_ATTEMPTS = 2
    }
}
