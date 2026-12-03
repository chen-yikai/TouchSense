package edu.saihs.touchsense.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private val TouchSenseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Material 3 Expressive theme with the TouchSense teal brand (dynamic color is
 * intentionally off so the logo colors stay).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TouchSenseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalExtendedColors provides if (darkTheme) DarkExtendedColors else LightExtendedColors) {
        MaterialExpressiveTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            motionScheme = MotionScheme.expressive(),
            typography = Typography,
            shapes = TouchSenseShapes,
            content = content,
        )
    }
}

/** Shortcut: `AppTheme.extended.critical` etc. */
object AppTheme {
    val extended: ExtendedColors
        @Composable get() = LocalExtendedColors.current
    val colors
        @Composable get() = MaterialTheme.colorScheme
}
