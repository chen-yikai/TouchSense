package edu.saihs.touchsense.ui.components

import edu.saihs.touchsense.model.Alert
import edu.saihs.touchsense.model.Severity
import edu.saihs.touchsense.model.Side
import kotlin.math.exp
import kotlin.math.roundToInt

/** Fake data for Compose previews. */
object SampleData {
    private val now = System.currentTimeMillis()
    private const val HOUR = 3_600_000L

    /** 32x24 frame (°C x100) with a warm blob, roughly like the Figma heat-vision card. */
    val frame: ShortArray = ShortArray(32 * 24) { i ->
        val x = i % 32
        val y = i / 32
        val d1 = (x - 9.0) * (x - 9.0) + (y - 10.0) * (y - 10.0)
        val d2 = (x - 16.0) * (x - 16.0) + (y - 6.0) * (y - 6.0)
        val t = 22 + 70 * exp(-d1 / 40.0) + 50 * exp(-d2 / 25.0) - if (x > 22) 6 else 0
        (t * 100).roundToInt().toShort()
    }

    val alerts = listOf(
        Alert(1, Severity.CRITICAL, Side.LEFT, 100f, now - 26 * HOUR, frame),
        Alert(2, Severity.WARNING, Side.RIGHT, 78f, now - 27 * HOUR),
        Alert(3, Severity.CAUTION, Side.BOTH, 56f, now - 28 * HOUR),
        Alert(4, Severity.CAUTION, Side.LEFT, 53f, now - 29 * HOUR),
        Alert(5, Severity.CAUTION, Side.RIGHT, 52f, now - 52 * HOUR),
    )
}
