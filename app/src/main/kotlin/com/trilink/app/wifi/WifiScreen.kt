package com.trilink.app.wifi

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.trilink.app.error.ErrorDomain
import com.trilink.app.error.RecoveryAction
import com.trilink.app.error.TriLinkError
import com.trilink.app.error.errorMessage
import com.trilink.app.platform.findActivity
import com.trilink.app.platform.hasAllPermissions
import com.trilink.app.platform.openSystemSettings
import com.trilink.app.platform.requiredWifiPermissions
import com.trilink.app.ui.components.BannerTone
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
import com.trilink.app.ui.components.rssiToLevel
import kotlin.math.max

@Composable
fun WifiScreen(viewModel: WifiViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val required = remember { requiredWifiPermissions() }
    var hasPermissions by remember { mutableStateOf(hasAllPermissions(context, required)) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableIntStateOf(0) }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            permissionRequested = true
            hasPermissions = hasAllPermissions(context, required)
            viewModel.refresh(hasPermissions)
        }

    LaunchedEffect(Unit) {
        if (hasPermissions) {
            viewModel.refresh(true)
        } else {
            permissionLauncher.launch(required.toTypedArray())
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    val granted = hasAllPermissions(context, required)
                    if (granted != hasPermissions || granted) {
                        hasPermissions = granted
                        viewModel.refresh(granted)
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val handleAction: (RecoveryAction) -> Unit = { action ->
        when (action) {
            is RecoveryAction.RequestPermission -> {
                permissionLauncher.launch(arrayOf(action.permission))
            }

            is RecoveryAction.OpenSettings -> {
                openSystemSettings(context, action.target)
            }

            RecoveryAction.Retry, is RecoveryAction.RetryAfter -> {
                viewModel.clearError()
                viewModel.startScan()
            }

            else -> {
                Unit
            }
        }
    }

    val permanent =
        permissionRequested &&
            !hasPermissions &&
            required.any { permission ->
                activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
            }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!state.available) {
            item {
                FeatureUnavailableCard(
                    error = TriLinkError("SYS_NO_HARDWARE_WIFI", ErrorDomain.SYS, false, RecoveryAction.None),
                    onAction = handleAction,
                )
            }
        } else if (!state.enabled) {
            item {
                FeatureUnavailableCard(
                    error =
                        TriLinkError(
                            "WIFI_DISABLED",
                            ErrorDomain.WIFI,
                            true,
                            RecoveryAction.OpenSettings(com.trilink.app.error.SettingsTarget.INTERNET_PANEL),
                        ),
                    onAction = handleAction,
                )
            }
        } else if (!state.locationEnabled) {
            item {
                FeatureUnavailableCard(
                    error =
                        TriLinkError(
                            "SYS_LOCATION_OFF",
                            ErrorDomain.SYS,
                            true,
                            RecoveryAction.OpenSettings(com.trilink.app.error.SettingsTarget.LOCATION),
                        ),
                    onAction = handleAction,
                )
            }
        } else if (!hasPermissions) {
            item {
                PermissionRequiredCard(
                    error =
                        TriLinkError(
                            if (permanent) "PERM_LOCATION_PERMANENT" else "PERM_WIFI_DENIED",
                            ErrorDomain.PERM,
                            true,
                            if (permanent) {
                                RecoveryAction.OpenSettings(com.trilink.app.error.SettingsTarget.APP)
                            } else {
                                RecoveryAction.RequestPermission(required.first())
                            },
                        ),
                    onAction = handleAction,
                )
            }
        }

        state.error?.let { error ->
            when {
                error.code == "WIFI_SCAN_THROTTLED" -> {
                    item {
                        InlineBanner(
                            text = errorMessage(error),
                            tone = BannerTone.WARNING,
                            actionLabel = stringResource(R.string.action_retry),
                            onAction = { handleAction(RecoveryAction.Retry) },
                        )
                    }
                }

                error.code.startsWith("PERM") -> {
                    item { PermissionRequiredCard(error = error, onAction = handleAction) }
                }

                error.code == "WIFI_DISABLED" || error.code == "SYS_LOCATION_OFF" || error.code == "SYS_NO_HARDWARE_WIFI" -> {
                    Unit
                }

                else -> {
                    item {
                        InlineBanner(
                            text = errorMessage(error),
                            tone = BannerTone.ERROR,
                            actionLabel = stringResource(R.string.action_retry),
                            onAction = { handleAction(RecoveryAction.Retry) },
                        )
                    }
                }
            }
        }

        item { CurrentConnectionCard(state = state) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { viewModel.startScan() },
                    enabled = state.enabled && hasPermissions && state.locationEnabled,
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.wifi_scan_button))
                }
                if (state.scanning) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                Spacer(Modifier.weight(1f))
                FilterChip(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    label = { Text(stringResource(R.string.wifi_view_list)) },
                )
                FilterChip(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    label = { Text(stringResource(R.string.wifi_view_channel)) },
                )
            }
        }

        if (mode == 1) {
            item { ChannelChartCard(aps = state.aps) }
        }

        if (state.aps.isEmpty()) {
            item {
                if (state.scanning) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.wifi_scanning), style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    EmptyState(
                        title = stringResource(R.string.wifi_empty_title),
                        subtitle = stringResource(R.string.error_wifi_scan_empty),
                        actionLabel = stringResource(R.string.action_refresh),
                        onAction = { viewModel.startScan() },
                    )
                }
            }
        } else if (mode == 0) {
            item { Text(stringResource(R.string.wifi_ap_count, state.aps.size), style = MaterialTheme.typography.titleSmall) }
            items(state.aps, key = { it.bssid }) { ap ->
                ApRow(ap = ap, onClick = { viewModel.select(ap.bssid) })
            }
        }
    }

    state.selected()?.let { ap ->
        ApDetailDialog(ap = ap, onDismiss = viewModel::clearSelection)
    }
}

