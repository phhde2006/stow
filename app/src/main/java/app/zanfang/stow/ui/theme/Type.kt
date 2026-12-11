package app.zanfang.stow.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 全部使用系统字体：不打包字体文件，保持包体轻量，中文字形完整覆盖。
 */
internal val StowTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 21.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.sp,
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

/**
 * 数字锚点与元信息：
 * - 取件码 / 车位号用等宽数字，避免位数变化时左右跳动；
 * - 元信息统一 12sp，只用次要色，不抢数字的视觉权重。
 */
object StowType {

    fun numericAnchor(compact: Boolean = false): TextStyle = TextStyle(
        fontSize = if (compact) 22.sp else 28.sp,
        lineHeight = if (compact) 28.sp else 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    )

    fun numericAnchorLarge(): TextStyle = TextStyle(
        fontSize = 26.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    )

    val meta: TextStyle = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    )
}
