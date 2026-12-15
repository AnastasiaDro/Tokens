package navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import presentation.settings_screen.SettingsNavigator
import presentation.tokens_screen.TokensNavigator

enum class SettingsLink { Youtube, OtherApps }

fun NavController.navigateFromBoard(
    entry: NavBackStackEntry,
    destination: TokensNavigator.Destination,
    openSettings: () -> Unit,
    openCount: (Int) -> Unit,
    openPhoto: () -> Unit,
) {
    if (!isCurrentEntry(entry.id)) return
    when (destination) {
        TokensNavigator.Destination.Settings -> openSettings()
        is TokensNavigator.Destination.SelectCount -> openCount(destination.count)
        TokensNavigator.Destination.Photo -> openPhoto()
    }
}

fun NavController.navigateFromSettings(
    entry: NavBackStackEntry,
    destination: SettingsNavigator.Destination,
    openCount: (Int) -> Unit,
    openColor: () -> Unit,
    openLink: (SettingsLink) -> Unit,
) {
    if (!isCurrentEntry(entry.id)) return
    when (destination) {
        SettingsNavigator.Destination.Back -> popBackStack()
        is SettingsNavigator.Destination.SelectCount -> openCount(destination.count)
        SettingsNavigator.Destination.SelectColor -> openColor()
        SettingsNavigator.Destination.Youtube -> openLink(SettingsLink.Youtube)
        SettingsNavigator.Destination.OtherApps -> openLink(SettingsLink.OtherApps)
    }
}

/** Completion belongs to one opening, including when a new entry has the same route. */
fun NavController.popEntryIfCurrent(entry: NavBackStackEntry): Boolean =
    isCurrentEntry(entry.id) && popBackStack()

internal fun NavController.isCurrentEntry(entryId: String): Boolean =
    currentBackStackEntry?.id == entryId
