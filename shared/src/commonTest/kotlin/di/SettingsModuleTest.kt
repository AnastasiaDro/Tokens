package di

import androidx.navigation.NavController
import navigation.AppNavigation
import navigation.TokensRoutes
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import presentation.settings_screen.SettingsNavigator
import kotlin.test.Test
import kotlin.test.assertNotSame

class SettingsModuleTest {
    @Test
    fun createsIndependentNavigatorsForEntries() {
        val application = koinApplication {
            modules(settingsModule(), module { single<TokensRoutes> { UnexpectedRoutes } })
        }
        try {
            val navigation = AppNavigation()
            val first = application.koin.get<SettingsNavigator> { parametersOf(navigation, FIRST) }
            val second = application.koin.get<SettingsNavigator> { parametersOf(navigation, SECOND) }
            assertNotSame(first, second)
            first.selectColor()
            second.selectCount(COUNT)
        } finally {
            application.close()
        }
    }

    private object UnexpectedRoutes : TokensRoutes {
        override fun openSettings(nav: NavController): Nothing = error("No host")
        override fun openCount(nav: NavController, count: Int): Nothing = error("No host")
        override fun openColor(nav: NavController): Nothing = error("No host")
        override fun openPhoto(nav: NavController): Nothing = error("No host")
    }

    private companion object {
        const val FIRST = "first-settings"
        const val SECOND = "second-settings"
        const val COUNT = 5
    }
}
