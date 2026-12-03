package com.trilink.app.wifi

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class WifiConnectionSnapshot(
    val ssidRaw: String?,
    val bssid: String?,
    val rssi: Int?,
    val linkSpeedMbps: Int?,
    val frequencyMhz: Int?,
    val wifiStandard: Int?,
    val hiddenSsid: Boolean,
)

/**
 * The only class that talks to the Wi-Fi framework (AI_RULES R2).
 * `WifiManager.getConnectionInfo()` is banned (R3.1); current connection comes
 * from ConnectivityManager + NetworkCapabilities.transportInfo (API 29+).
 */
class WifiPlatformAdapter(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val wifiManager: WifiManager? = appContext.getSystemService(WifiManager::class.java)
    private val connectivity: ConnectivityManager? =
        appContext.getSystemService(ConnectivityManager::class.java)
    val scheduler = WifiScanScheduler(appContext)

    val isAvailable: Boolean
        get() = wifiManager != null

    val isEnabled: Boolean
        get() = wifiManager?.isWifiEnabled == true

    fun currentConnection(): WifiConnectionSnapshot? {
        val capabilities =
            runCatching { connectivity?.getNetworkCapabilities(connectivity.activeNetwork) }
                .getOrNull()
        if (capabilities == null || !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return null
        }
        return (capabilities.transportInfo as? WifiInfo)?.toSnapshot()
    }

    fun observeConnection(): Flow<WifiConnectionSnapshot?> =
        callbackFlow {
            val manager = connectivity
            if (manager == null) {
                close()
                return@callbackFlow
            }
            val request =
                NetworkRequest
                    .Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build()
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(
                        network: Network,
                        capabilities: NetworkCapabilities,
                    ) {
                        trySend((capabilities.transportInfo as? WifiInfo)?.toSnapshot())
                    }

                    override fun onLost(network: Network) {
                        trySend(null)
                    }
                }
            runCatching { manager.registerNetworkCallback(request, callback) }
            trySend(currentConnection())
            awaitClose { runCatching { manager.unregisterNetworkCallback(callback) } }
        }

    @SuppressLint("MissingPermission")
    fun scanResults(): List<ScanResult> = runCatching { wifiManager?.scanResults.orEmpty() }.getOrDefault(emptyList())

    @SuppressLint("MissingPermission")
    fun observeScanResults(): Flow<List<ScanResult>> =
        callbackFlow {
            val manager = wifiManager
            if (manager == null) {
                close()
                return@callbackFlow
            }
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        context: Context?,
                        intent: Intent?,
                    ) {
                        trySend(scanResults())
                    }
                }
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            trySend(scanResults())
            awaitClose { runCatching { appContext.unregisterReceiver(receiver) } }
        }

    private fun WifiInfo.toSnapshot(): WifiConnectionSnapshot {
        val currentSsid = ssid?.trim('"')
        val hidden = currentSsid.isNullOrBlank() || currentSsid.startsWith("<")
        return WifiConnectionSnapshot(
            ssidRaw = currentSsid,
            bssid = bssid,
            rssi = rssi,
            linkSpeedMbps = linkSpeed,
            frequencyMhz = frequency.takeIf { it > 0 },
            wifiStandard =
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    runCatching { wifiStandard }.getOrNull()
                } else {
                    null
                },
            hiddenSsid = hidden,
        )
    }
}
