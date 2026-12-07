package com.trilink.app.ble

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trilink.app.R
import com.trilink.app.error.RecoveryAction
import com.trilink.app.error.TriLinkError
import com.trilink.app.platform.findActivity
import com.trilink.app.platform.hasAllPermissions
import com.trilink.app.platform.openSystemSettings
import com.trilink.app.platform.requiredBlePermissions
import com.trilink.app.ui.components.EmptyState
import com.trilink.app.ui.components.FeatureUnavailableCard
import com.trilink.app.ui.components.InlineBadge
import com.trilink.app.ui.components.InlineBanner
import com.trilink.app.ui.components.KeyValueRow
import com.trilink.app.ui.components.MonoText
import com.trilink.app.ui.components.PermissionRequiredCard
import com.trilink.app.ui.components.RssiBadge
import com.trilink.app.ui.components.ScreenChrome
import com.trilink.app.ui.components.SectionCard
import com.trilink.app.ui.components.SegmentedRow
import com.trilink.app.ui.components.SegmentedRowSpacing
import com.trilink.app.ui.components.screenListPadding
import com.trilink.app.ui.components.SignalBar
import com.trilink.app.ui.components.Sparkline
import com.trilink.app.ui.components.rssiToLevel

@Composable
internal fun BleMonitor(viewModel: BleViewModel = viewModel()) {
    LifecycleStartEffect(viewModel) {
        viewModel.startMonitoring()
        onStopOrDispose { viewModel.stopMonitoring() }
    }
}

@Composable
internal fun BleScreen(
    active: Boolean,
    insets: PaddingValues,
    onDevice: (String) -> Unit,
    viewModel: BleViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val required = remember { requiredBlePermissions() }
    var hasPermissions by remember { mutableStateOf(hasAllPermissions(context, required)) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            hasPermissions = hasAllPermissions(context, required)
            if (hasPermissions) {
                viewModel.clearError()
                viewModel.refreshDeviceLists()
            } else {
                val permanent =
                    required.any { permission ->
                        activity != null &&
                            !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
                    }
                viewModel.onPermissionDenied(permanent)
            }
        }
    val enableLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            viewModel.refreshDeviceLists()
        }

    LaunchedEffect(active) {
        if (active && !hasPermissions && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(required.toTypedArray())
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context, viewModel, required) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        hasPermissions = hasAllPermissions(context, required)
                        viewModel.refreshDeviceLists()
                    }

                    else -> {}
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val scanOnClick = {
        if (hasAllPermissions(context, required)) {
            viewModel.startScan()
        } else {
            permissionLauncher.launch(required.toTypedArray())
        }
    }
    val handleAction: (RecoveryAction) -> Unit = { action ->
        when (action) {
            RecoveryAction.RequestEnable -> {
                enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }

            is RecoveryAction.OpenSettings -> {
                openSystemSettings(context, action.target)
            }

            is RecoveryAction.RequestPermission -> {
                permissionLauncher.launch(required.toTypedArray())
            }

            RecoveryAction.Retry -> {
                scanOnClick()
            }

            else -> {}
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = screenListPadding(insets),
        verticalArrangement = Arrangement.spacedBy(SegmentedRowSpacing),
    ) {
        item(key = "scan-header") {
            ScanHeader(
                scanning = state.scanning,
                enabled = state.enabled && state.available,
                onToggle = {
                    if (state.scanning) viewModel.stopScan() else scanOnClick()
                },
                onRefresh = viewModel::refreshDeviceLists,
            )
        }

        if (!state.available) {
            item(key = "hardware-unavailable") {
                FeatureUnavailableCard(
                    error = TriLinkError("SYS_NO_HARDWARE_BLE", com.trilink.app.error.ErrorDomain.SYS, false, RecoveryAction.None),
                    onAction = handleAction,
                )
            }
        } else if (!state.enabled) {
            item(key = "bluetooth-disabled") {
                FeatureUnavailableCard(
                    error = TriLinkError("BLE_DISABLED", com.trilink.app.error.ErrorDomain.BLE, true, RecoveryAction.RequestEnable),
                    onAction = handleAction,
                )
            }
        }

        state.error?.let { error ->
            if (error.code.startsWith("PERM")) {
                item(key = "permission-error") { PermissionRequiredCard(error = error, onAction = handleAction) }
            } else if (error.code != "BLE_DISABLED") {
                item(key = "scan-error") {
                    InlineBanner(
                        text = errorMessageText(error),
                        tone = com.trilink.app.ui.components.BannerTone.ERROR,
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = { handleAction(RecoveryAction.Retry) },
                    )
                }
            }
        }

        if (state.connected.isNotEmpty()) {
            item(key = "connected-heading") { SectionLabel(stringResource(R.string.ble_section_connected)) }
            itemsIndexed(state.connected, key = { _, device -> "connected-${device.address}" }) { index, device ->
                DeviceRow(
                    device = device,
                    first = index == 0,
                    last = index == state.connected.lastIndex,
                    onClick = { onDevice(device.address) },
                )
            }
        }

        if (state.bonded.isNotEmpty()) {
            item(key = "bonded-heading") { SectionLabel(stringResource(R.string.ble_section_bonded)) }
            itemsIndexed(state.bonded, key = { _, device -> "bonded-${device.address}" }) { index, device ->
                DeviceRow(
                    device = device,
                    first = index == 0,
                    last = index == state.bonded.lastIndex,
                    onClick = { onDevice(device.address) },
                )
            }
        }

        item(key = "nearby-heading") { SectionLabel(stringResource(R.string.ble_section_nearby)) }
        if (state.nearby.isEmpty()) {
            item(key = "nearby-empty") {
                if (state.scanning) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.ble_scanning_empty), style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    EmptyState(
                        title = stringResource(R.string.ble_empty_title),
                        subtitle = stringResource(R.string.ble_empty_subtitle),
                    )
                }
            }
        } else {
            itemsIndexed(state.nearby, key = { _, device -> "nearby-${device.address}" }) { index, device ->
                DeviceRow(
                    device = device,
                    first = index == 0,
                    last = index == state.nearby.lastIndex,
                    onClick = { onDevice(device.address) },
                )
            }
        }
    }

}

