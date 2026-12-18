package com.cerebus.tokens.reinforcement_photo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cerebus.tokens.core.ui.theme.TokensTheme
import com.cerebus.tokens.core.ui.theme.TokensDimensions
import com.cerebus.tokens.reinforcement_photo.presentation.PhotoScreen
import presentation.photo.ImageSource
import presentation.photo.PhotoAction
import presentation.photo.PhotoDialogAppearance
import presentation.photo.PhotoDialogText
import presentation.photo.PhotoSelectionState
import presentation.photo.SharedPhotoDialog
import presentation.photo.PHOTO_CAMERA_TAG
import presentation.photo.PHOTO_CLOSE_TAG
import presentation.photo.PHOTO_GALLERY_TAG
import presentation.photo.PHOTO_RETRY_TAG
import presentation.photo.PHOTO_SOURCE_FAILURE_TAG
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun shortPhotoWindowShowsCloseAndBothSourceActionsWithoutScrolling() {
        compose.setContent { TokensTheme {
            Box(Modifier.size(COMPACT_WIDTH_DP.dp, COMPACT_HEIGHT_DP.dp)) { PhotoScreen(PhotoSelectionState(loading = false), {}) }
        } }
        compose.onNodeWithTag(PHOTO_CLOSE_TAG).assertIsDisplayed().assertIsEnabled()
            .assertWidthIsEqualTo(TokensDimensions.MinimumTouchTarget)
            .assertHeightIsEqualTo(TokensDimensions.MinimumTouchTarget)
        compose.onNodeWithContentDescription(context.getString(R.string.close_photo_dialog)).assertIsDisplayed()
        listOf(PHOTO_CAMERA_TAG, PHOTO_GALLERY_TAG).forEach {
            val action = compose.onNodeWithTag(it).assertIsDisplayed().assertIsEnabled()
            val node = action.fetchSemanticsNode()
            assertEquals(node.size.height.toFloat(), node.boundsInRoot.height, 0f)
        }
    }

    @Test fun readFailureAllowsRetryAndCancellationButNotSourceSelection() {
        val state = mutableStateOf(PhotoSelectionState())
        var retried = false
        var cancelled = false
        compose.setContent { TokensTheme {
            PhotoScreen(state.value, { action ->
                when (action) {
                    PhotoAction.Retry -> retried = true
                    PhotoAction.Close -> cancelled = true
                    is PhotoAction.Choose -> error("Source selection is disabled")
                }
            })
        } }
        listOf(PHOTO_CAMERA_TAG, PHOTO_GALLERY_TAG).forEach {
            compose.onNodeWithTag(it).performScrollTo().assertIsNotEnabled()
        }
        compose.onNodeWithTag(PHOTO_CLOSE_TAG).assertIsDisplayed().assertIsNotEnabled()
        compose.runOnIdle { state.value = PhotoSelectionState(loading = false, readFailure = true) }
        listOf(PHOTO_CAMERA_TAG, PHOTO_GALLERY_TAG).forEach {
            compose.onNodeWithTag(it).performScrollTo().assertIsNotEnabled()
        }
        compose.onNodeWithTag(PHOTO_RETRY_TAG).performScrollTo().performClick()
        compose.onNodeWithTag(PHOTO_CLOSE_TAG).assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(retried); assertTrue(cancelled) }
    }

    @Test fun selectingSourceDoesNotKeepLocalSelectionAndAwaitingResultDisablesBothButtons() {
        val state = mutableStateOf(PhotoSelectionState(loading = false))
        var gallerySelected = false
        compose.setContent { TokensTheme { PhotoScreen(state.value, { gallerySelected = it == PhotoAction.Choose(ImageSource.GALLERY) }) } }
        compose.onNodeWithTag(PHOTO_GALLERY_TAG).performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(gallerySelected)
            state.value = state.value.copy(awaiting = ImageSource.GALLERY)
        }
        listOf(PHOTO_CAMERA_TAG, PHOTO_GALLERY_TAG).forEach {
            compose.onNodeWithTag(it).performScrollTo().assertIsNotEnabled()
        }
        compose.runOnIdle { state.value = PhotoSelectionState(loading = false, sourceFailure = true) }
        compose.onNodeWithTag(PHOTO_SOURCE_FAILURE_TAG)
            .performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithTag(PHOTO_RETRY_TAG).assertDoesNotExist()
        compose.onNodeWithTag(PHOTO_GALLERY_TAG).performScrollTo().assertIsEnabled()
    }

    @Test fun iosLayoutKeepsLargePreviewLeftOfAlignedSourceButtons() {
        compose.setContent {
            TokensTheme {
                Box(Modifier.size(COMPACT_WIDTH_DP.dp, PREVIEW_TEST_HEIGHT_DP.dp)) {
                    SharedPhotoDialog(
                        PhotoSelectionState(loading = false),
                        {},
                        PhotoDialogText("Фото", "Из галереи", "Сделать фото", "Закрыть", "Retry read", "Retry save", "Error"),
                        PhotoDialogAppearance.Ios,
                    ) { _, modifier -> Box(modifier.testTag(PREVIEW_TAG)) }
                }
            }
        }
        val gallery = compose.onNodeWithTag(PHOTO_GALLERY_TAG).fetchSemanticsNode().boundsInRoot
        val camera = compose.onNodeWithTag(PHOTO_CAMERA_TAG).fetchSemanticsNode().boundsInRoot
        val preview = compose.onNodeWithTag(PREVIEW_TAG).assertIsDisplayed()
        val previewBounds = preview.getUnclippedBoundsInRoot()
        assertTrue(previewBounds.right - previewBounds.left > PREVIOUS_IOS_PREVIEW_DP.dp)
        assertTrue(preview.fetchSemanticsNode().boundsInRoot.right < gallery.left)
        assertTrue(gallery.bottom <= camera.top)
        assertEquals(gallery.left, camera.left)
        assertEquals(gallery.right, camera.right)
    }

    @Test fun compactIosLayoutSeparatesSourceMessageAndPreviousWriteRetry() {
        val state = mutableStateOf(PhotoSelectionState(loading = false, writeFailure = true, sourceFailure = true))
        val source = "Choose a photo again"
        val retry = "Retry saving the previous selection"
        val actions = mutableListOf<PhotoAction>()
        compose.setContent {
            TokensTheme {
                Box(Modifier.size(COMPACT_WIDTH_DP.dp, COMPACT_HEIGHT_DP.dp)) {
                    SharedPhotoDialog(
                        state.value,
                        { actions += it },
                        PhotoDialogText("Photo", "Gallery", "Camera", "Close", "Retry read", "Retry save", source, retry),
                        PhotoDialogAppearance.Ios,
                    ) { _, modifier -> Box(modifier) }
                }
            }
        }
        compose.onNodeWithText(source).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithTag(PHOTO_GALLERY_TAG).performScrollTo().assertIsEnabled()
        val button = compose.onNodeWithTag(PHOTO_RETRY_TAG)
        button.performScrollTo().assertTextEquals(retry).performClick()
        val bounds = button.fetchSemanticsNode().boundsInRoot
        compose.runOnIdle {
            assertEquals(listOf(PhotoAction.Retry), actions)
            state.value = state.value.copy(saving = true, sourceFailure = false)
        }
        button.assertIsNotEnabled().assertTextEquals(retry)
        assertEquals(bounds, button.fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithText(source).assertDoesNotExist()
        compose.onNodeWithTag(PHOTO_CLOSE_TAG).assertIsDisplayed().assertIsNotEnabled()
    }

    private companion object {
        const val PREVIEW_TAG = "test-photo-preview"
        const val PREVIEW_TEST_HEIGHT_DP = 260
        const val PREVIOUS_IOS_PREVIEW_DP = 120
        const val COMPACT_WIDTH_DP = 320
        const val COMPACT_HEIGHT_DP = 200
    }
}
