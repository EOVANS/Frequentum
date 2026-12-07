package com.trilink.app.ble

import android.app.Application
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
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_NEARBY_DEVICES = 256

internal data class BleDeviceUi(
    val address: String,
    val name: String,
    val originalName: String?,
    val alias: String?,
    val audioDevice: Boolean,
    val audioLinks: List<AudioLink> = emptyList(),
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

internal data class BleUiState(
    val available: Boolean = true,
    val enabled: Boolean = false,
    val scanning: Boolean = false,
    val bonded: List<BleDeviceUi> = emptyList(),
    val connected: List<BleDeviceUi> = emptyList(),
    val nearby: List<BleDeviceUi> = emptyList(),
    val error: TriLinkError? = null,
) {
    fun find(address: String): BleDeviceUi? {
        val paired = bonded.firstOrNull { it.address == address }
        val connection = connected.firstOrNull { it.address == address }
        val observation = nearby.firstOrNull { it.address == address }
        val base = observation ?: connection ?: paired ?: return null
        val originalName = connection?.originalName ?: paired?.originalName ?: base.originalName
        val alias = (paired ?: connection ?: base).alias
        return base.copy(
            name = alias ?: originalName ?: address,
            originalName = originalName,
            alias = alias,
            vendor = connection?.vendor.orEmpty().ifEmpty { paired?.vendor.orEmpty().ifEmpty { base.vendor } },
            bonded = paired != null,
            connected = connection != null,
            audioDevice = listOfNotNull(observation, connection, paired).any { it.audioDevice },
            audioLinks = connection?.audioLinks.orEmpty(),
        )
    }
}

internal class BleViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val container = (application as TriLinkApplication).container
    private val platform = container.ble
    private val core = container.core

    private val _state = MutableStateFlow(BleUiState())
    val state = _state.asStateFlow()

    private var scanJob: Job? = null

    private val refreshRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var monitorCount = 0
    private var connectionJob: Job? = null

    suspend fun readBattery(address: String): Int? =
        try {
            platform.readBattery(address)
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    fun startMonitoring() {
        monitorCount++
        if (monitorCount == 1) refreshDeviceLists()
    }

    fun stopMonitoring() {
        monitorCount--
        if (monitorCount == 0) stopMonitoringJobs()
    }

    private fun stopMonitoringJobs() {
        connectionJob?.cancel()
        connectionJob = null
        stopScan()
    }

    fun refreshDeviceLists() {
        _state.update { it.copy(available = platform.isAvailable, enabled = platform.isEnabled) }
        if (monitorCount == 0 || !platform.canReadConnections) return
        if (connectionJob?.isActive == true) {
            refreshRequests.tryEmit(Unit)
            return
        }
        connectionJob =
            viewModelScope.launch {
                platform.observeConnections(refreshRequests)
                    .distinctUntilChanged()
                    .catch { throwable ->
                        _state.update { it.copy(error = permissionOrUnknown(throwable)) }
                    }.collect { connections ->
                        if (!connections.enabled) stopScan()
                        val (bonded, connected) =
                            withContext(Dispatchers.IO) {
                                val bonded =
                                    connections.bonded.map { buildDevice(it, bonded = true) }
                                val connected =
                                    connections.connected.map {
                                        buildDevice(it.device, connected = true, audioLinks = it.audioLinks)
                                    }
                                bonded to connected
                            }
                        _state.update {
                            it.copy(enabled = connections.enabled, bonded = bonded, connected = connected)
                        }
                    }
            }
    }

    @OptIn(FlowPreview::class)
    fun startScan() {
        if (!platform.isAvailable) {
            _state.update { it.copy(error = error("SYS_NO_HARDWARE_BLE", RecoveryAction.None)) }
            return
        }
        if (!platform.isEnabled) {
            _state.update { it.copy(error = error("BLE_DISABLED", RecoveryAction.RequestEnable)) }
            return
        }
        if (scanJob?.isActive == true) return

        _state.update { it.copy(scanning = true, error = null) }
        refreshDeviceLists()
        scanJob =
            viewModelScope.launch {
                // Results from the previous scan are ordered by strength. Evict the weakest
                // cached results first until this scan has observed them again.
                val observations = _state.value.nearby.asReversed().associateByTo(linkedMapOf()) { it.address }
                val updates = MutableStateFlow(0)
                val publishJob =
                    launch {
                        // Nearby advertisements can arrive much faster than UI rows need refreshing.
                        updates.sample(150L).collect { publishNearby(observations.values.toList()) }
                    }
                try {
                    platform
                        .scan()
                        .catch { throwable ->
                            _state.update { it.copy(scanning = false, error = permissionOrUnknown(throwable)) }
                        }.collect { event ->
                            if (handleScanEvent(event, observations)) updates.value++
                        }
                } finally {
                    publishJob.cancel()
                }
                publishNearby(observations.values.toList())
                _state.update { it.copy(scanning = false) }
            }
    }

    private suspend fun handleScanEvent(
        event: BleScanEvent,
        observations: LinkedHashMap<String, BleDeviceUi>,
    ): Boolean {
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
            return false
        }
        val device = event.device ?: return false
        val previous = observations[device.address]
        val ui =
            withContext(Dispatchers.IO) {
                buildDevice(
                    device = device,
                    rssi = event.rssi,
                    raw = event.raw,
                    previous = previous,
                )
            }
        // Devices can rotate addresses. Bound retained results across successive scans.
        observations.remove(ui.address)
        observations[ui.address] = ui
        if (observations.size > MAX_NEARBY_DEVICES) {
            val oldest = observations.keys.iterator()
            oldest.next()
            oldest.remove()
        }
        return true
    }

    private suspend fun publishNearby(devices: Collection<BleDeviceUi>) {
        val nearby = withContext(Dispatchers.Default) { devices.sortedByDescending { it.rssi ?: Int.MIN_VALUE } }
        _state.update { it.copy(nearby = nearby) }
    }

    private suspend fun buildDevice(
        device: BleRemoteDevice,
        rssi: Int? = null,
        raw: ByteArray? = null,
        bonded: Boolean = false,
        connected: Boolean = false,
        audioLinks: List<AudioLink> = emptyList(),
        previous: BleDeviceUi? = null,
    ): BleDeviceUi {
        val parsed =
            raw?.let { bytes ->
                runCatching { core.parseBleAdvertisement(bytes) }
            }
        val advertisement = parsed?.getOrNull()
        val parseError = parsed?.exceptionOrNull()?.let(ErrorMapper::from)
        val originalName = device.originalName ?: advertisement?.localName ?: previous?.originalName
        val alias = device.alias?.takeIf { it != originalName }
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
            name = alias ?: originalName ?: device.address,
            originalName = originalName,
            alias = alias,
            audioDevice = device.audioDevice || audioLinks.isNotEmpty(),
            audioLinks = audioLinks,
            deviceType = device.type,
            rssi = rssi,
            smoothedRssi = smoothed,
            vendor = if (device.publicAddress) previous?.vendor ?: core.ouiVendor(device.address) else "",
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
        stopMonitoringJobs()
    }
}
