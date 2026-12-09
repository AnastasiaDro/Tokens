package presentation.tokens_screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.flow.map
import presentation.state.SettingsSnapshot
import presentation.state.SettingsSnapshotSource
import presentation.state.SettingsSnapshotState

class TokensViewModel(
    tokens: TokenBoardRepository,
    private val source: SettingsSnapshotSource,
    internal val navigator: TokensNavigator,
) : ViewModel() {
    private val controller = TokensController(
        tokens = tokens,
        observations = source.state.map { it.toObservation() },
        initialObservation = source.state.value.toObservation(),
        currentObservation = { source.state.value.toObservation() },
        retryObservation = source::retry,
        navigate = { destination ->
            when (destination) {
                is TokensDestination.SelectCount -> navigator.selectCount(destination.count)
                TokensDestination.Settings -> navigator.settings()
                TokensDestination.Photo -> navigator.photo()
            }
        },
        scope = viewModelScope,
    )
    val state = controller.state

    fun onAction(action: TokensAction) {
        controller.onAction(when (action) {
            is TokensAction.TokenClicked -> TokensCommand.TokenClicked(action.id)
            TokensAction.ClearClicked -> TokensCommand.ClearClicked
            TokensAction.RetryClicked -> TokensCommand.RetryClicked
            TokensAction.SelectCountClicked -> TokensCommand.SelectCountClicked
            TokensAction.SettingsClicked -> TokensCommand.SettingsClicked
            TokensAction.PhotoClicked -> TokensCommand.PhotoClicked
            is TokensAction.Observed -> TokensCommand.Observed(action.source.toObservation())
            TokensAction.Loading -> TokensCommand.Loading
            is TokensAction.Loaded -> TokensCommand.Loaded(action.snapshot.toTokensSnapshot())
            TokensAction.ReadFailed -> TokensCommand.ReadFailed
            TokensAction.WriteStarted -> TokensCommand.WriteStarted
            TokensAction.WriteSucceeded -> TokensCommand.WriteSucceeded
            TokensAction.WriteFailed -> TokensCommand.WriteFailed
            is TokensAction.Effects -> TokensCommand.Effects(action.effects)
        })
    }

    fun onStart() = controller.onStart()
    fun onStop() = controller.onStop()
    fun stopWinEffects() = controller.stopWinEffects()
}

private fun SettingsSnapshotState.toObservation() = TokensObservation(snapshot?.toTokensSnapshot(), loading, readFailure)

private fun SettingsSnapshot.toTokensSnapshot() = TokensSnapshot(
    board,
    effects,
    ReinforcementUiState(reinforcement.enabled, reinforcement.photoUri),
)
