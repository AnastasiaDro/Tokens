package data.persistence

import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals

/** Compatibility probe; production JSON format remains covered by Android repository tests. */
class OkioJsonCompatibilityTest {
    private val serializer = object : OkioSerializer<JsonElement> {
        override val defaultValue = Json.parseToJsonElement("{}")
        override suspend fun readFrom(source: BufferedSource): JsonElement =
            Json.parseToJsonElement(source.readUtf8())
        override suspend fun writeTo(t: JsonElement, sink: BufferedSink) {
            sink.writeUtf8(Json.encodeToString(JsonElement.serializer(), t))
        }
    }

    @Test fun jsonRoundTripThroughOkioPreservesSavedValues() = runBlocking {
        val expected = Json.parseToJsonElement(SAVED_JSON)
        val buffer = Buffer()
        serializer.writeTo(expected, buffer)
        assertEquals(expected, serializer.readFrom(buffer))
        // Resolve the real cross-platform storage API without opening a user file.
        OkioStorage(FileSystem.SYSTEM, serializer) { "compatibility-probe.json".toPath() }
        Unit
    }

    private companion object {
        const val SAVED_JSON = """{"version":1,"migrated":true,"tokens":[{"id":"saved-id","checked":true}],"color":-65536,"revision":12,"recentColors":[-65536]}"""
    }
}
