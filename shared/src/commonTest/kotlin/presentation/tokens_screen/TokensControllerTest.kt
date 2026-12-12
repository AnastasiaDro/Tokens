package presentation.tokens_screen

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
class TokensControllerTest {
    @Test fun settingsStopsVictoryBeforeNavigationAndReturnDoesNotReplayIt() = runTest {
        val repository = FakeBoardRepository()
        val observations = MutableStateFlow(observation(repository))
        val controller = controller(repository, observations)
        controller.onStart()
        runCurrent()
        controller.onAction(TokensCommand.TokenClicked(TOKEN_ID))
        runCurrent()
        assertTrue(controller.state.value.effects.isSoundPlaying)
        controller.onAction(TokensCommand.SettingsClicked)
        assertFalse(controller.state.value.effects.isSoundPlaying)
        controller.onStart()
        observations.value = observation(repository)
        runCurrent()
        assertFalse(controller.state.value.effects.isSoundPlaying)
        assertFalse(controller.state.value.effects.isAnimationRunning)
    }

    @Test fun completionStartsAndExpiresOnlyInForeground() = runTest {
        val repository = FakeBoardRepository()
        val observations = MutableStateFlow(observation(repository))
        val controller = controller(repository, observations)
        controller.onStart()
        runCurrent()
        controller.onAction(TokensCommand.TokenClicked(TOKEN_ID))
        runCurrent()
        assertTrue(controller.state.value.effects.isSoundPlaying)
        advanceTimeBy(WIN_EFFECTS_DURATION_MS)
        runCurrent()
        assertFalse(controller.state.value.effects.isSoundPlaying)
        controller.onAction(TokensCommand.TokenClicked(TOKEN_ID))
        runCurrent()
        controller.onStop()
        controller.onAction(TokensCommand.TokenClicked(TOKEN_ID))
        runCurrent()
        assertFalse(controller.state.value.effects.isAnimationRunning)
    }

    @Test fun failedWriteCanRetryWithoutPublishingVictoryEarly() = runTest {
        val repository = FakeBoardRepository()
        val observations = MutableStateFlow(observation(repository))
        val controller = controller(repository, observations)
        controller.onStart()
        runCurrent()
        repository.failWrite = true
        controller.onAction(TokensCommand.TokenClicked(TOKEN_ID))
        runCurrent()
        assertTrue(controller.state.value.writeFailure)
        assertFalse(controller.state.value.effects.isSoundPlaying)
        assertFalse(repository.board.value.completed)
        repository.failWrite = false
        controller.onAction(TokensCommand.RetryClicked)
        runCurrent()
        assertTrue(repository.board.value.completed)
        assertTrue(controller.state.value.effects.isSoundPlaying)
        assertEquals(EXPECTED_ATTEMPTS, repository.attempts)
    }

    @Test fun navigationUsesCurrentStateAndDoesNotWrite() = runTest {
        val repository = FakeBoardRepository()
        val observations = MutableStateFlow(TokensObservation())
        val destinations = mutableListOf<TokensDestination>()
        val controller = controller(repository, observations, destinations)
        controller.onAction(TokensCommand.SelectCountClicked)
        assertTrue(destinations.isEmpty())
        observations.value = observation(repository)
        runCurrent()
        controller.onAction(TokensCommand.SelectCountClicked)
        controller.onAction(TokensCommand.PhotoClicked)
        controller.onAction(TokensCommand.SettingsClicked)
        assertEquals(listOf(TokensDestination.SelectCount(BOARD_SIZE), TokensDestination.Photo,
            TokensDestination.Settings), destinations)
        assertEquals(NO_ATTEMPTS, repository.attempts)
    }

    private fun kotlinx.coroutines.test.TestScope.controller(
        repository: FakeBoardRepository,
        observations: MutableStateFlow<TokensObservation>,
        destinations: MutableList<TokensDestination> = mutableListOf(),
    ) = TokensController(repository, observations, observations.value, { observations.value }, {},
        { destinations += it }, backgroundScope)

    private fun observation(repository: FakeBoardRepository) = TokensObservation(
        TokensSnapshot(repository.board.value, EffectsSettings(), ReinforcementUiState(true, null)),
        loading = false,
    )

    private class FakeBoardRepository : TokenBoardRepository {
        override val board = MutableStateFlow(TokenBoard(listOf(Token(false, COLOR, TOKEN_ID)), COLOR, INITIAL_BOARD_REVISION))
        override val colorSettings = MutableStateFlow(domain.models.TokenColorSettings(COLOR))
        var failWrite = false
        var attempts = NO_ATTEMPTS
        override suspend fun toggle(id: String): TokenChange {
            attempts++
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
