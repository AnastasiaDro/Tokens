package presentation.photo

enum class ImageSource { CAMERA, GALLERY }

enum class PhotoError { READ, WRITE }

sealed interface PhotoSelectionResult<out T> {
    data object Ignored : PhotoSelectionResult<Nothing>
    data object Cancelled : PhotoSelectionResult<Nothing>
    data class Selected<T>(val value: T) : PhotoSelectionResult<T>
}

fun <T : Any> resolvePhotoSelection(
    awaiting: ImageSource?,
    source: ImageSource,
    value: T?,
): PhotoSelectionResult<T> = when {
    awaiting != source -> PhotoSelectionResult.Ignored
    value == null -> PhotoSelectionResult.Cancelled
    else -> PhotoSelectionResult.Selected(value)
}

data class PhotoSelectionState(
    val photoUri: String? = null,
    val cameraAvailable: Boolean = true,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val readFailure: Boolean = false,
    val writeFailure: Boolean = false,
    val sourceFailure: Boolean = false,
    val awaiting: ImageSource? = null,
    val launch: ImageSource? = null,
    val captureUri: String? = null,
) {
    val cancellable get() = !loading && !saving
    val canSelect get() = !loading && !saving && !saved && !readFailure && !writeFailure && awaiting == null
    val canReselectAfterWriteFailure get() = !loading && !saving && !saved && !readFailure && awaiting == null
    val showSourceFailure get() = sourceFailure && !readFailure
    val canRetry get() = !loading && !saving && !saved && awaiting == null && error != null
    val error: PhotoError?
        get() = when {
            readFailure -> PhotoError.READ
            writeFailure -> PhotoError.WRITE
            else -> null
        }
}

object PhotoSelectionReducer {
    fun PhotoSelectionState.sourceRequested(source: ImageSource) = copy(
        awaiting = source,
        sourceFailure = false,
    )

    fun PhotoSelectionState.sourceFinished() = copy(
        awaiting = null,
        launch = null,
        captureUri = null,
    )

    fun PhotoSelectionState.writeStarted() = copy(saving = true, sourceFailure = false)
    fun PhotoSelectionState.writeSucceeded(saved: Boolean = true) = copy(
        saving = false,
        saved = saved,
        writeFailure = false,
        sourceFailure = false,
    )
    fun PhotoSelectionState.photoUnreadable() = copy(saving = false, writeFailure = false, sourceFailure = true)

    fun PhotoSelectionState.writeFailed() = copy(saving = false, writeFailure = true)
}
