package presentation.photo

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import domain.repository.ReinforcementRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.IOException
import presentation.photo.PhotoSelectionReducer.photoUnreadable
import presentation.photo.PhotoSelectionReducer.sourceFinished
import presentation.photo.PhotoSelectionReducer.sourceRequested
import presentation.photo.PhotoSelectionReducer.writeFailed
import presentation.photo.PhotoSelectionReducer.writeStarted
import presentation.photo.PhotoSelectionReducer.writeSucceeded

sealed interface PhotoAction {
    data class Choose(val source: ImageSource) : PhotoAction
    data object Retry : PhotoAction
    data object Close : PhotoAction
}

sealed interface PickedPhoto {
    data class Uri(val value: String) : PickedPhoto
    data class Jpeg(val bytes: ByteArray) : PickedPhoto
}

/** The adapter could not open or decode the input before creating a usable private copy. */
class PhotoSourceReadException(cause: Throwable? = null) : IOException("Selected photo cannot be read", cause)

/** Identity is local to the dialog owner. Restoring the owner reconstructs its pending request. */
class PhotoRequest internal constructor(val source: ImageSource, val captureUri: String?)

interface PhotoFileAdapter {
    val cameraAvailable: Boolean
    val keepPreparedForRetry: Boolean
    suspend fun createCapture(): String?
    suspend fun prepare(source: ImageSource, photo: PickedPhoto): String
    fun discard(uri: String)
    fun releaseSource(photo: PickedPhoto)
}

