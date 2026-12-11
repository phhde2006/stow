package app.zanfang.stow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.ArchiveRetentionPolicy
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.ui.components.ArchiveItemCard
import app.zanfang.stow.ui.components.EmptyStateView
import app.zanfang.stow.ui.components.MetaText
import app.zanfang.stow.ui.state.MainTab
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing
import java.io.File

/**
 * 已收走分区：纯时间线，不提供备注筛选与分组。
 */
@Composable
fun ArchiveTabContent(
    items: List<StowItem>,
    query: String,
    archiveRetention: ArchiveRetentionPolicy,
    nowMillis: Long,
    attachmentFile: (StowItem) -> File?,
    onOpenDetail: (StowItem) -> Unit,
    onViewImage: (StowItem) -> Unit,
    onRestore: (StowItem) -> Unit,
    onRequestDelete: (StowItem) -> Unit,
    onAdjustRetention: () -> Unit,
    onCreate: () -> Unit
) {
    RetentionBar(archiveRetention = archiveRetention, onAdjustRetention = onAdjustRetention)
    Spacer(modifier = Modifier.height(StowSpacing.md))

    if (items.isEmpty()) {
        EmptyStateView(
            tab = MainTab.ARCHIVE,
            hasSearchQuery = query.isNotEmpty(),
            archiveRetention = archiveRetention,
            onCreateClick = onCreate
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = StowSpacing.listBottomInset),
        verticalArrangement = Arrangement.spacedBy(StowSpacing.listGap)
    ) {
        items(items, key = { it.id }) { item ->
            ArchiveItemCard(
                item = item,
                archiveRetention = archiveRetention,
                nowMillis = nowMillis,
                attachmentFile = attachmentFile(item),
                onOpenDetail = { onOpenDetail(item) },
                onViewImage = { onViewImage(item) },
                onRestore = { onRestore(item) },
                onRequestDelete = { onRequestDelete(item) },
                modifier = Modifier.animateItem()
            )
        }
    }
}

@Composable
private fun RetentionBar(
    archiveRetention: ArchiveRetentionPolicy,
    onAdjustRetention: () -> Unit
) {
    val colors = LocalStowColors.current
    Surface(
        shape = StowShape.fieldShape,
        color = colors.subtleSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            MetaText(
                text = if (archiveRetention == ArchiveRetentionPolicy.NEVER) {
                    "已收走的内容不会自动删除"
                } else {
                    "已收走满 ${archiveRetention.label}后自动彻底删除"
                },
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onAdjustRetention,
                modifier = Modifier.heightIn(min = StowSpacing.minTouch)
            ) {
                Text("调整", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
