package edu.saihs.touchsense.ble

import edu.saihs.touchsense.model.Severity
import edu.saihs.touchsense.model.Side
import edu.saihs.touchsense.model.WifiState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Byte fixtures follow firmware/TouchSense/protocol.h (little-endian, packed). */
class BleProtocolTest {

    private fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    @Test
    fun parsesStatus() {
        val raw = bytes(
            2,            // version
            75,           // battery
            0x04 or 0x08, // sensor ok, time synced
            3,            // wifi connected
            200, 0,       // dutyL, dutyR
            0x10, 0x27,   // peakL 100.00
            0xC4, 0x09,   // peakR 25.00
            0x88, 0x13,   // trigger 50.00
            0x02,         // right motor enabled only
            0x2A, 0x00,   // hotL 42
            0x00, 0x00,   // hotR 0
            0x58, 0x1B,   // warning 70.00
            0x28, 0x23,   // critical 90.00
        )
        val s = BleProtocol.parseStatus(raw)!!
        assertEquals(75, s.batteryPercent)
        assertTrue(s.sensorOk)
        assertTrue(s.timeSynced)
        assertEquals(WifiState.CONNECTED, s.wifiState)
        assertEquals(200, s.dutyLeft)
        assertEquals(100f, s.peakLeftC, 0.001f)
        assertEquals(25f, s.peakRightC, 0.001f)
        assertEquals(50f, s.triggerC, 0.001f)
        assertFalse(s.leftMotorEnabled)
        assertTrue(s.rightMotorEnabled)
        assertEquals(42, s.hotLeft)
        assertEquals(70f, s.warningC, 0.001f)
        assertEquals(90f, s.criticalC, 0.001f)
    }

    @Test
    fun noBatteryFlagGivesNullPercent() {
        val raw = bytes(2, 0xFF, 0x01, 0, 0, 0, 0, 0, 0, 0, 0x88, 0x13, 3, 0, 0, 0, 0, 0x58, 0x1B, 0x28, 0x23)
        assertNull(BleProtocol.parseStatus(raw)!!.batteryPercent)
    }

    @Test
    fun rejectsShortOrWrongVersion() {
        assertNull(BleProtocol.parseStatus(ByteArray(5)))
        assertNull(BleProtocol.parseStatus(ByteArray(21).also { it[0] = 9 }))
        assertNull(BleProtocol.parseStatus(ByteArray(17).also { it[0] = 2 }))   // v1-sized packet
    }

    @Test
    fun parsesAlert() {
        val raw = bytes(
            2, 2, 1, 0,                 // version, critical, left, reserved
            7, 0, 0, 0,                 // id 7
            0x10, 0x27,                 // 100.00 °C
            0, 0,
            0x00, 0x5E, 0xD0, 0x69,     // epoch 0x69D05E00
            0xE8, 0x03, 0, 0,           // uptime 1000
        )
        val a = BleProtocol.parseAlert(raw)!!
        assertEquals(7L, a.alertId)
        assertEquals(Severity.CRITICAL, a.severity)
        assertEquals(Side.LEFT, a.side)
        assertEquals(100f, a.maxTempC, 0.001f)
        assertEquals(0x69D05E00L, a.epochSec)
        assertEquals(1000L, a.uptimeMs)
    }

    @Test
    fun placeholderAlertIsIgnored() {
        val raw = ByteArray(20).also { it[0] = 2; it[1] = 0xFF.toByte() }
        assertNull(BleProtocol.parseAlert(raw))
    }

    @Test
    fun encodesCommands() {
        assertArrayEquals(bytes(0x01, 0x88, 0x13), BleProtocol.setTrigger(50f))
        assertArrayEquals(bytes(0x01, 0x98, 0x3A), BleProtocol.setTrigger(500f)) // clamped to 150 °C
        assertArrayEquals(bytes(0x02, 1, 0), BleProtocol.setMotor(Side.RIGHT, false))
        assertArrayEquals(bytes(0x03, 2, 'h'.code, 'i'.code, 3, 'a'.code, 'b'.code, 'c'.code), BleProtocol.setWifi("hi", "abc"))
        assertArrayEquals(bytes(0x05, 0x00, 0x5E, 0xD0, 0x69), BleProtocol.timeSync(0x69D05E00L))
        assertArrayEquals(bytes(0x07, 0x88, 0x13, 0x58, 0x1B, 0x28, 0x23), BleProtocol.setLevels(50f, 70f, 90f))
    }

    @Test
    fun parsesInfoWithIpAndSsidLast() {
        val i = BleProtocol.parseInfo("fw=1.0.0;proto=2;w=32;h=24;sensor=MLX90640;ip=10.46.247.28;ssid=Pixel;Hot=spot".toByteArray())
        assertEquals("1.0.0", i.firmware)
        assertEquals("10.46.247.28", i.ip)
        assertEquals("Pixel;Hot=spot", i.savedSsid)
        val empty = BleProtocol.parseInfo("fw=1.0.0;ip=;ssid=".toByteArray())
        assertNull(empty.ip)
        assertNull(empty.savedSsid)
    }
}
