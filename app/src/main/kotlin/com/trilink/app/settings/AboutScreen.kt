package com.trilink.app.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trilink.app.R
import com.trilink.app.platform.deviceLauncherIconResource
import com.trilink.app.ui.components.ExpressiveCard
import com.trilink.app.ui.components.ExpressiveIconTone
import com.trilink.app.ui.components.ExpressiveInfoRow
import com.trilink.app.ui.components.ExpressiveInfoTile
import com.trilink.app.ui.components.ExpressiveLabelChip
import com.trilink.app.ui.components.ExpressiveScreen
import com.trilink.app.ui.components.ExpressiveSectionHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboutScreen(
    onBack: () -> Unit,
    onDevelopers: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val versionName =
        remember(context) {
            runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull() ?: "—"
        }

    ExpressiveScreen(title = stringResource(R.string.settings_about), onBack = onBack) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    top = insets.calculateTopPadding() + 8.dp,
                    end = 16.dp,
                    bottom = insets.calculateBottomPadding() + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AboutHero(versionName = versionName, onDevelopers = onDevelopers)
            }
            item {
                PrivacyCard()
            }
            item {
                ExpressiveSectionHeader(
                    title = stringResource(R.string.about_section_versions),
                    subtitle = stringResource(R.string.about_section_versions_subtitle),
                )
            }
            item {
                ExpressiveCard(
                    title = stringResource(R.string.about_build_title),
                    icon = Icons.Outlined.Info,
                    tone = ExpressiveIconTone.Primary,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExpressiveInfoTile(
                            label = stringResource(R.string.settings_version),
                            value = versionName,
                            modifier = Modifier.weight(1f),
                        )
                        ExpressiveInfoTile(
                            label = stringResource(R.string.settings_core_version),
                            value = state.coreVersion.ifEmpty { "—" },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            item {
                ExpressiveSectionHeader(
                    title = stringResource(R.string.about_section_tech),
                    subtitle = stringResource(R.string.about_section_tech_subtitle),
                )
            }
            item {
                ExpressiveInfoRow(
                    icon = Icons.Outlined.Layers,
                    title = stringResource(R.string.about_tech_compose_title),
                    subtitle = stringResource(R.string.about_tech_compose_body),
                    tone = ExpressiveIconTone.Primary,
                )
            }
            item {
                ExpressiveInfoRow(
                    icon = Icons.Outlined.Code,
                    title = stringResource(R.string.about_tech_core_title),
                    subtitle = stringResource(R.string.about_tech_core_body),
                    tone = ExpressiveIconTone.Secondary,
                )
            }
            item {
                ExpressiveInfoRow(
                    icon = Icons.Outlined.Navigation,
                    title = stringResource(R.string.about_tech_nav_title),
                    subtitle = stringResource(R.string.about_tech_nav_body),
                    tone = ExpressiveIconTone.Tertiary,
                )
            }
        }
    }
}

@Composable
private fun AboutHero(versionName: String, onDevelopers: () -> Unit) {
    val context = LocalContext.current
    val iconSize = 72.dp
    val iconPixels = with(LocalDensity.current) { iconSize.roundToPx() }
    val iconResource = deviceLauncherIconResource()
    val icon = remember(context, iconResource, iconPixels) {
        requireNotNull(context.getDrawable(iconResource)).toBitmap(iconPixels, iconPixels).asImageBitmap()
    }
    val haptics = LocalHapticFeedback.current
    val developerLabel = stringResource(R.string.developer_title)
    val openDevelopers = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onDevelopers()
    }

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
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    bitmap = icon,
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier
                        .size(iconSize)
                        .pointerInput(haptics, onDevelopers) {
                            detectTapGestures(onLongPress = { openDevelopers() })
                        }
                        .semantics {
                            onLongClick(label = developerLabel) {
                                openDevelopers()
                                true
                            }
                        },
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.about_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ExpressiveLabelChip(
                text = stringResource(R.string.about_version_format, versionName),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                icon = Icons.Outlined.Info,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveLabelChip(
                    text = stringResource(R.string.about_chip_local),
                    icon = Icons.Outlined.Memory,
                )
                ExpressiveLabelChip(
                    text = stringResource(R.string.about_chip_no_internet),
                    icon = Icons.Outlined.WifiOff,
                )
                ExpressiveLabelChip(
                    text = stringResource(R.string.about_chip_material),
                    icon = Icons.Outlined.Palette,
                )
            }
        }
    }
}

@Composable
private fun PrivacyCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(R.string.about_privacy_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                text = stringResource(R.string.settings_privacy_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.86f),
            )
        }
    }
}
