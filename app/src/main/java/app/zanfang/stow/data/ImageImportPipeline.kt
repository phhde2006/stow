package app.zanfang.stow.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

sealed interface StagedImageResult {
    data class Success(val stagedFile: File) : StagedImageResult
    data class Error(val message: String) : StagedImageResult
}

/**
 * 安全的本地图片导入管线：
 * - 限量复制（最大 20 MiB）到私有 staging 目录；
 * - 先查尺寸（最大 64 MP），拒绝伪 MIME / 损坏图；
 * - 采样解码 + EXIF 旋转/镜像修正 + 长边 <= 2048px；
 * - 输出为剥离原始 EXIF 元数据的 JPEG 暂存文件，交由 Repository 原子提交。
 */
object ImageImportPipeline {

    private const val MAX_INPUT_BYTES: Long = 20L * 1024L * 1024L
    private const val MAX_SOURCE_PIXELS: Long = 64_000_000L
    private const val MAX_OUTPUT_LONG_EDGE: Int = 2048
    private const val JPEG_QUALITY: Int = 85

    suspend fun stageFromUri(context: Context, uri: Uri): StagedImageResult =
        withContext(Dispatchers.IO) {
            if (uri.scheme != "content") {
                return@withContext StagedImageResult.Error("仅支持从系统相册或应用分享导入图片")
            }

            val stagingDir = File(context.filesDir, "staging").apply { mkdirs() }
            val rawCopy = File(stagingDir, "raw_${UUID.randomUUID()}.tmp")
            val readyFile = File(stagingDir, "ready_${UUID.randomUUID()}.jpg")

            try {
                // 1. 前台授权有效期内，限量流式复制到私有暂存
                val inputStream = try {
                    context.contentResolver.openInputStream(uri)
                } catch (_: SecurityException) {
                    return@withContext StagedImageResult.Error("没有读取该图片的权限，请重新选择或分享")
                } catch (_: Exception) {
                    null
                } ?: return@withContext StagedImageResult.Error("无法读取图片（可能为离线云端图库项或原图已不可用）")

                inputStream.use { input ->
                    FileOutputStream(rawCopy).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > MAX_INPUT_BYTES) {
                                return@withContext StagedImageResult.Error("图片体积超过 20 MB 上限，无法导入")
                            }
                            output.write(buffer, 0, read)
                        }
                        if (total == 0L) {
                            return@withContext StagedImageResult.Error("图片内容为空，无法导入")
                        }
                        output.flush()
                    }
                }

                // 2. 先查尺寸，拒绝伪 MIME / 损坏图 / 超大像素图
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(rawCopy.absolutePath, bounds)
                val srcWidth = bounds.outWidth
                val srcHeight = bounds.outHeight
                if (srcWidth <= 0 || srcHeight <= 0) {
                    return@withContext StagedImageResult.Error("文件不是有效的图片或已损坏")
                }
                val totalPixels = srcWidth.toLong() * srcHeight.toLong()
                if (totalPixels > MAX_SOURCE_PIXELS) {
                    return@withContext StagedImageResult.Error("图片分辨率超过 6400 万像素上限，无法处理")
                }

                // 3. 读取 EXIF 方向（旋转/镜像）
                val orientation = try {
                    ExifInterface(rawCopy.absolutePath).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } catch (_: Exception) {
                    ExifInterface.ORIENTATION_NORMAL
                }

                // 4. 计算采样率并解码
                val sampleSize = computeInSampleSize(srcWidth, srcHeight, MAX_OUTPUT_LONG_EDGE)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = BitmapFactory.decodeFile(rawCopy.absolutePath, decodeOpts)
                    ?: return@withContext StagedImageResult.Error("图片解码失败，文件可能已损坏")

                var oriented: Bitmap = decoded
                try {
                    oriented = applyExifOrientation(decoded, orientation)
                    val finalBitmap = scaleDownIfNeeded(oriented, MAX_OUTPUT_LONG_EDGE)
                    try {
                        // 5. 输出 JPEG，天然剥离原始 EXIF 元数据
                        FileOutputStream(readyFile).use { fos ->
                            val ok = finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                            if (!ok) {
                                return@withContext StagedImageResult.Error("保存图片失败，请检查存储空间")
                            }
                            fos.flush()
                        }
                    } finally {
                        if (finalBitmap !== oriented) {
                            finalBitmap.recycle()
                        }
                    }
                } finally {
                    if (oriented !== decoded) {
                        oriented.recycle()
                    }
                    decoded.recycle()
                }

                StagedImageResult.Success(readyFile)
            } catch (e: IOException) {
                readyFile.delete()
                StagedImageResult.Error("存储空间不足或写入失败，请稍后重试")
            } catch (_: OutOfMemoryError) {
                readyFile.delete()
                StagedImageResult.Error("图片过大导致内存不足，无法处理")
            } catch (_: Exception) {
                readyFile.delete()
                StagedImageResult.Error("导入图片时发生异常，请重试")
            } finally {
                rawCopy.delete()
            }
        }

    private fun computeInSampleSize(width: Int, height: Int, targetMaxEdge: Int): Int {
        var inSampleSize = 1
        val longEdge = max(width, height)
        while (longEdge / (inSampleSize * 2) >= targetMaxEdge) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxLongEdge: Int): Bitmap {
        val longEdge = max(bitmap.width, bitmap.height)
        if (longEdge <= maxLongEdge) return bitmap
        val ratio = maxLongEdge.toFloat() / longEdge.toFloat()
        val newW = max(1, (bitmap.width * ratio).roundToInt())
        val newH = max(1, (bitmap.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
