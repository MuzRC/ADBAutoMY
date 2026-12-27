package com.muzrc.adbautomy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AdbPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val cardBg: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val accent: Color,
    val accentSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val successSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val devGuard: Color,
    val devGuardSoft: Color,
    val codeBoxBg: Color,
    val divider: Color
)

private val CyberSapphirePalette = AdbPalette(
    isDark = true,
    bgTop = Color(0xFF060B18),
    bgBottom = Color(0xFF0C1830),
    cardBg = Color(0xFF0F1B33),
    cardElevated = Color(0xFF152442),
    cardBorder = Color(0x3D38BDF8),
    accent = Color(0xFF38BDF8),
    accentSoft = Color(0x2438BDF8),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFFCBD5E1),
    textMuted = Color(0xFF8FA3BF),
    success = Color(0xFF34D399),
    successSoft = Color(0x2434D399),
    warn = Color(0xFFFBBF24),
    warnSoft = Color(0x24FBBF24),
    danger = Color(0xFFFB7185),
    dangerSoft = Color(0x24FB7185),
    devGuard = Color(0xFFC084FC),
    devGuardSoft = Color(0x26C084FC),
    codeBoxBg = Color(0xFF081020),
    divider = Color(0x2494A3B8)
)

private val SoftDayPalette = AdbPalette(
    isDark = false,
    bgTop = Color(0xFFF1F5F9),
    bgBottom = Color(0xFFE2E8F0),
    cardBg = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFF8FAFC),
    cardBorder = Color(0xFFCBD5E1),
    accent = Color(0xFF0284C7),
    accentSoft = Color(0x1A0284C7),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF64748B),
    success = Color(0xFF059669),
    successSoft = Color(0x1A059669),
    warn = Color(0xFFD97706),
    warnSoft = Color(0x1AD97706),
    danger = Color(0xFFE11D48),
    dangerSoft = Color(0x1AE11D48),
    devGuard = Color(0xFF7C3AED),
    devGuardSoft = Color(0x1A7C3AED),
    codeBoxBg = Color(0xFFF1F5F9),
    divider = Color(0xFFE2E8F0)
)

val LocalAdbPalette = staticCompositionLocalOf { CyberSapphirePalette }

@Composable
fun AdbAutoTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) CyberSapphirePalette else SoftDayPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            secondary = palette.devGuard,
            background = palette.bgTop,
            surface = palette.cardBg,
            onPrimary = Color(0xFF04131E),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            secondary = palette.devGuard,
            background = palette.bgTop,
            surface = palette.cardBg,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalAdbPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
