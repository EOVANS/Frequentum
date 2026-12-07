package com.trilink.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothLeAudio
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

internal enum class AudioProtocol { A2DP, HEADSET, LE_AUDIO }

internal data class AudioLink(val protocol: AudioProtocol, val streaming: Boolean?)

internal data class BleRemoteDevice(
    val address: String,
    val originalName: String?,
    val alias: String?,
    val type: Int,
    val publicAddress: Boolean,
    val audioDevice: Boolean,
)

internal data class ConnectedDevice(
    val device: BleRemoteDevice,
    val audioLinks: List<AudioLink>,
)

internal data class BleConnections(
    val enabled: Boolean,
    val bonded: List<BleRemoteDevice> = emptyList(),
    val connected: List<ConnectedDevice> = emptyList(),
)

internal data class BleScanEvent(
    val device: BleRemoteDevice? = null,
    val rssi: Int? = null,
    val raw: ByteArray? = null,
    val failureCode: Int? = null,
)

/** Translates Bluetooth framework objects at the platform boundary. */
class BlePlatformAdapter(context: Context) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(BluetoothManager::class.java)
    private val adapter get() = manager?.adapter

    val isAvailable: Boolean get() = adapter != null
    val isEnabled: Boolean get() = adapter?.isEnabled == true

    val canReadConnections: Boolean
        get() =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED

    internal suspend fun readBattery(address: String): Int? {
        if (!canReadConnections || !isEnabled) return null
        val device = adapter?.getRemoteDevice(address) ?: return null
        return readBleBattery(appContext, device)
    }

    internal fun observeConnections(refresh: Flow<Unit>): Flow<BleConnections> =
        profileChanges().conflate().combine(refresh.onStart { emit(Unit) }) { profiles, _ ->
            withContext(Dispatchers.IO) { readConnections(profiles) }
        }

    @SuppressLint("MissingPermission")
    private fun profileChanges(): Flow<Map<Int, BluetoothProfile>> =
        callbackFlow {
            val bluetooth = adapter
            if (bluetooth == null) {
                trySend(emptyMap())
                close()
                return@callbackFlow
            }

            val closed = AtomicBoolean()
            val main = Handler(Looper.getMainLooper())
            val requested = mutableSetOf<Int>()
            val profiles = mutableMapOf<Int, BluetoothProfile>()
            val listener =
                object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                        if (closed.get()) {
                            bluetooth.closeProfileProxy(profile, proxy)
                            return
                        }
                        profiles.put(profile, proxy)?.takeIf { it !== proxy }?.let {
                            bluetooth.closeProfileProxy(profile, it)
                        }
                        trySend(profiles.toMap())
                    }

                    override fun onServiceDisconnected(profile: Int) {
                        if (!closed.get()) trySend(profiles.toMap())
                    }
                }

            fun requestProfiles() {
                if (!isEnabled || !canReadConnections) return
                val ids = mutableListOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ids += BluetoothProfile.LE_AUDIO
                ids.forEach { profile ->
                    if (profile !in requested && bluetooth.getProfileProxy(appContext, listener, profile)) {
                        requested += profile
                    }
                }
            }

            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        if (closed.get()) return
                        if (intent.action == BluetoothAdapter.ACTION_STATE_CHANGED) requestProfiles()
                        trySend(profiles.toMap())
                    }
                }
            val filter =
                IntentFilter().apply {
                    addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                    addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                    addAction(BluetoothDevice.ACTION_NAME_CHANGED)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) addAction(BluetoothDevice.ACTION_ALIAS_CHANGED)
                    addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                    addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
                    addAction(BluetoothA2dp.ACTION_PLAYING_STATE_CHANGED)
                    addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
                    addAction(BluetoothHeadset.ACTION_AUDIO_STATE_CHANGED)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        addAction(BluetoothLeAudio.ACTION_LE_AUDIO_CONNECTION_STATE_CHANGED)
                    }
                }

            // Bluetooth broadcasts can come from a system process with a distinct UID.
            ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
            try {
                requestProfiles()
                trySend(profiles.toMap())
                awaitClose()
            } finally {
                closed.set(true)
                appContext.unregisterReceiver(receiver)
                main.post {
                    profiles.forEach { (profile, proxy) -> bluetooth.closeProfileProxy(profile, proxy) }
                    profiles.clear()
                }
            }
        }

    @SuppressLint("MissingPermission")
    private fun readConnections(profiles: Map<Int, BluetoothProfile>): BleConnections {
        if (!isEnabled) return BleConnections(enabled = false)
        val devices = linkedMapOf<BluetoothDevice, MutableList<AudioLink>>()
        manager?.getConnectedDevices(BluetoothProfile.GATT)?.forEach { devices[it] = mutableListOf() }
        profiles.values.forEach { proxy ->
            proxy.connectedDevices.forEach { device ->
                val link =
                    when (proxy) {
                        is BluetoothA2dp -> AudioLink(AudioProtocol.A2DP, proxy.isA2dpPlaying(device))
                        is BluetoothHeadset -> AudioLink(AudioProtocol.HEADSET, proxy.isAudioConnected(device))
                        else -> AudioLink(AudioProtocol.LE_AUDIO, streaming = null)
                    }
                devices.getOrPut(device) { mutableListOf() }.add(link)
            }
        }
        return BleConnections(
            enabled = true,
            bonded = adapter?.bondedDevices.orEmpty().map { it.toRemoteDevice() },
            connected =
                devices.map { (device, links) ->
                    ConnectedDevice(device.toRemoteDevice(), links.sortedBy { it.protocol.ordinal })
                },
        )
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toRemoteDevice(): BleRemoteDevice {
        val originalName = name?.takeIf(String::isNotBlank)
        val alias = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) this.alias else null
        val addressIsPublic =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                addressType == BluetoothDevice.ADDRESS_TYPE_PUBLIC
            } else {
                // Older APIs do not reliably identify public LE addresses.
                type == BluetoothDevice.DEVICE_TYPE_CLASSIC
            }
        return BleRemoteDevice(
            address = address,
            originalName = originalName,
            alias = alias?.takeIf { it.isNotBlank() && it != originalName },
            type = type,
            publicAddress = addressIsPublic,
            audioDevice = bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO,
        )
    }

    internal fun scan(): Flow<BleScanEvent> =
        scanResults()
            .map { result ->
                withContext(Dispatchers.IO) {
                    BleScanEvent(result.device.toRemoteDevice(), result.rssi, result.scanRecord?.bytes)
                }
            }.catch { error ->
                if (error is ScanFailed) emit(BleScanEvent(failureCode = error.code)) else throw error
            }

    private class ScanFailed(val code: Int) : RuntimeException()

    @SuppressLint("MissingPermission")
    private fun scanResults(): Flow<ScanResult> =
        callbackFlow {
            val scanner = adapter?.bluetoothLeScanner
            if (scanner == null) {
                close(IllegalStateException("BLE scanner unavailable"))
                return@callbackFlow
            }
            val callback =
                object : ScanCallback() {
                    private fun emitResult(result: ScanResult) {
                        trySend(result)
                    }

                    override fun onScanResult(callbackType: Int, result: ScanResult) {
                        emitResult(result)
                    }

                    override fun onBatchScanResults(results: MutableList<ScanResult>) {
                        results.forEach(::emitResult)
                    }

                    override fun onScanFailed(errorCode: Int) {
                        close(ScanFailed(errorCode))
                    }
                }
            scanner.startScan(callback)
            awaitClose {
                runCatching { scanner.stopScan(callback) }
            }
        }
}
