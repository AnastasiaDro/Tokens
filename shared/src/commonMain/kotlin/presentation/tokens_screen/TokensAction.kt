package presentation.tokens_screen

sealed interface TokensAction {
    data object UserInteraction : TokensAction
    data class TokenClicked(val id: String) : TokensAction
    data object ClearClicked : TokensAction
    data object RetryClicked : TokensAction
    data object SelectCountClicked : TokensAction
    data class CountDialog(val action: SelectTokensNumberAction) : TokensAction
    data object SettingsClicked : TokensAction
    data object PhotoClicked : TokensAction
}
