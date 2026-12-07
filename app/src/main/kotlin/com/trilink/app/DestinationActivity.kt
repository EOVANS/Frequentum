package com.trilink.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.Modifier
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LifecycleStartEffect
import com.trilink.app.ble.BleDetailScreen
import com.trilink.app.ble.BleMonitor
import com.trilink.app.ble.BleViewModel
import com.trilink.app.platform.hasAllPermissions
import com.trilink.app.platform.requiredWifiPermissions
import com.trilink.app.settings.AboutScreen
import com.trilink.app.settings.DeviceHardwareScreen
import com.trilink.app.settings.DeveloperScreen
import com.trilink.app.settings.OpenSourceLicensesScreen
import com.trilink.app.settings.SettingsScreen
import com.trilink.app.ui.FrequentumContent
import com.trilink.app.wifi.WifiDetailScreen
import com.trilink.app.wifi.WifiViewModel

internal enum class Destination {
    SETTINGS, ABOUT, DEVELOPERS, OPEN_SOURCE_LICENSES, DEVICE_HARDWARE, BLE_DETAIL, WIFI_DETAIL,
}

private const val EXTRA_DESTINATION = "destination"
private const val EXTRA_RADIO_ADDRESS = "radio_address"

internal class DestinationLauncher(private val activity: ComponentActivity) : DefaultLifecycleObserver {
    private var opening = false

    init {
        activity.lifecycle.addObserver(this)
    }

    override fun onResume(owner: LifecycleOwner) {
        opening = false
    }

    fun open(destination: Destination, radioAddress: String? = null) {
        if (opening) return
        opening = true
        activity.startActivity(
            Intent(activity, DestinationActivity::class.java)
                .putExtra(EXTRA_DESTINATION, destination.name)
                .putExtra(EXTRA_RADIO_ADDRESS, radioAddress),
        )
    }
}

class DestinationActivity : LocalizedActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val destination = Destination.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_DESTINATION) }
        if (destination == null) {
            finish()
            return
        }
        val radioAddress = intent.getStringExtra(EXTRA_RADIO_ADDRESS)
        if (destination == Destination.BLE_DETAIL || destination == Destination.WIFI_DETAIL) {
            if (radioAddress.isNullOrBlank()) {
                finish()
                return
            }
        }

        enableEdgeToEdge()
        val app = application as TriLinkApplication
        val radioModels = when (destination) {
            Destination.BLE_DETAIL, Destination.WIFI_DETAIL -> radioViewModels()
            else -> null
        }
        val ble = if (destination == Destination.BLE_DETAIL) radioModels?.get(BleViewModel::class.java) else null
        val wifi = if (destination == Destination.WIFI_DETAIL) radioModels?.get(WifiViewModel::class.java) else null
        val launcher = DestinationLauncher(this)
        // Leave system back unhandled so WindowManager can animate between Activity windows.
        setContent {
            FrequentumContent(app) {
                when (destination) {
                    Destination.SETTINGS -> SettingsScreen(
                        onBack = ::finish,
                        onDeviceHardware = { launcher.open(Destination.DEVICE_HARDWARE) },
                        onAbout = { launcher.open(Destination.ABOUT) },
                        onOpenSourceLicenses = { launcher.open(Destination.OPEN_SOURCE_LICENSES) },
                    )
                    Destination.DEVICE_HARDWARE -> DeviceHardwareScreen(onBack = ::finish)
                    Destination.ABOUT -> AboutScreen(
                        onBack = ::finish,
                        onDevelopers = { launcher.open(Destination.DEVELOPERS) },
                    )
                    Destination.DEVELOPERS -> DeveloperScreen(onBack = ::finish)
                    Destination.OPEN_SOURCE_LICENSES -> OpenSourceLicensesScreen(onBack = ::finish)
                    Destination.BLE_DETAIL -> {
                        val model = requireNotNull(ble)
                        // Existing task entries may still contain a legacy section/address route.
                        val address = requireNotNull(radioAddress).substringAfterLast('/')
                        BleMonitor(model)
                        BleDetailScreen(address, ::finish, Modifier, model)
                    }
                    Destination.WIFI_DETAIL -> {
                        val model = requireNotNull(wifi)
                        val address = requireNotNull(radioAddress)
                        LifecycleStartEffect(model, address) {
                            if (model.state.value.aps.none { it.bssid == address }) {
                                model.refresh(hasAllPermissions(this@DestinationActivity, requiredWifiPermissions()))
                            }
                            onStopOrDispose {}
                        }
                        WifiDetailScreen(address, ::finish, Modifier, model)
                    }
                }
            }
        }
    }

}
