package app.zanfang.stow.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatters {

    fun formatRemaining(expiresAt: Long?, nowMillis: Long): String {
        if (expiresAt == null) return "一直保留"
        val diff = expiresAt - nowMillis
        if (diff <= 0L) return "马上到期"
        val totalMinutes = (diff + 59_999L) / 60_000L
        return when {
            totalMinutes < 60L -> "剩 ${totalMinutes} 分钟"
            totalMinutes < 24L * 60L -> {
                val hours = totalMinutes / 60L
                val mins = totalMinutes % 60L
                if (mins == 0L) "剩 ${hours} 小时" else "剩 ${hours} 小时 ${mins} 分"
            }
            else -> {
                val days = totalMinutes / (24L * 60L)
                val hours = (totalMinutes % (24L * 60L)) / 60L
                if (hours == 0L) "剩 ${days} 天" else "剩 ${days} 天 ${hours} 小时"
            }
        }
    }

    fun formatShortDateTime(timestampMillis: Long): String {
        val sdf = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
        return sdf.format(Date(timestampMillis))
    }
}
