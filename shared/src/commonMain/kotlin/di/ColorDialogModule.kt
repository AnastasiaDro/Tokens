package di

import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import presentation.settings_screen.ColorDialogNavigator
import presentation.settings_screen.SelectColorViewModel

fun colorDialogModule() = module {
    factory { ColorDialogNavigator() }
    viewModelOf(::SelectColorViewModel)
}

@Composable
fun colorDialogViewModel(entry: NavBackStackEntry): SelectColorViewModel =
    koinViewModel(viewModelStoreOwner = entry, extras = entry.defaultViewModelCreationExtras)
