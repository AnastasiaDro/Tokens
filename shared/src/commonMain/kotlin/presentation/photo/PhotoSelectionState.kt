package presentation.photo

enum class ImageSource { CAMERA, GALLERY }

enum class PhotoError { READ, WRITE, SOURCE }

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
    val error: PhotoError?
        get() = when {
            readFailure -> PhotoError.READ
            writeFailure -> PhotoError.WRITE
            sourceFailure -> PhotoError.SOURCE
            else -> null
        }
}

object PhotoSelectionReducer {
    fun PhotoSelectionState.writeStarted() = copy(saving = true, writeFailure = false, sourceFailure = false)
    fun PhotoSelectionState.writeSucceeded(saved: Boolean = true) = copy(
        saving = false,
        saved = saved,
        writeFailure = false,
    )
    fun PhotoSelectionState.writeFailed() = copy(saving = false, writeFailure = true)
}
