package di

import org.koin.dsl.module
import presentation.settings_screen.SettingsNavigator

fun settingsModule() = module {
    factory { SettingsNavigator() }
}
