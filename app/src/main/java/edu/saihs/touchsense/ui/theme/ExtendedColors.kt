package edu.saihs.touchsense.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import edu.saihs.touchsense.model.Severity

/** A container color with its content color and an accent (icon badge, label). */
@Immutable
data class ToneColors(val container: Color, val onContainer: Color, val accent: Color)

/** Colors outside the Material scheme: alert severities and the status cards from the Figma frames. */
@Immutable
data class ExtendedColors(
    val critical: ToneColors,
    val warning: ToneColors,
    val caution: ToneColors,
    val bluetooth: ToneColors,
    val wifi: ToneColors,
    val battery: ToneColors,   // container = ring track, accent = ring
    val online: ToneColors,
    val offline: ToneColors,
) {
    fun severity(s: Severity) = when (s) {
        Severity.CRITICAL -> critical
        Severity.WARNING -> warning
        Severity.CAUTION -> caution
    }
}

val LightExtendedColors = ExtendedColors(
    critical = ToneColors(Color(0xFFF8D9D6), Color(0xFF7A1E14), Color(0xFFE98A80)),
    warning = ToneColors(Color(0xFFF9DFC4), Color(0xFF6B3A0A), Color(0xFFE9A866)),
    caution = ToneColors(Color(0xFFFBF0BA), Color(0xFF5E4B00), Color(0xFFE5C94A)),
    bluetooth = ToneColors(Color(0xFFCFF7A2), Color(0xFF1E3A00), Color(0xFF9EE06A)),
    wifi = ToneColors(Color(0xFFC7E2FF), Color(0xFF0A2A4A), Color(0xFF8FC2F5)),
    battery = ToneColors(Color(0xFFEDE3FA), Color(0xFF9F7BD6), Color(0xFFC0A0EE)),
    online = ToneColors(Color(0xFFDDF5E3), Color(0xFF1D5A32), Color(0xFF2E9E57)),
    offline = ToneColors(Color(0xFFECEEED), Color(0xFF4A5250), Color(0xFF9AA3A0)),
)

val DarkExtendedColors = ExtendedColors(
    critical = ToneColors(Color(0xFF5C1A13), Color(0xFFFFDAD5), Color(0xFFE98A80)),
    warning = ToneColors(Color(0xFF55300B), Color(0xFFFFDCC0), Color(0xFFE9A866)),
    caution = ToneColors(Color(0xFF4A3C00), Color(0xFFFBEA9C), Color(0xFFE5C94A)),
    bluetooth = ToneColors(Color(0xFF2B4A0E), Color(0xFFCFF7A2), Color(0xFF6FA83F)),
    wifi = ToneColors(Color(0xFF14365A), Color(0xFFC7E2FF), Color(0xFF4E8BC4)),
    battery = ToneColors(Color(0xFF3A2D52), Color(0xFFD9C2FA), Color(0xFFB08AE8)),
    online = ToneColors(Color(0xFF1B3D26), Color(0xFFB4EBC4), Color(0xFF4CC27A)),
    offline = ToneColors(Color(0xFF2A302F), Color(0xFFC4CCCA), Color(0xFF7A8481)),
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
