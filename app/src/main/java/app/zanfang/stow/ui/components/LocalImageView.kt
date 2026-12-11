package app.zanfang.stow.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.zanfang.stow.ui.theme.LocalStowColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

@Composable
fun LocalImagePreview(
    file: File?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    maxEdgePx: Int = 720,
    contentScale: ContentScale = ContentScale.Crop
) {
    val colors = LocalStowColors.current
    val fileKey = file?.let { "${it.absolutePath}:${it.lastModified()}" }

    val imageState = produceState<ImageBitmap?>(initialValue = null, key1 = fileKey, key2 = maxEdgePx) {
        value = if (file == null || !file.exists()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                decodeSampledImageBitmap(file, maxEdgePx)
            }
        }
    }

    val bmp = imageState.value
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        Box(
            modifier = modifier.background(colors.subtleSurface),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (file == null || !file.exists()) "图片不可用" else "加载中…",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 6.dp)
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