@Composable
private fun CurrentConnectionCard(state: WifiUiState) {
    SectionCard(title = stringResource(R.string.wifi_current_title)) {
        val current = state.current
        if (current == null) {
            Text(
                text = stringResource(R.string.error_wifi_not_connected),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Wifi, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = current.ssidRaw?.takeIf { !current.hiddenSsid } ?: stringResource(R.string.wifi_hidden_ssid),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            RssiBadge(rssi = current.rssi)
        }
        if (current.hiddenSsid) {
            InlineBadge(stringResource(R.string.error_wifi_ssid_redacted))
        }
        current.bssid?.let { KeyValueRow(stringResource(R.string.wifi_bssid), it, mono = true) }
        KeyValueRow(
            stringResource(R.string.wifi_link_speed),
            current.linkSpeedMbps?.let { "$it Mbps" } ?: "—",
            mono = true,
        )
        current.frequencyMhz?.let { freq ->
            val channel = state.currentChannel
            KeyValueRow(
                stringResource(R.string.wifi_frequency),
                if (channel != null) {
                    stringResource(R.string.wifi_frequency_channel, freq, channel.channel.toInt(), channel.band)
                } else {
                    "$freq MHz"
                },
                mono = true,
            )
        }
        KeyValueRow(
            stringResource(R.string.wifi_standard),
            standardLabel(current.wifiStandard ?: -1, state.currentChannel?.band),
        )
    }
}

@Composable
private fun ApRow(
    ap: WifiApUi,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SignalBar(level = rssiToLevel(ap.rssi), modifier = Modifier.padding(end = 10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ap.ssid,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (ap.isCurrent) {
                        Spacer(Modifier.width(6.dp))
                        InlineBadge(stringResource(R.string.wifi_badge_current))
                    }
                }
                Text(
                    text = ap.bssid,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    InlineBadge(ap.security)
                    InlineBadge(standardLabel(ap.standardCode, ap.band))
                    if (ap.channel != null) {
                        InlineBadge(stringResource(R.string.wifi_channel_badge, ap.channel, ap.band))
                    }
                }
                if (ap.vendor.isNotEmpty()) {
                    Text(
                        text = ap.vendor,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                RssiBadge(rssi = ap.rssi)
            }
        }
    }
}

@Composable
private fun ApDetailDialog(
    ap: WifiApUi,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(ap.ssid, style = MaterialTheme.typography.headlineSmall)
                Text(ap.bssid, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider()
                KeyValueRow(stringResource(R.string.wifi_ap_security), ap.security)
                KeyValueRow(stringResource(R.string.wifi_ap_standard), standardLabel(ap.standardCode, ap.band))
                KeyValueRow(stringResource(R.string.wifi_ap_rssi), "${ap.rssi} dBm", mono = true)
                KeyValueRow(stringResource(R.string.wifi_ap_frequency), "${ap.frequencyMhz} MHz", mono = true)
                KeyValueRow(stringResource(R.string.wifi_ap_channel), ap.channel?.toString() ?: "—", mono = true)
                KeyValueRow(stringResource(R.string.wifi_ap_width), "${ap.widthMhz} MHz", mono = true)
                KeyValueRow(stringResource(R.string.wifi_ap_band), ap.band.ifEmpty { "—" })
                KeyValueRow(stringResource(R.string.wifi_ap_vendor), ap.vendor.ifEmpty { "—" })
                ap.channelInfo?.let { info ->
                    KeyValueRow(
                        stringResource(R.string.wifi_ap_range),
                        "${info.startMhz} – ${info.endMhz} MHz",
                        mono = true,
                    )
                }
                SectionCard(title = stringResource(R.string.wifi_ap_capabilities)) {
                    MonoText(ap.capabilities)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
                }
            }
        }
    }
}

