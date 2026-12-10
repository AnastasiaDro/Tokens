package com.cerebus.tokens.kmp.spike

import data.persistence.IosRepositories
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import presentation.tokens_screen.TokensObservation
import presentation.tokens_screen.TokensSnapshot

/** Observes the persisted board and effects used by the iOS token controller. */
internal class IosTokensSource(repositories: IosRepositories, private val scope: CoroutineScope) {
    private val mutableState = MutableStateFlow(TokensObservation())
    val state = mutableState.asStateFlow()
    private val requests = Channel<Unit>(Channel.CONFLATED)

    init {
        requests.trySend(Unit)
        scope.launch {
            for (request in requests) {
                try {
                    combine(repositories.tokens.board, repositories.effects.settings,
                        repositories.reinforcement.settings) { board, effects, reinforcement ->
                        TokensObservation(TokensSnapshot(board, effects, reinforcement), loading = false)
                    }.collect { mutableState.value = it }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableState.update { it.copy(loading = false, readFailure = true) }
                }
            }
        }
    }

    fun retry() {
        if (!scope.isActive) return
        val current = state.value
        if (current.loading || !current.readFailure) return
        if (mutableState.compareAndSet(current, current.copy(loading = true))) requests.trySend(Unit)
    }
}
