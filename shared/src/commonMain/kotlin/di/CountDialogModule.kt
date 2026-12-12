package di

import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import presentation.tokens_screen.SelectTokensNumberNavigator
import presentation.tokens_screen.SelectTokensNumberViewModel

fun countDialogModule() = module {
    factory { SelectTokensNumberNavigator() }
    viewModelOf(::SelectTokensNumberViewModel)
}

@Composable
fun countDialogViewModel(entry: NavBackStackEntry): SelectTokensNumberViewModel =
    koinViewModel(viewModelStoreOwner = entry, extras = entry.defaultViewModelCreationExtras)
