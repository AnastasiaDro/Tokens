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
        val pending = with(PhotoSelectionReducer) {
            PhotoSelectionState(loading = false).sourceRequested(ImageSource.CAMERA)
        }

        assertFalse(pending.canSelect)
        assertFalse(pending.canReselectAfterWriteFailure)
        assertEquals(PhotoSelectionResult.Ignored,
            resolvePhotoSelection(pending.awaiting, ImageSource.GALLERY, PHOTO_URI))
        assertEquals(PhotoSelectionResult.Cancelled,
            resolvePhotoSelection<String>(pending.awaiting, ImageSource.CAMERA, null))
        assertEquals(PhotoSelectionResult.Selected(PHOTO_URI),
            resolvePhotoSelection(pending.awaiting, ImageSource.CAMERA, PHOTO_URI))
        assertTrue(with(PhotoSelectionReducer) { pending.sourceFinished() }.canSelect)
    }

    private companion object {
        const val PHOTO_URI = "content://photo/selected"
    }
}
