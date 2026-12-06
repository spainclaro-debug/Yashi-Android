package dev.spainclaro.tanoshi.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

val GlassShape = RoundedCornerShape(26.dp)
val GlassCardShape = RoundedCornerShape(24.dp)
val GlassButtonShape = RoundedCornerShape(18.dp)

@Composable
private fun isDarkTheme(): Boolean =
    MaterialTheme.colorScheme.onSurface.luminance() > 0.5f

/**
 * Clear glass: almost no fill, just a faint neutral tint so the border and
 * content define the surface. Deliberately no white paint and no shadow.
 */
@Composable
fun glassFillColor(selected: Boolean = false): Color {
    val dark = isDarkTheme()
    return when {
        selected && dark -> Color.White.copy(alpha = 0.09f)
        selected -> Color.Black.copy(alpha = 0.055f)
        dark -> Color.White.copy(alpha = 0.045f)
        else -> Color.Black.copy(alpha = 0.028f)
    }
}

@Composable
fun glassBorderColor(selected: Boolean = false): Color {
    val dark = isDarkTheme()
    return when {
        selected && dark -> Color.White.copy(alpha = 0.34f)
        selected -> Color.Black.copy(alpha = 0.22f)
        dark -> Color.White.copy(alpha = 0.18f)
        else -> Color.Black.copy(alpha = 0.12f)
    }
}

@Composable
fun Modifier.glassSurface(
    shape: Shape = GlassCardShape,
    selected: Boolean = false,
): Modifier {
    return this
        .clip(shape)
        .background(glassFillColor(selected))
        .border(1.dp, glassBorderColor(selected), shape)
}

@Composable
fun Modifier.glassButton(
    shape: Shape = GlassButtonShape,
    selected: Boolean = false,
): Modifier {
    return this
        .clip(shape)
        .background(glassFillColor(selected))
        .border(1.dp, glassBorderColor(selected), shape)
}

/** Soft neutral backdrop so the clear glass has something to sit on. */
@Composable
fun ambientBackgroundBrush(mode: ThemeMode): Brush {
    return if (mode.isDark) {
        Brush.linearGradient(
            listOf(
                Color(0xFF0C0F12),
                Color(0xFF1A1F25),
                Color(0xFF111418),
                Color(0xFF0B0D10),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color(0xFFF8FAFC),
                Color(0xFFE9EEF4),
                Color(0xFFF3F6F9),
                Color(0xFFE7EDF3),
            ),
        )
    }
}
