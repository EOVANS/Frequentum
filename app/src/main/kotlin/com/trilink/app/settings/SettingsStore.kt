package com.trilink.app.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
)

/** Small local preference store; no network, no analytics. */
class SettingsStore(
    context: Context,
) {
    private val preferences =
        context.applicationContext.getSharedPreferences("frequentum.settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings =
        AppSettings(
            themeMode =
                runCatching {
                    ThemeMode.valueOf(preferences.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)!!)
                }.getOrDefault(ThemeMode.SYSTEM),
            dynamicColor = preferences.getBoolean(KEY_DYNAMIC, true),
        )

    fun setThemeMode(mode: ThemeMode) {
        preferences.edit { putString(KEY_THEME_MODE, mode.name) }
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setDynamicColor(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_DYNAMIC, enabled) }
        _settings.value = _settings.value.copy(dynamicColor = enabled)
    }

    private companion object {
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC = "dynamic_color"
    }
}
