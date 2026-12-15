package navigation

import androidx.navigation.NavController

/** Platform route types and entry points. Implementations use the supplied controller synchronously. */
interface TokensRoutes {
    fun openSettings(nav: NavController)
    fun openColor(nav: NavController)
    fun openPhoto(nav: NavController)
}

enum class SettingsLink { Youtube, OtherApps }
