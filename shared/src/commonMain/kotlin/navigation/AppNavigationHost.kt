package navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController

val LocalAppNavigation = staticCompositionLocalOf<AppNavigation> {
    error("AppNavigationHost is required")
}

private val appNavigationFactory = viewModelFactory { initializer { AppNavigationViewModel() } }

@Composable
fun AppNavigationHost(
    controller: NavController,
    owner: ViewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current),
    content: @Composable () -> Unit,
) {
    val model = viewModel<AppNavigationViewModel>(owner, factory = appNavigationFactory)
    val navigation = model.navigation
    DisposableEffect(navigation, controller) {
        val binding = navigation.bind(controller)
        onDispose { binding.close() }
    }
    CompositionLocalProvider(LocalAppNavigation provides navigation, content = content)
}
