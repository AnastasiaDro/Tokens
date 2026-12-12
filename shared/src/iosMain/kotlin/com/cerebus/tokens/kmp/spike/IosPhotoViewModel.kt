package com.cerebus.tokens.kmp.spike

import data.persistence.IosReinforcementRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import platform.Foundation.NSUUID
import presentation.photo.PhotoSelectionReducer
import presentation.photo.PhotoSelectionResult
import presentation.photo.PhotoSelectionState
import presentation.photo.ImageSource
import presentation.photo.resolvePhotoSelection
import presentation.tokens_screen.TokensObservation

internal typealias IosPhotoUiState = PhotoSelectionState

internal sealed interface IosPhotoAction {
    data object GalleryClicked : IosPhotoAction
    data object CameraClicked : IosPhotoAction
    data object CloseClicked : IosPhotoAction
    data object RetryClicked : IosPhotoAction
    data class ImageSelected(val source: ImageSource, val bytes: ByteArray?) : IosPhotoAction
    data class Observed(val observation: TokensObservation) : IosPhotoAction
    data object WriteStarted : IosPhotoAction
    data object WriteSucceeded : IosPhotoAction
    data object WriteFailed : IosPhotoAction
}

internal object IosPhotoReducer {
    fun IosPhotoUiState.observed(observation: TokensObservation) = copy(
        photoUri = observation.snapshot?.reinforcement?.photoUri ?: photoUri,
        loading = observation.loading,
        readFailure = observation.readFailure,
    )

}

internal class IosPhotoNavigator {
    private var binding: Binding? = null

    sealed interface Destination {
        data object Gallery : Destination
        data object Camera : Destination
        data object Close : Destination
    }

    fun gallery() { binding?.navigate?.invoke(Destination.Gallery) }
    fun camera() { binding?.navigate?.invoke(Destination.Camera) }
    fun close() { binding?.navigate?.invoke(Destination.Close) }

    fun bind(navigate: (Destination) -> Unit): Binding {
        val current = Binding(navigate) { if (binding === it) binding = null }
        binding = current
        return current
    }

    class Binding internal constructor(
        internal val navigate: (Destination) -> Unit,
        private val unbind: (Binding) -> Unit,
    ) {
        fun close() = unbind(this)
    }
}

internal class IosPhotoViewModel(
    private val source: IosTokensSource,
    private val reinforcement: IosReinforcementRepository,
    val navigator: IosPhotoNavigator,
    private val scope: CoroutineScope,
    cameraAvailable: Boolean,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    private val mutableState = MutableStateFlow(with(IosPhotoReducer) {
        IosPhotoUiState(cameraAvailable = cameraAvailable).observed(source.state.value)
    })
    val state = mutableState.asStateFlow()
    private var retryImage: ByteArray? = null

    init { scope.launch { source.state.collect { onAction(IosPhotoAction.Observed(it)) } } }

    fun onAction(action: IosPhotoAction) {
        when (action) {
            IosPhotoAction.GalleryClicked -> requestSource(ImageSource.GALLERY)
            IosPhotoAction.CameraClicked -> requestSource(ImageSource.CAMERA)
            IosPhotoAction.CloseClicked -> if (!state.value.saving) {
                updateState { with(PhotoSelectionReducer) { sourceFinished() } }
                navigator.close()
            }
            IosPhotoAction.RetryClicked -> when {
                state.value.readFailure -> source.retry()
                state.value.writeFailure -> retryImage?.let(::save)
                else -> Unit
            }
            is IosPhotoAction.ImageSelected -> receiveImage(action.source, action.bytes)
            is IosPhotoAction.Observed -> updateState { with(IosPhotoReducer) { observed(action.observation) } }
            IosPhotoAction.WriteStarted -> updateState { with(PhotoSelectionReducer) { writeStarted() } }
            IosPhotoAction.WriteSucceeded -> updateState { with(PhotoSelectionReducer) { writeSucceeded(saved = false) } }
            IosPhotoAction.WriteFailed -> updateState { with(PhotoSelectionReducer) { writeFailed() } }
        }
    }

    private fun requestSource(source: ImageSource) {
        if (!state.value.canReselectAfterWriteFailure ||
            (source == ImageSource.CAMERA && !state.value.cameraAvailable)) return
        updateState { with(PhotoSelectionReducer) { sourceRequested(source) } }
        when (source) {
            ImageSource.GALLERY -> navigator.gallery()
            ImageSource.CAMERA -> navigator.camera()
        }
    }

    private fun receiveImage(source: ImageSource, bytes: ByteArray?) {
        val result = resolvePhotoSelection(state.value.awaiting, source, bytes?.takeIf { it.isNotEmpty() })
        if (result == PhotoSelectionResult.Ignored) return
        updateState { with(PhotoSelectionReducer) { sourceFinished() } }
        if (result is PhotoSelectionResult.Selected) save(result.value)
    }

    private fun save(bytes: ByteArray) {
        if (!state.value.canReselectAfterWriteFailure || bytes.isEmpty()) return
        retryImage = bytes
        onAction(IosPhotoAction.WriteStarted)
        scope.launch {
            var pendingPath: Path? = null
            try {
                val directory = reinforcement.photoDirectory()
                fileSystem.createDirectories(directory)
                val name = NSUUID().UUIDString + PHOTO_EXTENSION
                val path = directory / name
                pendingPath = path
                fileSystem.write(path) { write(bytes) }
                reinforcement.setPhotoUri(path.toString())
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) { discardUncommitted(pendingPath) }
                throw cancelled
            } catch (_: Exception) {
                discardUncommitted(pendingPath)
                onAction(IosPhotoAction.WriteFailed)
                return@launch
            }
            retryImage = null
            onAction(IosPhotoAction.WriteSucceeded)
            navigator.close()
        }
    }

    private suspend fun discardUncommitted(path: Path?) {
        if (path == null) return
        val savedPath = try {
            reinforcement.settings.first().photoUri
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return
        }
        if (savedPath == path.toString()) return
        try {
            fileSystem.delete(path, mustExist = false)
        } catch (_: Exception) {
            // Keep the save error visible even if best-effort cleanup fails.
        }
    }

    private fun updateState(reduce: IosPhotoUiState.() -> IosPhotoUiState) {
        mutableState.update { it.reduce() }
    }

    private companion object {
        const val PHOTO_EXTENSION = ".jpg"
    }
}
