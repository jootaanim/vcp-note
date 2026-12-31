package com.jootaanim.vcpnote

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** 깔끔한 모던 핀테크 팔레트 (라이트·다크). */
data class FinPalette(
    val dark: Boolean,
    val ground: Color,
    val card: Color,
    val fill: Color,
    val text: Color,
    val sub: Color,
    val muted: Color,
    val line: Color,
    val blue: Color,
    val blueDeep: Color,
    val blueSoft: Color,
    val up: Color,
    val down: Color,
    val green: Color,
    val greenSoft: Color,
    val amberBg: Color,
    val amberBorder: Color,
    val amberText: Color,
)

val LightFinPalette = FinPalette(
    dark = false,
    ground = Color(0xFFF2F4F6),
    card = Color(0xFFFFFFFF),
    fill = Color(0xFFF2F4F6),
    text = Color(0xFF191F28),
    sub = Color(0xFF6B7684),
    muted = Color(0xFF8B95A1),
    line = Color(0xFFE5E8EB),
    blue = Color(0xFF0E8F84),
    blueDeep = Color(0xFF0A6E66),
    blueSoft = Color(0xFFE3F5F1),
    up = Color(0xFFD92D20),
    down = Color(0xFF1D4ED8),
    green = Color(0xFF067647),
    greenSoft = Color(0xFFE3F4EC),
    amberBg = Color(0xFFFFF4E5),
    amberBorder = Color(0xFFF59E0B),
    amberText = Color(0xFFB45309),
)

val DarkFinPalette = FinPalette(
    dark = true,
    ground = Color(0xFF101114),
    card = Color(0xFF1B1D22),
    fill = Color(0xFF262931),
    text = Color(0xFFF4F5F7),
    sub = Color(0xFFB6BAC4),
    muted = Color(0xFF7E8490),
    line = Color(0xFF2B2E35),
    blue = Color(0xFF2BB3A3),
    blueDeep = Color(0xFF7BE0D2),
    blueSoft = Color(0xFF123B36),
    up = Color(0xFFFF6B61),
    down = Color(0xFF6EA8FF),
    green = Color(0xFF3CCB7F),
    greenSoft = Color(0xFF173526),
    amberBg = Color(0xFF3B240C),
    amberBorder = Color(0xFFF59E0B),
    amberText = Color(0xFFFBBF24),
)

val LocalFinPalette = staticCompositionLocalOf { LightFinPalette }

val finColors: FinPalette
    @Composable get() = LocalFinPalette.current

@Composable
fun VcpTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val p = if (dark) DarkFinPalette else LightFinPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.blue,
            onPrimary = Color.White,
            background = p.ground,
            onBackground = p.text,
            surface = p.card,
            onSurface = p.text,
            surfaceVariant = p.fill,
            onSurfaceVariant = p.sub,
            outline = p.line,
            error = p.up,
        )
    } else {
        lightColorScheme(
            primary = p.blue,
            onPrimary = Color.White,
            background = p.ground,
            onBackground = p.text,
            surface = p.card,
            onSurface = p.text,
            surfaceVariant = p.fill,
            onSurfaceVariant = p.sub,
            outline = p.line,
            error = p.up,
        )
    }
    CompositionLocalProvider(LocalFinPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
