package presentation

import tokens.shared.generated.resources.Res
import tokens.shared.generated.resources.board_menu
import tokens.shared.generated.resources.cancel
import tokens.shared.generated.resources.close
import tokens.shared.generated.resources.enable_keep_screen_on
import tokens.shared.generated.resources.keep_board_screen_on
import tokens.shared.generated.resources.confirm_ok
import tokens.shared.generated.resources.save_error
import tokens.shared.generated.resources.select
import tokens.shared.generated.resources.settings_title
import presentation.settings_screen.SETTINGS_CHANGE_COUNT_TAG
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import com.cerebus.tokens.core.ui.NAVIGATION_DIALOG_TAG
import presentation.settings_screen.COLOR_CLOSE_TAG
import presentation.settings_screen.quickColorTag
import presentation.settings_screen.recentColorTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.navigation.NavHostController
import navigation.AppNavigation
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.context.GlobalContext
import org.koin.core.parameter.parametersOf
import org.koin.viewmodel.resolveViewModel
import presentation.settings_screen.SettingsViewModel
import presentation.settings_screen.SettingsAction
import androidx.navigation.NavDestination.Companion.hasRoute
import com.cerebus.tokens.feature.tokens_feature.ColorDestination
import com.cerebus.tokens.feature.tokens_feature.api.TokensBoard
import com.cerebus.tokens.feature.tokens_feature.api.TokensSettings
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.pressBack
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cerebus.tokens.data.reinforcement.ReinforcementRepository
import com.cerebus.tokens.data.reinforcement.ReinforcementSettings
import com.cerebus.tokens.feature.tokens_feature.di.tokensFeatureModule
import domain.models.Token
import domain.models.TokenColorSettings
import domain.models.recentColorsAfterConfirmation
import domain.repository.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import presentation.settings_screen.SETTINGS_COUNT_TAG
import presentation.settings_screen.SETTINGS_COLOR_TAG
import presentation.settings_screen.COLOR_CONFIRM_TAG
import presentation.settings_screen.COLOR_PICKER_TAG
import presentation.settings_screen.COLOR_PREVIEW_TAG
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertNotEquals
import presentation.tokens_screen.COUNT_VALUE_TAG
import presentation.tokens_screen.COUNT_WHEEL_TAG
import presentation.tokens_screen.WinSoundOutput
import presentation.tokens_screen.sharedTokenTag
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class SettingsFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val board = TestBoardRepository()
    private val boardReads = AtomicInteger()
    private val effectsReads = AtomicInteger()
    private val photoReads = AtomicInteger()

    @Before fun before() {
        startKoin {
            androidContext(context)
            modules(tokensFeatureModule, module {
                single<TokenBoardRepository> {
                    object : TokenBoardRepository by board {
                        override val board = this@SettingsFlowTest.board.board.onStart { boardReads.incrementAndGet() }
                    }
                }
                single<WinEffectsRepository> {
                    val repository = TestEffectsRepository()
                    object : WinEffectsRepository by repository {
                        override val settings = repository.settings.onStart { effectsReads.incrementAndGet() }
                    }
                }
                single<ReinforcementRepository> {
                    val repository = TestReinforcementRepository()
                    object : ReinforcementRepository by repository {
                        override val settings = repository.settings.onStart { photoReads.incrementAndGet() }
                    }
                }
                factory<WinSoundOutput> {
                    object : WinSoundOutput {
                        override fun play() = Unit
                        override fun stop() = Unit
                    }
                }
            })
        }
    }
    @After fun after() { stopKoin() }

    private fun launch(startBoard: Boolean = false) = ActivityScenario.launch<SettingsTestActivity>(
        Intent(InstrumentationRegistry.getInstrumentation().context, SettingsTestActivity::class.java)
            .putExtra(SettingsTestActivity.EXTRA_START_BOARD, startBoard),
    )

    @Test fun keepScreenOnDialogClosesAndOnlyEnablesTheBoardAfterConfirmation() {
        launch(startBoard = true).use { scenario ->
            fun assertWindowState(expected: Boolean) {
                compose.waitForIdle()
                scenario.onActivity { assertEquals(expected, (it.window.attributes.flags and FLAG_KEEP_SCREEN_ON) != 0) }
            }
            fun openSettings() {
                compose.onNodeWithContentDescription(Res.string.board_menu.localized()).performClick()
                compose.onNodeWithText(Res.string.settings_title.localized()).performClick()
            }
            fun toggle() {
                compose.onNodeWithText(Res.string.keep_board_screen_on.localized()).performScrollTo().performClick()
            }

            assertWindowState(false)
            openSettings()
            toggle()
            compose.onNodeWithContentDescription(Res.string.close.localized()).performClick()
            toggle()
            compose.onNodeWithText(Res.string.cancel.localized()).performClick()
            toggle()
            compose.onNodeWithText(Res.string.enable_keep_screen_on.localized()).assertIsDisplayed().performClick()
            assertWindowState(false)
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            assertWindowState(true)
            openSettings()
            assertWindowState(false)
            toggle()
            compose.onNodeWithText(Res.string.enable_keep_screen_on.localized()).assertDoesNotExist()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            assertWindowState(false)
        }
    }

    private fun openCount() {
        compose.onNodeWithTag(SETTINGS_CHANGE_COUNT_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(COUNT_VALUE_TAG).assertTextEquals(INITIAL_COUNT.toString())
    }

    private fun selectCount(count: Int) {
        compose.onNodeWithTag(COUNT_WHEEL_TAG)
            .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
                assertTrue(setProgress(count.toFloat()))
            }
        compose.onNodeWithTag(COUNT_VALUE_TAG).assertTextEquals(count.toString())
    }

    @OptIn(KoinInternalApi::class)
    @Test fun rootNavigationSurvivesRecreationAndRejectsAnEntryUnderSettings() {
        launch(startBoard = true).use { scenario ->
            compose.onNodeWithTag(sharedTokenTag(board.board.value.tokens.first().id)).assertIsDisplayed()
            lateinit var boardId: String
            scenario.onActivity { boardId = checkNotNull(it.navController.currentBackStackEntry).id }
            compose.onNodeWithContentDescription(Res.string.board_menu.localized()).performClick()
            compose.onNodeWithText(Res.string.settings_title.localized()).performClick()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertIsDisplayed()

            lateinit var navigation: AppNavigation
            lateinit var originalController: NavHostController
            lateinit var settingsId: String
            lateinit var viewModel: SettingsViewModel
            scenario.onActivity {
                navigation = it.appNavigation
                originalController = it.navController
                settingsId = checkNotNull(it.navController.currentBackStackEntry).id
                val entry = checkNotNull(it.navController.currentBackStackEntry)
                viewModel = resolveViewModel(
                    vmClass = SettingsViewModel::class,
                    viewModelStore = entry.viewModelStore,
                    extras = entry.defaultViewModelCreationExtras,
                    scope = GlobalContext.get().scopeRegistry.rootScope,
                    parameters = { parametersOf(navigation, settingsId) },
                )
                assertTrue(viewModel.state.value.editable)
            }
            scenario.recreate()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertIsDisplayed()
            scenario.onActivity {
                assertTrue(it.appNavigation === navigation)
                assertTrue(it.navController !== originalController)
                assertEquals(settingsId, it.navController.currentBackStackEntry?.id)
                assertFalse(navigation.pop(boardId))
                viewModel.onAction(SettingsAction.BackClicked)
                assertEquals(boardId, it.navController.currentBackStackEntry?.id)
                viewModel.onAction(SettingsAction.BackClicked)
                assertEquals(boardId, it.navController.currentBackStackEntry?.id)
            }
            compose.onNodeWithTag(sharedTokenTag(board.board.value.tokens.first().id)).assertIsDisplayed()
        }
    }

    @Test fun boardAndSettingsShareOneRepositoryObservationAcrossNavigation() {
        launch(startBoard = true).use { scenario ->
            compose.onNodeWithTag(sharedTokenTag(board.board.value.tokens.first().id)).assertIsDisplayed()
            var boardEntryId: String? = null
            scenario.onActivity { boardEntryId = it.navController.currentBackStackEntry?.id }
            assertTrue(boardEntryId != null)
            repeat(REOPEN_ATTEMPTS) {
                compose.onNodeWithContentDescription(Res.string.board_menu.localized()).performClick()
                compose.onNodeWithText(Res.string.settings_title.localized()).performClick()
                compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertIsDisplayed()
                if (it == INITIAL_VISIT) {
                    openCount()
                    selectCount(CHANGED_COUNT)
                    compose.onNodeWithText(Res.string.confirm_ok.localized()).performClick()
                }
                compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertTextEquals(CHANGED_COUNT.toString())
                scenario.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
                compose.onNodeWithTag(sharedTokenTag("test-token-$INITIAL_COUNT")).assertIsDisplayed()
                scenario.onActivity { activity ->
                    assertTrue(activity.navController.currentDestination?.hasRoute<TokensBoard>() == true)
                    assertEquals(boardEntryId, activity.navController.currentBackStackEntry?.id)
                }
            }
            assertEquals(SINGLE_WRITE, board.writes.get())
            listOf(boardReads, effectsReads, photoReads).forEach {
                assertEquals(SINGLE_OBSERVATION, it.get())
            }
        }
    }

    @Test fun settingsAndColorDraftRemainUsableInBothOrientations() {
        launch().use { scenario ->
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            compose.waitUntil(SCREENSHOT_TIMEOUT_MS) { context.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT }
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).performScrollTo().assertIsDisplayed()
            openColor()
            val selected = changeColor()
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            compose.waitUntil(SCREENSHOT_TIMEOUT_MS) { context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
            assertEquals(selected, previewColor())
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).assertIsDisplayed().performClick()
            assertEquals(selected, settingsColor())
            assertEquals(SINGLE_WRITE, board.writes.get())
        }
    }

    @Test fun draftSurvivesActivityRecreationAndSavedCountUpdatesSettings() {
        launch().use { scenario ->
            openCount()
            selectCount(CHANGED_COUNT)
            assertEquals(INITIAL_COUNT, board.board.value.count)
            scenario.recreate()
            compose.onNodeWithTag(COUNT_VALUE_TAG).assertTextEquals(CHANGED_COUNT.toString())
            compose.onNodeWithText(Res.string.confirm_ok.localized()).performClick()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertTextEquals(CHANGED_COUNT.toString())
            assertEquals(CHANGED_COUNT, board.board.value.count)
            assertEquals(SINGLE_WRITE, board.writes.get())
            scenario.recreate()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertTextEquals(CHANGED_COUNT.toString())
            scenario.onActivity { activity ->
                assertTrue(activity.navController.currentDestination!!.hasRoute<TokensSettings>())
            }
            compose.onNodeWithTag(SETTINGS_CHANGE_COUNT_TAG).performScrollTo().performClick()
            compose.onNodeWithTag(COUNT_VALUE_TAG).assertTextEquals(CHANGED_COUNT.toString())
            compose.onNodeWithText(Res.string.cancel.localized()).performClick()
            scenario.onActivity { activity ->
                assertTrue(activity.navController.currentDestination!!.hasRoute<TokensSettings>())
            }
            assertEquals(SINGLE_WRITE, board.writes.get())
        }
    }

    @Test fun savedLegacyCountStackRestoresSettingsWithoutWriting() {
        lateinit var settingsId: String
        lateinit var savedStack: Bundle
        launch().use { scenario ->
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertIsDisplayed()
            scenario.onActivity { activity ->
                val nav = activity.navController
                settingsId = checkNotNull(nav.currentBackStackEntry).id
                nav.navigate(com.cerebus.tokens.feature.tokens_feature.CountDestination(CHANGED_COUNT))
                savedStack = checkNotNull(nav.saveState())
            }
        }
        val intent = Intent(InstrumentationRegistry.getInstrumentation().context, SettingsTestActivity::class.java)
            .putExtra(SettingsTestActivity.EXTRA_NAV_STATE, savedStack)
        ActivityScenario.launch<SettingsTestActivity>(intent).use { scenario ->
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertIsDisplayed()
            scenario.onActivity { activity ->
                assertEquals(settingsId, activity.navController.currentBackStackEntry?.id)
            }
            assertEquals(INITIAL_COUNT, board.board.value.count)
            assertEquals(NO_WRITES, board.writes.get())
        }
    }

    @Test fun savedLegacyColorStackRestoresSettingsWithoutWriting() {
        lateinit var settingsId: String
        lateinit var savedStack: Bundle
        launch().use { scenario ->
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertIsDisplayed()
            scenario.onActivity { activity ->
                val nav = activity.navController
                settingsId = checkNotNull(nav.currentBackStackEntry).id
                nav.navigate(ColorDestination)
                savedStack = checkNotNull(nav.saveState())
            }
        }
        val intent = Intent(InstrumentationRegistry.getInstrumentation().context, SettingsTestActivity::class.java)
            .putExtra(SettingsTestActivity.EXTRA_NAV_STATE, savedStack)
        ActivityScenario.launch<SettingsTestActivity>(intent).use { scenario ->
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertIsDisplayed()
            scenario.onActivity { activity ->
                assertEquals(settingsId, activity.navController.currentBackStackEntry?.id)
            }
            assertEquals(TOKEN_COLOR, board.board.value.color)
            assertEquals(NO_WRITES, board.writes.get())
        }
    }

    @Test fun cancelDiscardsDraftAndReopeningUsesSavedCount() {
        launch().use {
            openCount()
            selectCount(CHANGED_COUNT)
            compose.onNodeWithText(Res.string.cancel.localized()).performClick()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertTextEquals(INITIAL_COUNT.toString())
            openCount()
            assertEquals(NO_WRITES, board.writes.get())
        }
    }

    @Test fun composeSettingsOpensColorDialogAndCancelDiscardsDraft() {
        launch().use { scenario ->
            compose.onNodeWithText(Res.string.select.localized()).performScrollTo().performClick()
            scenario.onActivity { activity ->
                assertTrue(activity.navController.currentDestination!!.hasRoute<TokensSettings>())
            }
            changeColor()
            compose.onNodeWithText(Res.string.cancel.localized()).performClick()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertTextEquals(INITIAL_COUNT.toString())
            assertEquals(NO_WRITES, board.writes.get())
            openColor()
            assertEquals(TOKEN_COLOR, previewColor())
        }
    }

    @Test fun colorPresetsAreDraftUntilConfirmAndAllDismissActionsDiscardThem() {
        launch().use {
            val dismissActions: List<() -> Unit> = listOf(
                { compose.onNodeWithText(Res.string.cancel.localized()).performClick() },
                { compose.onNodeWithTag(COLOR_CLOSE_TAG).performClick() },
                { onView(isRoot()).inRoot(isDialog()).perform(pressBack()) },
                { compose.onNodeWithTag(NAVIGATION_DIALOG_TAG).performTouchInput { click(Offset(OUTSIDE_POINT, OUTSIDE_POINT)) } },
            )
            dismissActions.forEach { dismiss ->
                openColor()
                assertEquals(TOKEN_COLOR, draftColor())
                compose.onNodeWithTag(quickColorTag(ORANGE_SWATCH_INDEX)).performScrollTo().performClick()
                assertEquals(ORANGE_COLOR, draftColor())
                assertEquals(NO_WRITES, board.writes.get())
                dismiss()
                compose.onNodeWithTag(COLOR_CONFIRM_TAG).assertDoesNotExist()
                assertEquals(TOKEN_COLOR, board.board.value.color)
            }
            openColor()
            compose.onNodeWithTag(quickColorTag(ORANGE_SWATCH_INDEX)).performScrollTo().performClick()
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).assertIsDisplayed().performClick()
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).assertDoesNotExist()
            assertEquals(ORANGE_COLOR, board.board.value.color)
            assertEquals(SINGLE_WRITE, board.writes.get())
        }
    }

    @Test fun confirmedColorsReopenInHistoryAndSelectingRecentColorRemainsDraftUntilConfirm() {
        launch().use {
            openColor()
            compose.onNodeWithTag(quickColorTag(ORANGE_SWATCH_INDEX)).performScrollTo().performClick()
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).performClick()
            openColor()
            compose.onNodeWithTag(recentColorTag(FIRST_RECENT_INDEX)).assertIsSelected()
            assertEquals(ORANGE_COLOR, draftColor())

            compose.onNodeWithTag(quickColorTag(RED_SWATCH_INDEX)).performScrollTo().performClick()
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).performClick()
            openColor()
            compose.onNodeWithTag(recentColorTag(FIRST_RECENT_INDEX)).assertIsSelected()
            compose.onNodeWithTag(recentColorTag(SECOND_RECENT_INDEX)).performScrollTo().performClick()
            assertEquals(ORANGE_COLOR, draftColor())
            assertEquals(TOKEN_COLOR, board.board.value.color)
            compose.onNodeWithTag(recentColorTag(SECOND_RECENT_INDEX)).assertIsSelected()
            compose.onNodeWithText(Res.string.cancel.localized()).performClick()

            openColor()
            assertEquals(TOKEN_COLOR, draftColor())
            compose.onNodeWithTag(recentColorTag(FIRST_RECENT_INDEX)).assertIsSelected()
            assertEquals(RETRY_WRITES, board.writes.get())
            compose.onNodeWithTag(recentColorTag(SECOND_RECENT_INDEX)).performScrollTo().performClick()
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).performClick()
            openColor()
            assertEquals(ORANGE_COLOR, draftColor())
            compose.onNodeWithTag(recentColorTag(FIRST_RECENT_INDEX)).assertIsSelected()
            compose.onNodeWithTag(recentColorTag(SECOND_RECENT_INDEX)).performScrollTo().performClick()
            assertEquals(TOKEN_COLOR, draftColor())
        }
    }

    @Test fun colorDraftSurvivesRotationAndSavingFailureKeepsDialogOpen() {
        val gate = CompletableDeferred<Unit>()
        board.beforeWrite = { gate.await() }
        board.failWrite = true
        launch().use { scenario ->
            openColor()
            compose.onNodeWithTag(quickColorTag(ORANGE_SWATCH_INDEX)).performScrollTo().performClick()
            listOf(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE).forEach { orientation ->
                scenario.onActivity { it.requestedOrientation = orientation }
                val configuration = if (orientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
                    Configuration.ORIENTATION_PORTRAIT else Configuration.ORIENTATION_LANDSCAPE
                compose.waitUntil(SCREENSHOT_TIMEOUT_MS) { context.resources.configuration.orientation == configuration }
                assertEquals(ORANGE_COLOR, draftColor())
                compose.onNodeWithTag(COLOR_CONFIRM_TAG).assertIsDisplayed()
            }
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).performClick()
            compose.onNodeWithTag(COLOR_CLOSE_TAG).assertIsNotEnabled()
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).assertIsNotEnabled()
            onView(isRoot()).inRoot(isDialog()).perform(pressBack())
            scenario.recreate()
            assertEquals(ORANGE_COLOR, draftColor())
            compose.runOnIdle { gate.complete(Unit) }
            compose.onNodeWithText(Res.string.save_error.localized()).performScrollTo().assertIsDisplayed()
            assertEquals(TOKEN_COLOR, board.board.value.color)
            compose.runOnIdle { board.failWrite = false }
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).assertIsDisplayed().performClick()
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).assertDoesNotExist()
            assertEquals(ORANGE_COLOR, board.board.value.color)
            assertEquals(RETRY_WRITES, board.writes.get())
        }
    }

    private fun draftColor(): Int = compose.onNodeWithTag(COLOR_PREVIEW_TAG).fetchSemanticsNode()
        .config[SemanticsProperties.StateDescription].removePrefix("#").toLong(HEX_RADIX).toInt()

    private fun openColor() {
        compose.onNodeWithText(Res.string.select.localized()).performScrollTo().performClick()
        compose.onNodeWithTag(COLOR_PREVIEW_TAG).assertExists()
    }

    private fun previewColor(): Int {
        val marker = compose.onNodeWithTag(COLOR_PREVIEW_TAG)
        if (compose.onAllNodes(hasTestTag(COLOR_PREVIEW_TAG) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) {
            marker.performScrollTo()
        }
        val node = marker.fetchSemanticsNode()
        val windowOrigin = IntArray(POINT_DIMENSIONS)
        onView(isRoot()).inRoot(isDialog()).check { view, error ->
            if (error != null) throw error
            view.getLocationOnScreen(windowOrigin)
        }
        // captureToImage falls back to the Activity window for a ComposeView in DialogFragment.
        // Inspect the actual dialog pixels in the full display screenshot instead.
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        // Native window fade animations are not controlled by Compose's test clock.
        automation.waitForIdle(WINDOW_IDLE_MS, SCREENSHOT_TIMEOUT_MS)
        val bitmap = automation.takeScreenshot()
        return try {
            bitmap.getPixel(
                windowOrigin[X_AXIS] + node.boundsInWindow.center.x.toInt(),
                windowOrigin[Y_AXIS] + node.boundsInWindow.center.y.toInt(),
            )
        } finally { bitmap.recycle() }
    }

    private fun settingsColor(): Int {
        val pixels = compose.onNodeWithTag(SETTINGS_COLOR_TAG).performScrollTo().captureToImage().toPixelMap()
        return pixels[pixels.width / HALF_DIVISOR, pixels.height / HALF_DIVISOR].toArgb()
    }

    private fun changeColor(): Int {
        val picker = compose.onNodeWithTag(COLOR_PICKER_TAG)
        if (compose.onAllNodes(hasTestTag(COLOR_PICKER_TAG) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) {
            picker.performScrollTo()
        }
        picker.performTouchInput {
            click(Offset(width * PICKER_X_FRACTION, height * PICKER_Y_FRACTION))
        }
        val selected = previewColor()
        assertNotEquals(TOKEN_COLOR, selected)
        return selected
    }

    @Test fun colorDraftSurvivesRecreationAndConfirmationWritesOnce() {
        launch().use { scenario ->
            openColor()
            val selected = changeColor()
            assertEquals(NO_WRITES, board.writes.get())
            scenario.recreate()
            assertEquals(selected, previewColor())
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).performClick()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertExists()
            assertEquals(selected, board.board.value.color)
            assertEquals(selected, settingsColor())
            assertEquals(SINGLE_WRITE, board.writes.get())
            openColor()
            assertEquals(selected, previewColor())
        }
    }

    @Test fun colorSavingBlocksBackAcrossRecreationAndFailureCanRetry() {
        val gate = CompletableDeferred<Unit>()
        board.beforeWrite = { gate.await() }
        board.failWrite = true
        launch().use { scenario ->
            openColor()
            val selected = changeColor()
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).performClick()
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).assertIsNotEnabled()
            compose.onNodeWithText(Res.string.cancel.localized()).assertIsNotEnabled()
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(activity.navController.currentDestination!!.hasRoute<TokensSettings>())
            }
            onView(isRoot()).inRoot(isDialog()).perform(pressBack())
            assertEquals(selected, previewColor())
            compose.runOnIdle { gate.complete(Unit) }
            compose.onNodeWithText(Res.string.save_error.localized()).performScrollTo().assertIsDisplayed()
            assertEquals(selected, previewColor())
            assertEquals(TOKEN_COLOR, board.board.value.color)
            compose.runOnIdle { board.failWrite = false }
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).performClick()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertExists()
            assertEquals(selected, board.board.value.color)
            assertEquals(RETRY_WRITES, board.writes.get())
        }
    }

    @Test fun openingAndConfirmingDarkColorDoesNotChangeIt() {
        board.board.update { it.copy(color = DARK_COLOR) }
        launch().use { scenario ->
            openColor()
            assertEquals(DARK_COLOR, previewColor())
            scenario.recreate()
            assertEquals(DARK_COLOR, previewColor())
            compose.onNodeWithTag(COLOR_CONFIRM_TAG).performClick()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertExists()
            assertEquals(DARK_COLOR, board.board.value.color)
        }
    }

    @Test fun savingSurvivesRecreationBlocksBackAndFailureCanRetry() {
        val gate = CompletableDeferred<Unit>()
        board.beforeWrite = { gate.await() }
        board.failWrite = true
        launch().use { scenario ->
            openCount()
            selectCount(CHANGED_COUNT)
            compose.onNodeWithText(Res.string.confirm_ok.localized()).performClick()
            compose.onNodeWithText(Res.string.confirm_ok.localized()).assertIsNotEnabled()
            compose.onNodeWithText(Res.string.cancel.localized()).assertIsNotEnabled()
            scenario.recreate()
            scenario.onActivity { activity ->
                assertTrue(activity.navController.currentDestination!!.hasRoute<TokensSettings>())
            }
            onView(isRoot()).inRoot(isDialog()).perform(pressBack())
            compose.onNodeWithTag(COUNT_VALUE_TAG).assertTextEquals(CHANGED_COUNT.toString())
            compose.runOnIdle { gate.complete(Unit) }
            compose.onNodeWithText(Res.string.save_error.localized()).assertIsDisplayed()
            assertEquals(INITIAL_COUNT, board.board.value.count)
            compose.runOnIdle { board.failWrite = false }
            compose.onNodeWithText(Res.string.confirm_ok.localized()).performClick()
            compose.onNodeWithTag(SETTINGS_COUNT_TAG).assertTextEquals(CHANGED_COUNT.toString())
            assertEquals(RETRY_WRITES, board.writes.get())
        }
    }

    private class TestBoardRepository : TokenBoardRepository {
        override val board = MutableStateFlow(TokenBoard(
            List(INITIAL_COUNT) { Token(false, TOKEN_COLOR, "test-token-$it") }, TOKEN_COLOR, INITIAL_BOARD_REVISION,
        ))
        val writes = AtomicInteger()
        private val recentColors = MutableStateFlow<List<Int>>(emptyList())
        override val colorSettings = combine(board, recentColors) { board, history -> TokenColorSettings(board.color, history) }
        var beforeWrite: suspend () -> Unit = {}
        var failWrite = false
        override suspend fun resize(count: Int) {
            writes.incrementAndGet()
            beforeWrite()
            if (failWrite) throw IOException("Expected test failure")
            board.update { old -> old.copy(tokens = List(count) { index ->
                old.tokens.getOrNull(index) ?: Token(false, TOKEN_COLOR, "test-token-$index")
            }) }
        }
        override suspend fun setColor(color: Int) {
            writes.incrementAndGet()
            beforeWrite()
            if (failWrite) throw IOException("Expected test failure")
            board.update { it.copy(color = color, tokens = it.tokens.map { token -> token.copy(checkedColor = color) }) }
            recentColors.update { recentColorsAfterConfirmation(it, color) }
        }
        override suspend fun toggle(id: String): TokenChange = error("Not used in settings tests")
        override suspend fun setChecked(id: String, checked: Boolean): TokenChange = error("Not used in settings tests")
        override suspend fun clear() = error("Not used in settings tests")
    }

    private class TestEffectsRepository : WinEffectsRepository {
        override val settings = MutableStateFlow(EffectsSettings())
        override suspend fun setAnimation(enabled: Boolean) { settings.update { it.copy(animation = enabled) } }
        override suspend fun setKeepBoardScreenOn(enabled: Boolean) { settings.update { it.copy(keepBoardScreenOn = enabled) } }
        override suspend fun setSound(enabled: Boolean) { settings.update { it.copy(sound = enabled) } }
    }

    private class TestReinforcementRepository : ReinforcementRepository {
        override val settings = MutableStateFlow(ReinforcementSettings())
        override suspend fun setEnabled(enabled: Boolean) { settings.update { it.copy(enabled = enabled) } }
        override suspend fun setPhotoUri(uri: String) { settings.update { it.copy(photoUri = uri) } }
    }

    private companion object {
        const val HEX_RADIX = 16
        const val ORANGE_SWATCH_INDEX = 1
        const val RED_SWATCH_INDEX = 0
        const val FIRST_RECENT_INDEX = 0
        const val SECOND_RECENT_INDEX = 1
        const val ORANGE_COLOR = -26624
        const val OUTSIDE_POINT = 2f
        const val INITIAL_COUNT = 5
        const val CHANGED_COUNT = 6
        const val TOKEN_COLOR = -65536
        const val NO_WRITES = 0
        const val SINGLE_WRITE = 1
        const val RETRY_WRITES = 2
        const val HALF_DIVISOR = 2
        const val PICKER_X_FRACTION = 0.3f
        const val PICKER_Y_FRACTION = 0.3f
        const val DARK_COLOR = -14663584
        const val POINT_DIMENSIONS = 2
        const val X_AXIS = 0
        const val Y_AXIS = 1
        const val WINDOW_IDLE_MS = 500L
        const val SCREENSHOT_TIMEOUT_MS = 5_000L
        const val REOPEN_ATTEMPTS = 2
        const val INITIAL_VISIT = 0
        const val SINGLE_OBSERVATION = 1
    }
}
