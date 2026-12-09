package data.persistence

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OkioDataStoreFileTest {
    private val serializer = object : OkioSerializer<JsonElement> {
        override val defaultValue = Json.parseToJsonElement("{}")
        override suspend fun readFrom(source: BufferedSource): JsonElement =
            Json.parseToJsonElement(source.readUtf8())
        override suspend fun writeTo(t: JsonElement, sink: BufferedSink) {
            sink.writeUtf8(Json.encodeToString(JsonElement.serializer(), t))
        }
    }

    @Test fun committedJsonSurvivesClosingAndReopeningDataStore() = runBlocking {
        val directory = (NSTemporaryDirectory() + "tokens-datastore-test-" + NSUUID().UUIDString).toPath()
        val path = directory / FILE_NAME
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        val expected = Json.parseToJsonElement(SAVED_JSON)
        try {
            FileSystem.SYSTEM.createDirectories(directory)
            val first = DataStoreFactory.create(
                storage = OkioStorage(FileSystem.SYSTEM, serializer) { path },
                scope = CoroutineScope(firstJob + Dispatchers.Default),
            )
            assertEquals(serializer.defaultValue, first.data.first())
            assertEquals(expected, first.updateData { expected })
            assertEquals(expected, first.data.first())
            firstJob.cancelAndJoin()

            assertTrue(FileSystem.SYSTEM.exists(path))
            assertEquals(expected, Json.parseToJsonElement(FileSystem.SYSTEM.read(path) { readUtf8() }))
            val reopened = DataStoreFactory.create(
                storage = OkioStorage(FileSystem.SYSTEM, serializer) { path },
                scope = CoroutineScope(secondJob + Dispatchers.Default),
            )
            assertEquals(expected, reopened.data.first())
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            FileSystem.SYSTEM.deleteRecursively(directory, mustExist = false)
        }
    }

    private companion object {
        const val FILE_NAME = "tokens.json"
        const val SAVED_JSON = """{"version":1,"migrated":true,"tokens":[{"id":"saved-id","checked":true}],"color":-65536,"revision":12,"recentColors":[-65536]}"""
    }
}
