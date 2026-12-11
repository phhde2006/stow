package app.zanfang.stow.ui.components

import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import java.io.File

/**
 * 进程内轻量图片缓存：
 * - 按字节计量，上限为堆的 1/8 且不超过 32MB；
 * - key 带文件修改时间，同名文件被替换后不会命中旧图；
 * - 缩略图 / 详情 / 全屏共用同一个缓存，各自按目标边长分桶。
 */
object ImageMemoryCache {

    private val maxBytes: Int = run {
        val heapFraction = Runtime.getRuntime().maxMemory() / 8L
        heapFraction.coerceIn(4L * 1024L * 1024L, 32L * 1024L * 1024L).toInt()
    }

    private val cache = object : LruCache<String, ImageBitmap>(maxBytes) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun key(file: File, maxEdgePx: Int): String =
        "${file.absolutePath}:${file.lastModified()}:$maxEdgePx"

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }

    fun clear() {
        cache.evictAll()
    }
}
