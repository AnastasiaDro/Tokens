package di

import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import presentation.photo.PhotoNavigator
import presentation.photo.PhotoViewModel

fun photoDialogModule() = module {
    factory { PhotoNavigator() }
    viewModelOf(::PhotoViewModel)
}

@Composable
fun photoDialogViewModel(entry: NavBackStackEntry): PhotoViewModel =
    koinViewModel(viewModelStoreOwner = entry, extras = entry.defaultViewModelCreationExtras)
