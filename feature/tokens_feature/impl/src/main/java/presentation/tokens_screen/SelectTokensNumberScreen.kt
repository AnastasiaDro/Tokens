package presentation.tokens_screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import com.cerebus.tokens.core.ui.GuardedDialogProperties
import com.cerebus.tokens.core.ui.NavigationDialog

@Composable
internal fun SelectTokensNumberScreen(
    state: SelectTokensNumberUiState,
    onAction: (SelectTokensNumberAction) -> Unit,
) {
    SharedCountDialog(state, onAction, text = countDialogText(state))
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
