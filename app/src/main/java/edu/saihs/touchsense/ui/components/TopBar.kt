package edu.saihs.touchsense.ui.components

import edu.saihs.touchsense.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import edu.saihs.touchsense.ui.theme.AppTheme

/** "● Online" / "● Offline" pill from the Figma frames. */
@Composable
fun OnlineChip(online: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val tone = if (online) AppTheme.extended.online else AppTheme.extended.offline
    val container by animateColorAsState(tone.container, MaterialTheme.motionScheme.defaultEffectsSpec())
    Row(
        modifier
            .clip(CircleShape)
            .background(container)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = stringResource(R.string.cd_show_status), onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(tone.accent))
        Text(
            stringResource(if (online) R.string.status_online else R.string.status_offline),
            style = MaterialTheme.typography.labelMedium,
            color = tone.onContainer,
        )
    }
}

/** Round settings button (top-right); opens the settings menu. */
@Composable
fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.cd_settings), modifier = Modifier.size(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TouchSenseTopBar(
    online: Boolean,
    onAvatarClick: () -> Unit,
    onStatusClick: (() -> Unit)? = null,
    showStatusChip: Boolean = true,
    containerColor: Color = Color.Transparent,
    navigationIcon: @Composable () -> Unit = {},
) {
    CenterAlignedTopAppBar(
        title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                navigationIcon()
                if (showStatusChip) OnlineChip(online, Modifier.padding(start = 12.dp), onStatusClick)
            }
        },
        actions = { SettingsButton(onAvatarClick, Modifier.padding(end = 12.dp)) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
    )
}
