package com.trilink.app.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattConnectionSettings
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

private val batteryService = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
private val batteryLevel = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

/** Reads one standard Battery Level characteristic and releases the temporary GATT connection. */
@SuppressLint("MissingPermission")
internal suspend fun readBleBattery(context: Context, device: BluetoothDevice): Int? =
    withTimeoutOrNull(10_000) {
        callbackFlow<Int?> {
            val callback =
                object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                        if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                            if (!gatt.discoverServices()) trySend(null)
                        } else if (status != BluetoothGatt.GATT_SUCCESS || newState == BluetoothProfile.STATE_DISCONNECTED) {
                            trySend(null)
                        }
                    }

                    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                        val level = gatt.getService(batteryService)?.getCharacteristic(batteryLevel)
                        if (status != BluetoothGatt.GATT_SUCCESS || level == null || !gatt.readCharacteristic(level)) {
                            trySend(null)
                        }
                    }

                    override fun onCharacteristicRead(
                        gatt: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic,
                        value: ByteArray,
                        status: Int,
                    ) {
                        if (characteristic.uuid != batteryLevel) return
                        val percentage = value.singleOrNull()?.toUByte()?.toInt()?.takeIf { it in 0..100 }
                        trySend(percentage.takeIf { status == BluetoothGatt.GATT_SUCCESS })
                    }

                    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
                    override fun onCharacteristicRead(
                        gatt: BluetoothGatt,
                        characteristic: BluetoothGattCharacteristic,
                        status: Int,
                    ) {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            onCharacteristicRead(gatt, characteristic, characteristic.value ?: byteArrayOf(), status)
                        }
                    }
                }
            val gatt =
                if (Build.VERSION.SDK_INT >= 37) {
                    val settings =
                        BluetoothGattConnectionSettings.Builder()
                            .setAutoConnectEnabled(false)
                            .setTransport(BluetoothDevice.TRANSPORT_LE)
                            .build()
                    device.connectGatt(settings, context.mainExecutor, callback)
                } else {
                    @Suppress("DEPRECATION")
                    device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
                }
            if (gatt == null) trySend(null)
            awaitClose { gatt?.close() }
        }.first()
    }
