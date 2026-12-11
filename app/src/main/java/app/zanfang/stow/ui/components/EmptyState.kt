package app.zanfang.stow.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.ArchiveRetentionPolicy
import app.zanfang.stow.ui.state.MainTab
import app.zanfang.stow.ui.theme.LocalStowColors

/**
 * 空状态：只说清楚「这里为什么是空的」和「下一步能做什么」。
 */
@Composable
fun EmptyStateView(
    tab: MainTab,
    hasSearchQuery: Boolean,
    hasRemarkFilter: Boolean = false,
    archiveRetention: ArchiveRetentionPolicy = ArchiveRetentionPolicy.DAYS_7,
    onClearRemarkFilter: (() -> Unit)? = null,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 80.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            Text(
                text = when {
                    hasRemarkFilter && hasSearchQuery -> "这个备注下没找到匹配内容"
                    hasRemarkFilter -> "这个备注下暂时没有条目"
                    hasSearchQuery -> "没找到相关内容"
                    tab == MainTab.ACTIVE -> "还没有待用内容"
                    tab == MainTab.VAULT -> "加密暂放区还是空的"
                    else -> "还没有收走的内容"
                },
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = when {
                    hasRemarkFilter -> "可以切回「全部」查看所有条目。"
                    hasSearchQuery -> "换个词搜搜看"
                    tab == MainTab.ACTIVE ->
                        "取件码、车位号、临时链接或截图，用完就丢的东西可以先放这。其他应用里也能点「分享」直接存进来。"
                    tab == MainTab.VAULT ->
                        "敏感的备忘、链接或图片都可以放这，只有输入密码后才能查看、添加或删除。"
                    archiveRetention == ArchiveRetentionPolicy.NEVER ->
                        "手动收走或到期的记录会留在这，目前不会自动删除。"
                    else -> "手动收走或到期的记录会先留在这，满 ${archiveRetention.label}后自动彻底删除。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            if (hasRemarkFilter && onClearRemarkFilter != null) {
                Spacer(modifier = Modifier.height(6.dp))
                StowSecondaryButton(text = "查看全部", onClick = onClearRemarkFilter)
            } else if (!hasSearchQuery && (tab == MainTab.ACTIVE || tab == MainTab.VAULT)) {
                Spacer(modifier = Modifier.height(6.dp))
                StowSecondaryButton(
                    text = if (tab == MainTab.VAULT) "新建加密条目" else "新建一条",
                    onClick = onCreateClick
                )
            }
        }
    }
}
