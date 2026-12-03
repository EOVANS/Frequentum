package com.trilink.app.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class BleScanEvent(
    val result: ScanResult? = null,
    val failureCode: Int? = null,
)

/**
 * The only class that talks to the Android Bluetooth stack (AI_RULES R2).
 * Platform types never leave this adapter except at the ViewModel boundary,
 * where they are converted to UI models immediately.
 */
class BlePlatformAdapter(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val manager: BluetoothManager? = appContext.getSystemService(BluetoothManager::class.java)

    val adapter get() = manager?.adapter

    val isAvailable: Boolean
        get() = runCatching { adapter != null }.getOrDefault(false)

    val isEnabled: Boolean
        get() = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun bondedDevices(): List<BluetoothDevice> = runCatching { adapter?.bondedDevices?.toList().orEmpty() }.getOrDefault(emptyList())

    @SuppressLint("MissingPermission")
    fun connectedDevices(): List<BluetoothDevice> {
        val result = LinkedHashMap<String, BluetoothDevice>()
        val profiles =
            listOf(
                BluetoothProfile.GATT,
                BluetoothProfile.HEADSET,
                BluetoothProfile.A2DP,
            )
        for (profile in profiles) {
            runCatching { manager?.getConnectedDevices(profile) }
                .getOrNull()
                ?.forEach { device -> result[device.address] = device }
        }
        return result.values.toList()
    }

    @SuppressLint("MissingPermission")
    fun scan(): Flow<BleScanEvent> =
        callbackFlow {
            val scanner = adapter?.bluetoothLeScanner
            if (scanner == null) {
                close(IllegalStateException("BLE scanner unavailable"))
                return@callbackFlow
            }
            val callback =
                object : ScanCallback() {
                    override fun onScanResult(
                        callbackType: Int,
                        result: ScanResult,
                    ) {
                        trySend(BleScanEvent(result = result))
                    }

                    override fun onBatchScanResults(results: MutableList<ScanResult>) {
                        results.forEach { result -> trySend(BleScanEvent(result = result)) }
                    }

                    override fun onScanFailed(errorCode: Int) {
                        trySend(BleScanEvent(failureCode = errorCode))
                    }
                }
            scanner.startScan(callback)
            awaitClose {
                runCatching { scanner.stopScan(callback) }
            }
        }
}
