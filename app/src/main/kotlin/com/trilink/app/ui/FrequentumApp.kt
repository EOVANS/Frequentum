package com.trilink.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trilink.app.R
import com.trilink.app.TriLinkApplication
import com.trilink.app.ble.BleMonitor
import com.trilink.app.ble.BleScreen
import com.trilink.app.ble.BleViewModel
import com.trilink.app.core.CoreLoader
import com.trilink.app.nfc.NfcScreen
import com.trilink.app.theme.FrequentumTheme
import com.trilink.app.ui.components.FatalErrorScreen
import com.trilink.app.ui.components.FloatingTabs
import com.trilink.app.ui.components.ScreenChrome
import com.trilink.app.wifi.WifiScreen
import com.trilink.app.wifi.WifiViewModel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

internal enum class RadioTab(val label: Int, val icon: ImageVector) {
    BLUETOOTH(R.string.tab_bluetooth, Icons.Outlined.Bluetooth),
    WIFI(R.string.tab_wifi, Icons.Outlined.Wifi),
    NFC(R.string.tab_nfc, Icons.Outlined.Nfc),
}

@Composable
internal fun FrequentumContent(application: TriLinkApplication, content: @Composable () -> Unit) {
    val settings by application.container.settings.settings.collectAsStateWithLifecycle()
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
            content()
        }
    }
}

@Composable
internal fun FrequentumHome(
    application: TriLinkApplication,
    bleViewModel: BleViewModel,
    wifiViewModel: WifiViewModel,
    onSettings: () -> Unit,
    onBleDetail: (String) -> Unit,
    onWifiDetail: (String) -> Unit,
) {
    val store = application.container.settings
    val settings by store.settings.collectAsStateWithLifecycle()
    if (settings.welcomeCompleted) {
        HomeScreen(bleViewModel, wifiViewModel, onSettings, onBleDetail, onWifiDetail)
    } else {
        WelcomeScreen(onContinue = store::completeWelcome)
    }
}

private fun <T> navigationSpring() =
    spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

@Composable
private fun HomeScreen(
    bleViewModel: BleViewModel,
    wifiViewModel: WifiViewModel,
    onSettings: () -> Unit,
    onBleDetail: (String) -> Unit,
    onWifiDetail: (String) -> Unit,
) {
    val pager = rememberPagerState { RadioTab.entries.size }
    // Keep profile proxies bound while Home is visible so returning to Bluetooth doesn't
    // briefly publish an incomplete connected-device list as each proxy reconnects.
    BleMonitor(bleViewModel)
    val scope = rememberCoroutineScope()
    val layoutDirection = LocalLayoutDirection.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(pager, focusManager, bleViewModel) {
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            if (page != RadioTab.BLUETOOTH.ordinal) bleViewModel.stopScan()
            focusManager.clearFocus()
        }
    }
    val fling = PagerDefaults.flingBehavior(state = pager, snapAnimationSpec = navigationSpring())
    // Target page keeps the selection and title on the destination during multi-page jumps,
    // instead of flashing through every page in between.
    val selectedTab = RadioTab.entries[pager.targetPage]
    ScreenChrome(
        title = stringResource(selectedTab.label),
        actions = {
            IconButton(onClick = onSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings_title))
            }
        },
        bottomBar = {
            FloatingTabs(
                selected = selectedTab,
                position = { pager.currentPage + pager.currentPageOffsetFraction },
                scrolling = pager.isScrollInProgress,
                modifier = Modifier.tabStripDrag(pager, true, layoutDirection),
                onSelected = { tab ->
                    if (tab.ordinal != pager.targetPage) {
                        scope.launch { pager.animateScrollToPage(tab.ordinal, animationSpec = navigationSpring()) }
                    }
                },
            )
        },
    ) { insets ->
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            flingBehavior = fling,
            beyondViewportPageCount = 1,
            key = { RadioTab.entries[it].name },
        ) { page ->
            val interactive by remember(pager, page) { derivedStateOf { pager.settledPage == page } }
            when (RadioTab.entries[page]) {
                RadioTab.BLUETOOTH ->
                    BleScreen(
                        active = interactive,
                        insets = insets,
                        onDevice = { if (interactive && !pager.isScrollInProgress) onBleDetail(it) },
                        viewModel = bleViewModel,
                    )

                RadioTab.WIFI ->
                    WifiScreen(
                        active = interactive,
                        insets = insets,
                        onAp = { if (interactive && !pager.isScrollInProgress) onWifiDetail(it) },
                        titleModifier = { Modifier },
                        viewModel = wifiViewModel,
                    )

                RadioTab.NFC -> NfcScreen(active = interactive, insets = insets)
            }
        }
    }
}
