package com.trilink.app.ble

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.trilink.app.R
import com.trilink.app.ui.components.KeyValueRow
import com.trilink.app.ui.components.SectionCard

@Composable
internal fun BatterySection(address: String, read: suspend (String) -> Int?) {
    var request by remember(address) { mutableIntStateOf(0) }
    var loading by remember(address) { mutableStateOf(false) }
    var level by remember(address) { mutableStateOf<Int?>(null) }
    LaunchedEffect(address, request) {
        if (request > 0) {
            loading = true
            level = read(address)
            loading = false
        }
    }
    SectionCard(title = stringResource(R.string.ble_battery_title)) {
        val currentLevel = level
        val text =
            when {
                loading -> stringResource(R.string.ble_battery_reading)
                currentLevel != null -> stringResource(R.string.ble_battery_percent, currentLevel)
                request > 0 -> stringResource(R.string.ble_battery_unknown)
                else -> stringResource(R.string.ble_battery_hint)
            }
        Text(text)
        TextButton(onClick = { request++ }, enabled = !loading) {
            Text(stringResource(R.string.ble_battery_read))
        }
    }
}

/**
 * Resolves the chip platform from the device's advertised original name. Bluetooth never exposes
 * the SoC, so this cross-references the bundled product catalogue instead of guessing.
 */
@Composable
internal fun ChipSpecSection(deviceName: String?) {
    val match = remember(deviceName) { ChipCatalog.match(deviceName) }
    SectionCard(title = stringResource(R.string.ble_chip_title)) {
        if (deviceName.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.ble_chip_unmatched_body, stringResource(R.string.detail_unavailable)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        if (match == null) {
            Text(
                text = stringResource(R.string.ble_chip_unmatched_body, deviceName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }

        val model = match.model
        Text(
            text = stringResource(R.string.ble_chip_matched, "${model.brand} ${model.model}"),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.ble_chip_match_source, deviceName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        KeyValueRow(stringResource(R.string.ble_chip_model), model.chip)
        KeyValueRow(stringResource(R.string.ble_chip_vendor), model.chipVendor)
        KeyValueRow(stringResource(R.string.ble_chip_bluetooth), model.bluetoothVersion)
        KeyValueRow(stringResource(R.string.ble_chip_codecs), model.codecs)
        KeyValueRow(stringResource(R.string.ble_chip_features), model.features)

        match.spec?.let { spec ->
            HorizontalDivider()
            KeyValueRow(stringResource(R.string.ble_chip_positioning), spec.positioning)
            KeyValueRow(stringResource(R.string.ble_chip_cpu), spec.cpu)
            KeyValueRow(stringResource(R.string.ble_chip_platform_codecs), spec.codecs)
            KeyValueRow(stringResource(R.string.ble_chip_anc_ability), spec.anc)
            KeyValueRow(stringResource(R.string.ble_chip_extra), spec.features)
        }

        HorizontalDivider()
        KeyValueRow(stringResource(R.string.ble_chip_source), model.credibility)
        model.source?.let { source ->
            val uriHandler = LocalUriHandler.current
            TextButton(
                onClick = {
                    runCatching { uriHandler.openUri(source) }
                },
            ) {
                Text(stringResource(R.string.ble_chip_open_source))
            }
        }
    }
}
