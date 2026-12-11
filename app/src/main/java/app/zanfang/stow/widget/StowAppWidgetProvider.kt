package app.zanfang.stow.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.RemoteViews
import app.zanfang.stow.R
import app.zanfang.stow.StowApplication
import app.zanfang.stow.data.ItemStatus
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.ui.MainRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 桌面 4x2 快捷微件（Round 3 串行队列加固版）：
 * - 所有刷新请求（仓库提交、onUpdate、onAppWidgetOptionsChanged）均经单一串行调度器执行，
 *   每次刷新读取最新快照，杜绝旧任务覆盖新快照；
 * - 快捷入口 PendingIntent 绑定专属 data URI (stow://shortcut/{itemId})，避免旧桌面视图点击被重定向到新绑定；
 * - 不显示实时数字，不在桌面暴露正文/码值。
 */
class StowAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        enqueueRefresh(context, appWidgetIds, goAsync())
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        enqueueRefresh(context, intArrayOf(appWidgetId), goAsync())
    }

    companion object {
        private const val REQ_OPEN_ACTIVE = 1001
        private const val REQ_OPEN_NEW = 1002
        private const val REQ_OPEN_SHORTCUT_EMPTY = 1003

        @OptIn(ExperimentalCoroutinesApi::class)
        private val serialDispatcher = Dispatchers.IO.limitedParallelism(1)
        private val widgetScope = CoroutineScope(SupervisorJob() + serialDispatcher)

        fun requestRefreshAll(context: Context) {
            enqueueRefresh(context.applicationContext, specificIds = null, pendingResult = null)
        }

        private fun enqueueRefresh(
            context: Context,
            specificIds: IntArray?,
            pendingResult: PendingResult?
        ) {
            val appContext = context.applicationContext
            widgetScope.launch {
                try {
                    val manager = AppWidgetManager.getInstance(appContext)
                    val targetIds = specificIds ?: manager.getAppWidgetIds(
                        ComponentName(appContext, StowAppWidgetProvider::class.java)
                    )
                    if (targetIds.isEmpty()) return@launch

                    val now = System.currentTimeMillis()
                    val app = appContext as? StowApplication
                    val archiveRetentionMillis = runCatching {
                        app?.preferencesStore?.archiveRetentionFlow?.first()?.durationMillis
                    }.getOrNull()
                    val repo = app?.repository
                    val snap = repo?.reconcileExpiredItems(now, archiveRetentionMillis)
                    val shortcutItem = snap?.let { s ->
                        val id = s.widgetShortcutItemId
                        s.items.firstOrNull {
                            it.id == id && it.status == ItemStatus.ACTIVE && !it.isExpiredAt(now)
                        }
                    }

                    val views = buildRemoteViews(appContext, shortcutItem)
                    targetIds.forEach { widgetId ->
                        manager.updateAppWidget(widgetId, views)
                    }
                } catch (_: Throwable) {
                    // 微件刷新失败绝不影响主数据提交
                } finally {
                    pendingResult?.finish()
                }
            }
        }

        private fun buildRemoteViews(context: Context, shortcutItem: StowItem?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_stow)

            val openIntent = MainRoute.openActiveIntent(context)
            val openPending = PendingIntent.getActivity(
                context,
                REQ_OPEN_ACTIVE,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_open, openPending)

            val newIntent = MainRoute.openComposerIntent(context)
            val newPending = PendingIntent.getActivity(
                context,
                REQ_OPEN_NEW,
                newIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_new, newPending)

            val shortcutLabel = if (shortcutItem != null) {
                "已固定 · ${shortcutItem.kind.label}（点此查看）"
            } else {
                context.getString(R.string.widget_shortcut_empty)
            }
            views.setTextViewText(R.id.widget_shortcut_text, shortcutLabel)

            // 快捷入口使用带 itemId 标识的独立 Intent data 与 requestCode，避免旧视图点击被重定向到新绑定
            val shortcutIntent = MainRoute.openShortcutIntent(context, shortcutItem?.id).apply {
                data = Uri.parse("stow://shortcut/${shortcutItem?.id ?: "none"}")
            }
            val shortcutReqCode = shortcutItem?.id?.hashCode() ?: REQ_OPEN_SHORTCUT_EMPTY
            val shortcutPending = PendingIntent.getActivity(
                context,
                shortcutReqCode,
                shortcutIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_shortcut_container, shortcutPending)

            return views
        }
    }
}
