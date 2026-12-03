package edu.saihs.touchsense.model

import androidx.annotation.StringRes
import edu.saihs.touchsense.R

enum class Severity(val code: Int, @param:StringRes val labelRes: Int) {
    CAUTION(0, R.string.severity_caution),
    WARNING(1, R.string.severity_warning),
    CRITICAL(2, R.string.severity_critical);

    companion object {
        fun fromCode(code: Int): Severity? = entries.firstOrNull { it.code == code }
    }
}

/** Which half of the view (and which motor) an alert came from. Bit 0 = left, bit 1 = right. */
enum class Side(val bits: Int, @param:StringRes val labelRes: Int) {
    LEFT(1, R.string.side_left),
    RIGHT(2, R.string.side_right),
    BOTH(3, R.string.side_both);

    companion object {
        fun fromBits(bits: Int): Side? = entries.firstOrNull { it.bits == (bits and 3) }
    }
}

enum class WifiState { NOT_SET_UP, CREDENTIALS_SAVED, CONNECTING, CONNECTED;
    companion object {
        fun fromCode(code: Int): WifiState = entries.getOrElse(code) { NOT_SET_UP }
    }
}

/** Live device status from the BLE `status` characteristic. */
data class DeviceStatus(
    val batteryPercent: Int?,          // null = unknown / no battery
    val charging: Boolean,
    val sensorOk: Boolean,
    val timeSynced: Boolean,
    val wifiState: WifiState,
    val dutyLeft: Int,                 // 0-255
    val dutyRight: Int,
    val peakLeftC: Float,
    val peakRightC: Float,
    val triggerC: Float,
    val leftMotorEnabled: Boolean,
    val rightMotorEnabled: Boolean,
    val hotLeft: Int,
    val hotRight: Int,
    val warningC: Float,
    val criticalC: Float,
)

/** One alert as shown in the app. */
data class Alert(
    val id: Long,
    val severity: Severity,
    val side: Side,
    val maxTempC: Float,
    val timestampMillis: Long,
    /** 32x24 frame in °C x100, row-major. Null until it has been fetched over Wi-Fi. */
    val snapshot: ShortArray? = null,
) {
    override fun equals(other: Any?): Boolean =
        other is Alert && id == other.id && severity == other.severity && side == other.side &&
            maxTempC == other.maxTempC && timestampMillis == other.timestampMillis &&
            snapshot.contentEquals(other.snapshot)

    override fun hashCode(): Int = id.hashCode()
}
