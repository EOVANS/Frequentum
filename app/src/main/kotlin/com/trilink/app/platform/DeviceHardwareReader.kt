package com.trilink.app.platform

import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcManager
import android.os.Build
import android.os.Environment
import android.os.StatFs

internal data class DeviceHardwareInfo(
    val manufacturer: String,
    val model: String,
    val brand: String,
    val device: String,
    val hardware: String,
    val soc: String?,
    val androidVersion: String,
    val sdkInt: Int,
    val securityPatch: String?,
    val abis: List<String>,
    val ramTotalBytes: Long,
    val ramAvailableBytes: Long,
    val storageTotalBytes: Long,
    val storageAvailableBytes: Long,
    val displayWidthPx: Int,
    val displayHeightPx: Int,
    val densityDpi: Int,
    val bluetoothSupported: Boolean,
    val le2mPhy: Boolean?,
    val leCodedPhy: Boolean?,
    val leExtendedAdvertising: Boolean?,
    val leAudio: Boolean?,
    val wifiSupported: Boolean,
    val wifiDirect: Boolean,
    val wifiAware: Boolean,
    val nfcSupported: Boolean,
)

/** The only place that touches Android hardware services for the hardware screen. */
internal class DeviceHardwareReader(private val context: Context) {
    fun read(): DeviceHardwareInfo {
        val packageManager = context.packageManager
        val bluetoothAdapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        val memoryInfo =
            ActivityManager.MemoryInfo().also { info ->
                context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(info)
            }
        @Suppress("DEPRECATION")
        val storage = StatFs(Environment.getDataDirectory().absolutePath)
        val metrics = context.resources.displayMetrics
        val nfcManager = context.getSystemService(NfcManager::class.java)

        return DeviceHardwareInfo(
            manufacturer = Build.MANUFACTURER.orUnknown(),
            model = Build.MODEL.orUnknown(),
            brand = Build.BRAND.orUnknown(),
            device = Build.DEVICE.orUnknown(),
            hardware = Build.HARDWARE.orUnknown(),
            soc =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
                        .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                        .distinct()
                        .joinToString(" · ")
                        .takeIf { it.isNotBlank() }
                } else {
                    null
                },
            androidVersion = Build.VERSION.RELEASE.orUnknown(),
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH.orUnknown(),
            abis = Build.SUPPORTED_ABIS.toList(),
            ramTotalBytes = memoryInfo.totalMem,
            ramAvailableBytes = memoryInfo.availMem,
            storageTotalBytes = storage.totalBytes,
            storageAvailableBytes = storage.availableBytes,
            displayWidthPx = metrics.widthPixels,
            displayHeightPx = metrics.heightPixels,
            densityDpi = metrics.densityDpi,
            bluetoothSupported =
                packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) &&
                    bluetoothAdapter != null,
            le2mPhy = bluetoothAdapter?.isLe2MPhySupported,
            leCodedPhy = bluetoothAdapter?.isLeCodedPhySupported,
            leExtendedAdvertising = bluetoothAdapter?.isLeExtendedAdvertisingSupported,
            leAudio =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && bluetoothAdapter != null) {
                    bluetoothAdapter.isLeAudioSupported() == BluetoothStatusCodes.FEATURE_SUPPORTED
                } else {
                    null
                },
            wifiSupported = packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI),
            wifiDirect = packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT),
            wifiAware = packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE),
            nfcSupported =
                packageManager.hasSystemFeature(PackageManager.FEATURE_NFC) &&
                    nfcManager?.defaultAdapter != null,
        )
    }

    private fun String?.orUnknown(): String = this?.takeIf { it.isNotBlank() } ?: "—"
}
