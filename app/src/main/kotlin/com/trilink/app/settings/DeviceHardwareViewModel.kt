package com.trilink.app.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trilink.app.error.ErrorMapper
import com.trilink.app.error.TriLinkError
import com.trilink.app.platform.DeviceHardwareInfo
import com.trilink.app.platform.DeviceHardwareReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface DeviceHardwareUiState {
    data object Loading : DeviceHardwareUiState

    data class Ready(val info: DeviceHardwareInfo) : DeviceHardwareUiState

    data class Failed(val error: TriLinkError) : DeviceHardwareUiState
}

internal class DeviceHardwareViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow<DeviceHardwareUiState>(DeviceHardwareUiState.Loading)
    val state: StateFlow<DeviceHardwareUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = DeviceHardwareUiState.Loading
            _state.value =
                runCatching {
                    withContext(Dispatchers.IO) {
                        DeviceHardwareReader(getApplication<Application>()).read()
                    }
                }.fold(
                    onSuccess = { DeviceHardwareUiState.Ready(it) },
                    onFailure = { DeviceHardwareUiState.Failed(ErrorMapper.from(it)) },
                )
        }
    }
}
