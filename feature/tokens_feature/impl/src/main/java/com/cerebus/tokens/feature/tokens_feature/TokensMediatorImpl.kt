package com.cerebus.tokens.feature.tokens_feature

import androidx.navigation.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cerebus.tokens.core.ui.*
import com.cerebus.tokens.feature.tokens_feature.api.*
import kotlinx.serialization.Serializable
import di.colorDialogViewModel
import di.settingsViewModel
import di.tokensViewModel
import navigation.guardedDialog
import androidx.navigation.compose.composable
import presentation.settings_screen.*
import presentation.tokens_screen.*

// Keep the route ID so Android can restore a stack saved by an older version.
@Serializable internal data class CountDestination(val count: Int)
@Serializable internal data object ColorDestination

internal class TokensMediatorImpl : TokensMediator {
    override fun registerGraph(builder: NavGraphBuilder, navController: NavHostController, startEntry: TokensEntry) {
        builder.navigation<TokensGraph>(startDestination = if (startEntry == TokensEntry.BOARD) TokensBoard else TokensSettings) {
            composable<TokensBoard> { entry ->
                val model = tokensViewModel(entry)
                TokensLifecycle(model)
                TokensRoute(model) { state, onAction -> AndroidTokensContent(state, onAction) }
                val dialog by model.countDialog.collectAsStateWithLifecycle()
                dialog?.let { AndroidCountDialog(it) { action -> model.onAction(TokensAction.CountDialog(action)) } }
            }
            composable<TokensSettings>(deepLinks = listOf(navDeepLink { uriPattern = SETTINGS_DEEP_LINK })) {
                SettingsRoute(settingsViewModel(it))
            }
            guardedDialog<CountDestination>(navController, GuardedDialogProperties) { entry, close ->
                LaunchedEffect(entry) { close() }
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
