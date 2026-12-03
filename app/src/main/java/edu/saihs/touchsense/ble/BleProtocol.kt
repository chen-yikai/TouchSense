package edu.saihs.touchsense.ble

import edu.saihs.touchsense.model.DeviceStatus
import edu.saihs.touchsense.model.Severity
import edu.saihs.touchsense.model.Side
import edu.saihs.touchsense.model.WifiState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/**
 * BLE wire format. Keep in sync with docs/protocol.md and firmware/TouchSense/protocol.h.
 * Little-endian; temperatures are °C x100 as int16.
 */
object BleProtocol {
    const val VERSION = 2

    val SERVICE: UUID = UUID.fromString("6e7a0001-5c3b-4d9e-8f2a-1b7c0d9e4a10")
    val STATUS: UUID = UUID.fromString("6e7a0002-5c3b-4d9e-8f2a-1b7c0d9e4a10")
    val ALERT: UUID = UUID.fromString("6e7a0003-5c3b-4d9e-8f2a-1b7c0d9e4a10")
    val CONTROL: UUID = UUID.fromString("6e7a0004-5c3b-4d9e-8f2a-1b7c0d9e4a10")
    val INFO: UUID = UUID.fromString("6e7a0005-5c3b-4d9e-8f2a-1b7c0d9e4a10")
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val MTU = 247
    const val STATUS_SIZE = 21
    const val ALERT_SIZE = 20
    const val TRIGGER_MIN_C = 25f
    const val TRIGGER_MAX_C = 150f
    const val LEVEL_MAX_C = 250f
    const val FRAME_BYTES = 32 * 24 * 2

    private const val FLAG_NO_BATTERY = 0x01
    private const val FLAG_CHARGING = 0x02
    private const val FLAG_SENSOR_OK = 0x04
    private const val FLAG_TIME_SYNCED = 0x08

    private const val OP_SET_TRIGGER: Byte = 0x01
    private const val OP_SET_MOTOR: Byte = 0x02
    private const val OP_SET_WIFI: Byte = 0x03
    private const val OP_SELF_TEST: Byte = 0x04
    private const val OP_TIME_SYNC: Byte = 0x05
    private const val OP_CLEAR_WIFI: Byte = 0x06
    private const val OP_SET_LEVELS: Byte = 0x07

    /** Raw `alert` packet. */
    data class AlertPacket(
        val alertId: Long,
        val severity: Severity,
        val side: Side,
        val maxTempC: Float,
        val epochSec: Long,     // 0 if the device clock is not synced
        val uptimeMs: Long,
    )

    private fun le(bytes: ByteArray) = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    private fun ByteBuffer.u8() = get().toInt() and 0xFF
    private fun ByteBuffer.u16() = short.toInt() and 0xFFFF
    private fun ByteBuffer.i16c() = short / 100f
    private fun ByteBuffer.u32() = int.toLong() and 0xFFFFFFFFL

    fun parseStatus(bytes: ByteArray): DeviceStatus? {
        if (bytes.size < STATUS_SIZE) return null
        val b = le(bytes)
        if (b.u8() != VERSION) return null
        val battery = b.u8()
        val flags = b.u8()
        val wifi = b.u8()
        val dutyL = b.u8()
        val dutyR = b.u8()
        val peakL = b.i16c()
        val peakR = b.i16c()
        val trigger = b.i16c()
        val enabled = b.u8()
        val hotL = b.u16()
        val hotR = b.u16()
        val warning = b.i16c()
        val critical = b.i16c()
        return DeviceStatus(
            batteryPercent = if (flags and FLAG_NO_BATTERY != 0 || battery > 100) null else battery,
            charging = flags and FLAG_CHARGING != 0,
            sensorOk = flags and FLAG_SENSOR_OK != 0,
            timeSynced = flags and FLAG_TIME_SYNCED != 0,
            wifiState = WifiState.fromCode(wifi),
            dutyLeft = dutyL,
            dutyRight = dutyR,
            peakLeftC = peakL,
            peakRightC = peakR,
            triggerC = trigger,
            leftMotorEnabled = enabled and 1 != 0,
            rightMotorEnabled = enabled and 2 != 0,
            hotLeft = hotL,
            hotRight = hotR,
            warningC = warning,
            criticalC = critical,
        )
    }

