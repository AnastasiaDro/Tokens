package presentation.tokens_screen

sealed interface TokensAction {
    data class TokenClicked(val id: String) : TokensAction
    data object ClearClicked : TokensAction
    data object RetryClicked : TokensAction
    data object SelectCountClicked : TokensAction
    data object SettingsClicked : TokensAction
    data object PhotoClicked : TokensAction
}
