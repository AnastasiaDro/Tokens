package navigation

import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import com.cerebus.tokens.kmp.ios.IosTokensRoutes
import presentation.settings_screen.AppSettingsNavigator
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsNavigatorTest {
    @Test
    fun opensLinksOnlyForCurrentEntryWithCurrentHandler() {
        val nav = NavHostController().apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph = createGraph(startDestination = SCREEN) {
                composable(SCREEN) {}
                composable(OVERLAY) {}
            }
        }
        val app = AppNavigation()
        val navigator = AppSettingsNavigator(app, checkNotNull(nav.currentBackStackEntry).id, IosTokensRoutes)
        val links = mutableListOf<SettingsLink>()
        val old = navigator.bindLinks { error("Old handler invoked") }
        navigator.bindLinks { links += it }.use {
            old.close()
            app.bind(nav).use {
                navigator.youtube()
                nav.navigate(OVERLAY)
                navigator.youtube()
                nav.popBackStack()
                navigator.otherApps()
                nav.navigate(SCREEN)
                navigator.youtube()
                nav.popBackStack()
            }
            navigator.youtube()
        }
        app.bind(nav).use { navigator.otherApps() }
        assertEquals(listOf(SettingsLink.Youtube, SettingsLink.OtherApps), links)
    }

    private companion object {
        const val SCREEN = "settings"
        const val OVERLAY = "overlay"
    }
}
