package data.persistence

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import data.effects.DataStoreWinEffectsRepository
import data.tokens.DataStoreTokenBoardRepository
import domain.repository.TokenBoardRepository
import domain.repository.WinEffectsRepository
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal class IosRepositories(
    directory: Path,
    scope: CoroutineScope,
    fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    init {
        fileSystem.createDirectories(directory)
    }

    val tokens: TokenBoardRepository = DataStoreTokenBoardRepository(DataStoreFactory.create(
        storage = CommittedWriteStorage(OkioStorage(fileSystem, OkioDocumentSerializer(tokensDocumentCodec())) {
            directory / TOKENS_FILE_NAME
        }),
        scope = scope,
    ))
    val effects: WinEffectsRepository = DataStoreWinEffectsRepository(DataStoreFactory.create(
        storage = CommittedWriteStorage(OkioStorage(fileSystem, OkioDocumentSerializer(effectsDocumentCodec())) {
            directory / EFFECTS_FILE_NAME
        }),
        scope = scope,
    ))
    val reinforcement = IosReinforcementRepository(DataStoreFactory.create(
        storage = CommittedWriteStorage(OkioStorage(fileSystem, OkioDocumentSerializer(reinforcementDocumentCodec())) {
            directory / REINFORCEMENT_FILE_NAME
        }),
        scope = scope,
    ), directory)
}

@OptIn(ExperimentalForeignApi::class)
internal fun iosStorageDirectory(): Path {
    val support = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    return requireNotNull(support?.path).toPath() / STORAGE_DIRECTORY_NAME
}

internal const val TOKENS_FILE_NAME = "tokens.json"
internal const val EFFECTS_FILE_NAME = "effects.json"
internal const val REINFORCEMENT_FILE_NAME = "reinforcement.json"
private const val STORAGE_DIRECTORY_NAME = "Tokens"
