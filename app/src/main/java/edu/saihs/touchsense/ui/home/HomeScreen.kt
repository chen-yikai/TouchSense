package edu.saihs.touchsense.ui.home

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import java.time.LocalDate
import edu.saihs.touchsense.ui.components.dayLabel
import edu.saihs.touchsense.ui.components.rememberDateTexts
import edu.saihs.touchsense.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import edu.saihs.touchsense.ble.ConnectionState
import edu.saihs.touchsense.model.Alert
import edu.saihs.touchsense.model.DeviceStatus
import edu.saihs.touchsense.model.WifiState
import edu.saihs.touchsense.ui.components.SampleData
import edu.saihs.touchsense.ui.components.TouchSenseTopBar
import edu.saihs.touchsense.ui.components.groupByDay
import edu.saihs.touchsense.ui.theme.TouchSenseTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onAlertClick: (Alert) -> Unit,
    onOpenSettings: () -> Unit,
    onWifiClick: () -> Unit,
    onBluetoothClick: () -> Unit,
    onStatusClick: () -> Unit = {},
    onDeleteAlert: (Alert) -> Unit = {},
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            TouchSenseTopBar(online = state.connection == ConnectionState.Connected, onAvatarClick = onOpenSettings, onStatusClick = onStatusClick)
        },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding()).fillMaxSize()) {
            // Header: battery ring + Bluetooth / Wi-Fi cards
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BatteryRing(state.status?.batteryPercent)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BluetoothCard(state.connection, onBluetoothClick, Modifier.fillMaxWidth())
                    WifiCard(state.status?.wifiState, onWifiClick, Modifier.fillMaxWidth())
                }
            }

            // Alert history on a rounded sheet
            Surface(
                Modifier.fillMaxSize().padding(top = 12.dp),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                val dateTexts = rememberDateTexts()
                if (state.loaded && state.sections.isEmpty()) {
                    EmptyAlerts()
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp, end = 16.dp, top = 0.dp,
                            bottom = padding.calculateBottomPadding() + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        state.sections.forEach { section ->
                            stickyHeader(key = "h-${section.date}") {
                                val bg = MaterialTheme.colorScheme.surface
                                Text(
                                    dayLabel(section.date, LocalDate.now(), dateTexts),
                                    style = MaterialTheme.typography.headlineSmall,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        // Solid behind the text, then fades out over the cards scrolling underneath.
                                        .drawBehind {
                                            val fade = 24.dp.toPx()
                                            drawRect(
                                                Brush.verticalGradient(
                                                    0f to bg,
                                                    size.height / (size.height + fade) to bg,
                                                    1f to bg.copy(alpha = 0f),
                                                    endY = size.height + fade,
                                                ),
                                                topLeft = Offset(-16.dp.toPx(), 0f),
                                                size = Size(size.width + 32.dp.toPx(), size.height + fade),
                                            )
                                        }
                                        .padding(top = 20.dp, bottom = 4.dp, start = 4.dp),
                                )
                            }
                            items(section.alerts, key = { it.id }) { alert ->
                                SwipeToDelete(onDelete = { onDeleteAlert(alert) }, modifier = Modifier.animateItem()) {
                                    AlertCard(alert, { onAlertClick(alert) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Swipe end-to-start reveals a delete background and removes the item. */
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() },
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Rounded.Delete, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) { content() }
}

@Composable
private fun EmptyAlerts() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Rounded.NotificationsNone, null,
                Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.no_alerts_yet), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.no_alerts_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private val previewStatus = DeviceStatus(
    batteryPercent = 75, charging = false, sensorOk = true, timeSynced = true,
    wifiState = WifiState.CONNECTED, dutyLeft = 0, dutyRight = 0, peakLeftC = 30f, peakRightC = 28f,
    triggerC = 50f, leftMotorEnabled = true, rightMotorEnabled = true, hotLeft = 0, hotRight = 0,
    warningC = 70f, criticalC = 90f,
)

@Preview(showSystemUi = true)
@Composable
private fun HomePreview() = TouchSenseTheme {
    HomeScreen(
        HomeUiState(ConnectionState.Connected, previewStatus, groupByDay(SampleData.alerts), loaded = true),
        {}, {}, {}, {},
    )
}

@Preview(showSystemUi = true)
@Composable
private fun HomeEmptyPreview() = TouchSenseTheme(darkTheme = true) {
    HomeScreen(HomeUiState(ConnectionState.Connecting, null, emptyList(), loaded = true), {}, {}, {}, {})
}
