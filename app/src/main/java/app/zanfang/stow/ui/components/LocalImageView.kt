package app.zanfang.stow.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowMotion
import app.zanfang.stow.ui.theme.motionMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * 本地图片预览：
 * - 命中内存缓存直接出图，滚动回来不再重新读盘解码；
 * - 未命中时在 IO 线程按目标边长抽样解码，出图淡入，避免闪白；
 * - 缓存 key 带修改时间与目标边长，三个尺寸档位互不挤占。
 */
@Composable
fun LocalImagePreview(
    file: File?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    maxEdgePx: Int = 720,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderColor: Color = Color.Unspecified,
    placeholderContentColor: Color = Color.Unspecified
) {
    val colors = LocalStowColors.current
    val resolvedBackdrop = if (placeholderColor == Color.Unspecified) {
        colors.subtleSurface
    } else {
        placeholderColor
    }
    val resolvedPlaceholderText = if (placeholderContentColor == Color.Unspecified) {
        colors.textSecondary
    } else {
        placeholderContentColor
    }
    val usableFile = remember(file) { file?.takeIf { it.exists() && it.length() > 0L } }
    val cacheKey = remember(usableFile, maxEdgePx) {
        usableFile?.let { ImageMemoryCache.key(it, maxEdgePx) }
    }
    val cached = remember(cacheKey) { cacheKey?.let { ImageMemoryCache.get(it) } }

    val imageState = produceState<ImageBitmap?>(
        initialValue = cached,
        key1 = cacheKey,
        key2 = maxEdgePx
    ) {
        if (value != null) return@produceState
        val target = usableFile ?: return@produceState
        val key = cacheKey ?: return@produceState
        val decoded = withContext(Dispatchers.IO) { decodeSampledImageBitmap(target, maxEdgePx) }
        if (decoded != null) {
            ImageMemoryCache.put(key, decoded)
            value = decoded
        }
    }

    val bitmap = imageState.value
    val alpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = tween(motionMillis(StowMotion.FAST)),
        label = "imageFadeIn"
    )

    val showBackdrop = resolvedBackdrop != Color.Transparent &&
        (bitmap == null || contentScale == ContentScale.Crop)

    Box(
        modifier = if (showBackdrop) modifier.background(resolvedBackdrop) else modifier,
        contentAlignment = Alignment.Center
    ) {
        if (bitmap == null) {
            Text(
                text = if (usableFile == null) "图片不可用" else "加载中…",
                style = MaterialTheme.typography.labelMedium,
                color = resolvedPlaceholderText,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        } else {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(alpha),
                contentScale = contentScale
            )
        }
    }
}

private fun decodeSampledImageBitmap(file: File, maxEdgePx: Int): ImageBitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val longEdge = max(bounds.outWidth, bounds.outHeight)
        while (longEdge / (sample * 2) >= maxEdgePx) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
    } catch (_: Throwable) {
        null
    }
}
