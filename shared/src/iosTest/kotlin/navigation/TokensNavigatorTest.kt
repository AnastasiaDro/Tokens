package navigation

import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import presentation.tokens_screen.AppTokensNavigator
import kotlin.test.Test
import kotlin.test.assertEquals

class TokensNavigatorTest {
    @Test
    fun routesFromCurrentBoardOnlyAndDoesNotReplay() {
        val nav = NavHostController().apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph = createGraph(startDestination = BOARD) {
                composable(BOARD) {}
                composable(SETTINGS) {}
                composable(PHOTO) {}
            }
        }
        val routes = object : TokensRoutes {
            override fun openSettings(nav: NavController) { nav.navigate(SETTINGS) }
            override fun openColor(nav: NavController) = error("Unexpected color")
            override fun openPhoto(nav: NavController) { nav.navigate(PHOTO) }
        }
        val app = AppNavigation()
        val board = AppTokensNavigator(app, checkNotNull(nav.currentBackStackEntry).id, routes)
        board.settings()
        app.bind(nav).use {
            assertEquals(BOARD, nav.currentDestination?.route)
            board.photo()
            board.photo()
            assertEquals(PHOTO, nav.currentDestination?.route)
            nav.popBackStack()
            board.settings()
            board.settings()
            assertEquals(SETTINGS, nav.currentDestination?.route)
            assertEquals(BOARD, nav.previousBackStackEntry?.destination?.route)
            nav.popBackStack()
            nav.navigate(BOARD)
            board.settings()
            assertEquals(BOARD, nav.currentDestination?.route)
        }
    }

    private companion object {
        const val BOARD = "board"
        const val SETTINGS = "settings"
        const val PHOTO = "photo"
    }
}
