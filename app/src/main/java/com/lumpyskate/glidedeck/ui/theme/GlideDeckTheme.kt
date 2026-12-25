package com.lumpyskate.glidedeck.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.lumpyskate.glidedeck.model.BorderStyle
import com.lumpyskate.glidedeck.model.ThemeConfig

data class DeckTokens(
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val accent: Color,
    val text: Color,
    val textMuted: Color,
    val border: Color,
    val keyBorder: Color,
    val keyRadiusDp: Float,
    val keyGlow: Float,
    val hapticsEnabled: Boolean
)

val LocalDeckTokens = staticCompositionLocalOf {
    DeckTokens(
        bg = Color.Black,
        surface = Color(0xFF0E0E11),
        surfaceElevated = Color(0xFF17171C),
        accent = Color(0xFF38BDF8),
        text = Color(0xFFF4F4F6),
        textMuted = Color(0xFF9A9AA4),
        border = Color.White.copy(alpha = 0.08f),
        keyBorder = Color.White.copy(alpha = 0.10f),
        keyRadiusDp = 12f,
        keyGlow = 0.3f,
        hapticsEnabled = true
    )
}

@Composable
fun GlideDeckTheme(
    config: ThemeConfig,
    content: @Composable () -> Unit
) {
    val light = config.isLight
    val bg = config.backgroundColor
    val surface = config.surfaceColor
    val accent = config.accentColor
    val text = if (light) Color(0xFF0F172A) else Color(0xFFF4F4F6)
    val muted = if (light) Color(0xFF475569) else Color(0xFF9A9AA4)
    val elevated = if (light) Color(0xFFE8ECF2) else Color.White.copy(alpha = 0.06f)
    val border = if (light) Color(0xFF0F172A).copy(alpha = 0.10f) else Color.White.copy(alpha = 0.08f)
    val keyBorder = when (config.borderStyle) {
        BorderStyle.NONE -> Color.Transparent
        BorderStyle.ACCENT -> accent.copy(alpha = 0.36f)
        BorderStyle.CRISP -> if (light) Color(0xFF0F172A).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.22f)
        BorderStyle.HAIRLINE -> border
    }

    val tokens = DeckTokens(
        bg = bg,
        surface = surface,
        surfaceElevated = elevated,
        accent = accent,
        text = text,
        textMuted = muted,
        border = border,
        keyBorder = keyBorder,
        keyRadiusDp = config.keyRadiusDp,
        keyGlow = config.keyGlow,
        hapticsEnabled = config.hapticsEnabled
    )

    val colorScheme = if (light) {
        lightColorScheme(primary = accent, background = bg, surface = surface, onBackground = text, onSurface = text)
    } else {
        darkColorScheme(primary = accent, background = bg, surface = surface, onBackground = text, onSurface = text)
    }

    CompositionLocalProvider(LocalDeckTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
