package com.trilink.app.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trilink.app.R
import com.trilink.app.error.errorMessage
import com.trilink.app.platform.DeviceHardwareInfo
import com.trilink.app.ui.components.BannerTone
import com.trilink.app.ui.components.ExpressiveCard
import com.trilink.app.ui.components.ExpressiveIconTone
import com.trilink.app.ui.components.ExpressiveInfoTile
import com.trilink.app.ui.components.ExpressiveMetricTile
import com.trilink.app.ui.components.ExpressiveScreen
import com.trilink.app.ui.components.InlineBanner
import kotlin.math.roundToInt

@Composable
internal fun DeviceHardwareScreen(
    onBack: () -> Unit,
    viewModel: DeviceHardwareViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ExpressiveScreen(title = stringResource(R.string.hardware_title), onBack = onBack) { insets ->
        when (val current = state) {
            DeviceHardwareUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(insets),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is DeviceHardwareUiState.Failed -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(insets).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    InlineBanner(
                        text = errorMessage(current.error),
                        tone = BannerTone.ERROR,
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = viewModel::refresh,
                    )
                }
            }

            is DeviceHardwareUiState.Ready -> {
                HardwareContent(info = current.info, contentInsets = insets)
            }
        }
    }
}

@Composable
private fun HardwareContent(info: DeviceHardwareInfo, contentInsets: PaddingValues) {
    val context = LocalContext.current
    val ramUsedFraction =
        if (info.ramTotalBytes > 0) {
            ((info.ramTotalBytes - info.ramAvailableBytes).coerceAtLeast(0L).toFloat() / info.ramTotalBytes)
        } else {
            0f
        }
    val storageUsedFraction =
        if (info.storageTotalBytes > 0) {
            ((info.storageTotalBytes - info.storageAvailableBytes).coerceAtLeast(0L).toFloat() / info.storageTotalBytes)
        } else {
            0f
        }
    val readyCount =
        listOf(info.bluetoothSupported, info.wifiSupported, info.nfcSupported).count { it }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                top = contentInsets.calculateTopPadding() + 8.dp,
                end = 16.dp,
                bottom = contentInsets.calculateBottomPadding() + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            HardwareHero(info = info, readyCount = readyCount)
        }
        item {
            val facts =
                listOf(
                    stringResource(R.string.hardware_manufacturer) to info.manufacturer,
                    stringResource(R.string.hardware_model) to info.model,
                    stringResource(R.string.hardware_brand) to info.brand,
                    stringResource(R.string.hardware_device) to info.device,
                    stringResource(R.string.hardware_board) to info.hardware,
                    stringResource(R.string.hardware_soc) to
                        (info.soc ?: stringResource(R.string.detail_unavailable)),
                    stringResource(R.string.hardware_android) to
                        stringResource(R.string.hardware_android_value, info.androidVersion, info.sdkInt),
                    stringResource(R.string.hardware_sdk) to info.sdkInt.toString(),
                    stringResource(R.string.hardware_security_patch) to
                        (info.securityPatch ?: stringResource(R.string.detail_unavailable)),
                    stringResource(R.string.hardware_abis) to info.abis.joinToString(" · "),
                )
            ExpressiveCard(
                title = stringResource(R.string.hardware_system_title),
                subtitle = stringResource(R.string.hardware_system_subtitle),
                icon = Icons.Outlined.Smartphone,
                tone = ExpressiveIconTone.Primary,
            ) {
                facts.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { (label, value) ->
                            ExpressiveInfoTile(
                                label = label,
                                value = value,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) {
                            Box(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item {
            ExpressiveCard(
                title = stringResource(R.string.hardware_memory_title),
                subtitle = stringResource(R.string.hardware_memory_subtitle),
                icon = Icons.Outlined.Storage,
                tone = ExpressiveIconTone.Tertiary,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpressiveInfoTile(
                        label = stringResource(R.string.hardware_ram),
                        value =
                            Formatter.formatShortFileSize(
                                context,
                                info.ramTotalBytes,
                            ),
                        supporting =
                            stringResource(
                                R.string.hardware_available,
                                Formatter.formatShortFileSize(context, info.ramAvailableBytes),
                            ),
                        modifier = Modifier.weight(1f),
                    )
                    ExpressiveInfoTile(
                        label = stringResource(R.string.hardware_storage),
                        value =
                            Formatter.formatShortFileSize(
                                context,
                                info.storageTotalBytes,
                            ),
                        supporting =
                            stringResource(
                                R.string.hardware_available,
                                Formatter.formatShortFileSize(context, info.storageAvailableBytes),
                            ),
                        modifier = Modifier.weight(1f),
                    )
                }
                UsageBar(
                    label = stringResource(R.string.hardware_ram_used),
                    fraction = ramUsedFraction,
                    color = MaterialTheme.colorScheme.primary,
                )
                UsageBar(
                    label = stringResource(R.string.hardware_storage_used),
                    fraction = storageUsedFraction,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
        item {
            val wirelessFacts =
                listOf(
                    stringResource(R.string.hardware_ble) to info.bluetoothSupported.supportText(),
                    stringResource(R.string.hardware_le_2m) to info.le2mPhy.supportText(),
                    stringResource(R.string.hardware_le_coded) to info.leCodedPhy.supportText(),
                    stringResource(R.string.hardware_le_extended) to info.leExtendedAdvertising.supportText(),
                    stringResource(R.string.hardware_le_audio) to info.leAudio.supportText(),
                    stringResource(R.string.hardware_wifi) to info.wifiSupported.supportText(),
                    stringResource(R.string.hardware_wifi_direct) to info.wifiDirect.supportText(),
                    stringResource(R.string.hardware_wifi_aware) to info.wifiAware.supportText(),
                    stringResource(R.string.hardware_nfc) to info.nfcSupported.supportText(),
                )
            ExpressiveCard(
                title = stringResource(R.string.hardware_wireless_title),
                subtitle = stringResource(R.string.hardware_wireless_subtitle),
                icon = Icons.Outlined.Wifi,
                tone = ExpressiveIconTone.Secondary,
            ) {
                wirelessFacts.chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { (label, value) ->
                            ExpressiveInfoTile(
                                label = label,
                                value = value,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) {
                            Box(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item {
            ExpressiveCard(
                title = stringResource(R.string.hardware_display_title),
                subtitle = stringResource(R.string.hardware_display_subtitle),
                icon = Icons.Outlined.Memory,
                tone = ExpressiveIconTone.Neutral,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpressiveInfoTile(
                        label = stringResource(R.string.hardware_resolution),
                        value =
                            stringResource(
                                R.string.hardware_resolution_value,
                                info.displayWidthPx,
                                info.displayHeightPx,
                            ),
                        modifier = Modifier.weight(1f),
                    )
                    ExpressiveInfoTile(
                        label = stringResource(R.string.hardware_density),
                        value = stringResource(R.string.hardware_density_value, info.densityDpi),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HardwareHero(info: DeviceHardwareInfo, readyCount: Int) {
    val allReady = readyCount == 3
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (allReady) Icons.Outlined.CheckCircle else Icons.Outlined.Bluetooth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text =
                            stringResource(
                                if (allReady) R.string.hardware_ready_title else R.string.hardware_partial_title,
                            ),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.hardware_ready_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveMetricTile(
                    value = info.bluetoothSupported.supportText(),
                    label = stringResource(R.string.hardware_metric_bluetooth),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                ExpressiveMetricTile(
                    value = info.wifiSupported.supportText(),
                    label = stringResource(R.string.hardware_metric_wifi),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                ExpressiveMetricTile(
                    value = info.nfcSupported.supportText(),
                    label = stringResource(R.string.hardware_metric_nfc),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun UsageBar(label: String, fraction: Float, color: androidx.compose.ui.graphics.Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.hardware_percent, (fraction * 100).roundToInt()),
                style = MaterialTheme.typography.labelMedium,
            )
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

@Composable
private fun Boolean?.supportText(): String =
    when (this) {
        true -> stringResource(R.string.hardware_supported)
        false -> stringResource(R.string.hardware_unsupported)
        null -> stringResource(R.string.hardware_unknown)
    }
