package presentation.state

import domain.repository.ReinforcementRepository
import domain.repository.TokenBoardRepository
import domain.repository.WinEffectsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import presentation.settings_screen.SettingsObservation
import presentation.settings_screen.SettingsSnapshot
import presentation.settings_screen.SettingsSource
import presentation.settings_screen.TokenSettingsState
import presentation.tokens_screen.TokensObservation
import presentation.tokens_screen.TokensSnapshot
import presentation.tokens_screen.TokensSource

/** One repository observation for both screens. The caller owns the parent scope. */
class TokensObservationSource(
    tokens: TokenBoardRepository,
    effects: WinEffectsRepository,
    reinforcement: ReinforcementRepository,
    scope: CoroutineScope,
) : AutoCloseable {
    private val mutableState = MutableStateFlow(TokensObservation())
    val state = mutableState.asStateFlow()

    private val requests = Channel<Unit>(Channel.CONFLATED).apply { trySend(Unit) }
    private val observation = scope.launch {
        for (request in requests) {
            try {
                combine(tokens.board, effects.settings, reinforcement.settings, ::TokensSnapshot)
                    .collect { mutableState.value = TokensObservation(it, loading = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.update { it.copy(loading = false, readFailure = true) }
            }
        }
    }.also { job -> job.invokeOnCompletion { requests.close() } }

    val tokensSource = TokensSource({ state.value }, state, ::retry)
    val settingsSource = SettingsSource(
        current = { state.value.toSettingsObservation() },
        observations = state.map { it.toSettingsObservation() },
        retry = ::retry,
    )

    private fun retry() {
        if (!observation.isActive) return
        val current = state.value
        if (current.loading || !current.readFailure) return
        val loading = current.copy(loading = true)
        if (mutableState.compareAndSet(current, loading) && requests.trySend(Unit).isFailure) {
            mutableState.compareAndSet(loading, current)
        }
    }

    override fun close() {
        observation.cancel()
        requests.close()
    }
}

private fun TokensObservation.toSettingsObservation() = SettingsObservation(
    snapshot = snapshot?.let {
        SettingsSnapshot(TokenSettingsState(it.board.count, it.board.color), it.effects, it.reinforcement)
    },
    loading = loading,
    readFailure = readFailure,
)
