package navigation

import androidx.lifecycle.ViewModel
import androidx.navigation.NavController

/** One instance per root host. Access is confined to the main thread. */
class AppNavigation internal constructor() {
    private var binding: Binding? = null

    internal fun bind(controller: NavController): AutoCloseable {
        val current = Binding(controller)
        binding = current
        return AutoCloseable {
            if (binding === current) binding = null
        }
    }

    /** Returns whether the command was delivered to the controller. */
    internal fun dispatch(entryId: String, command: (NavController) -> Unit): Boolean {
        val controller = binding?.controller ?: return false
        if (!controller.isCurrentEntry(entryId)) return false
        command(controller)
        return true
    }

    fun pop(entryId: String): Boolean = dispatch(entryId) { it.popBackStack() }

    internal fun clear() { binding = null }

    private class Binding(val controller: NavController)
}

internal class AppNavigationViewModel : ViewModel() {
    val navigation = AppNavigation()

    override fun onCleared() = navigation.clear()
}
