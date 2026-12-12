package presentation.photo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhotoSelectionStateTest {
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
        val pending = PhotoSelectionState(loading = false, awaiting = ImageSource.CAMERA)

        assertFalse(pending.canSelect)
        assertFalse(pending.canReselectAfterWriteFailure)
    }
}
