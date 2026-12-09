package data.persistence

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.okio.OkioSerializer
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.BufferedSink
import okio.BufferedSource

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

class JsonDocumentCodec<T>(
    private val codec: KSerializer<T>,
    private val defaults: () -> T,
    private val validate: (T) -> Boolean,
) {
    val defaultValue: T get() = defaults()

    fun decode(content: String): T {
        val value = try {
            json.decodeFromString(codec, content)
        } catch (error: SerializationException) {
            throw CorruptionException("Invalid saved document", error)
        }
        if (!validate(value)) throw CorruptionException("Unsupported or invalid saved document")
        return value
    }

    fun encode(value: T): String {
        check(validate(value)) { "Invalid document" }
        return json.encodeToString(codec, value)
    }
}

class OkioDocumentSerializer<T>(private val codec: JsonDocumentCodec<T>) : OkioSerializer<T> {
    override val defaultValue: T get() = codec.defaultValue
    override suspend fun readFrom(source: BufferedSource): T = codec.decode(source.readUtf8())
    override suspend fun writeTo(t: T, sink: BufferedSink) {
        sink.writeUtf8(codec.encode(t))
    }
}

fun tokensDocumentCodec() = JsonDocumentCodec(TokensDocument.serializer(), { TokensDocument() }) {
    it.version == FORMAT_VERSION && it.tokens.size in MIN_TOKENS..MAX_TOKENS &&
        it.tokens.all { token -> token.id.isNotBlank() } &&
        it.tokens.map { token -> token.id }.distinct().size == it.tokens.size &&
        it.revision >= INITIAL_REVISION
}

fun effectsDocumentCodec() = JsonDocumentCodec(EffectsDocument.serializer(), { EffectsDocument() }) {
    it.version == FORMAT_VERSION
}
