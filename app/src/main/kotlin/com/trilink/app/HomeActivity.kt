package com.trilink.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.trilink.app.ble.BleViewModel
import com.trilink.app.ui.FrequentumContent
import com.trilink.app.ui.FrequentumHome
import com.trilink.app.wifi.WifiViewModel

class HomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as TriLinkApplication
        val radioModels = radioViewModels()
        val ble = radioModels[BleViewModel::class.java]
        val wifi = radioModels[WifiViewModel::class.java]
        val launcher = DestinationLauncher(this)
        setContent {
            FrequentumContent(app) {
                FrequentumHome(
                    application = app,
                    bleViewModel = ble,
                    wifiViewModel = wifi,
                    onSettings = { launcher.open(Destination.SETTINGS) },
                    onBleDetail = { launcher.open(Destination.BLE_DETAIL, it) },
                    onWifiDetail = { launcher.open(Destination.WIFI_DETAIL, it) },
                )
            }
        }
    }
}
