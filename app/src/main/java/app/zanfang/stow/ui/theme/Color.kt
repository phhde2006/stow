package app.zanfang.stow.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 语义色板：主色取自新图标中段，其余为中性与少量类型色。
 * 所有前景/背景组合的对比度均按 >= 4.5:1 挑选（浅色背景 #EEF2F9，深色背景 #0B0F16）。
 */
@Immutable
data class StowSemanticColors(
    val canvasBackground: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val borderStrong: Color,
    val subtleSurface: Color,
    val segmentedTrack: Color,
    val segmentedThumb: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val pickupTint: Color,
    val pickupContainer: Color,
    val parkingTint: Color,
    val parkingContainer: Color,
    val linkTint: Color,
    val linkContainer: Color,
    val imageTint: Color,
    val imageContainer: Color,
    val dangerTint: Color,
    val dangerContainer: Color,
    val warningTint: Color,
    val warningContainer: Color
)

internal val LightSemanticColors = StowSemanticColors(
    canvasBackground = Color(0xFFEEF2F9),
    cardSurface = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE2E8F0),
    borderStrong = Color(0xFFCBD5E1),
    subtleSurface = Color(0xFFF4F7FC),
    segmentedTrack = Color(0xFFE1E7F2),
    segmentedThumb = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    pickupTint = Color(0xFFA94B00),
    pickupContainer = Color(0xFFFFF0E3),
    parkingTint = Color(0xFF0A6B57),
    parkingContainer = Color(0xFFE6F6F2),
    linkTint = Color(0xFF1D4ED8),
    linkContainer = Color(0xFFE8EFFE),
    imageTint = Color(0xFF5B3FD1),
    imageContainer = Color(0xFFF0EDFD),
    dangerTint = Color(0xFFB91C1C),
    dangerContainer = Color(0xFFFEEAEA),
    warningTint = Color(0xFF8A5300),
    warningContainer = Color(0xFFFFF4E0)
)

internal val DarkSemanticColors = StowSemanticColors(
    canvasBackground = Color(0xFF0B0F16),
    cardSurface = Color(0xFF141A24),
    cardBorder = Color(0xFF27313F),
    borderStrong = Color(0xFF3A4657),
    subtleSurface = Color(0xFF1B2330),
    segmentedTrack = Color(0xFF111722),
    segmentedThumb = Color(0xFF222C3C),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFFA8B4C4),
    pickupTint = Color(0xFFFFB273),
    pickupContainer = Color(0xFF332114),
    parkingTint = Color(0xFF6FE2C9),
    parkingContainer = Color(0xFF122C27),
    linkTint = Color(0xFF9EB5FF),
    linkContainer = Color(0xFF192445),
    imageTint = Color(0xFFC5B3FF),
    imageContainer = Color(0xFF271F40),
    dangerTint = Color(0xFFFF9699),
    dangerContainer = Color(0xFF3A181A),
    warningTint = Color(0xFFFFC27A),
    warningContainer = Color(0xFF33260F)
)

internal val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4EDFE),
    onPrimaryContainer = Color(0xFF163A8F),
    secondary = Color(0xFF475569),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFEEF2F9),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF4F7FC),
    onSurfaceVariant = Color(0xFF475569),
    surfaceDim = Color(0xFFE1E7F2),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE8EEF7),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEEAEA),
    onErrorContainer = Color(0xFF7F1D1D)
)

internal val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF7BA7FF),
    onPrimary = Color(0xFF0A1220),
    primaryContainer = Color(0xFF1B2C4D),
    onPrimaryContainer = Color(0xFFD8E4FF),
    secondary = Color(0xFFA8B4C4),
    onSecondary = Color(0xFF141A24),
    background = Color(0xFF0B0F16),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF141A24),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1B2330),
    onSurfaceVariant = Color(0xFFA8B4C4),
    surfaceDim = Color(0xFF0B0F16),
    surfaceBright = Color(0xFF222C3C),
    surfaceContainerLowest = Color(0xFF090D13),
    surfaceContainerLow = Color(0xFF111722),
    surfaceContainer = Color(0xFF1C2432),
    surfaceContainerHigh = Color(0xFF141A24),
    surfaceContainerHighest = Color(0xFF222C3C),
    outline = Color(0xFF3A4657),
    outlineVariant = Color(0xFF27313F),
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF2D0B0D),
    errorContainer = Color(0xFF3A181A),
    onErrorContainer = Color(0xFFFFD6D6)
)

val LocalStowColors = staticCompositionLocalOf { LightSemanticColors }
