package com.trilink.app.ble

import android.app.Application
import android.bluetooth.BluetoothDevice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trilink.app.TriLinkApplication
import com.trilink.app.error.ErrorDomain
import com.trilink.app.error.ErrorMapper
import com.trilink.app.error.RecoveryAction
import com.trilink.app.error.SettingsTarget
import com.trilink.app.error.TriLinkError
import com.trilink.core.BleAdvertisement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BleDeviceUi(
    val address: String,
    val name: String,
    val deviceType: Int,
    val rssi: Int?,
    val smoothedRssi: Int?,
    val vendor: String,
    val bonded: Boolean,
    val connected: Boolean,
    val advertisement: BleAdvertisement?,
    val rawHex: String,
    val parseError: TriLinkError?,
    val history: List<Float>,
)

data class BleUiState(
    val available: Boolean = true,
    val enabled: Boolean = false,
    val scanning: Boolean = false,
    val bonded: List<BleDeviceUi> = emptyList(),
    val connected: List<BleDeviceUi> = emptyList(),
    val nearby: List<BleDeviceUi> = emptyList(),
    val selectedAddress: String? = null,
    val error: TriLinkError? = null,
) {
    fun find(address: String?): BleDeviceUi? {
        if (address == null) return null
        return bonded.firstOrNull { it.address == address }
            ?: connected.firstOrNull { it.address == address }
            ?: nearby.firstOrNull { it.address == address }
    }
}

class BleViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val container = (application as TriLinkApplication).container
    private val platform = container.ble
    private val core = container.core

    private val _state = MutableStateFlow(BleUiState())
    val state = _state.asStateFlow()

    private var scanJob: Job? = null

    init {
        refreshDeviceLists()
    }

    fun refreshDeviceLists() {
        viewModelScope.launch {
            val available = platform.isAvailable
            val enabled = platform.isEnabled
            _state.update { it.copy(available = available, enabled = enabled) }
            if (!available || !enabled) return@launch
            runCatching {
                withContext(Dispatchers.IO) {
                    val bonded = platform.bondedDevices().map { device -> buildDevice(device, null, null, true, false) }
                    val connected = platform.connectedDevices().map { device -> buildDevice(device, null, null, false, true) }
                    bonded to connected
                }
            }.onSuccess { (bonded, connected) ->
                _state.update { it.copy(bonded = bonded, connected = connected) }
            }.onFailure { throwable ->
                _state.update { it.copy(error = permissionOrUnknown(throwable)) }
            }
        }
    }

    fun startScan() {
        if (!platform.isAvailable) {
            _state.update { it.copy(error = error("SYS_NO_HARDWARE_BLE", RecoveryAction.None)) }
            return
        }
        if (!platform.isEnabled) {
            _state.update { it.copy(error = error("BLE_DISABLED", RecoveryAction.RequestEnable)) }
            return
        }
        if (scanJob != null) return

        _state.update { it.copy(scanning = true, error = null) }
        refreshDeviceLists()
        scanJob =
            viewModelScope.launch {
                platform
                    .scan()
                    .catch { throwable ->
                        _state.update { it.copy(scanning = false, error = permissionOrUnknown(throwable)) }
                    }.collect { event -> handleScanEvent(event) }
            }
    }

    private suspend fun handleScanEvent(event: BleScanEvent) {
        val failure = event.failureCode
        if (failure != null) {
            _state.update {
                it.copy(
                    scanning = false,
                    error =
                        TriLinkError(
                            code = "BLE_SCAN_FAILED",
                            domain = ErrorDomain.BLE,
                            recoverable = true,
                            action = RecoveryAction.Retry,
                            formatArgs = listOf(failure),
                        ),
                )
            }
            return
        }
        val result = event.result ?: return
        val device = result.device
        val raw = result.scanRecord?.bytes
        val previous = _state.value.nearby.firstOrNull { it.address == device.address }
        val ui =
            withContext(Dispatchers.IO) {
                buildDevice(
                    device = device,
                    rssi = result.rssi,
                    raw = raw,
                    bonded = previous?.bonded ?: false,
                    connected = previous?.connected ?: false,
                    previous = previous,
                )
            }
        _state.update { current ->
            val nearby =
                (current.nearby.filterNot { it.address == ui.address } + ui)
                    .sortedByDescending { it.rssi ?: Int.MIN_VALUE }
            current.copy(nearby = nearby)
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    private suspend fun buildDevice(
        device: BluetoothDevice,
        rssi: Int?,
        raw: ByteArray?,
        bonded: Boolean,
        connected: Boolean,
        previous: BleDeviceUi? = null,
    ): BleDeviceUi {
        val parsed =
            raw?.let { bytes ->
                runCatching { core.parseBleAdvertisement(bytes) }
            }
        val advertisement = parsed?.getOrNull()
        val parseError = parsed?.exceptionOrNull()?.let(ErrorMapper::from)
        val deviceName =
            advertisement?.localName
                ?: runCatching { device.name }.getOrNull()
        val smoothed =
            if (rssi != null) {
                val prior = previous?.smoothedRssi?.toDouble() ?: rssi.toDouble()
                core.rssiEwma(prior, rssi).toInt()
            } else {
                null
            }
        val history =
            rssi?.let { sample ->
                ((previous?.history ?: emptyList()) + sample.toFloat()).takeLast(40)
            } ?: emptyList()
        return BleDeviceUi(
            address = device.address,
            name = deviceName ?: device.address,
            deviceType = device.type,
            rssi = rssi,
            smoothedRssi = smoothed,
            vendor = core.ouiVendor(device.address),
            bonded = bonded,
            connected = connected,
            advertisement = advertisement,
            rawHex = advertisement?.rawHex ?: raw?.joinToString(" ") { "%02X".format(it) } ?: "",
            parseError = parseError,
            history = history,
        )
    }

    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        _state.update { it.copy(scanning = false) }
    }

    fun onPermissionDenied(permanent: Boolean) {
        val legacy = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S
        val error =
            when {
                legacy && permanent -> error("PERM_LOCATION_PERMANENT", RecoveryAction.OpenSettings(SettingsTarget.APP))
                legacy -> error("PERM_LOCATION_DENIED", RecoveryAction.RequestPermission(android.Manifest.permission.ACCESS_FINE_LOCATION))
                permanent -> error("PERM_BLE_PERMANENT", RecoveryAction.OpenSettings(SettingsTarget.APP))
                else -> error("PERM_BLE_DENIED", RecoveryAction.RequestPermission(android.Manifest.permission.BLUETOOTH_SCAN))
            }
        _state.update { it.copy(error = error) }
    }

    fun select(address: String) {
        _state.update { it.copy(selectedAddress = address) }
    }

    fun clearSelection() {
        _state.update { it.copy(selectedAddress = null) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun permissionOrUnknown(throwable: Throwable): TriLinkError =
        if (throwable is SecurityException) {
            val legacy = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S
            if (legacy) {
                error("PERM_LOCATION_DENIED", RecoveryAction.RequestPermission(android.Manifest.permission.ACCESS_FINE_LOCATION))
            } else {
                error("PERM_BLE_DENIED", RecoveryAction.RequestPermission(android.Manifest.permission.BLUETOOTH_SCAN))
            }
        } else {
            ErrorMapper.from(throwable)
        }

    private fun error(
        code: String,
        action: RecoveryAction,
    ) = TriLinkError(
        code = code,
        domain = if (code.startsWith("PERM")) ErrorDomain.PERM else ErrorDomain.BLE,
        recoverable = action != RecoveryAction.None,
        action = action,
    )

    override fun onCleared() {
        stopScan()
    }
}
