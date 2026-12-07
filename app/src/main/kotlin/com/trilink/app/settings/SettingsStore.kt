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
    val welcomeCompleted: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
)

/** Small local preference store; no network, no analytics. */
class SettingsStore(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val preferences =
        appContext.getSharedPreferences(SETTINGS_PREFERENCES, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings =
        AppSettings(
            themeMode =
                runCatching {
                    ThemeMode.valueOf(preferences.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)!!)
                }.getOrDefault(ThemeMode.SYSTEM),
            dynamicColor = preferences.getBoolean(KEY_DYNAMIC, true),
            welcomeCompleted = preferences.getBoolean(KEY_WELCOME_COMPLETED, false),
            language = AppLocale.current(appContext),
        )

    fun setThemeMode(mode: ThemeMode) {
        preferences.edit { putString(KEY_THEME_MODE, mode.name) }
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    fun setLanguage(language: AppLanguage) {
        AppLocale.persist(appContext, language)
        _settings.value = _settings.value.copy(language = language)
    }

    fun setDynamicColor(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_DYNAMIC, enabled) }
        _settings.value = _settings.value.copy(dynamicColor = enabled)
    }

    fun completeWelcome() {
        preferences.edit { putBoolean(KEY_WELCOME_COMPLETED, true) }
        _settings.value = _settings.value.copy(welcomeCompleted = true)
    }

    private companion object {
        const val KEY_WELCOME_COMPLETED = "welcome_completed"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC = "dynamic_color"
    }
}
