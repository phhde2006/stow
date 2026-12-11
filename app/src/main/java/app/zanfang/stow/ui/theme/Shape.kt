package app.zanfang.stow.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 圆角只有 8 / 12 / 16 / 20 / 28 五档。
 * 嵌套时遵守同心规则：内层圆角 = 外层圆角 - 内缩距离。
 */
object StowShape {
    val small: Dp = 8.dp
    val medium: Dp = 12.dp
    val field: Dp = 16.dp
    val card: Dp = 20.dp
    val sheet: Dp = 28.dp

    val smallShape = RoundedCornerShape(small)
    val mediumShape = RoundedCornerShape(medium)
    val fieldShape = RoundedCornerShape(field)
    val cardShape = RoundedCornerShape(card)
    val sheetShape = RoundedCornerShape(topStart = sheet, topEnd = sheet)
    val fullShape = RoundedCornerShape(percent = 50)

    /** 与外层圆角同心：外 20dp、内缩 6dp -> 14dp。 */
    fun nested(outer: Dp, inset: Dp): Dp = (outer - inset).coerceAtLeast(2.dp)

    fun nestedShape(outer: Dp, inset: Dp) = RoundedCornerShape(nested(outer, inset))
}

internal val StowShapes = Shapes(
    extraSmall = StowShape.smallShape,
    small = StowShape.mediumShape,
    medium = StowShape.fieldShape,
    large = StowShape.cardShape,
    extraLarge = RoundedCornerShape(StowShape.sheet)
)
