package data.persistence

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.runBlocking
import okio.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DocumentSerializerTest {
    @Test fun oldJsonWithoutHistoryRoundTripsThroughProductionSerializer() = runBlocking<Unit> {
        val codec = tokensDocumentCodec()
        val serializer = OkioDocumentSerializer(codec)
        val saved = serializer.readFrom(Buffer().writeUtf8(OLD_JSON))
        assertEquals(TOKEN_ID, saved.tokens.single().id)
        assertTrue(saved.tokens.single().checked)
        assertEquals(COLOR, saved.color)
        assertEquals(REVISION, saved.revision)
        assertTrue(saved.recentColors.isEmpty())
        val output = Buffer()
        serializer.writeTo(saved, output)
        assertEquals(saved, serializer.readFrom(output))
    }

    @Test fun invalidAndIncompleteDocumentsAreRejected() {
        val codec = tokensDocumentCodec()
        assertFailsWith<CorruptionException> { codec.decode("{}") }
        assertFailsWith<CorruptionException> { codec.decode("{broken") }
        for (tokens in listOf(emptyList(), listOf(StoredToken(id = " ")),
            listOf(StoredToken(id = TOKEN_ID), StoredToken(id = TOKEN_ID)))) {
            assertFailsWith<IllegalStateException> { codec.encode(TokensDocument(tokens = tokens)) }
        }
        assertFailsWith<IllegalStateException> { codec.encode(TokensDocument(revision = INVALID_REVISION)) }
        assertFailsWith<CorruptionException> { codec.decode(OLD_JSON.replace("\"revision\":12", "\"revision\":-1")) }
    }

    @Test fun effectsRoundTripAndRejectMissingOrFutureFields() = runBlocking<Unit> {
        val codec = effectsDocumentCodec()
        val serializer = OkioDocumentSerializer(codec)
        val expected = EffectsDocument(migrated = true, sound = false, animation = true, keepBoardScreenOn = true)
        val buffer = Buffer()
        serializer.writeTo(expected, buffer)
        assertEquals(expected, serializer.readFrom(buffer))
        val legacy = """{"version":1,"migrated":true,"sound":false,"animation":true}"""
        assertEquals(expected.copy(keepBoardScreenOn = false), codec.decode(legacy))
        assertFailsWith<CorruptionException> { codec.decode("{}") }
        assertFailsWith<CorruptionException> { codec.decode("{broken") }
        assertFailsWith<IllegalStateException> { codec.encode(expected.copy(version = FUTURE_VERSION)) }
    }

    @Test fun unknownFieldsDoNotChangeSavedValues() {
        val codec = tokensDocumentCodec()
        assertEquals(codec.decode(OLD_JSON), codec.decode(OLD_JSON.replaceFirst("{", "{\"unknown\":true,")))
    }

    private companion object {
        const val TOKEN_ID = "saved-id"
        const val COLOR = -65536
        const val REVISION = 12L
        const val INVALID_REVISION = -1L
        const val FUTURE_VERSION = 999
        const val OLD_JSON = """{"version":1,"migrated":true,"tokens":[{"id":"saved-id","checked":true}],"color":-65536,"revision":12}"""
    }
}
