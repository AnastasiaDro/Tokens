package data.persistence

import android.content.Context
import androidx.datastore.dataStoreFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.KSerializer
import java.io.File
import java.io.InputStream
import java.io.OutputStream

internal class DocumentSerializer<T>(private val codec: JsonDocumentCodec<T>) : Serializer<T> {
    constructor(codec: KSerializer<T>, defaults: () -> T, validate: (T) -> Boolean) :
        this(JsonDocumentCodec(codec, defaults, validate))

    override val defaultValue: T get() = codec.defaultValue
    override suspend fun readFrom(input: InputStream): T = codec.decode(input.readBytes().decodeToString())
    override suspend fun writeTo(t: T, output: OutputStream) {
        output.write(codec.encode(t).encodeToByteArray())
    }
}

internal fun tokensStore(file: File, legacy: () -> Map<String, *>, scope: CoroutineScope): DataStore<TokensDocument> =
    DataStoreFactory.create(
        serializer = DocumentSerializer(tokensDocumentCodec()),
        migrations = listOf(object : DataMigration<TokensDocument> {
            override suspend fun shouldMigrate(currentData: TokensDocument) = !currentData.migrated
            override suspend fun migrate(currentData: TokensDocument) = migrateTokens(currentData, legacy())
            override suspend fun cleanUp() = Unit
        }),
        scope = scope,
        produceFile = { file },
    )

internal fun effectsStore(file: File, legacy: () -> Map<String, *>, scope: CoroutineScope): DataStore<EffectsDocument> =
    DataStoreFactory.create(
        serializer = DocumentSerializer(effectsDocumentCodec()),
        migrations = listOf(object : DataMigration<EffectsDocument> {
            override suspend fun shouldMigrate(currentData: EffectsDocument) = !currentData.migrated
            override suspend fun migrate(currentData: EffectsDocument) = migrateEffects(currentData, legacy())
            override suspend fun cleanUp() = Unit
        }),
        scope = scope,
        produceFile = { file },
    )

internal fun tokensStore(context: Context): DataStore<TokensDocument> = tokensStore(
    context.applicationContext.dataStoreFile("tokens.json"),
    { context.applicationContext.getSharedPreferences("TokensPreferences", Context.MODE_PRIVATE).all },
    CoroutineScope(SupervisorJob() + Dispatchers.IO),
)

internal fun effectsStore(context: Context): DataStore<EffectsDocument> = effectsStore(
    context.applicationContext.dataStoreFile("effects.json"),
    { context.applicationContext.getSharedPreferences("WinEffectsPreferences", Context.MODE_PRIVATE).all },
    CoroutineScope(SupervisorJob() + Dispatchers.IO),
)