@Composable
private fun ChannelChartCard(aps: List<WifiApUi>) {
    var bandIndex by rememberSaveable { mutableIntStateOf(0) }
    val bands = listOf("2.4G", "5G", "6G")
    SectionCard(title = stringResource(R.string.wifi_channel_chart_title)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bands.forEachIndexed { index, band ->
                FilterChip(
                    selected = bandIndex == index,
                    onClick = { bandIndex = index },
                    label = { Text(band) },
                )
            }
        }
        val filtered = aps.filter { it.band == bands[bandIndex] }
        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.wifi_channel_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val range =
                when (bandIndex) {
                    0 -> 2390f to 2500f
                    1 -> 5150f to 5900f
                    else -> 5925f to 7135f
                }
            ChannelChart(
                aps = filtered,
                range = range,
                modifier = Modifier.fillMaxWidth().height(180.dp),
            )
            Text(
                text =
                    when (bandIndex) {
                        0 -> stringResource(R.string.wifi_channel_range_24)
                        1 -> stringResource(R.string.wifi_channel_range_5)
                        else -> stringResource(R.string.wifi_channel_range_6)
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChannelChart(
    aps: List<WifiApUi>,
    range: Pair<Float, Float>,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier = modifier) {
        val (start, end) = range
        val span = max(1f, end - start)
        drawRoundRect(
            color = surface,
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(16.dp.toPx()),
        )
        drawLine(
            color = outline,
            start = Offset(0f, size.height - 1.dp.toPx()),
            end = Offset(size.width, size.height - 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
        aps.forEach { ap ->
            val centerX = ((ap.frequencyMhz - start) / span) * size.width
            val barWidth = (ap.widthMhz / span * size.width).coerceAtLeast(4.dp.toPx())
            val strength = (((ap.rssi + 100).toFloat() / 60f).coerceIn(0.15f, 1f))
            val barHeight = size.height * 0.82f * strength
            val left = (centerX - barWidth / 2f).coerceIn(0f, size.width - barWidth)
            drawRoundRect(
                color = primary.copy(alpha = if (ap.isCurrent) 0.85f else 0.45f),
                topLeft = Offset(left, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
    }
}

@Composable
private fun standardLabel(
    code: Int,
    band: String?,
): String =
    when (code) {
        4 -> "Wi-Fi 4"
        5 -> "Wi-Fi 5"
        6 -> if (band == "6G") "Wi-Fi 6E" else "Wi-Fi 6"
        7 -> "Wi-Fi 6E"
        8 -> "Wi-Fi 7"
        1 -> stringResource(R.string.wifi_standard_legacy)
        else -> stringResource(R.string.wifi_standard_unknown)
    }
