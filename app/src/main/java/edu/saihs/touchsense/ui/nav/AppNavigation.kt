package edu.saihs.touchsense.ui.nav

import edu.saihs.touchsense.R
import androidx.compose.ui.res.stringResource
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import edu.saihs.touchsense.TouchSenseApp
import edu.saihs.touchsense.ble.ConnectionState
import edu.saihs.touchsense.ble.DeviceRepository
import edu.saihs.touchsense.ble.TouchSenseService
import edu.saihs.touchsense.model.WifiState
import edu.saihs.touchsense.ui.connect.ConnectScreen
import edu.saihs.touchsense.ui.connect.ConnectViewModel
import edu.saihs.touchsense.ui.detail.AlertDetailScreen
import edu.saihs.touchsense.ui.home.HomeScreen
import edu.saihs.touchsense.ui.home.HomeViewModel
import edu.saihs.touchsense.ui.settings.AlertLevelsSheet
import edu.saihs.touchsense.ui.settings.DeviceInfoSheet
import edu.saihs.touchsense.ui.settings.LanguageSheet
import edu.saihs.touchsense.ui.settings.SettingsMenuSheet
import edu.saihs.touchsense.ui.settings.SettingsSheet
import edu.saihs.touchsense.ui.settings.StatusSheet
import edu.saihs.touchsense.ui.settings.VibrationSheet
import edu.saihs.touchsense.ui.settings.WifiSheet
import edu.saihs.touchsense.ui.settings.DeviceViewModel
import kotlinx.serialization.Serializable

@Serializable data object ConnectRoute : NavKey
@Serializable data object HomeRoute : NavKey
@Serializable data class AlertDetailRoute(val alertId: Long) : NavKey

@Composable
private fun repository(): DeviceRepository =
    (LocalContext.current.applicationContext as TouchSenseApp).container.repository

@Composable
private inline fun <reified VM : androidx.lifecycle.ViewModel> repoViewModel(
    crossinline create: (DeviceRepository) -> VM,
): VM {
    val repo = repository()
    return viewModel(factory = viewModelFactory { initializer { create(repo) } })
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val deviceVm = repoViewModel { DeviceViewModel(it) }
    val device by deviceVm.device.collectAsStateWithLifecycle()
    val connection by deviceVm.connection.collectAsStateWithLifecycle()
    val status by deviceVm.status.collectAsStateWithLifecycle()
    val info by deviceVm.info.collectAsStateWithLifecycle()
    val userDisconnected by deviceVm.userDisconnected.collectAsStateWithLifecycle()
    val online = connection == ConnectionState.Connected

    val backStack = rememberNavBackStack(if (device == null) ConnectRoute else HomeRoute)
    var sheet by remember { mutableStateOf<SettingsSheet?>(null) }
    val snackbar = remember { SnackbarHostState() }

    // Choosing / forgetting a device swaps the whole flow.
    LaunchedEffect(device == null) {
        val root = if (device == null) ConnectRoute else HomeRoute
        if (backStack.firstOrNull() != root) {
            backStack.clear()
            backStack.add(root)
        }
        if (device != null) TouchSenseService.startIfReady(context)
        else sheet = null
    }
    // Snapshots come over Wi-Fi: once the device is on the hotspot, make sure we may reach it.
    val localNetLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) deviceVm.retrySnapshots()
    }
    val wifiUp = status?.wifiState == WifiState.CONNECTED
    LaunchedEffect(wifiUp) {
        if (wifiUp && context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            localNetLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }

    // Background service follows the user's Connect / Disconnect choice.
    LaunchedEffect(userDisconnected) { if (!userDisconnected) TouchSenseService.startIfReady(context) }
    val resources = LocalResources.current
    LaunchedEffect(Unit) { deviceVm.messages.collect { snackbar.showSnackbar(resources.getString(it)) } }
    LaunchedEffect(Unit) {
        deviceVm.undoable.collect { u ->
            val r = snackbar.showSnackbar(resources.getString(u.message), actionLabel = resources.getString(R.string.undo), duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) u.undo()
        }
    }
    var confirmClearAll by remember { mutableStateOf(false) }
    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text(stringResource(R.string.clear_all_title)) },
            text = { Text(stringResource(R.string.clear_all_body)) },
            confirmButton = {
                TextButton(onClick = { confirmClearAll = false; deviceVm.clearHistory() }) { Text(stringResource(R.string.clear_all)) }
            },
            dismissButton = { TextButton(onClick = { confirmClearAll = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    Box(Modifier.fillMaxSize()) {
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<ConnectRoute> {
                    val vm = repoViewModel { ConnectViewModel(it) }
                    val state by vm.state.collectAsStateWithLifecycle()
                    ConnectScreen(state, vm::startScan, vm::stopScan, vm::select)
                }
                entry<HomeRoute> {
                    val vm = repoViewModel { HomeViewModel(it) }
                    val state by vm.state.collectAsStateWithLifecycle()
                    HomeScreen(
                        state = state,
                        onAlertClick = { backStack.add(AlertDetailRoute(it.id)) },
                        onOpenSettings = { sheet = SettingsSheet.MENU },
                        onWifiClick = { sheet = SettingsSheet.WIFI },
                        onBluetoothClick = { if (!online) vm.reconnect(); sheet = SettingsSheet.DEVICE },
                        onStatusClick = { sheet = SettingsSheet.STATUS },
                        onDeleteAlert = { deviceVm.deleteAlert(it.id) },
                    )
                }
                entry<AlertDetailRoute> { key ->
                    val repo = repository()
                    val alert by remember(key.alertId) { repo.alert(key.alertId) }.collectAsStateWithLifecycle(null)
                    AlertDetailScreen(
                        alert,
                        onBack = { backStack.removeLastOrNull() },
                        onDelete = {
                            backStack.removeLastOrNull()
                            deviceVm.deleteAlert(key.alertId)
                        },
                    )
                }
            },
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    val close = { sheet = null }
    when (sheet) {
        SettingsSheet.MENU -> SettingsMenuSheet(device, connection, status, onOpen = { sheet = it }, onDismiss = close)
        SettingsSheet.STATUS -> StatusSheet(
            device, connection, status, info, userDisconnected, onOpen = { sheet = it }, onDismiss = close,
        )
        SettingsSheet.LEVELS -> AlertLevelsSheet(connection, status, deviceVm::setLevels, onDismiss = close)
        SettingsSheet.VIBRATION -> VibrationSheet(
            connection, status, deviceVm::setMotor, deviceVm::selfTest,
            onOpenLevels = { sheet = SettingsSheet.LEVELS }, onDismiss = close,
        )
        SettingsSheet.WIFI -> WifiSheet(
            connection, status, info?.savedSsid, deviceVm::setWifi, deviceVm::clearWifi, onDismiss = close,
        )
        SettingsSheet.DEVICE -> DeviceInfoSheet(
            device, connection, status,
            onConnect = deviceVm::connect,
            onDisconnect = deviceVm::disconnect,
            onClearHistory = { sheet = null; confirmClearAll = true },
            onForget = deviceVm::forget,
            onDismiss = close,
        )
        SettingsSheet.LANGUAGE -> LanguageSheet(onDismiss = close)
        null -> Unit
    }
}
