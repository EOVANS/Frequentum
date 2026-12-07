package com.trilink.app.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trilink.app.R
import com.trilink.app.ui.components.BannerTone
import com.trilink.app.ui.components.EmptyState
import com.trilink.app.ui.components.ExpressiveCard
import com.trilink.app.ui.components.ExpressiveIconTone
import com.trilink.app.ui.components.ExpressiveNavigationRow
import com.trilink.app.ui.components.ExpressiveScreen
import com.trilink.app.ui.components.InlineBanner
import com.trilink.core.HistoryEntry
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onDeviceHardware: () -> Unit,
    onAbout: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showClearConfirm by remember { mutableStateOf(false) }
    var exportResult by remember { mutableStateOf<Boolean?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) {
                viewModel.export(uri, context.contentResolver) { success -> exportResult = success }
            }
        }

    val query = searchQuery.trim()
    val appearanceKeywords =
        listOf(
            stringResource(R.string.settings_appearance),
            stringResource(R.string.settings_appearance_subtitle),
            stringResource(R.string.settings_theme_mode),
            stringResource(R.string.settings_dynamic_color),
            stringResource(R.string.settings_dynamic_color_hint),
            stringResource(R.string.settings_theme_system),
            stringResource(R.string.settings_theme_light),
            stringResource(R.string.settings_theme_dark),
        )
    val hardwareKeywords =
        listOf(
            stringResource(R.string.settings_hardware_title),
            stringResource(R.string.settings_hardware_subtitle),
            stringResource(R.string.hardware_system_title),
            stringResource(R.string.hardware_wireless_title),
        )
    val aboutKeywords =
        listOf(
            stringResource(R.string.settings_about),
            stringResource(R.string.settings_about_subtitle),
            stringResource(R.string.settings_version),
            stringResource(R.string.settings_core_version),
        )
    val historyKeywords =
        listOf(
            stringResource(R.string.settings_history),
            stringResource(R.string.settings_history_subtitle),
            stringResource(R.string.settings_history_clear),
            stringResource(R.string.settings_history_export),
        )
    val favoriteKeywords =
        listOf(
            stringResource(R.string.settings_favorites),
            stringResource(R.string.settings_favorites_subtitle),
        )

    fun matches(keywords: List<String>): Boolean =
        query.isEmpty() || keywords.any { it.contains(query, ignoreCase = true) }

    val showAppearance = matches(appearanceKeywords)
    val showHardware = matches(hardwareKeywords)
    val showAbout = matches(aboutKeywords)
    val showHistory =
        matches(historyKeywords) ||
            state.history.any {
                it.title.contains(query, ignoreCase = true) ||
                    it.subtitle.contains(query, ignoreCase = true)
            }
    val showFavorites =
        state.favorites.isNotEmpty() &&
            (matches(favoriteKeywords) ||
                state.favorites.any { it.title.contains(query, ignoreCase = true) })
    val nothingMatches = !showAppearance && !showHardware && !showAbout && !showHistory && !showFavorites

    ExpressiveScreen(title = stringResource(R.string.settings_title), onBack = onBack) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    top = insets.calculateTopPadding() + 4.dp,
                    end = 16.dp,
                    bottom = insets.calculateBottomPadding() + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.settings_search_hint)) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.settings_search_clear),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors =
                        TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                )
            }

            if (showHardware || showAbout) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (showHardware) {
                            ExpressiveNavigationRow(
                                icon = Icons.Outlined.Memory,
                                title = stringResource(R.string.settings_hardware_title),
                                subtitle = stringResource(R.string.settings_hardware_subtitle),
                                onClick = onDeviceHardware,
                                tone = ExpressiveIconTone.Primary,
                            )
                        }
                        if (showAbout) {
                            ExpressiveNavigationRow(
                                icon = Icons.Outlined.Info,
                                title = stringResource(R.string.settings_about),
                                subtitle = stringResource(R.string.settings_about_subtitle),
                                onClick = onAbout,
                                tone = ExpressiveIconTone.Tertiary,
                            )
                        }
                    }
                }
            }

            if (showAppearance) {
                item {
                    ExpressiveCard(
                        title = stringResource(R.string.settings_appearance),
                        subtitle = stringResource(R.string.settings_appearance_subtitle),
                        icon = Icons.Outlined.Palette,
                        tone = ExpressiveIconTone.Secondary,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_theme_mode),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = settings.themeMode == ThemeMode.SYSTEM,
                                onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                                label = { Text(stringResource(R.string.settings_theme_system)) },
                            )
                            FilterChip(
                                selected = settings.themeMode == ThemeMode.LIGHT,
                                onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                                label = { Text(stringResource(R.string.settings_theme_light)) },
                            )
                            FilterChip(
                                selected = settings.themeMode == ThemeMode.DARK,
                                onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                                label = { Text(stringResource(R.string.settings_theme_dark)) },
                            )
                        }
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_dynamic_color),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = stringResource(R.string.settings_dynamic_color_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.dynamicColor,
                                onCheckedChange = viewModel::setDynamicColor,
                                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                            )
                        }
                    }
                }
            }

            if (showHistory) {
                item {
                    ExpressiveCard(
                        title = stringResource(R.string.settings_history),
                        subtitle = stringResource(R.string.settings_history_subtitle),
                        icon = Icons.Outlined.History,
                        tone = ExpressiveIconTone.Primary,
                    ) {
                        if (state.loading) {
                            Text(
                                text = stringResource(R.string.state_loading),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else if (state.history.isEmpty()) {
                            Text(
                                text = stringResource(R.string.settings_history_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            state.history.take(30).forEach { entry -> HistoryRow(entry) }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { showClearConfirm = true }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.settings_history_clear))
                                }
                                Button(
                                    onClick = {
                                        val stamp =
                                            SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                        exportLauncher.launch("frequentum-export-$stamp.json")
                                    },
                                ) {
                                    Icon(Icons.Outlined.SaveAlt, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.settings_history_export))
                                }
                            }
                        }
                        exportResult?.let { success ->
                            InlineBanner(
                                text =
                                    stringResource(
                                        if (success) {
                                            R.string.settings_export_success
                                        } else {
                                            R.string.settings_export_failure
                                        },
                                    ),
                                tone = if (success) BannerTone.INFO else BannerTone.ERROR,
                            )
                        }
                        state.error?.let { error ->
                            InlineBanner(
                                text = com.trilink.app.error.errorMessage(error),
                                tone = BannerTone.ERROR,
                                actionLabel = stringResource(R.string.action_retry),
                                onAction = viewModel::load,
                            )
                        }
                    }
                }
            }

            if (showFavorites) {
                item {
                    ExpressiveCard(
                        title = stringResource(R.string.settings_favorites),
                        subtitle = stringResource(R.string.settings_favorites_subtitle),
                        icon = Icons.Outlined.Star,
                        tone = ExpressiveIconTone.Neutral,
                    ) {
                        state.favorites.forEach { favorite ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = favorite.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = favorite.kind,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            if (nothingMatches) {
                item {
                    EmptyState(
                        title = stringResource(R.string.settings_search_empty_title),
                        subtitle = stringResource(R.string.settings_search_empty_body),
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.settings_history_clear_title)) },
            text = { Text(stringResource(R.string.settings_history_clear_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        viewModel.clearHistory()
                    },
                ) {
                    Text(stringResource(R.string.settings_history_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.bodyMedium)
            Text(
                entry.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(kindLabel(entry.kind), style = MaterialTheme.typography.labelSmall)
            Text(
                DateFormat
                    .getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(Date(entry.createdAtMs)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun kindLabel(kind: String): String =
    when (kind) {
        "ble" -> stringResource(R.string.tab_bluetooth)
        "wifi" -> stringResource(R.string.tab_wifi)
        "nfc" -> stringResource(R.string.tab_nfc)
        else -> kind
    }
