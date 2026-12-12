package navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

inline fun <reified Board : Any, reified Settings : Any> NavGraphBuilder.tokensDestinations(
    settingsDeepLinks: List<NavDeepLink> = emptyList(),
    crossinline board: @Composable (NavBackStackEntry) -> Unit,
    crossinline settings: @Composable (NavBackStackEntry) -> Unit,
) {
    composable<Board> { entry -> board(entry) }
    composable<Settings>(deepLinks = settingsDeepLinks) { entry -> settings(entry) }
}
