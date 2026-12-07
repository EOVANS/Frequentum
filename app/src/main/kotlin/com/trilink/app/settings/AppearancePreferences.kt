package com.trilink.app.settings

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trilink.app.R
import com.trilink.app.ui.components.ExpressiveLabelChip
import kotlinx.coroutines.launch

private enum class AppearanceSheet { LANGUAGE, THEME }

@Composable
internal fun AppearancePreferences(
    settings: AppSettings,
    onLanguage: (AppLanguage) -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var sheet by rememberSaveable { mutableStateOf<AppearanceSheet?>(null) }
    val languageTitle = stringResource(R.string.settings_language)
    val themeTitle = stringResource(R.string.settings_theme_mode)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppearanceChoiceCard(
            icon = Icons.Outlined.Language,
            title = languageTitle,
            description = stringResource(R.string.settings_language_hint),
            currentValue = languageLabel(settings.language),
            onClick = { sheet = AppearanceSheet.LANGUAGE },
        )
        AppearanceChoiceCard(
            icon = Icons.Outlined.LightMode,
            title = themeTitle,
            description = stringResource(R.string.settings_theme_mode_hint),
            currentValue = themeLabel(settings.themeMode),
            onClick = { sheet = AppearanceSheet.THEME },
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_dynamic_color), style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = stringResource(R.string.settings_dynamic_color_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = settings.dynamicColor,
                onCheckedChange = onDynamicColor,
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
            )
        }
    }

    when (sheet) {
        AppearanceSheet.LANGUAGE -> AppearanceChoiceSheet(
            title = languageTitle,
            options = AppLanguage.entries,
            selected = settings.language,
            label = { languageLabel(it) },
            onDismiss = { sheet = null },
            onSelected = { language ->
                if (language != settings.language) {
                    // A locale change can recreate the activity immediately.
                    sheet = null
                    onLanguage(language)
                    (context as? Activity)?.let { AppLocale.apply(it, language) }
                }
            },
        )
        AppearanceSheet.THEME -> AppearanceChoiceSheet(
            title = themeTitle,
            options = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM),
            selected = settings.themeMode,
            label = { themeLabel(it) },
            onDismiss = { sheet = null },
            onSelected = onThemeMode,
        )
        null -> Unit
    }
}

@Composable
private fun AppearanceChoiceCard(
    icon: ImageVector,
    title: String,
    description: String,
    currentValue: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(26.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExpressiveLabelChip(
                    text = currentValue,
                    containerColor = MaterialTheme.colorScheme.surfaceBright,
                    contentColor = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> AppearanceChoiceSheet(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onDismiss: () -> Unit,
    onSelected: (T) -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    var selecting by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .selectableGroup().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineSmall)
            options.forEach { option ->
                val checked = option == selected
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = if (checked) colors.primaryContainer else colors.surfaceContainerHigh,
                    contentColor = if (checked) colors.onPrimaryContainer else colors.onSurface,
                    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).selectable(
                        selected = checked,
                        enabled = !selecting,
                        role = Role.RadioButton,
                        onClick = choose@{
                            if (selecting) return@choose
                            selecting = true
                            onSelected(option)
                            scope.launch {
                                try {
                                    sheetState.hide()
                                    onDismiss()
                                } finally {
                                    selecting = false
                                }
                            }
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = label(option),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        if (checked) Icon(Icons.Outlined.Check, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun languageLabel(language: AppLanguage): String = stringResource(
    when (language) {
        AppLanguage.SYSTEM -> R.string.settings_language_system
        AppLanguage.SIMPLIFIED_CHINESE -> R.string.language_simplified_chinese
        AppLanguage.TRADITIONAL_CHINESE -> R.string.language_traditional_chinese
        AppLanguage.ENGLISH -> R.string.language_english
        AppLanguage.JAPANESE -> R.string.language_japanese
    },
)

@Composable
private fun themeLabel(theme: ThemeMode): String = stringResource(
    when (theme) {
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
        ThemeMode.SYSTEM -> R.string.settings_theme_system
    },
)
