package data.persistence

import androidx.datastore.core.CorruptionException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JsonStoresTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun legacyPositionsOverrideCounterAndKeepColor() = runBlocking {
        val job = SupervisorJob()
        try {
            val store = tokensStore(folder.newFolder().resolve("tokens.json"), {
                mapOf("TokensNumber" to BOARD_SIZE, "CheckedTokensNumber" to CORRUPT_COUNT,
                    "CheckedTokenIndices" to setOf("1", "-1", "99", "bad"), "CheckedTokensColor" to CUSTOM_COLOR)
            }, CoroutineScope(job + Dispatchers.IO))
            val result = store.data.first()
            assertEquals(listOf(false, true, false), result.tokens.map { it.checked })
            assertEquals(CUSTOM_COLOR, result.color)
            assertTrue(result.migrated)
        } finally { job.cancelAndJoin() }
    }

    @Test fun legacyCounterIsClamped() = runBlocking {
        val job = SupervisorJob()
        try {
            val store = tokensStore(folder.newFolder().resolve("tokens.json"),
                { mapOf("TokensNumber" to BOARD_SIZE, "CheckedTokensNumber" to CORRUPT_COUNT) },
                CoroutineScope(job + Dispatchers.IO))
            assertTrue(store.data.first().tokens.all { it.checked })
        } finally { job.cancelAndJoin() }
    }

    @Test fun reopeningPreservesIdsAndDoesNotReimportLegacy() = runBlocking {
        val file = folder.newFolder().resolve("tokens.json")
        val firstJob = SupervisorJob()
        val store = tokensStore(file, { emptyMap<String, Any>() }, CoroutineScope(firstJob + Dispatchers.IO))
        val written = try {
            store.updateData { it.copy(color = CUSTOM_COLOR) }
        } finally { firstJob.cancelAndJoin() }
        val secondJob = SupervisorJob()
        try {
            val reopened = tokensStore(file, { error("Must not read legacy again") }, CoroutineScope(secondJob + Dispatchers.IO))
            assertEquals(written, reopened.data.first())
        } finally { secondJob.cancelAndJoin() }
    }

    @Test fun effectsMigrateAndPersistIndependently() = runBlocking {
        val job = SupervisorJob()
        try {
            val store = effectsStore(folder.newFolder().resolve("effects.json"),
                { mapOf("SoundPlaying" to false, "AnimationShowing" to true) }, CoroutineScope(job + Dispatchers.IO))
            assertFalse(store.data.first().sound)
            assertTrue(store.data.first().animation)
            store.updateData { it.copy(animation = false) }
            assertFalse(store.data.first().animation)
        } finally { job.cancelAndJoin() }
    }

    @Test fun malformedAndFutureDocumentsAreNotReplaced() = runBlocking {
        val future = Json.encodeToString(TokensDocument.serializer(), TokensDocument(version = 999))
        for (content in listOf("{broken", "{}", future)) {
            val file = folder.newFile()
            file.writeText(content)
            val job = SupervisorJob()
            try {
                val store = tokensStore(file, { emptyMap<String, Any>() }, CoroutineScope(job + Dispatchers.IO))
                try {
                    store.data.first()
                    fail("Corrupt document must fail")
                } catch (_: CorruptionException) {
                    assertEquals(content, file.readText())
                }
            } finally { job.cancelAndJoin() }
        }
    }

    @Test fun cancelledMigrationLeavesLegacyUntouchedAndCanRetry() = runBlocking {
        val file = folder.newFolder().resolve("tokens.json")
        val legacy = mapOf("TokensNumber" to BOARD_SIZE)
        val failedJob = SupervisorJob()
        try {
            val store = tokensStore(file, { throw java.io.IOException("Unavailable") }, CoroutineScope(failedJob + Dispatchers.IO))
            try { store.data.first(); fail("Expected failure") } catch (_: java.io.IOException) { }
        } finally { failedJob.cancelAndJoin() }
        val retryJob = SupervisorJob()
        try {
            val store = tokensStore(file, { legacy }, CoroutineScope(retryJob + Dispatchers.IO))
            assertEquals(BOARD_SIZE, store.data.first().tokens.size)
        } finally { retryJob.cancelAndJoin() }
    }

    @Test fun legacyNormalizationStillClampsAtHistoricalTen() {
        for (count in listOf(MAX_TOKENS, CORRUPT_LEGACY_COUNT)) {
            val migrated = migrateTokens(TokensDocument(), mapOf(
                "TokensNumber" to count, "CheckedTokensNumber" to count,
            ))
            assertEquals(LEGACY_MAX_TOKENS, migrated.tokens.size)
            assertTrue(migrated.tokens.all { it.checked })
        }
    }

    @Test fun oldJsonAndNewTwentyTokenDocumentsKeepIdsMarksColorAndRevision() = runBlocking {
        for (count in listOf(LEGACY_MAX_TOKENS, MAX_TOKENS)) {
            val expected = TokensDocument(migrated = true,
                tokens = List(count) { StoredToken("saved-$it", checked = it == LAST_CHECKED_INDEX) },
                color = CUSTOM_COLOR, revision = SAVED_REVISION)
            val file = folder.newFile()
            file.writeText(Json.encodeToString(TokensDocument.serializer(), expected))
            val job = SupervisorJob()
            try {
                val store = tokensStore(file, { error("Must not reimport legacy") }, CoroutineScope(job + Dispatchers.IO))
                assertEquals(expected, store.data.first())
            } finally { job.cancelAndJoin() }
        }
    }

    @Test fun documentsAboveTwentyAreRejectedWithoutReplacingSavedFile() = runBlocking {
        val content = Json.encodeToString(TokensDocument.serializer(), TokensDocument(migrated = true,
            tokens = List(MAX_TOKENS + SINGLE_TOKEN) { StoredToken() }))
        val file = folder.newFile()
        file.writeText(content)
        val job = SupervisorJob()
        try {
            val store = tokensStore(file, { error("Must not migrate corrupt data") }, CoroutineScope(job + Dispatchers.IO))
            try { store.data.first(); fail("Above-limit data must fail") }
            catch (_: CorruptionException) { assertEquals(content, file.readText()) }
        } finally { job.cancelAndJoin() }
    }

    @Test fun invalidIdsAndNegativeRevisionAreRejectedWithoutReplacingFile() = runBlocking {
        val documents = listOf(
            TokensDocument(migrated = true, tokens = listOf(StoredToken(id = " "))),
            TokensDocument(migrated = true, tokens = listOf(StoredToken(id = "same"), StoredToken(id = "same"))),
            TokensDocument(migrated = true, revision = INVALID_REVISION),
        )
        for (document in documents) {
            val content = Json.encodeToString(TokensDocument.serializer(), document)
            val file = folder.newFile().apply { writeText(content) }
            val job = SupervisorJob()
            try {
                val store = tokensStore(file, { error("Must not migrate") }, CoroutineScope(job + Dispatchers.IO))
                try { store.data.first(); fail("Invalid document must fail") }
                catch (_: CorruptionException) { assertEquals(content, file.readText()) }
            } finally { job.cancelAndJoin() }
        }
    }

    @Test fun unknownFieldsAreIgnored() = runBlocking {
        val expected = TokensDocument(migrated = true)
        val content = Json.encodeToString(TokensDocument.serializer(), expected)
            .replaceFirst("{", "{\"futureField\":true,")
        val file = folder.newFile().apply { writeText(content) }
        val job = SupervisorJob()
        try {
            val store = tokensStore(file, { error("Must not migrate") }, CoroutineScope(job + Dispatchers.IO))
            assertEquals(expected, store.data.first())
        } finally { job.cancelAndJoin() }
    }

    @Test fun corruptEffectsAreRejectedWithoutReplacingFile() = runBlocking {
        val future = Json.encodeToString(EffectsDocument.serializer(), EffectsDocument(version = FUTURE_VERSION))
        for (content in listOf("{broken", "{}", future)) {
            val file = folder.newFile().apply { writeText(content) }
            val job = SupervisorJob()
            try {
                val store = effectsStore(file, { error("Must not migrate") }, CoroutineScope(job + Dispatchers.IO))
                try { store.data.first(); fail("Invalid effects must fail") }
                catch (_: CorruptionException) { assertEquals(content, file.readText()) }
            } finally { job.cancelAndJoin() }
        }
    }

    private companion object {
        const val INVALID_REVISION = -1L
        const val FUTURE_VERSION = 999
        const val BOARD_SIZE = 3
        const val CORRUPT_COUNT = 9
        const val CUSTOM_COLOR = -65536
        const val CORRUPT_LEGACY_COUNT = 99
        const val LAST_CHECKED_INDEX = 9
        const val SAVED_REVISION = 12L
        const val SINGLE_TOKEN = 1
    }
}
