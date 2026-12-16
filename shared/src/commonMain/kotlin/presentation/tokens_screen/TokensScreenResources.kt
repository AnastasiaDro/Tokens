package presentation.tokens_screen

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource
import tokens.shared.generated.resources.*

@Composable
fun tokensScreenText(): TokensScreenText = TokensScreenText(
    loading = stringResource(Res.string.tokens_loading),
    readRetry = stringResource(Res.string.tokens_read_retry),
    writeRetry = stringResource(Res.string.save_retry),
    token = stringResource(Res.string.token_description),
    checked = stringResource(Res.string.token_checked),
    unchecked = stringResource(Res.string.token_unchecked),
    selectCount = stringResource(Res.string.tokens_count),
    clear = stringResource(Res.string.clear_tokens),
    settings = stringResource(Res.string.settings_title),
    photo = stringResource(Res.string.reinforcement_photo),
    menu = stringResource(Res.string.board_menu),
)

@Composable
fun countDialogText(state: SelectTokensNumberUiState): CountDialogText = CountDialogText(
    title = stringResource(Res.string.tokens_count),
    quickSelection = stringResource(Res.string.quick_selection),
    range = stringResource(Res.string.count_range, state.minimum, state.maximum),
    saveError = stringResource(Res.string.save_error),
    cancel = stringResource(Res.string.cancel),
    confirm = stringResource(Res.string.confirm_ok),
)
