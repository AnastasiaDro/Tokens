package navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import presentation.settings_screen.SettingsNavigator
import presentation.tokens_screen.TokensNavigator

inline fun <reified Board : Any, reified Settings : Any> NavGraphBuilder.tokensDestinations(
    settingsDeepLinks: List<NavDeepLink> = emptyList(),
    crossinline board: @Composable (NavBackStackEntry) -> Unit,
    crossinline settings: @Composable (NavBackStackEntry) -> Unit,
) {
    composable<Board> { entry -> board(entry) }
    composable<Settings>(deepLinks = settingsDeepLinks) { entry -> settings(entry) }
}

inline fun <reified Board : Any, reified Settings : Any, reified Count : Any, reified Color : Any>
    NavGraphBuilder.tokensDestinations(
        nav: NavController,
        settingsRoute: Settings,
        crossinline countRoute: (Int) -> Count,
        colorRoute: Color,
        countProperties: DialogProperties,
        colorProperties: DialogProperties,
        settingsDeepLinks: List<NavDeepLink> = emptyList(),
        crossinline openPhoto: () -> Unit,
        crossinline settingsLinks: @Composable () -> (SettingsLink) -> Unit,
        crossinline board: @Composable (NavBackStackEntry, (TokensNavigator.Destination) -> Unit) -> Unit,
        crossinline settings: @Composable (NavBackStackEntry, (SettingsNavigator.Destination) -> Unit) -> Unit,
        crossinline count: @Composable (NavBackStackEntry, () -> Unit) -> Unit,
        crossinline color: @Composable (NavBackStackEntry, () -> Unit) -> Unit,
    ) {
    val openCount: (Int) -> Unit = { nav.navigate(countRoute(it)) }
    tokensDestinations<Board, Settings>(
        settingsDeepLinks = settingsDeepLinks,
        board = { entry ->
            board(entry) { destination ->
                nav.navigateFromBoard(
                    entry, destination,
                    openSettings = { nav.navigate(settingsRoute) { launchSingleTop = true } },
                    openCount = openCount,
                    openPhoto = { openPhoto() },
                )
            }
        },
        settings = { entry ->
            val openLink = settingsLinks()
            settings(entry) { destination ->
                nav.navigateFromSettings(
                    entry, destination, openCount,
                    openColor = { nav.navigate(colorRoute) },
                    openLink = openLink,
                )
            }
        },
    )
    tokenDialogs<Count, Color>(
        countProperties, colorProperties,
        count = { entry -> count(entry) { nav.popEntryIfCurrent(entry) } },
        color = { entry -> color(entry) { nav.popEntryIfCurrent(entry) } },
    )
}

inline fun <reified Count : Any, reified Color : Any> NavGraphBuilder.tokenDialogs(
    countProperties: DialogProperties,
    colorProperties: DialogProperties,
    crossinline count: @Composable (NavBackStackEntry) -> Unit,
    crossinline color: @Composable (NavBackStackEntry) -> Unit,
) {
    dialog<Count>(dialogProperties = countProperties) { entry -> count(entry) }
    dialog<Color>(dialogProperties = colorProperties) { entry -> color(entry) }
}

inline fun <reified Photo : Any> NavGraphBuilder.photoDestination(
    nav: NavController,
    properties: DialogProperties,
    deepLinks: List<NavDeepLink> = emptyList(),
    crossinline content: @Composable (NavBackStackEntry, () -> Unit) -> Unit,
) {
    dialog<Photo>(deepLinks = deepLinks, dialogProperties = properties) { entry ->
        content(entry) { nav.popEntryIfCurrent(entry) }
    }
}
