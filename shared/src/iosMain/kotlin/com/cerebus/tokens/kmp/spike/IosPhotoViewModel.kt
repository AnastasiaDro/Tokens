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
import presentation.tokens_screen.TokensObservation

internal data class IosPhotoUiState(
    val photoPath: String? = null,
    val cameraAvailable: Boolean = false,
    val loading: Boolean = true,
    val readFailure: Boolean = false,
    val saving: Boolean = false,
    val writeFailure: Boolean = false,
) {
    val canSelect: Boolean get() = !loading && !readFailure && !saving
}

internal sealed interface IosPhotoAction {
    data object GalleryClicked : IosPhotoAction
    data object CameraClicked : IosPhotoAction
    data object CloseClicked : IosPhotoAction
    data object RetryClicked : IosPhotoAction
    data class ImageSelected(val bytes: ByteArray?) : IosPhotoAction
    data class Observed(val observation: TokensObservation) : IosPhotoAction
    data object WriteStarted : IosPhotoAction
    data object WriteSucceeded : IosPhotoAction
    data object WriteFailed : IosPhotoAction
}

internal object IosPhotoReducer {
    fun IosPhotoUiState.observed(observation: TokensObservation) = copy(
        photoPath = observation.snapshot?.reinforcement?.photoUri ?: photoPath,
        loading = observation.loading,
        readFailure = observation.readFailure,
    )

    fun IosPhotoUiState.writeStarted() = copy(saving = true, writeFailure = false)
    fun IosPhotoUiState.writeSucceeded() = copy(saving = false)
    fun IosPhotoUiState.writeFailed() = copy(saving = false, writeFailure = true)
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
            IosPhotoAction.GalleryClicked -> if (state.value.canSelect) navigator.gallery()
            IosPhotoAction.CameraClicked -> if (state.value.canSelect && state.value.cameraAvailable) navigator.camera()
            IosPhotoAction.CloseClicked -> if (!state.value.saving) navigator.close()
            IosPhotoAction.RetryClicked -> when {
                state.value.readFailure -> source.retry()
                state.value.writeFailure -> retryImage?.let(::save)
                else -> Unit
            }
            is IosPhotoAction.ImageSelected -> action.bytes?.let(::save)
            is IosPhotoAction.Observed -> updateState { with(IosPhotoReducer) { observed(action.observation) } }
            IosPhotoAction.WriteStarted -> updateState { with(IosPhotoReducer) { writeStarted() } }
            IosPhotoAction.WriteSucceeded -> updateState { with(IosPhotoReducer) { writeSucceeded() } }
            IosPhotoAction.WriteFailed -> updateState { with(IosPhotoReducer) { writeFailed() } }
        }
    }

    private fun save(bytes: ByteArray) {
        if (!state.value.canSelect || bytes.isEmpty()) return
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
