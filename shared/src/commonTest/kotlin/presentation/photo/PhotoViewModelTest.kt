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
            first.onResult(cancelled, null)
            val active = first.openGallery()
            first.onResult(cancelled, PickedPhoto.Uri(NEW_PHOTO))
            first.sourceUnavailable(cancelled)
            assertEquals(ImageSource.GALLERY, first.state.value.awaiting)
            first.onResult(active, null)
            first.navigator.bind { }.use { first.onAction(PhotoAction.Close) }
            store.clear()

            val second = create(store, repository)
            runCurrent()
            val next = second.openGallery()
            second.onResult(active, PickedPhoto.Uri(NEW_PHOTO))
            assertEquals(ImageSource.GALLERY, second.state.value.awaiting)
            second.onResult(next, PickedPhoto.Uri(NEW_PHOTO))
            runCurrent()
            assertTrue(second.state.value.saved)
            assertEquals(NEW_PHOTO, repository.value.value.photoUri)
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

    private fun create(store: ViewModelStore, repository: Repository): PhotoViewModel {
        val factory = viewModelFactory {
            initializer { PhotoViewModel(repository, Files, SavedStateHandle(), PhotoNavigator()) }
        }
        return ViewModelProvider.create(store, factory)[PhotoViewModel::class]
    }

    private fun PhotoViewModel.openGallery(): PhotoRequest {
        onAction(PhotoAction.Choose(ImageSource.GALLERY))
        return assertNotNull(consumeLaunch())
    }

    private object Files : PhotoFileAdapter {
        override val cameraAvailable = true
        override val keepPreparedForRetry = true
        override suspend fun createCapture(): String? = null
        override suspend fun prepare(source: ImageSource, photo: PickedPhoto) = (photo as PickedPhoto.Uri).value
        override fun discard(uri: String) = error("No temporary file expected")
        override fun releaseSource(photo: PickedPhoto) = Unit
    }

    private class Repository : ReinforcementRepository {
        val value = MutableStateFlow(ReinforcementSettings(photoUri = OLD_PHOTO))
        val readFailure = MutableStateFlow(false)
        var failAfterCommit = false
        var attempts = NO_WRITES
        override val settings = combine(value, readFailure) { settings, failed ->
            check(!failed)
            settings
        }
        override suspend fun setPhotoUri(uri: String) {
            attempts++
            value.value = value.value.copy(photoUri = uri)
            check(!failAfterCommit)
        }
        override suspend fun setEnabled(enabled: Boolean) = error("Not expected")
    }

    private companion object {
        const val OLD_PHOTO = "old-photo"
        const val NEW_PHOTO = "new-photo"
        const val NO_WRITES = 0
        const val SINGLE_WRITE = 1
    }
}