@Composable
private fun errorMessageText(error: TriLinkError): String =
    com.trilink.app.error
        .errorMessage(error)

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun ScanHeader(
    scanning: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onRefresh: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape =
            androidx.compose.foundation.shape
                .RoundedCornerShape(20.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Bluetooth, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ble_scan_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text =
                            stringResource(
                                if (scanning) R.string.ble_scan_running else R.string.ble_scan_idle,
                            ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onToggle, enabled = enabled) {
                    Icon(
                        imageVector = if (scanning) Icons.Outlined.Stop else Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (scanning) R.string.ble_scan_stop else R.string.ble_scan_start))
                }
                FilledTonalButton(onClick = onRefresh, enabled = enabled) {
                    Text(stringResource(R.string.action_refresh))
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: BleDeviceUi,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
) {
    SegmentedRow(first = first, last = last, onClick = onClick) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SignalBar(level = rssiToLevel(device.rssi), modifier = Modifier.padding(end = 10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = device.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (device.vendor.isNotEmpty()) {
                    Text(
                        text = device.vendor,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (device.history.size > 3) {
                    Sparkline(
                        values = device.history,
                        modifier = Modifier.fillMaxWidth().height(22.dp).padding(top = 4.dp),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                RssiBadge(rssi = device.smoothedRssi ?: device.rssi)
                Spacer(Modifier.height(4.dp))
                val badge =
                    when {
                        device.connected -> stringResource(R.string.ble_badge_connected)
                        device.bonded -> stringResource(R.string.ble_badge_bonded)
                        device.deviceType == BluetoothDevice.DEVICE_TYPE_LE -> stringResource(R.string.ble_badge_le)
                        else -> stringResource(R.string.ble_badge_nearby)
                    }
                InlineBadge(badge)
            }
        }
    }
}

@Composable
internal fun BleDetailScreen(
    address: String,
    onBack: () -> Unit,
    modifier: Modifier,
    viewModel: BleViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state.find(address)
    var last by remember(address) { mutableStateOf<BleDeviceUi?>(null) }
    SideEffect { if (current != null) last = current }
    val device = current ?: last?.copy(connected = false, audioLinks = emptyList())

    ScreenChrome(title = stringResource(R.string.ble_detail_title), onBack = onBack) { insets ->
        if (device == null) {
            EmptyState(
                title = stringResource(R.string.detail_unavailable),
                subtitle = address,
                modifier = Modifier.padding(insets).padding(16.dp),
            )
        } else {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(screenListPadding(insets)),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(device.name, modifier = modifier, style = MaterialTheme.typography.headlineSmall)
                Text(
                    device.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                DeviceTypeBadge(device)
                Spacer(Modifier.height(4.dp))

                SectionCard(title = stringResource(R.string.ble_detail_overview)) {
                    KeyValueRow(
                        stringResource(R.string.ble_detail_original_name),
                        device.originalName ?: stringResource(R.string.detail_unavailable),
                    )
                    device.alias?.let { KeyValueRow(stringResource(R.string.ble_detail_alias), it) }
                    KeyValueRow(stringResource(R.string.ble_detail_address), device.address, mono = true)
                    KeyValueRow(stringResource(R.string.ble_detail_type), deviceTypeLabel(device.deviceType))
                    KeyValueRow(stringResource(R.string.ble_detail_vendor), device.vendor.ifEmpty { "—" })
                    KeyValueRow(
                        stringResource(R.string.ble_detail_rssi),
                        device.rssi?.let { "$it dBm" } ?: stringResource(R.string.ble_rssi_unavailable_short),
                        mono = true,
                    )
                    KeyValueRow(
                        stringResource(R.string.ble_detail_bond),
                        if (device.bonded) stringResource(R.string.ble_bonded_yes) else stringResource(R.string.ble_bonded_no),
                    )
                }

                if (device.audioDevice) AudioDetails(device.audioLinks)

                if (device.deviceType != BluetoothDevice.DEVICE_TYPE_CLASSIC) {
                    BatterySection(device.address, viewModel::readBattery)
                }
                ChipSpecSection(
                    deviceName = device.originalName?.takeUnless { it.isBlank() } ?: device.name,
                )

                if (device.parseError != null) {
                    InlineBanner(
                        text = stringResource(R.string.error_core_parse_malformed),
                        tone = com.trilink.app.ui.components.BannerTone.WARNING,
                    )
                }

                if (device.advertisement != null) {
                    SectionCard(title = stringResource(R.string.ble_detail_ad)) {
                        device.advertisement.structures.forEach { structure ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    adKeyTitle(structure.key),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    structure.value,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                MonoText(structure.rawHex)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            }
                        }
                    }
                }

                SectionCard(title = stringResource(R.string.ble_detail_raw)) {
                    MonoText(device.rawHex.ifEmpty { "—" })
                }

            }
        }
    }
}

@Composable
private fun AudioDetails(links: List<AudioLink>) {
    SectionCard(title = stringResource(R.string.ble_audio_title)) {
        if (links.isEmpty()) {
            Text(
                text = stringResource(R.string.ble_audio_no_profile),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            links.forEach { link ->
                val protocol =
                    when (link.protocol) {
                        AudioProtocol.A2DP -> stringResource(R.string.ble_audio_a2dp)
                        AudioProtocol.HEADSET -> stringResource(R.string.ble_audio_headset)
                        AudioProtocol.LE_AUDIO -> stringResource(R.string.ble_audio_le)
                    }
                val label =
                    when (link.streaming) {
                        true -> R.string.ble_audio_streaming
                        false -> R.string.ble_audio_idle
                        null -> R.string.ble_audio_linked
                    }
                KeyValueRow(protocol, stringResource(label))
            }
            val unavailable = stringResource(R.string.ble_audio_system_unavailable)
            KeyValueRow(stringResource(R.string.ble_audio_codec), unavailable)
            KeyValueRow(stringResource(R.string.ble_audio_bitrate), unavailable)
        }
    }
}

@Composable
private fun DeviceTypeBadge(device: BleDeviceUi) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        InlineBadge(deviceTypeLabel(device.deviceType))
        if (device.connected) InlineBadge(stringResource(R.string.ble_badge_connected))
        if (device.bonded) InlineBadge(stringResource(R.string.ble_badge_bonded))
    }
}

@Composable
private fun deviceTypeLabel(type: Int): String =
    when (type) {
        BluetoothDevice.DEVICE_TYPE_CLASSIC -> stringResource(R.string.ble_type_classic)
        BluetoothDevice.DEVICE_TYPE_LE -> stringResource(R.string.ble_type_le)
        BluetoothDevice.DEVICE_TYPE_DUAL -> stringResource(R.string.ble_type_dual)
        else -> stringResource(R.string.ble_type_unknown)
    }

@Composable
private fun adKeyTitle(key: String): String =
    stringResource(
        when (key) {
            "flags" -> R.string.ad_flags
            "local_name" -> R.string.ad_local_name
            "uuid16", "uuid32", "uuid128" -> R.string.ad_uuids
            "tx_power" -> R.string.ad_tx_power
            "service_data16", "service_data32", "service_data128" -> R.string.ad_service_data
            "manufacturer" -> R.string.ad_manufacturer
            "uri" -> R.string.ad_uri
            else -> R.string.ad_unknown
        },
    )
