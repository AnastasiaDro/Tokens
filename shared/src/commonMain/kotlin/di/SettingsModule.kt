package di

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModelStoreOwner
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import presentation.settings_screen.SettingsNavigator
import presentation.settings_screen.SettingsViewModel
import presentation.settings_screen.SettingsWriteDelegate

fun settingsModule() = module {
    factory { SettingsNavigator() }
    factory { SettingsWriteDelegate(get(), get()) }
    viewModelOf(::SettingsViewModel)
}

@Composable
fun settingsViewModel(owner: ViewModelStoreOwner): SettingsViewModel =
    koinViewModel(viewModelStoreOwner = owner)
