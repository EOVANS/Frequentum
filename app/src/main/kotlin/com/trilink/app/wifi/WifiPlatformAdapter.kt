package com.trilink.app.wifi

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import java.net.Inet4Address
import java.net.Inet6Address

data class WifiConnectionSnapshot(
    val ssidRaw: String?,
    val bssid: String?,
    val rssi: Int?,
    val linkSpeedMbps: Int?,
    val frequencyMhz: Int?,
    val wifiStandard: Int?,
    val hiddenSsid: Boolean,
    val securityType: Int?,
    val macAddress: String?,
    val ipv4Addresses: List<String>,
    val ipv6Addresses: List<String>,
)

data class WifiDeviceSnapshot(
    val name: String?,
    val brand: String?,
    val systemOnChip: String?,
    val basebandFirmware: String?,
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

    fun deviceInformation(): WifiDeviceSnapshot {
        val name =
            try {
                Settings.Global.getString(appContext.contentResolver, Settings.Global.DEVICE_NAME).reportedValue()
            } catch (_: SecurityException) {
                null
            }
        val systemOnChip =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                listOfNotNull(Build.SOC_MANUFACTURER.reportedValue(), Build.SOC_MODEL.reportedValue())
                    .joinToString(" ").reportedValue()
            } else {
                null
            }
        return WifiDeviceSnapshot(
            name = name ?: Build.MODEL.reportedValue(),
            brand = Build.BRAND.reportedValue(),
            systemOnChip = systemOnChip,
            basebandFirmware = Build.getRadioVersion().reportedValue(),
        )
    }

    fun observeConnection(includeLocation: Boolean): Flow<WifiConnectionSnapshot?> =
        callbackFlow<WifiConnectionSnapshot?> {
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && includeLocation) {
                    ConnectionCallback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO)
                } else {
                    ConnectionCallback()
                }
            callback.publish = { trySend(it) }
            val defaultCallback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) = callback.onDefaultAvailable(network)

                    override fun onLost(network: Network) = callback.onDefaultLost(network)
                }
            manager.registerNetworkCallback(request, callback)
            try {
                manager.registerDefaultNetworkCallback(defaultCallback)
                awaitClose { manager.unregisterNetworkCallback(defaultCallback) }
            } finally {
                manager.unregisterNetworkCallback(callback)
            }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)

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

    private class ConnectionCallback : ConnectivityManager.NetworkCallback {
        constructor() : super()

        @RequiresApi(Build.VERSION_CODES.S)
        constructor(flags: Int) : super(flags)

        lateinit var publish: (WifiConnectionSnapshot?) -> Unit
        private val networks = linkedMapOf<Network, WifiLink>()
        private var defaultNetwork: Network? = null

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            val previous = networks[network] ?: WifiLink()
            networks[network] =
                previous.copy(
                    info = capabilities.transportInfo as? WifiInfo,
                    validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                )
            publishCurrent()
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
            val previous = networks[network] ?: WifiLink()
            networks[network] = previous.copy(links = linkProperties)
            publishCurrent()
        }

        override fun onLost(network: Network) {
            networks.remove(network)
            publishCurrent()
        }

        fun onDefaultAvailable(network: Network) {
            defaultNetwork = network
            publishCurrent()
        }

        fun onDefaultLost(network: Network) {
            if (defaultNetwork == network) {
                defaultNetwork = null
                publishCurrent()
            }
        }

        private fun publishCurrent() {
            val link = networks[defaultNetwork]?.takeIf { it.info != null }
                ?: networks.values.filter { it.info != null }.maxByOrNull { if (it.validated) 1 else 0 }
            publish(link?.info?.toSnapshot(link.links))
        }
    }

    private data class WifiLink(
        val info: WifiInfo? = null,
        val links: LinkProperties? = null,
        val validated: Boolean = false,
    )
}

private fun WifiInfo.toSnapshot(links: LinkProperties?): WifiConnectionSnapshot {
    val rawSsid = ssid
    val hidden = rawSsid.isNullOrBlank() || rawSsid == UNKNOWN_SSID
    val currentSsid = rawSsid?.removeSurrounding("\"")
    val addresses = links?.linkAddresses.orEmpty().map { it.address }
    return WifiConnectionSnapshot(
        ssidRaw = currentSsid,
        bssid = bssid?.takeUnless { it == REDACTED_MAC },
        rssi = rssi.takeIf { it > -127 },
        linkSpeedMbps = linkSpeed.takeIf { it > 0 },
        frequencyMhz = frequency.takeIf { it > 0 },
        wifiStandard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) wifiStandard else null,
        hiddenSsid = hidden,
        securityType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) currentSecurityType else null,
        macAddress = visibleMacAddress(),
        ipv4Addresses = addresses.filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress }.distinct(),
        ipv6Addresses = addresses.filterIsInstance<Inet6Address>().mapNotNull { it.hostAddress }.distinct(),
    )
}

private fun String?.reportedValue(): String? =
    this?.trim()?.takeIf { it.isNotEmpty() && !it.equals(Build.UNKNOWN, ignoreCase = true) }

// Read only for the on-device connection details, without storing the address.
@SuppressLint("HardwareIds")
private fun WifiInfo.visibleMacAddress(): String? = macAddress?.takeUnless { it == REDACTED_MAC }

private const val REDACTED_MAC = "02:00:00:00:00:00"
private const val UNKNOWN_SSID = "<unknown ssid>"
