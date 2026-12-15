package di

import androidx.compose.runtime.Composable
import domain.repository.TokenBoardRepository
import presentation.tokens_screen.CountDialogDelegate
import androidx.navigation.NavBackStackEntry
import navigation.AppNavigation
import navigation.LocalAppNavigation
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module
import presentation.tokens_screen.AppTokensNavigator
import presentation.tokens_screen.TokensNavigator
import presentation.tokens_screen.TokensViewModel

fun tokensModule() = module {
    factory<TokensNavigator> { (navigation: AppNavigation, entryId: String) ->
        AppTokensNavigator(navigation, entryId, get())
    }
    viewModel { params -> TokensViewModel(get(), get(), get { params }, CountDialogDelegate(get(), get<TokenBoardRepository>()::resize)) }
}

@Composable
fun tokensViewModel(entry: NavBackStackEntry): TokensViewModel {
    val navigation = LocalAppNavigation.current
    return koinViewModel(viewModelStoreOwner = entry) { parametersOf(navigation, entry.id) }
}
