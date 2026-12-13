package com.cerebus.tokens.feature.tokens_feature

import androidx.compose.ui.platform.LocalContext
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
import navigation.tokenDialogs
import navigation.tokensDestinations
import presentation.settings_screen.*
import presentation.tokens_screen.*

@Serializable internal data class CountDestination(val count: Int)
@Serializable internal data object ColorDestination

internal class TokensMediatorImpl : TokensMediator {
    override fun registerGraph(builder: NavGraphBuilder, navController: NavHostController, startEntry: TokensEntry) {
        builder.navigation<TokensGraph>(startDestination = if (startEntry == TokensEntry.BOARD) TokensBoard else TokensSettings) {
            tokensDestinations<TokensBoard, TokensSettings>(
                settingsDeepLinks = listOf(navDeepLink { uriPattern = SETTINGS_DEEP_LINK }),
                board = { entry ->
                    val vm = tokensViewModel(entry)
                    TokensLifecycle(vm)
                    TokensRoute(vm, onNavigate = { destination ->
                        if (navController.currentBackStackEntry == entry) {
                            when (destination) {
                                is TokensNavigator.Destination.SelectCount -> navController.navigate(CountDestination(destination.count))
                                TokensNavigator.Destination.Settings -> navController.navigate(TokensSettings)
                                TokensNavigator.Destination.Photo -> GlobalContext.get().get<ReinforcementPhotoMediator>().open(navController)
                            }
                        }
                    }) { state, onAction -> AndroidTokensContent(state, onAction) }
                },
                settings = { entry ->
                    val vm = settingsViewModel(entry)
                    val context = LocalContext.current
                    SettingsRoute(vm) { destination ->
                        when (destination) {
                            SettingsNavigator.Destination.Back -> navController.popBackStack()
                            is SettingsNavigator.Destination.SelectCount -> navController.navigate(CountDestination(destination.count))
                            SettingsNavigator.Destination.SelectColor -> navController.navigate(ColorDestination)
                            SettingsNavigator.Destination.Youtube -> context.openSettingsLink(R.string.youtube_link)
                            SettingsNavigator.Destination.OtherApps -> context.openSettingsLink(R.string.other_apps)
                        }
                    }
                },
            )
            tokenDialogs<CountDestination, ColorDestination>(
                countProperties = GuardedDialogProperties,
                colorProperties = GuardedDialogProperties,
                count = { entry ->
                    CountDialogRoute(countDialogViewModel(entry), entry.toRoute<CountDestination>().count,
                        closeDialog = { navController.popEntryIfCurrent(entry) },
                    ) { state, onAction ->
                        NavigationDialog({ onAction(SelectTokensNumberAction.Cancel) }) {
                            SelectTokensNumberScreen(state, onAction)
                        }
                    }
                },
                color = { entry ->
                    ColorDialogRoute(colorDialogViewModel(entry), closeDialog = { navController.popEntryIfCurrent(entry) }) { state, onAction ->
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
