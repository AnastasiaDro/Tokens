package com.cerebus.tokens.kmp.spike

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavBackStackEntry
import androidx.navigation.toRoute
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import org.jetbrains.compose.resources.stringResource
import presentation.tokens_screen.CountDialogRoute
import presentation.tokens_screen.CountDialogText
import presentation.tokens_screen.SelectTokensNumberAction
import presentation.tokens_screen.SelectTokensNumberViewModel
import presentation.tokens_screen.SharedCountDialog
import tokens.shared.generated.resources.*

internal val IosCountDialogProperties = DialogProperties(
    dismissOnBackPress = false,
    dismissOnClickOutside = false,
    usePlatformDefaultWidth = false,
)

@Composable
internal fun IosCountDialog(
    entry: NavBackStackEntry,
    viewModel: SelectTokensNumberViewModel,
    closeDialog: () -> Unit,
) {
    CountDialogRoute(viewModel, entry.toRoute<IosCountDestination>().count, closeDialog) { state, onAction ->
        val cancel by rememberUpdatedState { onAction(SelectTokensNumberAction.Cancel) }
        NavigationBackHandler(state = rememberNavigationEventState(NavigationEventInfo.None)) { cancel() }
        Box(
            modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { cancel() } },
            contentAlignment = Alignment.Center,
        ) {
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
}

internal const val IOS_COUNT_VALUE_TAG = "ios-count-value"
internal const val IOS_COUNT_WHEEL_TAG = "ios-count-wheel"
private const val CONFIRM_LABEL = "OK"
private val DIALOG_OUTER_PADDING = 16.dp
