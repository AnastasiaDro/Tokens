package com.cerebus.tokens.kmp.spike

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import data.persistence.IosReinforcementRepository
import data.persistence.IosRepositories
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
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import presentation.photo.ImageSource
import presentation.photo.PhotoAction
import presentation.photo.PhotoNavigator
import presentation.photo.PhotoViewModel
import presentation.photo.PickedPhoto
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class IosPhotoViewModelTest {
    @Test fun selectedPhotoIsSavedAndObserved() = runBlocking {
        withRepository { repository, store ->
            val viewModel = create(store, repository, cameraAvailable = true)
            viewModel.whenReady()

            viewModel.onAction(PhotoAction.Choose(ImageSource.GALLERY))
            val gallery = requireNotNull(viewModel.consumeLaunch())
            assertEquals(ImageSource.GALLERY, gallery.source)
            assertNull(viewModel.awaitingResult(ImageSource.CAMERA))
            viewModel.onResult(gallery, null)

            viewModel.onAction(PhotoAction.Choose(ImageSource.CAMERA))
            withTimeout(TEST_TIMEOUT_MS) { viewModel.state.first { it.launch == ImageSource.CAMERA } }
            val camera = requireNotNull(viewModel.consumeLaunch())
            assertEquals(ImageSource.CAMERA, camera.source)
            viewModel.onResult(gallery, PickedPhoto.Jpeg(PHOTO_BYTES))
            assertSame(camera, viewModel.awaitingResult(ImageSource.CAMERA))
            viewModel.onResult(camera, PickedPhoto.Jpeg(PHOTO_BYTES))

            val saved = withTimeout(TEST_TIMEOUT_MS) { viewModel.state.first { it.saved } }
            val path = requireNotNull(saved.photoUri).toPath()
            assertContentEquals(PHOTO_BYTES, FileSystem.SYSTEM.read(path) { readByteArray() })
            assertEquals(path.toString(), repository.settings.first().photoUri)

            store.clear()
            val unavailable = create(store, repository)
            unavailable.whenReady()
            unavailable.onAction(PhotoAction.Choose(ImageSource.CAMERA))
            assertNull(unavailable.consumeLaunch())
            assertFalse(unavailable.state.value.cameraAvailable)
            unavailable.onAction(PhotoAction.Choose(ImageSource.GALLERY))
            assertEquals(ImageSource.GALLERY, unavailable.consumeLaunch()?.source)
        }
    }

    @Test fun failedSettingWriteRemovesOnlyNewPhotoAndRetrySavesIt() = runBlocking {
        val storeFileSystem = FailingWritesFileSystem()
        withRepository(storeFileSystem) { repository, store ->
            val photoDirectory = repository.photoDirectory()
            val originalPath = photoDirectory / ORIGINAL_NAME
            FileSystem.SYSTEM.createDirectories(photoDirectory)
            FileSystem.SYSTEM.write(originalPath) { write(PHOTO_BYTES) }
            repository.setPhotoUri(originalPath.toString())
            val viewModel = create(store, repository)
            viewModel.whenReady()

            storeFileSystem.failWrites = true
            viewModel.onAction(PhotoAction.Choose(ImageSource.GALLERY))
            val request = requireNotNull(viewModel.consumeLaunch())
            viewModel.onResult(request, PickedPhoto.Jpeg(REPLACEMENT_BYTES))
            val failed = withTimeout(TEST_TIMEOUT_MS) { viewModel.state.first { it.writeFailure } }
            assertEquals(originalPath.toString(), failed.photoUri)
            assertEquals(originalPath.toString(), repository.settings.first().photoUri)
            assertContentEquals(PHOTO_BYTES, FileSystem.SYSTEM.read(originalPath) { readByteArray() })
            assertEquals(listOf(originalPath), FileSystem.SYSTEM.list(photoDirectory))

            viewModel.onAction(PhotoAction.Choose(ImageSource.GALLERY))
            val replacementRequest = requireNotNull(viewModel.consumeLaunch())
            viewModel.sourceUnavailable(replacementRequest)
            assertTrue(viewModel.state.value.showSourceFailure)
            assertTrue(viewModel.state.value.canRetry)
            assertEquals(originalPath.toString(), repository.settings.first().photoUri)

            storeFileSystem.failWrites = false
            viewModel.onAction(PhotoAction.Retry)
            val retried = withTimeout(TEST_TIMEOUT_MS) { viewModel.state.first { it.saved } }
            val newPath = requireNotNull(retried.photoUri).toPath()
            assertContentEquals(REPLACEMENT_BYTES, FileSystem.SYSTEM.read(newPath) { readByteArray() })
            assertContentEquals(PHOTO_BYTES, FileSystem.SYSTEM.read(originalPath) { readByteArray() })
            assertEquals(newPath.toString(), repository.settings.first().photoUri)
        }
    }

    private suspend fun withRepository(
        fileSystem: FileSystem = FileSystem.SYSTEM,
        block: suspend (IosReinforcementRepository, ViewModelStore) -> Unit,
    ) {
        Dispatchers.setMain(Dispatchers.Default)
        val directory = (NSTemporaryDirectory() + "tokens-photo-test-" + NSUUID().UUIDString).toPath()
        val job = SupervisorJob()
        val store = ViewModelStore()
        try {
            val repositories = IosRepositories(directory, CoroutineScope(job + Dispatchers.Default), fileSystem)
            block(repositories.reinforcement, store)
        } finally {
            store.clear()
            job.cancelAndJoin()
            Dispatchers.resetMain()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    private fun create(store: ViewModelStore, repository: IosReinforcementRepository, cameraAvailable: Boolean = false): PhotoViewModel {
        val factory = viewModelFactory {
            initializer {
                PhotoViewModel(repository, IosPhotoFiles(repository, cameraAvailable), SavedStateHandle(), PhotoNavigator())
            }
        }
        return ViewModelProvider.create(store, factory)[PhotoViewModel::class]
    }

    private suspend fun PhotoViewModel.whenReady() =
        withTimeout(TEST_TIMEOUT_MS) { state.first { it.canSelect } }

    private class FailingWritesFileSystem : ForwardingFileSystem(FileSystem.SYSTEM) {
        var failWrites = false
        override fun atomicMove(source: Path, target: Path) {
            if (failWrites) throw IOException("Expected photo-setting write failure")
            super.atomicMove(source, target)
        }
    }

    private companion object {
        const val ORIGINAL_NAME = "original.jpg"
        const val TEST_TIMEOUT_MS = 5_000L
        val PHOTO_BYTES = byteArrayOf(1, 2, 3)
        val REPLACEMENT_BYTES = byteArrayOf(4, 5, 6)
    }
}
