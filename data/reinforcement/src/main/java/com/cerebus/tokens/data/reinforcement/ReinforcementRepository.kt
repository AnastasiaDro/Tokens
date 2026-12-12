package com.cerebus.tokens.data.reinforcement

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.dataStoreFile
import data.reinforcement.ReinforcementDocument
import data.reinforcement.SharedReinforcementRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

typealias ReinforcementSettings = domain.repository.ReinforcementSettings

interface ReinforcementRepository : domain.repository.ReinforcementRepository

/** One application-scoped instance, supplied by DI. Camera availability is a UI concern. */
class DataStoreReinforcementRepository internal constructor(
    store: DataStore<ReinforcementDocument>,
) : ReinforcementRepository {
    private val delegate = SharedReinforcementRepository(store)
    constructor(context: Context) : this(reinforcementStore(
        context.applicationContext.dataStoreFile("reinforcement.json"),
        { context.applicationContext.getSharedPreferences("ReinforcementPreferences", Context.MODE_PRIVATE).all },
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
    ))

    override val settings = delegate.settings
    override suspend fun setEnabled(enabled: Boolean) = delegate.setEnabled(enabled)
    override suspend fun setPhotoUri(uri: String) = delegate.setPhotoUri(uri)
}

