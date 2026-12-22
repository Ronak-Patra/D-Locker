package com.dlocker.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dlocker.app.data.model.AppThemeId
import com.dlocker.app.data.model.ThemeMode

object SemanticColors {
    val ValidEmerald = Color(0xFF10B981)
    val CloudSkyBlue = Color(0xFF38BDF8)
    val LocalSlate = Color(0xFF94A3B8)
    val EncryptedViolet = Color(0xFFA855F7)
    val ExpiringAmber = Color(0xFFF59E0B)
    val ConflictCoral = Color(0xFFEF4444)
    val GoldStar = Color(0xFFFBBF24)
    val PdfRed = Color(0xFFEF4444)
    val ImageBlue = Color(0xFF3B82F6)
    val SheetGreen = Color(0xFF22C55E)
    val WordIndigo = Color(0xFF6366F1)
    val PptOrange = Color(0xFFF97316)
}

@Immutable
data class DLockerColors(
    val themeId: AppThemeId,
    val isLight: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassCard: Color,
    val glassBorder: Color,
    val accent: Color,
    val accentSecondary: Color,
    val syncButtonBg: Color,
    val syncButtonText: Color,
    val ambientGlowTop: Color,
    val ambientGlowBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val navBarBg: Color,
    val wordmarkD: Color,
    val wordmarkLocker: Color,
    val bentoVehicleBg: Color,
    val bentoIdBg: Color,
    val bentoCustomBg: Color,
    val bentoOfflineBg: Color
)

val CyberVaultBluePalette = DLockerColors(
    themeId = AppThemeId.CYBER_VAULT_BLUE,
    isLight = false,
    canvas = Color(0xFF070B14),
    surface = Color(0xFF0F172A),
    surfaceElevated = Color(0xFF13203A),
    glassCard = Color(0xCC0F172A),
    glassBorder = Color(0x5500E5FF),
    accent = Color(0xFF00E5FF),
    accentSecondary = Color(0xFF1D4ED8),
    syncButtonBg = Color(0xFF14569C),
    syncButtonText = Color(0xFFFFFFFF),
    ambientGlowTop = Color(0x550088FF),
    ambientGlowBottom = Color(0x4400E5FF),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    navBarBg = Color(0xEE091224),
    wordmarkD = Color(0xFF00E5FF),
    wordmarkLocker = Color(0xFFFFFFFF),
    bentoVehicleBg = Color(0xCC0E2A47),
    bentoIdBg = Color(0xCC1E2656),
    bentoCustomBg = Color(0xCC0D362B),
    bentoOfflineBg = Color(0xCC35281C)
)

val DaylightEmeraldPalette = DLockerColors(
    themeId = AppThemeId.DAYLIGHT_EMERALD,
    isLight = true,
    canvas = Color(0xFFF8FAFC),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF1F5F9),
    glassCard = Color(0xEEFFFFFF),
    glassBorder = Color(0x3310B981),
    accent = Color(0xFF10B981),
    accentSecondary = Color(0xFF059669),
    syncButtonBg = Color(0xFF117A3E),
    syncButtonText = Color(0xFFFFFFFF),
    ambientGlowTop = Color(0x28CBD5E1),
    ambientGlowBottom = Color(0x3310B981),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    navBarBg = Color(0xF5FFFFFF),
    wordmarkD = Color(0xFF0F172A),
    wordmarkLocker = Color(0xFF0F172A),
    bentoVehicleBg = Color(0xFFD9F7EC),
    bentoIdBg = Color(0xFFE5E4FA),
    bentoCustomBg = Color(0xFFDCFCE7),
    bentoOfflineBg = Color(0xFFDCEEFF)
)

