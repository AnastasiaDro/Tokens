package com.cerebus.tokens.feature.tokens_feature

import androidx.navigation.*
import com.cerebus.tokens.core.ui.*
import com.cerebus.tokens.feature.tokens_feature.api.*
import com.cerebus.tokens.reinforcement_photo.api.ReinforcementPhotoMediator
import kotlinx.serialization.Serializable
import di.colorDialogViewModel
import di.countDialogViewModel
import di.settingsViewModel
import di.tokensViewModel
import org.koin.core.context.GlobalContext
import navigation.tokensDestinations
import presentation.settings_screen.*
import presentation.tokens_screen.*

@Serializable internal data class CountDestination(val count: Int)
@Serializable internal data object ColorDestination

internal class TokensMediatorImpl : TokensMediator {
    override fun registerGraph(builder: NavGraphBuilder, navController: NavHostController, startEntry: TokensEntry) {
        builder.navigation<TokensGraph>(startDestination = if (startEntry == TokensEntry.BOARD) TokensBoard else TokensSettings) {
            tokensDestinations<TokensBoard, TokensSettings, CountDestination, ColorDestination>(
                nav = navController,
                settingsRoute = TokensSettings,
                countRoute = ::CountDestination,
                colorRoute = ColorDestination,
                countProperties = GuardedDialogProperties,
                colorProperties = GuardedDialogProperties,
                settingsDeepLinks = listOf(navDeepLink { uriPattern = SETTINGS_DEEP_LINK }),
                openPhoto = { GlobalContext.get().get<ReinforcementPhotoMediator>().open(navController) },
                settingsLinks = { androidSettingsLinks() },
                board = { entry, onNavigate ->
                    val vm = tokensViewModel(entry)
                    TokensLifecycle(vm)
                    TokensRoute(vm, onNavigate = onNavigate) { state, onAction ->
                        AndroidTokensContent(state, onAction)
                    }
                },
                settings = { entry, onNavigate -> SettingsRoute(settingsViewModel(entry), onNavigate) },
                count = { entry, closeDialog ->
                    CountDialogRoute(countDialogViewModel(entry), entry.toRoute<CountDestination>().count, closeDialog) { state, onAction ->
                        NavigationDialog({ onAction(SelectTokensNumberAction.Cancel) }) {
                            SelectTokensNumberScreen(state, onAction)
                        }
                    }
                },
                color = { entry, closeDialog ->
                    ColorDialogRoute(colorDialogViewModel(entry), closeDialog) { state, onAction ->
                        NavigationDialog({ onAction(ColorAction.Cancel) }) {
                            SelectColorScreen(state, onAction)
                        }
                    }
                },
            )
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
