package app.zanfang.stow.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.zanfang.stow.ui.theme.StowMotion
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.motionMillis
import kotlinx.coroutines.launch
import java.io.File

/**
 * 全屏看图：
 * - 双击在 1x 与 2.5x 之间切换；
 * - 双指捏合连续缩放，拖拽平移并夹在图片边界内；
 * - 未放大时单击关闭，放大状态下单击先复位。
 */
@Composable
fun ZoomableImageDialog(
    file: File?,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(view, context) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
            if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
        }
    }

    val scale = remember { Animatable(1f) }
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()
    val zoomMillis = motionMillis(StowMotion.EMPHASIZED)
    val barrierInteraction = remember { MutableInteractionSource() }

    fun clampAxis(value: Float, size: Int, currentScale: Float): Float {
        val max = ((size * (currentScale - 1f)) / 2f).coerceAtLeast(0f)
        return value.coerceIn(-max, max)
    }

    fun animatedReset() {
        scope.launch { scale.animateTo(1f, tween(zoomMillis)) }
        scope.launch { offsetX.animateTo(0f, tween(zoomMillis)) }
        scope.launch { offsetY.animateTo(0f, tween(zoomMillis)) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = barrierInteraction,
                indication = null,
                onClick = {}
            )
            .onSizeChanged { containerSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        if (scale.value <= 1.05f) {
                            onDismiss()
                        } else {
                            animatedReset()
                        }
                    },
                    onDoubleTap = {
                        if (scale.value > 1.2f) {
                            animatedReset()
                        } else {
                            scope.launch {
                                scale.animateTo(2.5f, tween(zoomMillis))
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val previous = scale.value
                    val next = (previous * zoom).coerceIn(1f, 4f)
                    scope.launch {
                        scale.snapTo(next)
                        if (next <= 1f) {
                            offsetX.snapTo(0f)
                            offsetY.snapTo(0f)
                        } else {
                            offsetX.snapTo(
                                clampAxis(offsetX.value + pan.x, containerSize.width, next)
                            )
                            offsetY.snapTo(
                                clampAxis(offsetY.value + pan.y, containerSize.height, next)
                            )
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    translationX = offsetX.value
                    translationY = offsetY.value
                }
        ) {
            LocalImagePreview(
                file = file,
                contentDescription = "查看大图",
                maxEdgePx = 2048,
                contentScale = ContentScale.Fit,
                placeholderColor = Color.Transparent,
                placeholderContentColor = Color.White.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Black.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 12.dp, end = 16.dp)
                .size(48.dp)
                .clickable(onClick = onDismiss)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "关闭大图",
                    tint = Color.White
                )
            }
        }

        Surface(
            shape = StowShape.fullShape,
            color = Color.Black.copy(alpha = 0.62f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "双击放大 · 双指缩放 · 点空白关闭",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
