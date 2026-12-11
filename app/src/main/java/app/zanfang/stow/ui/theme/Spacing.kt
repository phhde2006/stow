package app.zanfang.stow.ui.theme

import androidx.compose.ui.unit.dp

/**
 * 4dp 基准的间距阶梯，避免出现 12/14/18 混用。
 */
object StowSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp

    /** 页面左右留白。 */
    val screen = 16.dp

    /** 列表条目之间的间距。 */
    val listGap = 10.dp

    /** 卡片内边距。 */
    val cardHorizontal = 16.dp
    val cardVertical = 14.dp

    /** 底部浮动操作区给列表留出的空间。 */
    val listBottomInset = 96.dp

    /** 最小可点击热区（Android 48dp）。 */
    val minTouch = 48.dp

    /** 主按钮高度。 */
    val primaryButtonHeight = 52.dp

    /** 紧凑可点击控件（芯片、开关行）高度。 */
    val compactTouch = 40.dp
}
