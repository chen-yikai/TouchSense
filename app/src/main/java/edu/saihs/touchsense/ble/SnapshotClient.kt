package edu.saihs.touchsense.ble

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Fetches thermal frames from the device's HTTP server on the phone's hotspot. */
class SnapshotClient(private val context: Context) {

    sealed interface Result {
        data class Ok(val bytes: ByteArray) : Result
        /** The device no longer has it (rebooted, or more than 8 newer alerts). Don't retry. */
        data object Gone : Result
        /** Network problem: worth retrying later. */
        data object Failed : Result
    }

    fun hasPermission() =
        context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED

    suspend fun snapshot(ip: String, alertId: Long): Result = get("http://$ip/snapshot?id=$alertId")

    suspend fun liveFrame(ip: String): Result = get("http://$ip/frame")

    private suspend fun get(url: String): Result = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 3_000
            conn.readTimeout = 3_000
            when (conn.responseCode) {
                200 -> {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    if (bytes.size == BleProtocol.FRAME_BYTES) Result.Ok(bytes) else Result.Failed
                }
                404 -> Result.Gone
                else -> Result.Failed
            }
        } catch (e: IOException) {
            Log.w("SnapshotClient", "GET $url failed: ${e.message}")
            Result.Failed
        } finally {
            conn.disconnect()
        }
    }
}
