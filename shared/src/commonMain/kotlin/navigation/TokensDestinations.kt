package navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog

inline fun <reified Board : Any, reified Settings : Any, reified Count : Any, reified Color : Any>
    NavGraphBuilder.tokensDestinations(
        nav: NavController,
        countProperties: DialogProperties,
        colorProperties: DialogProperties,
        settingsDeepLinks: List<NavDeepLink> = emptyList(),
        crossinline board: @Composable (NavBackStackEntry) -> Unit,
        crossinline settings: @Composable (NavBackStackEntry) -> Unit,
        crossinline count: @Composable (NavBackStackEntry, () -> Unit) -> Unit,
        crossinline color: @Composable (NavBackStackEntry, () -> Unit) -> Unit,
    ) {
    composable<Board> { board(it) }
    composable<Settings>(deepLinks = settingsDeepLinks) { settings(it) }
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
