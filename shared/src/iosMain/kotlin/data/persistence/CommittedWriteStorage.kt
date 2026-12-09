package data.persistence

import androidx.datastore.core.ReadScope
import androidx.datastore.core.Storage
import androidx.datastore.core.StorageConnection
import androidx.datastore.core.WriteScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * DataStore 1.2.1 updates its cache inside WriteScope.writeData, but OkioStorage commits
 * its temporary file after that scope returns. Complete the delegate transaction inside
 * writeData so a failed atomic move cannot publish an uncommitted document.
 */
internal class CommittedWriteStorage<T>(private val delegate: Storage<T>) : Storage<T> {
    override fun createConnection(): StorageConnection<T> {
        val connection = delegate.createConnection()
        return object : StorageConnection<T> {
            override val coordinator = connection.coordinator
            private val writes = Mutex()

            override suspend fun <R> readScope(block: suspend ReadScope<T>.(Boolean) -> R): R =
                connection.readScope(block)

            override suspend fun writeScope(block: suspend WriteScope<T>.() -> Unit) {
                writes.withLock {
                    val scope = object : WriteScope<T> {
                        private var closed = false
                        override suspend fun readData(): T {
                            check(!closed)
                            return connection.readScope { readData() }
                        }
                        override suspend fun writeData(value: T) {
                            check(!closed)
                            connection.writeScope { writeData(value) }
                        }
                        override fun close() {
                            closed = true
                        }
                    }
                    try { block(scope) } finally { scope.close() }
                }
            }

            override fun close() = connection.close()
        }
    }
}
