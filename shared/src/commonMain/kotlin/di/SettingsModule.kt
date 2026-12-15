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
import presentation.settings_screen.AppSettingsNavigator
import presentation.settings_screen.SettingsNavigator
import presentation.settings_screen.SettingsViewModel
import presentation.settings_screen.SettingsWriteDelegate

fun settingsModule() = module {
    factory<SettingsNavigator> { (navigation: AppNavigation, entryId: String) ->
        AppSettingsNavigator(navigation, entryId, get())
    }
    factory { SettingsWriteDelegate(get(), get()) }
    viewModel { params -> SettingsViewModel(get(), get(), get { params }, CountDialogDelegate(get(), get<TokenBoardRepository>()::resize)) }
}

@Composable
fun settingsViewModel(entry: NavBackStackEntry): SettingsViewModel {
    val navigation = LocalAppNavigation.current
    return koinViewModel(viewModelStoreOwner = entry) { parametersOf(navigation, entry.id) }
}
