package presentation.photo

enum class ImageSource { CAMERA, GALLERY }

enum class PhotoError { READ, WRITE }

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
    val cancelled: Boolean = false,
) {
    val closeRequested get() = saved || cancelled
    val cancellable get() = !loading && !saving && !closeRequested
    val canSelect get() = !loading && !saving && !closeRequested && !readFailure && !writeFailure && awaiting == null
    val canReselectAfterWriteFailure get() = !loading && !saving && !closeRequested && !readFailure && awaiting == null
    val showSourceFailure get() = sourceFailure && !readFailure
    val canRetry get() = !loading && !saving && !closeRequested && awaiting == null && error != null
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
