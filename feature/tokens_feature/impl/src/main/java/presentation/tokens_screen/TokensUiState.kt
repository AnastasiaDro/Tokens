package presentation.tokens_screen

import presentation.state.SettingsSnapshot
import presentation.state.SettingsSnapshotState

sealed interface TokensAction {
    data class TokenClicked(val id: String) : TokensAction
    data object ClearClicked : TokensAction
    data object RetryClicked : TokensAction
    data object SelectCountClicked : TokensAction
    data object SettingsClicked : TokensAction
    data object PhotoClicked : TokensAction
    data class Observed(val source: SettingsSnapshotState) : TokensAction
    data object Loading : TokensAction
    data class Loaded(val snapshot: SettingsSnapshot) : TokensAction
    data object ReadFailed : TokensAction
    data object WriteStarted : TokensAction
    data object WriteSucceeded : TokensAction
    data object WriteFailed : TokensAction
    data class Effects(val effects: WinEffectsState) : TokensAction
}
