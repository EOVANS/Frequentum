package com.trilink.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trilink.app.R
import com.trilink.app.TriLinkApplication
import com.trilink.app.ble.BleScreen
import com.trilink.app.core.CoreLoader
import com.trilink.app.nfc.NfcScreen
import com.trilink.app.settings.SettingsScreen
import com.trilink.app.theme.FrequentumTheme
import com.trilink.app.ui.components.FatalErrorScreen
import com.trilink.app.wifi.WifiScreen

@Composable
fun FrequentumApp() {
    val context = LocalContext.current
    val application = context.applicationContext as TriLinkApplication
    val settings by application.container.settings.settings
        .collectAsStateWithLifecycle()

    FrequentumTheme(themeMode = settings.themeMode, dynamicColor = settings.dynamicColor) {
        val failure = CoreLoader.failure
        if (failure != null) {
            Scaffold(modifier = Modifier.fillMaxSize()) { insets ->
                FatalErrorScreen(
                    error = failure,
                    onAction = {},
                    modifier = Modifier.padding(insets),
                )
            }
        } else {
            MainShell()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showSettings) { showSettings = false }

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false })
        return
    }

    val title =
        when (tab) {
            0 -> stringResource(R.string.tab_bluetooth)
            1 -> stringResource(R.string.tab_wifi)
            else -> stringResource(R.string.tab_nfc)
        }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Frequentum · $title") },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Outlined.Bluetooth, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_bluetooth)) },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Outlined.Wifi, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_wifi)) },
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Outlined.Nfc, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_nfc)) },
                )
            }
        },
    ) { insets ->
        Box(modifier = Modifier.fillMaxSize().padding(insets)) {
            when (tab) {
                0 -> BleScreen()
                1 -> WifiScreen()
                else -> NfcScreen()
            }
        }
    }
}
