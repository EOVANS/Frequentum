package com.trilink.app.settings

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import java.util.Locale

/** App language overrides; [tag] is null when following the system locale. */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    SIMPLIFIED_CHINESE("zh-CN"),
    TRADITIONAL_CHINESE("zh-TW"),
    ENGLISH("en"),
    JAPANESE("ja"),
}

internal const val SETTINGS_PREFERENCES = "frequentum.settings"

internal object AppLocale {
    private const val KEY_LANGUAGE = "app_language"

    fun persisted(context: Context): AppLanguage {
        val stored =
            context.getSharedPreferences(SETTINGS_PREFERENCES, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, AppLanguage.SYSTEM.name)
        return AppLanguage.entries.firstOrNull { it.name == stored } ?: AppLanguage.SYSTEM
    }

    fun persist(context: Context, language: AppLanguage) {
        context.getSharedPreferences(SETTINGS_PREFERENCES, Context.MODE_PRIVATE).edit {
            putString(KEY_LANGUAGE, language.name)
        }
    }

    /** API 33+ owns the per-app locale; older releases fall back to the shared preference. */
    fun current(context: Context): AppLanguage =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val tags = context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
            fromTags(tags)
        } else {
            persisted(context)
        }

    /** Applies the choice and recreates the activity on releases without per-app locales. */
    fun apply(activity: Activity, language: AppLanguage) {
        persist(activity, language)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                language.tag?.let(LocaleList::forLanguageTags) ?: LocaleList.getEmptyLocaleList()
        } else {
            activity.recreate()
        }
    }

    /** Wraps the activity base context below API 33; newer systems apply per-app locales natively. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val language = persisted(base)
        val tag = language.tag
        val locales =
            if (tag == null) {
                base.resources.configuration.locales
            } else {
                LocaleList(Locale.forLanguageTag(tag))
            }
        LocaleList.setDefault(locales)
        if (tag == null) return base
        val configuration = Configuration(base.resources.configuration).apply {
            setLocales(locales)
        }
        return base.createConfigurationContext(configuration)
    }

    private fun fromTags(tags: String): AppLanguage {
        if (tags.isBlank()) return AppLanguage.SYSTEM
        val locale = Locale.forLanguageTag(tags.substringBefore(','))
        return when {
            locale.language == "zh" ->
                if (locale.script == "Hant" || locale.country in TRADITIONAL_REGIONS) {
                    AppLanguage.TRADITIONAL_CHINESE
                } else {
                    AppLanguage.SIMPLIFIED_CHINESE
                }
            locale.language == "en" -> AppLanguage.ENGLISH
            locale.language == "ja" -> AppLanguage.JAPANESE
            else -> AppLanguage.SYSTEM
        }
    }

    private val TRADITIONAL_REGIONS = setOf("TW", "HK", "MO")
}
