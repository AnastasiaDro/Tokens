package navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog

inline fun <reified Board : Any, reified Settings : Any> NavGraphBuilder.tokensDestinations(
    settingsDeepLinks: List<NavDeepLink> = emptyList(),
    crossinline board: @Composable (NavBackStackEntry) -> Unit,
    crossinline settings: @Composable (NavBackStackEntry) -> Unit,
) {
    composable<Board> { entry -> board(entry) }
    composable<Settings>(deepLinks = settingsDeepLinks) { entry -> settings(entry) }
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
    properties: DialogProperties,
    deepLinks: List<NavDeepLink> = emptyList(),
    crossinline content: @Composable (NavBackStackEntry) -> Unit,
) {
    dialog<Photo>(deepLinks = deepLinks, dialogProperties = properties) { entry -> content(entry) }
}
