package app.zanfang.stow.ui.theme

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class StowSemanticColors(
    val canvasBackground: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val subtleSurface: Color,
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
    val dangerContainer: Color
)

// 所有文字与背景组合均满足 >= 4.5:1 对比度
private val LightSemanticColors = StowSemanticColors(
    canvasBackground = Color(0xFFF3F5F9),
    cardSurface = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE4E8F0),
    subtleSurface = Color(0xFFEBF0F7),
    textPrimary = Color(0xFF14171F),
    textSecondary = Color(0xFF4E5768),
    pickupTint = Color(0xFFB34E00),
    pickupContainer = Color(0xFFFFF1E5),
    parkingTint = Color(0xFF0A6B57),
    parkingContainer = Color(0xFFE6F6F2),
    linkTint = Color(0xFF2846B8),
    linkContainer = Color(0xFFEAEEFE),
    imageTint = Color(0xFF5D3FD3),
    imageContainer = Color(0xFFF1EDFD),
    dangerTint = Color(0xFFB82025),
    dangerContainer = Color(0xFFFDECEC)
)

private val DarkSemanticColors = StowSemanticColors(
    canvasBackground = Color(0xFF0D1016),
    cardSurface = Color(0xFF171C25),
    cardBorder = Color(0xFF283140),
    subtleSurface = Color(0xFF212836),
    textPrimary = Color(0xFFF3F6FB),
    textSecondary = Color(0xFFB2BCCB),
    pickupTint = Color(0xFFFFB273),
    pickupContainer = Color(0xFF332114),
    parkingTint = Color(0xFF6FE2C9),
    parkingContainer = Color(0xFF122C27),
    linkTint = Color(0xFF9EB5FF),
    linkContainer = Color(0xFF192445),
    imageTint = Color(0xFFC5B3FF),
    imageContainer = Color(0xFF271F40),
    dangerTint = Color(0xFFFF9699),
    dangerContainer = Color(0xFF3A181A)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1F58DF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7EEFE),
    onPrimaryContainer = Color(0xFF133899),
    secondary = Color(0xFF4E5768),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F5F9),
    onBackground = Color(0xFF14171F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14171F),
    surfaceVariant = Color(0xFFEBF0F7),
    onSurfaceVariant = Color(0xFF4E5768),
    outline = Color(0xFFD5DCE8),
    error = Color(0xFFB82025),
    onError = Color(0xFFFFFFFF)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5E92FF),
    onPrimary = Color(0xFF081226),
    primaryContainer = Color(0xFF1C2D52),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFB2BCCB),
    onSecondary = Color(0xFF14171F),
    background = Color(0xFF0D1016),
    onBackground = Color(0xFFF3F6FB),
    surface = Color(0xFF171C25),
    onSurface = Color(0xFFF3F6FB),
    surfaceVariant = Color(0xFF212836),
    onSurfaceVariant = Color(0xFFB2BCCB),
    outline = Color(0xFF313C4E),
    error = Color(0xFFFF8A8E),
    onError = Color(0xFF2D0B0D)
)

val LocalStowColors = staticCompositionLocalOf { LightSemanticColors }

private val StowTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun StowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    CompositionLocalProvider(LocalStowColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StowTypography,
            content = content
        )
    }
}
