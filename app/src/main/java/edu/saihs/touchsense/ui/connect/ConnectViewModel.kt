package edu.saihs.touchsense.ui.connect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.saihs.touchsense.ble.DeviceRepository
import edu.saihs.touchsense.ble.ScannedDevice
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class ConnectUiState(
    val scanning: Boolean = false,
    val bluetoothOn: Boolean = true,
    val devices: List<ScannedDevice> = emptyList(),
)

class ConnectViewModel(private val repo: DeviceRepository) : ViewModel() {
    private val _state = MutableStateFlow(ConnectUiState())
    val state: StateFlow<ConnectUiState> = _state.asStateFlow()
    private var scanJob: Job? = null

    fun startScan() {
        if (scanJob?.isActive == true) return
        if (!repo.isBluetoothOn) {
            _state.update { it.copy(bluetoothOn = false, scanning = false) }
            return
        }
        _state.update { it.copy(bluetoothOn = true, scanning = true) }
        scanJob = viewModelScope.launch {
            withTimeoutOrNull(SCAN_MS) {
                repo.scan().catch { _state.update { s -> s.copy(scanning = false) } }.collect { d ->
                    _state.update { s ->
                        val others = s.devices.filterNot { it.address == d.address }
                        s.copy(devices = (others + d).sortedByDescending { it.rssi })
                    }
                }
            }
            _state.update { it.copy(scanning = false) }
        }
    }

    fun stopScan() {
        scanJob?.cancel()
        _state.update { it.copy(scanning = false) }
    }

    fun select(device: ScannedDevice) {
        stopScan()
        repo.select(device.address, device.name)
    }

    private companion object {
        const val SCAN_MS = 15_000L
    }
}
