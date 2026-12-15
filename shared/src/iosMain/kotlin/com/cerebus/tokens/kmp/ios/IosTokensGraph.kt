package com.cerebus.tokens.kmp.ios

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import di.colorDialogViewModel
import di.countDialogViewModel
import di.photoDialogViewModel
import di.settingsViewModel
import di.tokensViewModel
import navigation.guardedDialog
import presentation.tokens_screen.TokensRoute

internal fun NavGraphBuilder.iosTokensGraph(nav: NavController, lifecycle: IosBoardLifecycle) {
    composable<Board> { entry ->
        val model = tokensViewModel(entry)
        IosTokensEffects(entry.id, model, lifecycle)
        TokensRoute(model) { state, onAction -> IosTokensScreen(state, onAction) }
    }
    composable<Settings> { IosSettingsRoute(settingsViewModel(it)) }
    guardedDialog<IosCountDestination>(nav, IosCountDialogProperties) { entry, close ->
        IosCountDialog(entry, countDialogViewModel(entry), close)
    }
    guardedDialog<IosColorDestination>(nav, IosColorDialogProperties) { entry, close ->
        IosColorDialog(colorDialogViewModel(entry), close)
    }
    guardedDialog<IosPhotoDestination>(nav, IosPhotoDialogProperties) { entry, close ->
        IosPhotoRoute(photoDialogViewModel(entry), close)
    }
}