open class PhotoViewModel(
    private val repository: ReinforcementRepository,
    private val files: PhotoFileAdapter,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val restoredSaved = savedState.get<Boolean>(SAVED) == true
    private val restoredCancelled = savedState.get<Boolean>(CANCELLED) == true
    private var closed = restoredSaved || restoredCancelled
    private var request = savedState.get<String>(AWAITING)?.takeUnless { closed }?.let {
        PhotoRequest(ImageSource.valueOf(it), savedState[CAPTURE])
    }
    private var selection: PickedPhoto? = savedState.get<String>(SELECTION)?.let(PickedPhoto::Uri)
    private var selectionSource = savedState.get<String>(SOURCE)?.let(ImageSource::valueOf)
    private var prepared: String? = savedState[PREPARED]
    private var restoringWrite = prepared != null
    private var uncertainWrite = restoringWrite
    private val mutableState = MutableStateFlow(PhotoSelectionState(
        cameraAvailable = files.cameraAvailable,
        saved = restoredSaved,
        cancelled = restoredCancelled,
        loading = !closed,
        writeFailure = selection != null,
        awaiting = request?.source,
        launch = savedState.get<String>(LAUNCH)?.takeUnless { closed }?.let(ImageSource::valueOf),
        captureUri = request?.captureUri,
    ))
    val state = mutableState.asStateFlow()
    private var observation: Job? = null
    private var saveWhenReady = false

    init { if (!closed) observe() }

    fun onAction(action: PhotoAction) {
        if (closed) return
        when (action) {
            is PhotoAction.Choose -> choose(action.source)
            PhotoAction.Retry -> retry()
            PhotoAction.Close -> close()
        }
    }

    override fun onCleared() {
        closed = true
    }

    private fun observe(retryPending: Boolean = false) {
        observation?.cancel()
        updateState { copy(loading = true) }
        observation = viewModelScope.launch {
            var retry = retryPending
            try {
                repository.settings.collect { value ->
                    updateState { copy(photoUri = value.photoUri, loading = false, readFailure = false) }
                    if (restoringWrite) {
                        restoringWrite = false
                        uncertainWrite = false
                        val restoredUri = prepared
                        if (restoredUri != null && restoredUri == value.photoUri) {
                            finishWrite(restoredUri)
                            return@collect
                        }
                    }
                    if (saveWhenReady || retry) {
                        saveWhenReady = false
                        retry = false
                        savePending()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                updateState { copy(loading = false, readFailure = true) }
            }
        }
    }

    private fun retry() {
        val current = state.value
        if (!current.canRetry) return
        when (current.error) {
            PhotoError.READ -> observe(current.writeFailure)
            PhotoError.WRITE -> savePending()
            null -> Unit
        }
    }

    private fun choose(source: ImageSource) {
        val current = state.value
        if (!current.canSelect && !(current.canReselectAfterWriteFailure && !files.keepPreparedForRetry)) return
        if (source == ImageSource.CAMERA && !current.cameraAvailable) return
        if (source == ImageSource.GALLERY) {
            waitFor(source)
            return
        }
        updateState { copy(saving = true, sourceFailure = false) }
        viewModelScope.launch {
            try {
                waitFor(source, files.createCapture())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                updateState { copy(saving = false, sourceFailure = true) }
            }
        }
    }

    private fun waitFor(source: ImageSource, captureUri: String? = null) {
        request = PhotoRequest(source, captureUri)
        savedState[CAPTURE] = captureUri
        savedState[AWAITING] = source.name
        savedState[LAUNCH] = source.name
        updateState { sourceRequested(source).copy(launch = source, captureUri = captureUri, saving = false) }
    }

    /** Acknowledge before the system launch so recreation only registers for the result. */
    fun consumeLaunch(): PhotoRequest? {
        if (closed || state.value.launch == null) return null
        savedState[LAUNCH] = null
        updateState { copy(launch = null) }
        return request
    }

    fun awaitingResult(source: ImageSource): PhotoRequest? =
        request?.takeIf { !closed && it.source == source && state.value.launch == null }

    fun sourceUnavailable(request: PhotoRequest) {
        if (request !== awaitingResult(request.source)) return
        request.captureUri?.let(::discardCapture)
        clearWaiting()
        updateState { copy(sourceFailure = true) }
    }

    fun onResult(request: PhotoRequest, photo: PickedPhoto?) {
        if (request !== awaitingResult(request.source)) return
        clearWaiting()
        if (photo == null) {
            request.captureUri?.let(::discardCapture)
        } else {
            select(request.source, photo)
        }
    }

    private fun discardCapture(uri: String) {
        // The freshly allocated capture belongs to this request, including before the initial read.
        if (uri != state.value.photoUri) files.discard(uri)
    }

    private fun clearWaiting() {
        request = null
        savedState[AWAITING] = null
        savedState[LAUNCH] = null
        savedState[CAPTURE] = null
        updateState { sourceFinished() }
    }

    private fun select(source: ImageSource, photo: PickedPhoto) {
        // iOS allows a new selection after a failed write. Keep an unverified file until its
        // repository status can be determined, even if the user replaces the pending selection.
        discardPending()
        selection = photo
        selectionSource = source
        savedState[SELECTION] = (photo as? PickedPhoto.Uri)?.value
        savedState[SOURCE] = source.name
        if (state.value.loading || state.value.readFailure) {
            saveWhenReady = true
            updateState { copy(writeFailure = true) }
        } else savePending()
    }

    private fun savePending() {
        val selected = selection ?: return
        val source = selectionSource ?: return
        val current = state.value
        if (current.loading || current.readFailure || current.saving || current.saved || current.awaiting != null) return
        updateState { writeStarted() }
        viewModelScope.launch {
            try {
                val uri = try {
                    prepared ?: if (files.keepPreparedForRetry) {
                        files.prepare(source, selected).also(::storePrepared)
                    } else {
                        // Record the iOS file before a cancelled continuation can lose its path.
                        withContext(NonCancellable) { files.prepare(source, selected).also(::storePrepared) }
                    }
                } catch (_: PhotoSourceReadException) {
                    discardPending()
                    updateState { photoUnreadable() }
                    return@launch
                }
                ensureActive()
                if (!uncertainWrite || repository.settings.first().photoUri != uri) {
                    uncertainWrite = true
                    repository.setPhotoUri(uri)
                }
                finishWrite(uri)
            } catch (cancelled: CancellationException) {
                if (!files.keepPreparedForRetry) withContext(NonCancellable) { reconcileWrite() }
                throw cancelled
            } catch (_: Exception) {
                if (reconcileWrite()) return@launch
                updateState { writeFailed() }
            }
        }
    }

    /** A failed call can have committed. Verify before deleting or retrying its private copy. */
    private suspend fun reconcileWrite(): Boolean {
        val uri = prepared ?: return false
        val currentUri = try {
            repository.settings.first().photoUri
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return false
        }
        uncertainWrite = false
        if (uri == currentUri) {
            finishWrite(uri)
            return true
        }
        if (!files.keepPreparedForRetry) {
            files.discard(uri)
            storePrepared(null)
        }
        return false
    }

    private fun finishWrite(uri: String) {
        closed = true
        observation?.cancel()
        releaseSelection()
        savedState[SAVED] = true
        clearSelection()
        updateState { copy(photoUri = uri).writeSucceeded() }
    }

    private fun close() {
        if (!state.value.cancellable) return
        closed = true
        request?.captureUri?.let(::discardCapture)
        discardPending()
        clearWaiting()
        observation?.cancel()
        savedState[CANCELLED] = true
        updateState { copy(cancelled = true) }
    }

    private fun discardPending() {
        val pending = prepared ?: (selection as? PickedPhoto.Uri)?.value
            ?.takeIf { selectionSource == ImageSource.CAMERA }
        if (pending != null && pending != state.value.photoUri && !uncertainWrite && !state.value.readFailure) {
            files.discard(pending)
        }
        if ((selection as? PickedPhoto.Uri)?.value != state.value.photoUri || selection is PickedPhoto.Jpeg) {
            releaseSelection()
        }
        clearSelection()
    }

    private fun releaseSelection() {
        if (selectionSource == ImageSource.GALLERY) selection?.let(files::releaseSource)
    }

    private fun clearSelection() {
        savedState[SELECTION] = null
        savedState[SOURCE] = null
        selection = null
        selectionSource = null
        storePrepared(null)
        uncertainWrite = false
        saveWhenReady = false
    }

    private fun storePrepared(uri: String?) {
        prepared = uri
        savedState[PREPARED] = uri
    }

    private fun updateState(reduce: PhotoSelectionState.() -> PhotoSelectionState) {
        mutableState.update { it.reduce() }
    }

    private companion object {
        const val CAPTURE = "photo.capture"
        const val AWAITING = "photo.awaiting"
        const val LAUNCH = "photo.launch"
        const val SELECTION = "photo.selection"
        const val SOURCE = "photo.source"
        const val PREPARED = "photo.prepared"
        const val SAVED = "photo.saved"
        const val CANCELLED = "photo.cancelled"
    }
}
