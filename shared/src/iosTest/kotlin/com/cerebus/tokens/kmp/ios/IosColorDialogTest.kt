package com.cerebus.tokens.kmp.ios

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.DialogNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import data.persistence.IosRepositories
import presentation.state.TokensObservationSource
import domain.repository.TokenBoardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import navigation.popEntryIfCurrent
import navigation.guardedDialog
import okio.FileSystem
import okio.Path.Companion.toPath
import org.koin.core.annotation.KoinInternalApi
import org.koin.dsl.koinApplication
import org.koin.viewmodel.resolveViewModel
import org.koin.core.parameter.parametersOf
import navigation.AppNavigation
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import presentation.settings_screen.ColorAction.Cancel
import presentation.settings_screen.ColorAction.Confirm
import presentation.settings_screen.ColorAction.Select
import presentation.settings_screen.SelectColorViewModel
import presentation.settings_screen.SettingsViewModel
import presentation.state.SaveState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class, KoinInternalApi::class)
class IosColorDialogTest {
    @Test
    fun acceptsDarkArgbUnchangedAndPreservesSettingsAndHistoryOnCancel() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-color-test-" + NSUUID().UUIDString).toPath()
        val ioJob = SupervisorJob()
        val ioScope = CoroutineScope(ioJob + Dispatchers.Default)
        val repositories = IosRepositories(directory, ioScope)
        val tokens = repositories.tokens
        val application = koinApplication {
            val source = TokensObservationSource(
                repositories.tokens, repositories.effects, repositories.reinforcement, ioScope,
            )
            modules(iosSettingsModule(source, repositories))
        }
        val store = ViewModelStore()
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            assertSame(tokens, application.koin.get<TokenBoardRepository>())
            tokens.setColor(EXTERNAL_COLOR)
            tokens.setColor(DARK_COLOR)
            val original = tokens.colorSettings.first()
            val nav = NavHostController()
            nav.setViewModelStore(store)
            nav.navigatorProvider.addNavigator(ComposeNavigator())
            nav.navigatorProvider.addNavigator(DialogNavigator())
            nav.graph = nav.createGraph(startDestination = TestSettings) {
                composable<TestSettings> {}
                guardedDialog<IosCountDestination>(nav, IosCountDialogProperties) { _, _ -> }
                guardedDialog<IosColorDestination>(nav, IosColorDialogProperties) { _, _ -> }
            }

            val settingsEntry = requireNotNull(nav.currentBackStackEntry)
            val navigation = AppNavigation()
            fun settingsViewModel(): SettingsViewModel = resolveViewModel(
                vmClass = SettingsViewModel::class,
                viewModelStore = settingsEntry.viewModelStore,
                extras = settingsEntry.defaultViewModelCreationExtras,
                parameters = { parametersOf(navigation, settingsEntry.id) },
                scope = application.koin.scopeRegistry.rootScope,
            )
            val settings = settingsViewModel()

            suspend fun open(): SelectColorViewModel {
                nav.navigate(IosColorDestination)
                val entry = requireNotNull(nav.currentBackStackEntry)
                val dialog = resolveViewModel(
                    vmClass = SelectColorViewModel::class,
                    viewModelStore = entry.viewModelStore,
                    extras = entry.defaultViewModelCreationExtras,
                    scope = application.koin.scopeRegistry.rootScope,
                )
                withTimeout(TEST_TIMEOUT_MS) { dialog.state.first { it.editable } }
                return dialog
            }

            val cancelled = open()
            val cancelledEntry = requireNotNull(nav.currentBackStackEntry)
            cancelled.navigator.bind { nav.popEntryIfCurrent(cancelledEntry) }.use {
                cancelled.onAction(Select(ANOTHER_COLOR))
                cancelled.onAction(Cancel)
            }
            assertSame(settingsEntry, nav.currentBackStackEntry)
            assertSame(settings, settingsViewModel())
            assertEquals(original, tokens.colorSettings.first())

            val confirmDark = open()
            assertNotSame(cancelled, confirmDark)
            assertEquals(DARK_COLOR, confirmDark.state.value.color)
            confirmDark.onAction(Confirm)
            withTimeout(TEST_TIMEOUT_MS) { confirmDark.state.first { it.save == SaveState.SAVED } }
            assertEquals(original, tokens.colorSettings.first())
            nav.popBackStack()

            val confirmAnother = open()
            confirmAnother.onAction(Select(ANOTHER_COLOR))
            confirmAnother.onAction(Confirm)
            withTimeout(TEST_TIMEOUT_MS) { confirmAnother.state.first { it.save == SaveState.SAVED } }
            nav.popBackStack()
            val reopened = open()
            assertEquals(ANOTHER_COLOR, reopened.state.value.color)
            assertEquals(listOf(ANOTHER_COLOR, DARK_COLOR, EXTERNAL_COLOR), reopened.state.value.recentColors)
            assertSame(settingsEntry, nav.previousBackStackEntry)
            assertSame(settings, settingsViewModel())
        } finally {
            store.clear()
            application.close()
            ioJob.cancelAndJoin()
            Dispatchers.resetMain()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test
    fun hsvRoundTripsDarkGrayBlackAndTransparentArgb() {
        for (color in listOf(DARK_COLOR, DARK_GRAY, BLACK, TRANSLUCENT_DARK)) {
            assertEquals(color, IosColorHsv.fromArgb(color).toArgb())
        }
        assertEquals(ZERO, IosColorHsv.fromArgb(DARK_GRAY).saturation)
        assertEquals(ZERO, IosColorHsv.fromArgb(BLACK).brightness)
    }

    @Test
    fun wheelAndBrightnessKeepHueAtZeroAndPreserveAlpha() {
        val original = IosColorHsv.fromArgb(TRANSLUCENT_DARK)
        val selected = original.atWheelPoint(Offset(WHEEL_EDGE, WHEEL_CENTER), Size(WHEEL_EDGE, WHEEL_EDGE))
        assertEquals(original.brightness, selected.brightness)
        assertEquals(original.alpha, selected.alpha)
        val darkened = selected.copy(brightness = ZERO)
        assertEquals(TRANSLUCENT_BLACK, darkened.toArgb())
        assertEquals(selected.markerPosition(Size(WHEEL_EDGE, WHEEL_EDGE)),
            darkened.markerPosition(Size(WHEEL_EDGE, WHEEL_EDGE)))
        assertEquals(selected.toArgb(), darkened.copy(brightness = selected.brightness).toArgb())
    }

    @Serializable private data object TestSettings

    private companion object {
        const val TEST_TIMEOUT_MS = 5_000L
        const val DARK_COLOR = 0xFF1D0A16.toInt()
        const val EXTERNAL_COLOR = 0xFFB16322.toInt()
        const val ANOTHER_COLOR = 0xFF316C47.toInt()
        const val DARK_GRAY = 0xFF3D3D3D.toInt()
        const val BLACK = 0xFF000000.toInt()
        const val TRANSLUCENT_DARK = 0x771D0A16
        const val TRANSLUCENT_BLACK = 0x77000000
        const val ZERO = 0f
        const val WHEEL_EDGE = 200f
        const val WHEEL_CENTER = 100f
    }
}