    /** Returns null for malformed packets and for the "no alert yet" placeholder. */
    fun parseAlert(bytes: ByteArray): AlertPacket? {
        if (bytes.size < ALERT_SIZE) return null
        val b = le(bytes)
        if (b.u8() != VERSION) return null
        val severity = Severity.fromCode(b.u8()) ?: return null
        val side = Side.fromBits(b.u8()) ?: return null
        b.u8() // reserved
        val id = b.u32()
        val maxTemp = b.i16c()
        b.u16() // reserved
        val epoch = b.u32()
        val uptime = b.u32()
        return AlertPacket(id, severity, side, maxTemp, epoch, uptime)
    }

    /** Parsed `info` text. */
    data class DeviceInfo(val firmware: String?, val savedSsid: String?, val ip: String? = null)

    /** "fw=1.0.0;proto=1;...;ssid=<name>" — ssid is last and may contain ';'. */
    fun parseInfo(bytes: ByteArray): DeviceInfo {
        val text = bytes.toString(Charsets.UTF_8)
        val ssidIdx = text.indexOf("ssid=")
        val ssid = if (ssidIdx >= 0) text.substring(ssidIdx + 5).ifEmpty { null } else null
        val head = if (ssidIdx >= 0) text.substring(0, ssidIdx) else text
        val fields = head.split(';').mapNotNull { kv -> kv.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
        return DeviceInfo(fields["fw"], ssid, fields["ip"]?.ifEmpty { null })
    }

    fun setTrigger(celsius: Float): ByteArray {
        val centi = (celsius.coerceIn(TRIGGER_MIN_C, TRIGGER_MAX_C) * 100).toInt()
        return le(ByteArray(3)).put(OP_SET_TRIGGER).putShort(centi.toShort()).array()
    }

    /** Caution (= vibration trigger), warning and critical temperatures in °C. */
    fun setLevels(cautionC: Float, warningC: Float, criticalC: Float): ByteArray {
        fun c(v: Float) = (v * 100).toInt().toShort()
        return le(ByteArray(7)).put(OP_SET_LEVELS)
            .putShort(c(cautionC.coerceIn(TRIGGER_MIN_C, TRIGGER_MAX_C)))
            .putShort(c(warningC.coerceIn(TRIGGER_MIN_C, LEVEL_MAX_C)))
            .putShort(c(criticalC.coerceIn(TRIGGER_MIN_C, LEVEL_MAX_C)))
            .array()
    }

    fun setMotor(side: Side, enabled: Boolean): ByteArray {
        require(side != Side.BOTH) { "one motor at a time" }
        return byteArrayOf(OP_SET_MOTOR, if (side == Side.LEFT) 0 else 1, if (enabled) 1 else 0)
    }

    fun setWifi(ssid: String, password: String): ByteArray {
        val s = ssid.toByteArray(Charsets.UTF_8)
        val p = password.toByteArray(Charsets.UTF_8)
        require(s.size in 1..32) { "SSID must be 1-32 bytes" }
        require(p.size <= 63) { "Password must be at most 63 bytes" }
        return byteArrayOf(OP_SET_WIFI, s.size.toByte()) + s + byteArrayOf(p.size.toByte()) + p
    }

    fun selfTest(): ByteArray = byteArrayOf(OP_SELF_TEST)

    fun clearWifi(): ByteArray = byteArrayOf(OP_CLEAR_WIFI)

    fun timeSync(epochSec: Long): ByteArray =
        le(ByteArray(5)).put(OP_TIME_SYNC).putInt(epochSec.toInt()).array()
}
