package com.trilink.app.settings

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trilink.app.TriLinkApplication
import com.trilink.app.error.ErrorMapper
import com.trilink.app.error.TriLinkError
import com.trilink.core.FavoriteEntry
import com.trilink.core.HistoryEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.Instant

data class SettingsUiState(
    val coreVersion: String = "",
    val history: List<HistoryEntry> = emptyList(),
    val favorites: List<FavoriteEntry> = emptyList(),
    val loading: Boolean = true,
    val error: TriLinkError? = null,
)

class SettingsViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val container = (application as TriLinkApplication).container
    private val core = container.core
    private val app = application

    val settings: StateFlow<AppSettings> = container.settings.settings

    private val _state = MutableStateFlow(SettingsUiState())
    val state = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    val version = core.coreVersion()
                    val history = core.listHistory(200)
                    val favorites = core.listFavorites()
                    Triple(version, history, favorites)
                }
            }.onSuccess { (version, history, favorites) ->
                _state.update {
                    it.copy(
                        coreVersion = version,
                        history = history,
                        favorites = favorites,
                        loading = false,
                    )
                }
            }.onFailure { throwable ->
                _state.update {
                    it.copy(loading = false, error = ErrorMapper.from(throwable))
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) = container.settings.setThemeMode(mode)

    fun setLanguage(language: AppLanguage) = container.settings.setLanguage(language)

    fun setDynamicColor(enabled: Boolean) = container.settings.setDynamicColor(enabled)

    fun clearHistory() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { core.clearHistory() }
            }.onSuccess {
                _state.update { it.copy(history = emptyList()) }
            }.onFailure { throwable ->
                _state.update { it.copy(error = ErrorMapper.from(throwable)) }
            }
        }
    }

    fun export(
        uri: Uri,
        resolver: ContentResolver,
        onResult: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            val success =
                runCatching {
                    withContext(Dispatchers.IO) {
                        val history = core.listHistory(200)
                        val favorites = core.listFavorites()
                        val version =
                            runCatching {
                                app.packageManager.getPackageInfo(app.packageName, 0).versionName
                            }.getOrNull() ?: ""
                        val root =
                            buildJsonObject {
                                put("app", "Frequentum")
                                put("versionName", version)
                                put("coreVersion", core.coreVersion())
                                put("exportedAt", Instant.now().toString())
                                putJsonArray("history") {
                                    history.forEach { entry ->
                                        addJsonObject {
                                            put("kind", entry.kind)
                                            put("title", entry.title)
                                            put("subtitle", entry.subtitle)
                                            put("createdAtMs", entry.createdAtMs)
                                        }
                                    }
                                }
                                putJsonArray("favorites") {
                                    favorites.forEach { entry ->
                                        addJsonObject {
                                            put("kind", entry.kind)
                                            put("itemKey", entry.itemKey)
                                            put("title", entry.title)
                                        }
                                    }
                                }
                            }
                        val text = Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), root)
                        resolver.openOutputStream(uri)?.use { stream ->
                            stream.write(text.toByteArray())
                        } ?: error("cannot open output stream")
                    }
                }.isSuccess
            onResult(success)
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}
