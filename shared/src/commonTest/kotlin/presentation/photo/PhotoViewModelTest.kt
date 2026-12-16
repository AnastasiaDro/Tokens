package presentation.photo

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import domain.repository.ReinforcementRepository
import domain.repository.ReinforcementSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoViewModelTest {
    @Test fun previousRequestCannotAffectNewRequestForSameSourceOrAnotherOwner() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val repository = Repository()
            val first = create(store, repository)
            runCurrent()
            val cancelled = first.openGallery()
            val wrongSource = PhotoRequest(ImageSource.CAMERA, captureUri = null)
            assertNull(first.awaitingResult(ImageSource.CAMERA))
            first.onResult(wrongSource, PickedPhoto.Uri(NEW_PHOTO))
            assertSame(cancelled, first.awaitingResult(ImageSource.GALLERY))
            assertEquals(NO_WRITES, repository.attempts)
            first.onResult(cancelled, null)
            runCurrent()
            assertEquals(OLD_PHOTO, first.state.value.photoUri)
            assertEquals(OLD_PHOTO, repository.value.value.photoUri)
            assertEquals(NO_WRITES, repository.attempts)
            assertFalse(first.state.value.saved)
            assertFalse(first.state.value.sourceFailure)
            val active = first.openGallery()
            first.onResult(cancelled, PickedPhoto.Uri(NEW_PHOTO))
            first.sourceUnavailable(cancelled)
            assertSame(active, first.awaitingResult(ImageSource.GALLERY))
            first.onResult(active, null)
            first.onAction(PhotoAction.Close)
            assertTrue(first.state.value.closeRequested)
            first.onResult(active, PickedPhoto.Uri(NEW_PHOTO))
            store.clear()

            val second = create(store, repository)
            runCurrent()
            val next = second.openGallery()
            second.onResult(active, PickedPhoto.Uri(NEW_PHOTO))
            assertSame(next, second.awaitingResult(ImageSource.GALLERY))
            assertEquals(NO_WRITES, repository.attempts)
            second.onResult(next, PickedPhoto.Uri(NEW_PHOTO))
            second.onResult(next, PickedPhoto.Uri(REPLACEMENT_PHOTO))
            runCurrent()
            assertTrue(second.state.value.saved)
            assertEquals(NEW_PHOTO, repository.value.value.photoUri)
            assertEquals(SINGLE_WRITE, repository.attempts)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    @Test fun readFailureKeepsPreviewAndAllowsRetry() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val repository = Repository()
            val viewModel = create(store, repository)
            runCurrent()
            repository.readFailure.value = true
            runCurrent()
            assertEquals(OLD_PHOTO, viewModel.state.value.photoUri)
            assertEquals(PhotoError.READ, viewModel.state.value.error)
            assertFalse(viewModel.state.value.canSelect)

            repository.readFailure.value = false
            viewModel.onAction(PhotoAction.Retry)
            runCurrent()
            assertEquals(OLD_PHOTO, viewModel.state.value.photoUri)
            assertTrue(viewModel.state.value.canSelect)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    @Test fun committedWriteWithFailedAcknowledgementClosesWithoutWritingAgain() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val repository = Repository().apply { failAfterCommit = true }
            val viewModel = create(store, repository)
            runCurrent()
            viewModel.onResult(viewModel.openGallery(), PickedPhoto.Uri(NEW_PHOTO))
            runCurrent()
            assertTrue(viewModel.state.value.saved)
            assertEquals(NEW_PHOTO, viewModel.state.value.photoUri)
            assertEquals(SINGLE_WRITE, repository.attempts)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    @Test fun sourceOnlyRetryLeavesTheFailureAndDoesNotLaunchOrWrite() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val repository = Repository()
            val model = create(store, repository)
            runCurrent()
            model.sourceUnavailable(model.openGallery())
            model.onAction(PhotoAction.Retry)
            runCurrent()
            assertTrue(model.state.value.sourceFailure)
            assertEquals(null, model.consumeLaunch())
            assertEquals(NO_WRITES, repository.attempts)
            assertEquals(OLD_PHOTO, model.state.value.photoUri)
            val next = model.openGallery()
            assertFalse(model.state.value.sourceFailure)
            model.onResult(next, null)
            assertFalse(model.state.value.sourceFailure)
            assertEquals(NO_WRITES, repository.attempts)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    @Test fun failedReplacementShowsSourceFailureAndRetriesOnlyPreviousPhoto() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val repository = Repository().apply { failWrite = true }
            val files = Files(keepPreparedForRetry = false)
            val model = create(store, repository, files)
            runCurrent()
            model.onResult(model.openGallery(), PickedPhoto.Uri(NEW_PHOTO))
            runCurrent()
            val replacement = model.openGallery()
            model.onAction(PhotoAction.Retry)
            runCurrent()
            assertEquals(listOf(NEW_PHOTO), repository.writes)
            model.sourceUnavailable(replacement)
            assertTrue(model.state.value.sourceFailure)
            assertTrue(model.state.value.writeFailure)
            assertEquals(OLD_PHOTO, model.state.value.photoUri)
            model.onResult(replacement, PickedPhoto.Uri(REPLACEMENT_PHOTO))
            model.onAction(PhotoAction.Retry)
            model.onAction(PhotoAction.Retry)
            assertFalse(model.state.value.sourceFailure)
            runCurrent()
            assertEquals(listOf(NEW_PHOTO, NEW_PHOTO), repository.writes)
            assertEquals(listOf(NEW_PHOTO, NEW_PHOTO), files.prepared)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    @Test fun aSuccessfulReplacementMakesSubsequentRetryReferOnlyToIt() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val repository = Repository().apply { failWrite = true }
            val files = Files(keepPreparedForRetry = false)
            val model = create(store, repository, files)
            runCurrent()
            model.onResult(model.openGallery(), PickedPhoto.Uri(NEW_PHOTO))
            runCurrent()
            model.onResult(model.openGallery(), null)
            runCurrent()
            assertEquals(listOf(NEW_PHOTO), repository.writes)
            assertFalse(model.state.value.sourceFailure)
            model.onResult(model.openGallery(), PickedPhoto.Uri(REPLACEMENT_PHOTO))
            runCurrent()
            assertTrue(model.state.value.writeFailure)
            assertEquals(OLD_PHOTO, repository.value.value.photoUri)

            repository.failWrite = false
            model.onAction(PhotoAction.Retry)
            runCurrent()
            val expected = listOf(NEW_PHOTO, REPLACEMENT_PHOTO, REPLACEMENT_PHOTO)
            assertEquals(expected, repository.writes)
            assertEquals(expected, files.prepared)
            assertEquals(REPLACEMENT_PHOTO, repository.value.value.photoUri)
            assertTrue(model.state.value.saved)
            assertFalse(model.state.value.sourceFailure)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    @Test fun preparedCopyPolicyBlocksReplacementAndDoesNotImportAgain() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val repository = Repository().apply { failWrite = true }
            val files = Files()
            val model = create(store, repository, files)
            runCurrent()
            model.onResult(model.openGallery(), PickedPhoto.Uri(NEW_PHOTO))
            runCurrent()
            model.onAction(PhotoAction.Choose(ImageSource.GALLERY))
            assertEquals(null, model.consumeLaunch())
            repository.failWrite = false
            model.onAction(PhotoAction.Retry)
            runCurrent()
            assertEquals(listOf(NEW_PHOTO, NEW_PHOTO), repository.writes)
            assertEquals(listOf(NEW_PHOTO), files.prepared)
            assertEquals(NEW_PHOTO, repository.value.value.photoUri)
        } finally {
            store.clear()
            Dispatchers.resetMain()
        }
    }

    private fun create(store: ViewModelStore, repository: Repository, files: Files = Files()): PhotoViewModel {
        val factory = viewModelFactory {
            initializer { PhotoViewModel(repository, files, SavedStateHandle()) }
        }
        return ViewModelProvider.create(store, factory)[PhotoViewModel::class]
    }

    private fun PhotoViewModel.openGallery(): PhotoRequest {
        onAction(PhotoAction.Choose(ImageSource.GALLERY))
        return assertNotNull(consumeLaunch())
    }

    private class Files(override val keepPreparedForRetry: Boolean = true) : PhotoFileAdapter {
        override val cameraAvailable = true
        val prepared = mutableListOf<String>()
        override suspend fun createCapture(): String? = null
        override suspend fun prepare(source: ImageSource, photo: PickedPhoto) =
            (photo as PickedPhoto.Uri).value.also { prepared += it }
        override fun discard(uri: String) { check(uri != OLD_PHOTO) }
        override fun releaseSource(photo: PickedPhoto) = Unit
    }

    private class Repository : ReinforcementRepository {
        val value = MutableStateFlow(ReinforcementSettings(photoUri = OLD_PHOTO))
        val readFailure = MutableStateFlow(false)
        var failAfterCommit = false
        var failWrite = false
        val writes = mutableListOf<String>()
        val attempts get() = writes.size
        override val settings = combine(value, readFailure) { settings, failed ->
            check(!failed)
            settings
        }
        override suspend fun setPhotoUri(uri: String) {
            writes += uri
            check(!failWrite)
            value.value = value.value.copy(photoUri = uri)
            check(!failAfterCommit)
        }
        override suspend fun setEnabled(enabled: Boolean) = error("Not expected")
    }

    private companion object {
        const val OLD_PHOTO = "old-photo"
        const val NEW_PHOTO = "new-photo"
        const val REPLACEMENT_PHOTO = "replacement-photo"
        const val NO_WRITES = 0
        const val SINGLE_WRITE = 1
    }
}
