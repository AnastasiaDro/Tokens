package com.cerebus.tokens.kmp.ios

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import presentation.tokens_screen.CountDialogText
import presentation.tokens_screen.SelectTokensNumberAction
import presentation.tokens_screen.SharedCountDialog
import presentation.tokens_screen.SelectTokensNumberUiState
import tokens.shared.generated.resources.*

@Composable
internal fun IosCountDialog(
    state: SelectTokensNumberUiState,
    onAction: (SelectTokensNumberAction) -> Unit,
) {
    IosSettingsModal(onDismiss = { onAction(SelectTokensNumberAction.Cancel) }) {
        Box(Modifier.pointerInput(Unit) { detectTapGestures { /* Keep taps inside the dialog. */ } }) {
            SharedCountDialog(
                state = state,
                onAction = onAction,
                text = CountDialogText(
                    title = stringResource(Res.string.tokens_count),
                    quickSelection = stringResource(Res.string.quick_selection),
                    range = stringResource(Res.string.count_range, state.minimum, state.maximum),
                    saveError = stringResource(Res.string.save_error),
                    cancel = stringResource(Res.string.cancel),
                    confirm = CONFIRM_LABEL,
                ),
                modifier = Modifier.padding(horizontal = DIALOG_OUTER_PADDING),
                wheelTag = IOS_COUNT_WHEEL_TAG,
                valueTag = IOS_COUNT_VALUE_TAG,
            )
        }
    }
}

internal const val IOS_COUNT_VALUE_TAG = "ios-count-value"
internal const val IOS_COUNT_WHEEL_TAG = "ios-count-wheel"
private const val CONFIRM_LABEL = "OK"
private val DIALOG_OUTER_PADDING = 16.dp
