package navigation

import androidx.navigation.NavController

/** Platform route types and entry points. Implementations use the supplied controller synchronously. */
interface TokensRoutes {
    fun openSettings(nav: NavController)
    fun openPhoto(nav: NavController)
}

enum class SettingsLink(val url: String) {
    Youtube("https://www.youtube.com/channel/UCy-bYj7AH7QcmMxWWFklfkg"),
    OtherApps("https://hablotech.ru"),
}
