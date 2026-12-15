package navigation

import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class AppNavigationTest {
    @Test
    fun replacingBindingDoesNotRouteToOldControllerOrReplayCommands() {
        val navigation = AppNavigation()
        val first = controller()
        val second = controller()
        val firstId = checkNotNull(first.currentBackStackEntry).id
        val secondId = checkNotNull(second.currentBackStackEntry).id

        assertFalse(navigation.dispatch(firstId) { error("Detached command ran") })
        val old = navigation.bind(first)
        navigation.bind(second).use {
            old.close()
            old.close()
            assertFalse(navigation.dispatch(firstId) { error("Stale command ran") })
            assertTrue(navigation.dispatch(secondId) { assertSame(second, it) })
        }
        assertFalse(navigation.dispatch(secondId) { error("Disposed command ran") })
    }

    @Test
    fun twoHostsAndRepeatedBindingOfSameControllerHaveIndependentLifetimes() {
        val first = AppNavigation()
        val second = AppNavigation()
        val controller = controller()
        val otherController = controller()
        val firstId = checkNotNull(controller.currentBackStackEntry).id
        val secondId = checkNotNull(otherController.currentBackStackEntry).id

        val old = first.bind(controller)
        first.bind(controller).use {
            second.bind(otherController).use {
                old.close()
                assertTrue(first.dispatch(firstId) { assertSame(controller, it) })
                first.clear()
                assertFalse(first.dispatch(firstId) { error("Cleared command ran") })
                assertTrue(second.dispatch(secondId) { assertSame(otherController, it) })
            }
        }
    }

    private fun controller() = NavHostController().apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        graph = createGraph(startDestination = BOARD) { composable(BOARD) {} }
    }

    private companion object {
        const val BOARD = "board"
    }
}
