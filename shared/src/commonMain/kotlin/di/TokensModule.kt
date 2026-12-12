package di

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModelStoreOwner
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import presentation.tokens_screen.TokensNavigator
import presentation.tokens_screen.TokensViewModel

fun tokensModule() = module {
    factory { TokensNavigator() }
    viewModelOf(::TokensViewModel)
}

@Composable
fun tokensViewModel(owner: ViewModelStoreOwner): TokensViewModel =
    koinViewModel(viewModelStoreOwner = owner)
