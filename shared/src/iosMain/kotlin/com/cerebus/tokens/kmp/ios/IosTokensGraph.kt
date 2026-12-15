package com.cerebus.tokens.kmp.ios

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import presentation.tokens_screen.TokensAction
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import di.colorDialogViewModel
import di.photoDialogViewModel
import di.settingsViewModel
import di.tokensViewModel
import navigation.guardedDialog
import presentation.tokens_screen.TokensRoute

internal fun NavGraphBuilder.iosTokensGraph(nav: NavController, lifecycle: IosBoardLifecycle) {
    composable<Board> { entry ->
        val model = tokensViewModel(entry)
        IosTokensEffects(entry.id, model, lifecycle)
        val dialog by model.countDialog.collectAsStateWithLifecycle()
        Box {
            Box(if (dialog == null) Modifier else Modifier.clearAndSetSemantics { }) {
                TokensRoute(model) { state, onAction -> IosTokensScreen(state, onAction) }
            }
            dialog?.let { IosCountDialog(it) { action -> model.onAction(TokensAction.CountDialog(action)) } }
        }
    }
    composable<Settings> { IosSettingsRoute(settingsViewModel(it)) }
    guardedDialog<IosColorDestination>(nav, IosColorDialogProperties) { entry, close ->
        IosColorDialog(colorDialogViewModel(entry), close)
    }
    guardedDialog<IosPhotoDestination>(nav, IosPhotoDialogProperties) { entry, close ->
        IosPhotoRoute(photoDialogViewModel(entry), close)
    }
}