val SunsetAmberPalette = DLockerColors(
    themeId = AppThemeId.SUNSET_AMBER,
    isLight = false,
    canvas = Color(0xFF120E0A),
    surface = Color(0xFF231911),
    surfaceElevated = Color(0xFF2D2116),
    glassCard = Color(0xCC231911),
    glassBorder = Color(0x55F59E0B),
    accent = Color(0xFFF59E0B),
    accentSecondary = Color(0xFFD97706),
    syncButtonBg = Color(0xFFF59E0B),
    syncButtonText = Color(0xFF1A1108),
    ambientGlowTop = Color(0x55EA580C),
    ambientGlowBottom = Color(0x44F59E0B),
    textPrimary = Color(0xFFFEF3C7),
    textSecondary = Color(0xFFD6B999),
    navBarBg = Color(0xEE18110B),
    wordmarkD = Color(0xFF00E5FF),
    wordmarkLocker = Color(0xFFFFFFFF),
    bentoVehicleBg = Color(0xCC4B3212),
    bentoIdBg = Color(0xCC33232D),
    bentoCustomBg = Color(0xCC343312),
    bentoOfflineBg = Color(0xCC3F2813)
)

val NordicForestPalette = DLockerColors(
    themeId = AppThemeId.NORDIC_FOREST,
    isLight = false,
    canvas = Color(0xFF07120D),
    surface = Color(0xFF0E2419),
    surfaceElevated = Color(0xFF133122),
    glassCard = Color(0xCC0E2419),
    glassBorder = Color(0x5534D399),
    accent = Color(0xFF34D399),
    accentSecondary = Color(0xFF10B981),
    syncButtonBg = Color(0xFF5EEAD4),
    syncButtonText = Color(0xFF042F2E),
    ambientGlowTop = Color(0x5510B981),
    ambientGlowBottom = Color(0x4434D399),
    textPrimary = Color(0xFFECFDF5),
    textSecondary = Color(0xFF94C5B0),
    navBarBg = Color(0xEE081710),
    wordmarkD = Color(0xFF34D399),
    wordmarkLocker = Color(0xFFFFFFFF),
    bentoVehicleBg = Color(0xCC133A2E),
    bentoIdBg = Color(0xCC1E263B),
    bentoCustomBg = Color(0xCC103C23),
    bentoOfflineBg = Color(0xCC212C20)
)

val LocalDLockerColors = staticCompositionLocalOf { CyberVaultBluePalette }

val MonoTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp
)

private val DLockerTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp
    )
)

fun paletteFor(themeId: AppThemeId, themeMode: ThemeMode, systemDark: Boolean, highContrast: Boolean): DLockerColors {
    val resolvedId = when (themeMode) {
        ThemeMode.LIGHT -> AppThemeId.DAYLIGHT_EMERALD
        ThemeMode.SYSTEM -> if (!systemDark) AppThemeId.DAYLIGHT_EMERALD else if (themeId.isLight) AppThemeId.CYBER_VAULT_BLUE else themeId
        ThemeMode.DARK -> themeId
    }
    val base = when (resolvedId) {
        AppThemeId.CYBER_VAULT_BLUE -> CyberVaultBluePalette
        AppThemeId.DAYLIGHT_EMERALD -> DaylightEmeraldPalette
        AppThemeId.SUNSET_AMBER -> SunsetAmberPalette
        AppThemeId.NORDIC_FOREST -> NordicForestPalette
    }
    return if (!highContrast) base else base.copy(
        glassBorder = base.accent,
        textPrimary = if (base.isLight) Color.Black else Color.White,
        textSecondary = if (base.isLight) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    )
}

@Composable
fun DLockerTheme(
    themeId: AppThemeId = AppThemeId.CYBER_VAULT_BLUE,
    themeMode: ThemeMode = ThemeMode.DARK,
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val palette = paletteFor(themeId, themeMode, systemDark, highContrast)

    val m3Scheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            secondary = palette.accentSecondary,
            background = palette.canvas,
            surface = palette.surface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            secondary = palette.accentSecondary,
            background = palette.canvas,
            surface = palette.surface,
            onPrimary = Color(0xFF04101B),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }

    CompositionLocalProvider(LocalDLockerColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = DLockerTypography,
            content = content
        )
    }
}
