package app.zanfang.stow.util

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle

object ClipboardHelper {

    /**
     * 复制文本到系统剪贴板。
     * @param isSensitive 取件码等敏感短码设为 true，标记 EXTRA_IS_SENSITIVE。
     * @return true 表示需要应用自行弹出“已复制”提示（Android 12 及以下）；
     *         Android 13+ 系统自带剪贴板确认气泡，不重复叠加提示。
     */
    fun copyText(context: Context, label: String, text: String, isSensitive: Boolean): Boolean {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val clip = ClipData.newPlainText(label, text)
        if (isSensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
    }

    /**
     * 仅在用户主动点按「粘贴剪贴板」时在前台调用。
     */
    fun readPlainText(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        val clip = clipboard.primaryClip ?: return null
        if (clip.itemCount <= 0) return null
        return clip.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
    }
}
