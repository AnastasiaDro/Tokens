package navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.dialog

inline fun <reified Route : Any> NavGraphBuilder.guardedDialog(
    nav: NavController,
    properties: DialogProperties,
    deepLinks: List<NavDeepLink> = emptyList(),
    crossinline content: @Composable (NavBackStackEntry, () -> Unit) -> Unit,
) {
    dialog<Route>(deepLinks = deepLinks, dialogProperties = properties) { entry ->
        content(entry) { nav.popEntryIfCurrent(entry) }
    }
}
