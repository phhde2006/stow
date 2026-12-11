package app.zanfang.stow.ui.theme

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 动效只服务于「状态变化被看见」，不做回弹与花活。
 * 系统关闭动画（开发者选项 / 无障碍）时，所有时长归零，直接落到终态。
 */
object StowMotion {
    const val PRESS = 90
    const val FAST = 150
    const val STANDARD = 200
    const val EMPHASIZED = 220

    val easing: Easing = FastOutSlowInEasing
}

val LocalMotionEnabled = staticCompositionLocalOf { true }

@Composable
fun motionMillis(base: Int): Int = if (LocalMotionEnabled.current) base else 0

@Composable
fun motionEasing(): Easing = if (LocalMotionEnabled.current) {
    StowMotion.easing
} else {
    FastOutSlowInEasing
}
