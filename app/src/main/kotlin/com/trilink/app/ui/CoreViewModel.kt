package com.trilink.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.trilink.app.core.CoreLoader
import com.trilink.app.data.CoreRepository
import com.trilink.app.data.DefaultCoreRepository
import com.trilink.app.error.ErrorMapper
import com.trilink.app.error.TriLinkError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CoreUiState {
    data object Loading : CoreUiState

    data class Ready(
        val version: String,
    ) : CoreUiState

    data class Fatal(
        val error: TriLinkError,
    ) : CoreUiState
}

/** Owns Phase 0 state; FFI access goes through [CoreRepository]. */
class CoreViewModel(
    private val repository: CoreRepository = DefaultCoreRepository(),
) : ViewModel() {
    private val _state = MutableStateFlow<CoreUiState>(CoreUiState.Loading)
    val state = _state.asStateFlow()

    private val _demoError = MutableStateFlow<TriLinkError?>(null)
    val demoError = _demoError.asStateFlow()

    init {
        load()
    }

    fun load() {
        val loadFailure = CoreLoader.failure
        if (loadFailure != null) {
            _state.value = CoreUiState.Fatal(loadFailure)
            return
        }
        viewModelScope.launch {
            _state.value = CoreUiState.Loading
            _state.value =
                runCatching { repository.coreVersion() }
                    .fold(
                        onSuccess = { CoreUiState.Ready(it) },
                        onFailure = { CoreUiState.Fatal(ErrorMapper.from(it)) },
                    )
        }
    }

    fun triggerDemoError() {
        viewModelScope.launch {
            _demoError.value =
                runCatching { repository.demoError() }
                    .exceptionOrNull()
                    ?.let(ErrorMapper::from)
        }
    }
}
