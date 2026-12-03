package com.trilink.app

import android.app.Application
import android.util.Log
import com.trilink.app.ble.BlePlatformAdapter
import com.trilink.app.data.CoreRepository
import com.trilink.app.data.DefaultCoreRepository
import com.trilink.app.nfc.NfcPlatformAdapter
import com.trilink.app.settings.SettingsStore
import com.trilink.app.wifi.WifiPlatformAdapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/** Manual dependency container (v1 deliberately avoids Hilt/Koin). */
class AppContainer(
    private val application: Application,
) {
    val core: CoreRepository = DefaultCoreRepository()
    val settings = SettingsStore(application)
    val ble = BlePlatformAdapter(application)
    val wifi = WifiPlatformAdapter(application)
    val nfc = NfcPlatformAdapter(application)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun initialize() {
        scope.launch {
            runCatching {
                core.storeInit(File(application.filesDir, "history.db").absolutePath)
            }.onFailure { throwable ->
                Log.e("AppContainer", "history store init failed", throwable)
            }
        }
    }
}
