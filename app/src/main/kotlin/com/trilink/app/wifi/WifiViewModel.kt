package com.trilink.app.wifi

import android.app.Application
import android.net.wifi.ScanResult
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trilink.app.TriLinkApplication
import com.trilink.app.error.ErrorDomain
import com.trilink.app.error.RecoveryAction
import com.trilink.app.error.SettingsTarget
import com.trilink.app.error.TriLinkError
import com.trilink.app.platform.locationServicesEnabled
import com.trilink.core.WifiChannelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WifiApUi(
    val ssid: String,
    val bssid: String,
    val rssi: Int,
    val frequencyMhz: Int,
    val widthMhz: Int,
    val channel: Int?,
    val band: String,
    val channelInfo: WifiChannelInfo?,
    val standardCode: Int,
    val security: String,
    val capabilities: String,
    val vendor: String,
)

data class WifiUiState(
    val available: Boolean = true,
    val enabled: Boolean = false,
    val permissionGranted: Boolean = true,
    val locationEnabled: Boolean = true,
    val current: WifiConnectionSnapshot? = null,
    val device: WifiDeviceSnapshot? = null,
    val currentChannel: WifiChannelInfo? = null,
    val aps: List<WifiApUi> = emptyList(),
    val scanning: Boolean = false,
    val throttleSeconds: Int? = null,
    val error: TriLinkError? = null,
)

class WifiViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val container = (application as TriLinkApplication).container
    private val platform = container.wifi
    private val core = container.core
    private val appContext = application.applicationContext

    private val _state = MutableStateFlow(WifiUiState())
    val state = _state.asStateFlow()

    private var resultsJob: Job? = null
    private var refreshJob: Job? = null
    private var connectionJob: Job? = null
    private var includeConnectionLocation: Boolean? = null
    private var automaticScanRequested = false

    private fun observeConnection(includeLocation: Boolean) {
        if (includeConnectionLocation == includeLocation && connectionJob?.isActive == true) return
        includeConnectionLocation = includeLocation
        connectionJob?.cancel()
        connectionJob =
            viewModelScope.launch {
                platform.observeConnection(includeLocation)
                    .catch { throwable ->
                        _state.update { it.copy(error = permissionOrUnknown(throwable), current = null, currentChannel = null) }
                    }.collect { snapshot ->
                        val previous = _state.value
                        val channel =
                            if (snapshot?.frequencyMhz == previous.current?.frequencyMhz) {
                                previous.currentChannel
                            } else {
                                snapshot?.frequencyMhz?.let { freq ->
                                    withContext(Dispatchers.IO) {
                                        runCatching { core.wifiChannelInfo(freq, 20) }.getOrNull()
                                    }
                                }
                            }
                        _state.update { it.copy(current = snapshot, currentChannel = channel) }
                    }
            }
    }

    fun refresh(permissionGranted: Boolean) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val available = platform.isAvailable
            val (enabled, locationEnabled, device) =
                withContext(Dispatchers.IO) {
                    Triple(platform.isEnabled, locationServicesEnabled(appContext), platform.deviceInformation())
                }
            observeConnection(permissionGranted && locationEnabled)
            _state.update {
                it.copy(
                    available = available,
                    enabled = enabled,
                    locationEnabled = locationEnabled,
                    permissionGranted = permissionGranted,
                    device = device,
                    current = it.current.takeIf { enabled },
                    currentChannel = it.currentChannel.takeIf { enabled },
                )
            }
            val canScan = available && enabled && permissionGranted && locationEnabled
            if (canScan && !automaticScanRequested) startScan()
            automaticScanRequested = canScan
        }
    }

    fun startScan() {
        val current = _state.value
        when {
            !current.available -> {
                setError("SYS_NO_HARDWARE_WIFI", RecoveryAction.None, ErrorDomain.SYS)
                return
            }

            !current.enabled -> {
                setError("WIFI_DISABLED", RecoveryAction.OpenSettings(SettingsTarget.INTERNET_PANEL), ErrorDomain.WIFI)
                return
            }

            !current.permissionGranted -> {
                setError(
                    "PERM_WIFI_DENIED",
                    RecoveryAction.RequestPermission(wifiPermission()),
                    ErrorDomain.PERM,
                )
                return
            }

            !current.locationEnabled -> {
                setError("SYS_LOCATION_OFF", RecoveryAction.OpenSettings(SettingsTarget.LOCATION), ErrorDomain.SYS)
                return
            }
        }

        when (val request = platform.scheduler.requestScan()) {
            WifiScanRequest.Started -> {
                _state.update { it.copy(scanning = true, error = null, throttleSeconds = null) }
                collectResults()
                viewModelScope.launch {
                    delay(4_000)
                    _state.update { it.copy(scanning = false) }
                }
            }

            is WifiScanRequest.Throttled -> {
                _state.update {
                    it.copy(
                        scanning = false,
                        throttleSeconds = request.seconds,
                        error =
                            TriLinkError(
                                code = "WIFI_SCAN_THROTTLED",
                                domain = ErrorDomain.WIFI,
                                recoverable = true,
                                action = RecoveryAction.RetryAfter(request.seconds),
                                formatArgs = listOf(request.seconds),
                            ),
                    )
                }
            }

            WifiScanRequest.PermissionDenied -> {
                setError(
                    "PERM_LOCATION_DENIED",
                    RecoveryAction.RequestPermission(android.Manifest.permission.ACCESS_FINE_LOCATION),
                    ErrorDomain.PERM,
                )
            }

            WifiScanRequest.Failed -> {
                setError("WIFI_SCAN_THROTTLED", RecoveryAction.RetryAfter(20), ErrorDomain.WIFI, listOf(20))
            }
        }
    }

    private fun collectResults() {
        resultsJob?.cancel()
        resultsJob =
            viewModelScope.launch {
                platform
                    .observeScanResults()
                    .catch { throwable ->
                        _state.update { it.copy(scanning = false, error = permissionOrUnknown(throwable)) }
                    }.collect { results ->
                        val mapped = withContext(Dispatchers.IO) { results.map { it.toUi() } }
                        val deduped =
                            mapped
                                .groupBy { it.bssid }
                                .map { (_, group) -> group.maxBy { it.rssi } }
                                .sortedByDescending { it.rssi }
                        _state.update { it.copy(aps = deduped, scanning = false) }
                    }
            }
    }

    private suspend fun ScanResult.toUi(): WifiApUi =
        withContext(Dispatchers.IO) {
            val freq = frequency
            val width = widthOf(channelWidth)
            val info =
                runCatching { core.wifiChannelInfo(freq, width) }
                    .getOrElse {
                        runCatching { core.wifiChannelInfo(freq, 20) }.getOrNull()
                    }
            WifiApUi(
                ssid = ssidText()?.takeIf { it.isNotBlank() } ?: appContext.getString(com.trilink.app.R.string.wifi_hidden_network),
                bssid = BSSID ?: "",
                rssi = level,
                frequencyMhz = freq,
                widthMhz = info?.widthMhz?.toInt() ?: width,
                channel = info?.channel?.toInt(),
                band = info?.band ?: "",
                channelInfo = info,
                standardCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) wifiStandard else -1,
                security = securityLabel(capabilities),
                capabilities = capabilities,
                vendor = core.ouiVendor(BSSID ?: ""),
            )
        }

    @Suppress("DEPRECATION")
    private fun ScanResult.ssidText(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            wifiSsid?.toString()?.trim('"')
        } else {
            SSID
        }

    private fun wifiPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            android.Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            android.Manifest.permission.ACCESS_FINE_LOCATION
        }

    private fun widthOf(channelWidth: Int): Int =
        when (channelWidth) {
            0 -> 20
            1 -> 40
            2 -> 80
            3 -> 160
            4 -> 80
            5 -> 320
            else -> 20
        }

    private fun securityLabel(capabilities: String): String =
        when {
            capabilities.contains("OWE") -> "OWE"
            capabilities.contains("WPA3") || capabilities.contains("SAE") -> "WPA3"
            capabilities.contains("WPA2") -> "WPA2"
            capabilities.contains("WPA") -> "WPA"
            capabilities.contains("WEP") -> "WEP"
            else -> "OPEN"
        }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun setError(
        code: String,
        action: RecoveryAction,
        domain: ErrorDomain,
        args: List<Any> = emptyList(),
    ) {
        _state.update {
            it.copy(
                scanning = false,
                error =
                    TriLinkError(
                        code = code,
                        domain = domain,
                        recoverable = action != RecoveryAction.None,
                        action = action,
                        formatArgs = args,
                    ),
            )
        }
    }

    private fun permissionOrUnknown(throwable: Throwable): TriLinkError =
        if (throwable is SecurityException) {
            TriLinkError(
                code = "PERM_LOCATION_DENIED",
                domain = ErrorDomain.PERM,
                recoverable = true,
                action = RecoveryAction.RequestPermission(android.Manifest.permission.ACCESS_FINE_LOCATION),
            )
        } else {
            TriLinkError(
                code = "CORE_UNKNOWN",
                domain = ErrorDomain.CORE,
                recoverable = true,
                action = RecoveryAction.Retry,
                debugDetail = throwable.stackTraceToString(),
            )
        }

    override fun onCleared() {
        resultsJob?.cancel()
    }
}
