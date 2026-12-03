package com.trilink.app.ble

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
import com.trilink.app.ui.components.SectionCard
import com.trilink.app.ui.components.SignalBar
import com.trilink.app.ui.components.Sparkline
import com.trilink.app.ui.components.rssiToLevel

@Composable
fun BleScreen(viewModel: BleViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val required = remember { requiredBlePermissions() }
    var hasPermissions by remember { mutableStateOf(hasAllPermissions(context, required)) }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            hasPermissions = hasAllPermissions(context, required)
            if (hasPermissions) {
                viewModel.startScan()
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
            if (hasPermissions) viewModel.startScan()
        }

    LaunchedEffect(Unit) {
        if (hasPermissions) viewModel.startScan() else permissionLauncher.launch(required.toTypedArray())
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        hasPermissions = hasAllPermissions(context, required)
                        if (hasPermissions) viewModel.startScan()
                    }

                    Lifecycle.Event.ON_STOP -> {
                        viewModel.stopScan()
                    }

                    else -> {
                        Unit
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopScan()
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
                permissionLauncher.launch(arrayOf(action.permission))
            }

            RecoveryAction.Retry -> {
                viewModel.clearError()
                viewModel.stopScan()
                viewModel.startScan()
            }

            else -> {
                Unit
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            androidx.compose.foundation.layout
                .PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScanHeader(
                scanning = state.scanning,
                enabled = state.enabled && state.available,
                onToggle = {
                    if (state.scanning) viewModel.stopScan() else viewModel.startScan()
                },
                onRefresh = viewModel::refreshDeviceLists,
            )
        }

        if (!state.available) {
            item {
                FeatureUnavailableCard(
                    error = TriLinkError("SYS_NO_HARDWARE_BLE", com.trilink.app.error.ErrorDomain.SYS, false, RecoveryAction.None),
                    onAction = handleAction,
                )
            }
        } else if (!state.enabled) {
            item {
                FeatureUnavailableCard(
                    error = TriLinkError("BLE_DISABLED", com.trilink.app.error.ErrorDomain.BLE, true, RecoveryAction.RequestEnable),
                    onAction = handleAction,
                )
            }
        }

        state.error?.let { error ->
            if (error.code.startsWith("PERM")) {
                item { PermissionRequiredCard(error = error, onAction = handleAction) }
            } else if (error.code != "BLE_DISABLED") {
                item {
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
            item { SectionLabel(stringResource(R.string.ble_section_connected)) }
            items(state.connected, key = { "connected-${it.address}" }) { device ->
                DeviceRow(device = device, onClick = { viewModel.select(device.address) })
            }
        }

        if (state.bonded.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.ble_section_bonded)) }
            items(state.bonded, key = { "bonded-${it.address}" }) { device ->
                DeviceRow(device = device, onClick = { viewModel.select(device.address) })
            }
        }

        item { SectionLabel(stringResource(R.string.ble_section_nearby)) }
        if (state.nearby.isEmpty()) {
            item {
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
            items(state.nearby, key = { "nearby-${it.address}" }) { device ->
                DeviceRow(device = device, onClick = { viewModel.select(device.address) })
            }
        }
    }

    val selected = state.find(state.selectedAddress)
    if (selected != null) {
        DeviceDetailDialog(device = selected, onDismiss = viewModel::clearSelection)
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
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape =
            androidx.compose.foundation.shape
                .RoundedCornerShape(16.dp),
        shadowElevation = 1.dp,
    ) {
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
private fun DeviceDetailDialog(
    device: BleDeviceUi,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape =
                androidx.compose.foundation.shape
                    .RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier =
                    Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(device.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    device.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                DeviceTypeBadge(device)
                Spacer(Modifier.height(4.dp))

                SectionCard(title = stringResource(R.string.ble_detail_overview)) {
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
                }
            }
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
