package presentation.settings_screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import navigation.AppNavigation
import navigation.SettingsLink
import navigation.TokensRoutes

interface SettingsNavigator {
    fun back()
    fun selectCount(count: Int)
    fun selectColor()
    fun youtube()
    fun otherApps()
    fun bindLinks(openLink: (SettingsLink) -> Unit): AutoCloseable
}

internal class AppSettingsNavigator(
    private val navigation: AppNavigation,
    private val entryId: String,
    private val routes: TokensRoutes,
) : SettingsNavigator {
    private var links: LinkBinding? = null

    override fun back() { navigation.pop(entryId) }
    override fun selectCount(count: Int) { navigation.dispatch(entryId) { routes.openCount(it, count) } }
    override fun selectColor() { navigation.dispatch(entryId, routes::openColor) }
    override fun youtube() = open(SettingsLink.Youtube)
    override fun otherApps() = open(SettingsLink.OtherApps)

    override fun bindLinks(openLink: (SettingsLink) -> Unit): AutoCloseable {
        val current = LinkBinding(openLink)
        links = current
        return AutoCloseable { if (links === current) links = null }
    }

    private fun open(link: SettingsLink) {
        navigation.dispatch(entryId) { links?.open?.invoke(link) }
    }

    private class LinkBinding(val open: (SettingsLink) -> Unit)
}

@Composable
fun BindSettingsLinks(navigator: SettingsNavigator, openLink: (SettingsLink) -> Unit) {
    val latest by rememberUpdatedState(openLink)
    DisposableEffect(navigator) {
        val binding = navigator.bindLinks { latest(it) }
        onDispose { binding.close() }
    }
}
