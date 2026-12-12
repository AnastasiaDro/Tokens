package data.reinforcement

import androidx.datastore.core.DataStore
import domain.repository.ReinforcementSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SharedReinforcementRepositoryTest {
    @Test fun writesPreserveOtherSavedFields() = runBlocking {
        val store = FakeStore(ReinforcementDocument(migrated = true))
        val repository = SharedReinforcementRepository(store)

        repository.setEnabled(true)
        repository.setPhotoUri(PHOTO_URI)

        assertEquals(ReinforcementSettings(true, PHOTO_URI), repository.settings.first())
        assertTrue(store.value.migrated)
        assertEquals(PHOTO_URI, store.value.photoUri)
    }

    @Test fun platformUriMappingDoesNotChangeStoredName() = runBlocking {
        val store = FakeStore()
        val repository = SharedReinforcementRepository(
            store,
            resolvePhotoUri = { it?.let { name -> PHOTO_DIRECTORY + name } },
            storedPhotoUri = { it.removePrefix(PHOTO_DIRECTORY) },
        )

        repository.setPhotoUri(PHOTO_DIRECTORY + PHOTO_NAME)

        assertEquals(PHOTO_NAME, store.value.photoUri)
        assertEquals(PHOTO_DIRECTORY + PHOTO_NAME, repository.settings.first().photoUri)
    }

    private class FakeStore(initial: ReinforcementDocument = ReinforcementDocument()) : DataStore<ReinforcementDocument> {
        private val mutableData = MutableStateFlow(initial)
        override val data = mutableData
        val value get() = mutableData.value

        override suspend fun updateData(transform: suspend (t: ReinforcementDocument) -> ReinforcementDocument): ReinforcementDocument {
            val updated = transform(value)
            mutableData.value = updated
            return updated
        }
    }

    private companion object {
        const val PHOTO_URI = "content://photo/selected"
        const val PHOTO_DIRECTORY = "/private/photos/"
        const val PHOTO_NAME = "selected.jpg"
    }
}
