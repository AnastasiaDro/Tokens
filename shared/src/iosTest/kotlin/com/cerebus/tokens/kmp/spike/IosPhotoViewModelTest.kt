package com.cerebus.tokens.kmp.spike

import data.persistence.IosRepositories
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import presentation.photo.ImageSource
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IosPhotoViewModelTest {
    @Test fun selectedPhotoIsSavedAndObserved() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-photo-test-" + NSUUID().UUIDString).toPath()
        val job = SupervisorJob()
        try {
            val scope = CoroutineScope(job + Dispatchers.Default)
            val repositories = IosRepositories(directory, scope)
            val source = IosTokensSource(repositories, scope)
            val navigator = IosPhotoNavigator()
            val viewModel = IosPhotoViewModel(source, repositories.reinforcement, navigator, scope,
                cameraAvailable = true)
            val ready = withTimeoutOrNull(TEST_TIMEOUT_MS) { viewModel.state.first { it.canReselectAfterWriteFailure } }
            assertTrue(ready != null)

            var destination: IosPhotoNavigator.Destination? = null
            val binding = navigator.bind { destination = it }
            viewModel.onAction(IosPhotoAction.GalleryClicked)
            assertEquals(IosPhotoNavigator.Destination.Gallery, destination)
            viewModel.onAction(IosPhotoAction.ImageSelected(ImageSource.CAMERA, PHOTO_BYTES))
            assertEquals(ImageSource.GALLERY, viewModel.state.value.awaiting)
            viewModel.onAction(IosPhotoAction.ImageSelected(ImageSource.GALLERY, null))
            viewModel.onAction(IosPhotoAction.CameraClicked)
            assertEquals(IosPhotoNavigator.Destination.Camera, destination)
            viewModel.onAction(IosPhotoAction.ImageSelected(ImageSource.CAMERA, null))
            assertEquals(null, viewModel.state.value.photoUri)
            assertEquals(IosPhotoNavigator.Destination.Camera, destination)

            viewModel.onAction(IosPhotoAction.GalleryClicked)
            viewModel.onAction(IosPhotoAction.ImageSelected(ImageSource.GALLERY, PHOTO_BYTES))
            val saved = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.photoUri != null && !it.saving }
            }
            assertTrue(saved != null, "Photo was not saved: ${viewModel.state.value}")
            assertEquals(IosPhotoNavigator.Destination.Close, destination)
            val path = requireNotNull(saved.photoUri).toPath()
            assertContentEquals(PHOTO_BYTES, FileSystem.SYSTEM.read(path) { readByteArray() })
            assertEquals(path.toString(), repositories.reinforcement.settings.first().photoUri)
            binding.close()

            val unavailableNavigator = IosPhotoNavigator()
            val unavailable = IosPhotoViewModel(source, repositories.reinforcement,
                unavailableNavigator, scope, cameraAvailable = false)
            val unavailableReady = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                unavailable.state.first { it.canReselectAfterWriteFailure }
            }
            assertTrue(unavailableReady != null)
            var unavailableDestination: IosPhotoNavigator.Destination? = null
            val unavailableBinding = unavailableNavigator.bind { unavailableDestination = it }
            unavailable.onAction(IosPhotoAction.CameraClicked)
            assertEquals(null, unavailableDestination)
            unavailableBinding.close()
        } finally {
            job.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    @Test fun failedSettingWriteRemovesOnlyNewPhotoAndRetrySavesIt() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-photo-failure-test-" + NSUUID().UUIDString).toPath()
        val job = SupervisorJob()
        val storeFileSystem = FailingWritesFileSystem()
        try {
            val scope = CoroutineScope(job + Dispatchers.Default)
            val repositories = IosRepositories(directory, scope, storeFileSystem)
            val source = IosTokensSource(repositories, scope)
            val navigator = IosPhotoNavigator()
            val viewModel = IosPhotoViewModel(source, repositories.reinforcement, navigator, scope,
                cameraAvailable = false)
            assertTrue(withTimeoutOrNull(TEST_TIMEOUT_MS) { viewModel.state.first { it.canReselectAfterWriteFailure } } != null)
            var destination: IosPhotoNavigator.Destination? = null
            val binding = navigator.bind { destination = it }

            viewModel.onAction(IosPhotoAction.GalleryClicked)
            viewModel.onAction(IosPhotoAction.ImageSelected(ImageSource.GALLERY, PHOTO_BYTES))
            val original = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.photoUri != null && !it.saving }
            }
            assertTrue(original != null)
            val originalPath = requireNotNull(original.photoUri).toPath()
            val photoDirectory = repositories.reinforcement.photoDirectory()
            destination = null

            storeFileSystem.failWrites = true
            viewModel.onAction(IosPhotoAction.GalleryClicked)
            destination = null
            viewModel.onAction(IosPhotoAction.ImageSelected(ImageSource.GALLERY, REPLACEMENT_BYTES))
            val failed = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.writeFailure && !it.saving }
            }
            assertTrue(failed != null)
            assertEquals(originalPath.toString(), failed.photoUri)
            assertEquals(originalPath.toString(), repositories.reinforcement.settings.first().photoUri)
            assertContentEquals(PHOTO_BYTES, FileSystem.SYSTEM.read(originalPath) { readByteArray() })
            assertEquals(listOf(originalPath), FileSystem.SYSTEM.list(photoDirectory))
            assertEquals(null, destination)

            storeFileSystem.failWrites = false
            viewModel.onAction(IosPhotoAction.RetryClicked)
            val retried = withTimeoutOrNull(TEST_TIMEOUT_MS) {
                viewModel.state.first { it.photoUri != null && it.photoUri != original.photoUri && !it.saving }
            }
            assertTrue(retried != null)
            val newPath = requireNotNull(retried.photoUri).toPath()
            assertContentEquals(REPLACEMENT_BYTES, FileSystem.SYSTEM.read(newPath) { readByteArray() })
            assertContentEquals(PHOTO_BYTES, FileSystem.SYSTEM.read(originalPath) { readByteArray() })
            assertEquals(newPath.toString(), repositories.reinforcement.settings.first().photoUri)
            assertEquals(IosPhotoNavigator.Destination.Close, destination)
            binding.close()
        } finally {
            job.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    private class FailingWritesFileSystem : ForwardingFileSystem(FileSystem.SYSTEM) {
        var failWrites = false
        override fun atomicMove(source: Path, target: Path) {
            if (failWrites) throw IOException("Expected photo-setting write failure")
            super.atomicMove(source, target)
        }
    }

    private companion object {
        const val TEST_TIMEOUT_MS = 5_000L
        val PHOTO_BYTES = byteArrayOf(1, 2, 3)
        val REPLACEMENT_BYTES = byteArrayOf(4, 5, 6)
    }
}
