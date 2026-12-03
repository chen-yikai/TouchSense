package edu.saihs.touchsense.ui.home

import edu.saihs.touchsense.ui.components.rememberDateTexts
import edu.saihs.touchsense.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.saihs.touchsense.ble.ConnectionState
import edu.saihs.touchsense.model.Alert
import edu.saihs.touchsense.model.WifiState
import edu.saihs.touchsense.ui.components.shortTimestamp
import edu.saihs.touchsense.ui.theme.AppTheme
import edu.saihs.touchsense.ui.theme.ToneColors
import edu.saihs.touchsense.ui.theme.TouchSenseTheme

/** Lavender battery ring from the Figma Home frame. [percent] null = no battery / unknown. */
@Composable
fun BatteryRing(percent: Int?, modifier: Modifier = Modifier) {
    val tone = AppTheme.extended.battery
    val sweep by animateFloatAsState(
        (percent ?: 0) / 100f,
        MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "battery",
    )
    val description = percent?.let { stringResource(R.string.cd_battery_percent, it) } ?: stringResource(R.string.no_battery)
    Box(
        modifier
            .size(140.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 16.dp.toPx()
            val inset = w / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(tone.container, 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
            if (sweep > 0f) {
                drawArc(tone.accent, -90f, 360f * sweep, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Bolt, null, tint = tone.accent, modifier = Modifier.size(20.dp))
            Text(
                percent?.let { "$it%" } ?: "—",
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp),
                color = tone.onContainer,
            )
            Text(
                stringResource(if (percent != null) R.string.battery_level else R.string.no_battery),
                style = MaterialTheme.typography.labelSmall,
                color = tone.onContainer.copy(alpha = 0.8f),
            )
        }
    }
}

/** Rounded status card with an icon badge (Bluetooth / Wi-Fi). */
@Composable
fun StatusCard(
    icon: ImageVector,
    label: String,
    value: String,
    tone: ToneColors,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val content = @Composable {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(tone.accent),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = tone.onContainer, modifier = Modifier.size(22.dp)) }
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    val shape = MaterialTheme.shapes.large
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = tone.container, contentColor = tone.onContainer, modifier = modifier) { content() }
    } else {
        Surface(shape = shape, color = tone.container, contentColor = tone.onContainer, modifier = modifier) { content() }
    }
}

@Composable
fun BluetoothCard(connection: ConnectionState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ext = AppTheme.extended
    val (icon, value, tone) = when (connection) {
        ConnectionState.Connected -> Triple(Icons.Rounded.Bluetooth, R.string.bt_connected, ext.bluetooth)
        ConnectionState.Connecting -> Triple(Icons.AutoMirrored.Rounded.BluetoothSearching, R.string.bt_searching, ext.offline)
        else -> Triple(Icons.AutoMirrored.Rounded.BluetoothSearching, R.string.bt_tap_to_connect, ext.offline)
    }
    StatusCard(icon, stringResource(R.string.bluetooth), stringResource(value), tone, modifier, onClick)
}

@Composable
fun WifiCard(state: WifiState?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ext = AppTheme.extended
    when (state) {
        WifiState.CONNECTED -> StatusCard(Icons.Rounded.Wifi, stringResource(R.string.wifi_connected_via), stringResource(R.string.wifi_device_hotspot), ext.wifi, modifier, onClick)
        WifiState.CONNECTING -> StatusCard(Icons.Rounded.Wifi, stringResource(R.string.wifi), stringResource(R.string.connecting), ext.wifi, modifier, onClick)
        WifiState.CREDENTIALS_SAVED -> StatusCard(Icons.Rounded.Wifi, stringResource(R.string.wifi_via_hotspot), stringResource(R.string.ready), ext.wifi, modifier, onClick)
        else -> StatusCard(Icons.Rounded.WifiOff, stringResource(R.string.wifi), stringResource(R.string.not_set_up), ext.offline, modifier, onClick)
    }
}

/** Alert row tinted by severity: label, title, time. */
@Composable
fun AlertCard(alert: Alert, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tone = AppTheme.extended.severity(alert.severity)
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = tone.container,
        contentColor = tone.onContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(stringResource(alert.severity.labelRes), style = MaterialTheme.typography.labelSmall, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.alert_high_temp), style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp))
            Spacer(Modifier.height(4.dp))
            Text(
                shortTimestamp(alert.timestampMillis, rememberDateTexts()),
                style = MaterialTheme.typography.bodySmall,
                color = tone.onContainer.copy(alpha = 0.85f),
            )
        }
    }
}

@Preview
@Composable
private fun HeaderPreview() = TouchSenseTheme {
    Surface {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            BatteryRing(75)
            Spacer(Modifier.size(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BluetoothCard(ConnectionState.Connected, {})
                WifiCard(WifiState.CONNECTED, {})
            }
        }
    }
}
