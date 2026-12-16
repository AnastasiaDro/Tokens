package com.cerebus.tokens.kmp.ios

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import presentation.tokens_screen.TokensAction
import presentation.tokens_screen.observeBoardInteraction
import presentation.tokens_screen.countDialogText
import presentation.tokens_screen.SelectTokensNumberAction
import presentation.tokens_screen.SharedCountDialog
import presentation.tokens_screen.SelectTokensNumberUiState

@Composable
internal fun IosCountDialog(
    state: SelectTokensNumberUiState,
    onBoardAction: ((TokensAction) -> Unit)? = null,
    onAction: (SelectTokensNumberAction) -> Unit,
) {
    IosSettingsModal(onDismiss = { onAction(SelectTokensNumberAction.Cancel) }) {
        Box(Modifier.pointerInput(Unit) { detectTapGestures { /* Keep taps inside the dialog. */ } }) {
            SharedCountDialog(
                state = state,
                onAction = onAction,
                text = countDialogText(state),
                modifier = Modifier.observeBoardInteraction(onBoardAction).padding(horizontal = DIALOG_OUTER_PADDING),
                wheelTag = IOS_COUNT_WHEEL_TAG,
                valueTag = IOS_COUNT_VALUE_TAG,
            )
        }
    }
}

internal const val IOS_COUNT_VALUE_TAG = "ios-count-value"
internal const val IOS_COUNT_WHEEL_TAG = "ios-count-wheel"
private val DIALOG_OUTER_PADDING = 16.dp
