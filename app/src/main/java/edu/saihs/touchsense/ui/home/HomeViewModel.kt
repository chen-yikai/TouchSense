package edu.saihs.touchsense.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.saihs.touchsense.ble.ConnectionState
import edu.saihs.touchsense.ble.DeviceRepository
import edu.saihs.touchsense.model.DeviceStatus
import edu.saihs.touchsense.ui.components.AlertSection
import edu.saihs.touchsense.ui.components.groupByDay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val connection: ConnectionState = ConnectionState.Disconnected,
    val status: DeviceStatus? = null,
    val sections: List<AlertSection> = emptyList(),
    val loaded: Boolean = false,
)

class HomeViewModel(private val repo: DeviceRepository) : ViewModel() {
    val state: StateFlow<HomeUiState> =
        combine(repo.connection, repo.status, repo.alerts) { c, s, alerts ->
            HomeUiState(c, s, groupByDay(alerts), loaded = true)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun reconnect() = repo.connect()
}
