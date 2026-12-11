package app.zanfang.stow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.ArchiveRetentionPolicy
import app.zanfang.stow.data.ItemStatus
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.domain.normalizeRemark
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowType
import app.zanfang.stow.util.TimeFormatters
import java.io.File

private const val NEAR_PURGE_WINDOW_MILLIS = 24L * 60L * 60L * 1000L

/**
 * 已收走卡片：纯时间线视图，不参与备注筛选与分组。
 * 距自动清除不足 24 小时时，倒计时放进浅橙提示块，让「快没了」这件事一眼可见。
 */
@Composable
fun ArchiveItemCard(
    item: StowItem,
    archiveRetention: ArchiveRetentionPolicy,
    nowMillis: Long,
    attachmentFile: File?,
    onOpenDetail: () -> Unit,
    onViewImage: () -> Unit,
    onRestore: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current
    val statusLabel = if (item.status == ItemStatus.COMPLETED) "手动收走" else "到期收走"
    val timeStamp = item.archivedSinceMillis()
    val purgeAt = item.purgeAtMillis(archiveRetention.durationMillis)
    val countdown = TimeFormatters.formatArchivePurgeRemaining(purgeAt = purgeAt, nowMillis = nowMillis)
    val nearPurge = purgeAt != null && purgeAt - nowMillis <= NEAR_PURGE_WINDOW_MILLIS

    Surface(
        shape = StowShape.cardShape,
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KindPill(kind = item.kind)
                Spacer(modifier = Modifier.width(8.dp))

                if (nearPurge && countdown.isNotEmpty()) {
                    MetaText(text = statusLabel, modifier = Modifier.weight(1f))
                    Surface(
                        shape = StowShape.smallShape,
                        color = colors.warningContainer
                    ) {
                        Text(
                            text = countdown,
                            style = StowType.meta,
                            color = colors.warningTint,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else {
                    MetaText(
                        text = if (countdown.isNotEmpty()) "$statusLabel · $countdown" else statusLabel,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = TimeFormatters.formatShortDateTime(timeStamp),
                    style = StowType.meta,
                    color = colors.textSecondary
                )
            }

            val copyableSummary = item.copyableText()
            val normalizedRemark = normalizeRemark(item.remark)

            if (item.imageFileName != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    ItemThumbnail(
                        file = attachmentFile,
                        size = 76.dp,
                        contentDescription = "已归档图片缩略图",
                        onClick = onViewImage
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 76.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!copyableSummary.isNullOrBlank()) {
                            Text(
                                text = copyableSummary,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (normalizedRemark != null) {
                            RemarkBadge(remark = normalizedRemark)
                        } else if (copyableSummary.isNullOrBlank()) {
                            Text(
                                text = "图片附件",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = copyableSummary ?: "图片附件",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (normalizedRemark != null) {
                    RemarkBadge(remark = normalizedRemark)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StowSecondaryButton(
                    text = "恢复待用",
                    icon = Icons.Outlined.Restore,
                    onClick = onRestore,
                    modifier = Modifier.weight(1f)
                )
                StowDangerButton(
                    text = "彻底删除",
                    icon = Icons.Outlined.DeleteOutline,
                    onClick = onRequestDelete,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
