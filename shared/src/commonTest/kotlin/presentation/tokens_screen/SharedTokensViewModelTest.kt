package presentation.tokens_screen

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.test.resetMain
import kotlin.test.AfterTest

import domain.models.Token
import domain.repository.EffectsSettings
import domain.repository.INITIAL_BOARD_REVISION
import domain.repository.TokenBoard
import domain.repository.TokenBoardRepository
import domain.repository.TokenChange
import domain.repository.WIN_EFFECTS_DURATION_MS
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SharedTokensViewModelTest {
    private val store = ViewModelStore()

    @AfterTest
    fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }


    @Test fun keepScreenOnExpiresFromLastTouchAndClearsWhenBoardStops() = runTest {
        val repository = FakeBoardRepository()
        val disabled = observation(repository)
        val enabled = disabled.copy(snapshot = disabled.snapshot!!.copy(effects = EffectsSettings(keepBoardScreenOn = true)))
        val observations = MutableStateFlow(disabled)
        val model = viewModel(repository, observations)
        model.onStart()
        model.onAction(TokensAction.UserInteraction)
        assertFalse(model.state.value.shouldKeepScreenOn)

        observations.value = enabled
        runCurrent()
        assertTrue(model.state.value.shouldKeepScreenOn)
        val duration = KEEP_SCREEN_ON_DURATION.inWholeMilliseconds
        val lastSecond = 1_000L
        advanceTimeBy(duration - lastSecond)
        model.onAction(TokensAction.UserInteraction)
        runCurrent()
        advanceTimeBy(duration - lastSecond)
        assertTrue(model.state.value.shouldKeepScreenOn)
        advanceTimeBy(lastSecond)
        runCurrent()
        assertFalse(model.state.value.shouldKeepScreenOn)

        model.onAction(TokensAction.UserInteraction)
        assertTrue(model.state.value.shouldKeepScreenOn)
        model.onStop()
        model.onAction(TokensAction.UserInteraction)
        assertFalse(model.state.value.shouldKeepScreenOn)
        model.onStart()
        assertTrue(model.state.value.shouldKeepScreenOn)
        observations.value = disabled
        runCurrent()
        assertFalse(model.state.value.shouldKeepScreenOn)
    }

    @Test fun settingsStopsVictoryBeforeNavigationAndReturnDoesNotReplayIt() = runTest {
        val repository = FakeBoardRepository()
        val observations = MutableStateFlow(observation(repository))
        val viewModel = viewModel(repository, observations)
        viewModel.onStart()
        runCurrent()
        viewModel.onAction(TokensAction.TokenClicked(TOKEN_ID))
        runCurrent()
        assertTrue(viewModel.state.value.effects.isSoundPlaying)
        viewModel.onAction(TokensAction.SettingsClicked)
        assertFalse(viewModel.state.value.effects.isSoundPlaying)
        viewModel.onStart()
        observations.value = observation(repository)
        runCurrent()
        assertFalse(viewModel.state.value.effects.isSoundPlaying)
        assertFalse(viewModel.state.value.effects.isAnimationRunning)
    }

    @Test fun completionStartsAndExpiresOnlyInForeground() = runTest {
        val repository = FakeBoardRepository()
        val observations = MutableStateFlow(observation(repository))
        val viewModel = viewModel(repository, observations)
        viewModel.onStart()
        runCurrent()
        viewModel.onAction(TokensAction.TokenClicked(TOKEN_ID))
        runCurrent()
        assertTrue(viewModel.state.value.effects.isSoundPlaying)
        advanceTimeBy(WIN_EFFECTS_DURATION_MS)
        runCurrent()
        assertFalse(viewModel.state.value.effects.isSoundPlaying)
        viewModel.onAction(TokensAction.TokenClicked(TOKEN_ID))
        runCurrent()
        viewModel.onStop()
        viewModel.onAction(TokensAction.TokenClicked(TOKEN_ID))
        runCurrent()
        assertFalse(viewModel.state.value.effects.isAnimationRunning)
    }

    @Test fun failedWriteCanRetryWithoutPublishingVictoryEarly() = runTest {
        val repository = FakeBoardRepository()
        val observations = MutableStateFlow(observation(repository))
        val viewModel = viewModel(repository, observations)
        viewModel.onStart()
        runCurrent()
        repository.failWrite = true
        viewModel.onAction(TokensAction.TokenClicked(TOKEN_ID))
        runCurrent()
        assertTrue(viewModel.state.value.writeFailure)
        assertFalse(viewModel.state.value.effects.isSoundPlaying)
        assertFalse(repository.board.value.completed)
        repository.failWrite = false
        viewModel.onAction(TokensAction.RetryClicked)
        runCurrent()
        assertTrue(repository.board.value.completed)
        assertTrue(viewModel.state.value.effects.isSoundPlaying)
        assertEquals(EXPECTED_ATTEMPTS, repository.attempts)
    }

    @Test fun navigationUsesCurrentStateAndDoesNotWrite() = runTest {
        val repository = FakeBoardRepository()
        val observations = MutableStateFlow(TokensObservation())
        val destinations = mutableListOf<RecordingTokensNavigator.Destination>()
        val viewModel = viewModel(repository, observations, destinations)
        viewModel.onAction(TokensAction.SelectCountClicked)
        assertTrue(destinations.isEmpty())
        observations.value = observation(repository)
        runCurrent()
        viewModel.onAction(TokensAction.SelectCountClicked)
        assertEquals(BOARD_SIZE, viewModel.countDialog.value?.count)
        viewModel.onAction(TokensAction.CountDialog(SelectTokensNumberAction.Cancel))
        viewModel.onAction(TokensAction.PhotoClicked)
        viewModel.onAction(TokensAction.SettingsClicked)
        assertEquals(listOf(RecordingTokensNavigator.Destination.Photo,
            RecordingTokensNavigator.Destination.Settings), destinations)
        assertEquals(NO_ATTEMPTS, repository.attempts)
    }

    @Test fun pendingCompletionAfterFastReturnDoesNotPlayVictory() = runTest {
        val repository = FakeBoardRepository()
        val observations = MutableStateFlow(observation(repository))
        val viewModel = viewModel(repository, observations)
        val gate = CompletableDeferred<Unit>()
        repository.beforeWrite = { gate.await() }
        viewModel.onStart()
        viewModel.onAction(TokensAction.TokenClicked(TOKEN_ID))
        runCurrent()
        viewModel.onAction(TokensAction.SettingsClicked)
        viewModel.onStart()
        gate.complete(Unit)
        runCurrent()
        observations.value = observation(repository)
        runCurrent()
        assertTrue(viewModel.state.value.board!!.tokens.single().checked)
        assertFalse(viewModel.state.value.effects.isAnimationRunning)
        assertFalse(viewModel.state.value.effects.isSoundPlaying)
    }

    private fun kotlinx.coroutines.test.TestScope.viewModel(
        repository: FakeBoardRepository,
        observations: MutableStateFlow<TokensObservation>,
        destinations: MutableList<RecordingTokensNavigator.Destination> = mutableListOf(),
    ): TokensViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val source = TokensSource({ observations.value }, observations, {})
        val navigator = RecordingTokensNavigator()
        navigator.bind { destinations += it }
        val factory = viewModelFactory { initializer { TokensViewModel(repository, source, navigator, CountDialogDelegate(SavedStateHandle(), repository::resize)) } }
        return ViewModelProvider.create(store, factory)[TokensViewModel::class]
    }

    private fun observation(repository: FakeBoardRepository) = TokensObservation(
        TokensSnapshot(repository.board.value, EffectsSettings(), ReinforcementUiState(true, null)),
        loading = false,
    )

    private class FakeBoardRepository : TokenBoardRepository {
        override val board = MutableStateFlow(TokenBoard(listOf(Token(false, COLOR, TOKEN_ID)), COLOR, INITIAL_BOARD_REVISION))
        override val colorSettings = MutableStateFlow(domain.models.TokenColorSettings(COLOR))
        var beforeWrite: suspend () -> Unit = {}
        var failWrite = false
        var attempts = NO_ATTEMPTS
        override suspend fun toggle(id: String): TokenChange {
            attempts++
            beforeWrite()
            if (failWrite) error("Expected write failure")
            val current = board.value
            val next = current.copy(tokens = current.tokens.map {
                if (it.id == id) it.copy(isChecked = !it.isChecked) else it
            }, revision = current.revision + REVISION_STEP)
            board.value = next
            return TokenChange(next, true, !current.completed && next.completed)
        }
        override suspend fun setChecked(id: String, checked: Boolean): TokenChange = error("Unused")
        override suspend fun resize(count: Int) = error("Unused")
        override suspend fun setColor(color: Int) = error("Unused")
        override suspend fun clear() { board.value = board.value.copy(tokens = board.value.tokens.map { it.copy(isChecked = false) }) }
    }

    private companion object {
        const val TOKEN_ID = "token-id"
        const val COLOR = -65536
        const val BOARD_SIZE = 1
        const val REVISION_STEP = 1L
        const val NO_ATTEMPTS = 0
        const val EXPECTED_ATTEMPTS = 2
    }
}
