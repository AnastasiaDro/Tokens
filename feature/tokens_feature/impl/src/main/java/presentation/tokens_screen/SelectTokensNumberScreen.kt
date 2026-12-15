package presentation.tokens_screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import com.cerebus.tokens.core.ui.GuardedDialogProperties
import com.cerebus.tokens.core.ui.NavigationDialog
import androidx.compose.ui.res.stringResource
import com.cerebus.tokens.feature.tokens_feature.R
import com.cerebus.tokens.core.ui.R as CoreR

@Composable
internal fun SelectTokensNumberScreen(
    state: SelectTokensNumberUiState,
    onAction: (SelectTokensNumberAction) -> Unit,
) {
    SharedCountDialog(state, onAction, text = CountDialogText(
        title = stringResource(R.string.changeChips),
        quickSelection = stringResource(R.string.quick_count_selection),
        range = stringResource(R.string.token_count_range, state.minimum, state.maximum),
        saveError = stringResource(CoreR.string.storage_save_error),
        cancel = stringResource(CoreR.string.cancel),
        confirm = stringResource(CoreR.string.OK),
    ))
}

@Composable
internal fun AndroidCountDialog(
    state: SelectTokensNumberUiState,
    onAction: (SelectTokensNumberAction) -> Unit,
) {
    val cancel = { onAction(SelectTokensNumberAction.Cancel) }
    Dialog(onDismissRequest = cancel, properties = GuardedDialogProperties) {
        NavigationDialog(onDismissRequest = cancel) {
            SelectTokensNumberScreen(state, onAction)
        }
    }
}
