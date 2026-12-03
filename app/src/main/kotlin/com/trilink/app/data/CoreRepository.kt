package com.trilink.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.trilink.core.coreVersion as rustCoreVersion
import com.trilink.core.demoError as rustDemoError

/**
 * The only place that talks to the UniFFI bindings (AI_RULES R2:
 * UI -> ViewModel -> Repository -> bindings). All calls stay off the main thread.
 */
interface CoreRepository {
    suspend fun coreVersion(): String

    suspend fun demoError()
}

class DefaultCoreRepository : CoreRepository {
    override suspend fun coreVersion(): String =
        withContext(Dispatchers.IO) {
            rustCoreVersion()
        }

    override suspend fun demoError() =
        withContext(Dispatchers.IO) {
            rustDemoError()
        }
}
