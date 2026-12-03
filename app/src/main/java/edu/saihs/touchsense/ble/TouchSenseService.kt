package edu.saihs.touchsense.ble

import kotlin.math.roundToInt
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import edu.saihs.touchsense.MainActivity
import edu.saihs.touchsense.R
import edu.saihs.touchsense.TouchSenseApp
import edu.saihs.touchsense.model.Alert
import edu.saihs.touchsense.model.Severity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Keeps the BLE link alive while the app is in the background and turns
 * WARNING / CRITICAL alerts into notifications.
 */
class TouchSenseService : LifecycleService() {

    private val repo by lazy { (application as TouchSenseApp).container.repository }
    private val nm by lazy { getSystemService(NotificationManager::class.java) }

    override fun onCreate() {
        super.onCreate()
        createChannels()
        ServiceCompat.startForeground(
            this, ONGOING_ID, ongoing(getString(R.string.notif_connecting)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        repo.start()
        lifecycleScope.launch {
            combine(repo.connection, repo.device, repo.userDisconnected) { c, d, off -> Triple(c, d, off) }.collect { (c, d, off) ->
                if (d == null || off) {   // forgotten or disconnected by the user: nothing to keep alive
                    stopSelf()
                    return@collect
                }
                val text = when (c) {
                    ConnectionState.Connected -> getString(R.string.notif_connected_to, d.name)
                    ConnectionState.Connecting -> getString(R.string.notif_connecting_to, d.name)
                    else -> getString(R.string.notif_waiting_for, d.name)
                }
                nm.notify(ONGOING_ID, ongoing(text))
            }
        }
        lifecycleScope.launch { repo.newAlerts.collect(::notifyAlert) }
    }

    private fun notifyAlert(alert: Alert) {
        if (alert.severity == Severity.CAUTION) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val n = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_touchsense)
            .setContentTitle(getString(R.string.notif_alert_title, getString(alert.severity.labelRes)))
            .setContentText(getString(R.string.notif_alert_text, alert.maxTempC.roundToInt(), getString(alert.side.labelRes)))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
        nm.notify(ALERT_ID_BASE + alert.id.toInt(), n)
    }

    private fun ongoing(text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_LINK)
            .setSmallIcon(R.drawable.ic_stat_touchsense)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openApp())
            .build()

    private fun openApp() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun createChannels() {
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_LINK, getString(R.string.channel_link), NotificationManager.IMPORTANCE_LOW),
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    companion object {
        private const val CHANNEL_LINK = "link"
        private const val CHANNEL_ALERTS = "alerts"
        private const val ONGOING_ID = 1
        private const val ALERT_ID_BASE = 1000

        /** Starts the service if a device is chosen and Bluetooth permission is granted. */
        fun startIfReady(context: Context) {
            val app = context.applicationContext as TouchSenseApp
            val repo = app.container.repository
            if (repo.device.value == null || repo.userDisconnected.value) return
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                PackageManager.PERMISSION_GRANTED
            ) return
            ContextCompat.startForegroundService(context, Intent(context, TouchSenseService::class.java))
        }
    }
}
