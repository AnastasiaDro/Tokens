package com.cerebus.tokens.feature.tokens_feature

import androidx.navigation.*
import com.cerebus.tokens.core.ui.*
import com.cerebus.tokens.feature.tokens_feature.api.*
import kotlinx.serialization.Serializable
import di.colorDialogViewModel
import di.countDialogViewModel
import di.settingsViewModel
import di.tokensViewModel
import navigation.guardedDialog
import androidx.navigation.compose.composable
import presentation.settings_screen.*
import presentation.tokens_screen.*

@Serializable internal data class CountDestination(val count: Int)
@Serializable internal data object ColorDestination

internal class TokensMediatorImpl : TokensMediator {
    override fun registerGraph(builder: NavGraphBuilder, navController: NavHostController, startEntry: TokensEntry) {
        builder.navigation<TokensGraph>(startDestination = if (startEntry == TokensEntry.BOARD) TokensBoard else TokensSettings) {
            composable<TokensBoard> { entry ->
                val model = tokensViewModel(entry)
                TokensLifecycle(model)
                TokensRoute(model) { state, onAction -> AndroidTokensContent(state, onAction) }
            }
            composable<TokensSettings>(deepLinks = listOf(navDeepLink { uriPattern = SETTINGS_DEEP_LINK })) {
                SettingsRoute(settingsViewModel(it))
            }
            guardedDialog<CountDestination>(navController, GuardedDialogProperties) { entry, close ->
                val count = entry.toRoute<CountDestination>().count
                CountDialogRoute(countDialogViewModel(entry), count, close) { state, onAction ->
                    NavigationDialog({ onAction(SelectTokensNumberAction.Cancel) }) {
                        SelectTokensNumberScreen(state, onAction)
                    }
                }
            }
            guardedDialog<ColorDestination>(navController, GuardedDialogProperties) { entry, close ->
                ColorDialogRoute(colorDialogViewModel(entry), close) { state, onAction ->
                    NavigationDialog({ onAction(ColorAction.Cancel) }) {
                        SelectColorScreen(state, onAction)
                    }
                }
            }
        }
    }
    override fun open(navController: NavController, entry: TokensEntry) {
        when (entry) {
            TokensEntry.BOARD -> navController.navigate(TokensBoard) { launchSingleTop = true }
            TokensEntry.SETTINGS -> navController.navigate(TokensSettings) { launchSingleTop = true }
        }
    }

    private companion object { const val SETTINGS_DEEP_LINK = "android-app://com.cerebus.tokens.tokens/settings" }
}
