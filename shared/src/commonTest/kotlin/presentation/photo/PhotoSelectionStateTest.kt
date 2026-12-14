package presentation.photo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhotoSelectionStateTest {
    @Test fun sourceMessageAndWriteRetryRemainIndependentAndReadHasPriority() {
        val source = PhotoSelectionState(loading = false, sourceFailure = true)
        assertTrue(source.showSourceFailure)
        assertFalse(source.canRetry)
        val both = source.copy(writeFailure = true)
        assertTrue(both.showSourceFailure)
        assertEquals(PhotoError.WRITE, both.error)
        assertTrue(both.canRetry)
        assertFalse(both.copy(awaiting = ImageSource.GALLERY).canRetry)

        val read = both.copy(readFailure = true)
        assertEquals(PhotoError.READ, read.error)
        assertFalse(read.showSourceFailure)
        assertFalse(read.canReselectAfterWriteFailure)
        assertTrue(read.canRetry)
    }

    @Test fun writeFailureKeepsRetryAvailableAndCanPermitAnotherSource() {
        val failed = with(PhotoSelectionReducer) {
            PhotoSelectionState(loading = false).writeStarted().writeFailed()
        }

        assertEquals(PhotoError.WRITE, failed.error)
        assertFalse(failed.canSelect)
        assertTrue(failed.canReselectAfterWriteFailure)
        assertTrue(failed.cancellable)
    }

    @Test fun successfulWriteCanCloseSelectionOrAllowAnotherPhoto() {
        val writing = with(PhotoSelectionReducer) { PhotoSelectionState(loading = false).writeStarted() }

        val completed = with(PhotoSelectionReducer) { writing.writeSucceeded() }
        assertTrue(completed.saved)
        assertFalse(completed.canSelect)

        val reusable = with(PhotoSelectionReducer) { writing.writeSucceeded(saved = false) }
        assertFalse(reusable.saved)
        assertTrue(reusable.canSelect)
    }

    @Test fun pendingSystemResultBlocksNewSelection() {
        val pending = with(PhotoSelectionReducer) {
            PhotoSelectionState(loading = false).sourceRequested(ImageSource.CAMERA)
        }

        assertFalse(pending.canSelect)
        assertFalse(pending.canReselectAfterWriteFailure)
        assertTrue(with(PhotoSelectionReducer) { pending.sourceFinished() }.canSelect)
    }
}
