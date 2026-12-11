package app.zanfang.stow.ui.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.ItemKind
import app.zanfang.stow.data.ItemStatus
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.domain.normalizeRemark
import app.zanfang.stow.ui.components.DetailField
import app.zanfang.stow.ui.components.KindPill
import app.zanfang.stow.ui.components.LocalImagePreview
import app.zanfang.stow.ui.components.MetaText
import app.zanfang.stow.ui.components.RemarkBadge
import app.zanfang.stow.ui.components.StowDangerButton
import app.zanfang.stow.ui.components.StowPrimaryButton
import app.zanfang.stow.ui.components.StowSecondaryButton
import app.zanfang.stow.ui.components.StowSheetScaffold
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing
import app.zanfang.stow.ui.theme.StowType
import app.zanfang.stow.util.TimeFormatters
import java.io.File

@Composable
fun ItemDetailSheet(
    item: StowItem,
    isWidgetShortcut: Boolean,
    nowMillis: Long,
    attachmentFile: File?,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onViewImage: () -> Unit,
    onEdit: () -> Unit,
    onComplete: () -> Unit,
    onRestore: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val colors = LocalStowColors.current
    val copyable = item.copyableText()
    val normalizedRemark = normalizeRemark(item.remark)

    StowSheetScaffold(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StowSpacing.xl)
                .padding(bottom = StowSpacing.xxl)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(StowSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StowSpacing.sm)
                ) {
                    KindPill(kind = item.kind)
                    if (isWidgetShortcut) {
                        MetaText(
                            text = "桌面卡片",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (item.isEncrypted) {
                        MetaText(text = "加密区", color = MaterialTheme.colorScheme.primary)
                    }
                }
                MetaText(
                    text = if (item.status == ItemStatus.ACTIVE) {
                        TimeFormatters.formatRemaining(item.expiresAt, nowMillis)
                    } else {
                        TimeFormatters.formatShortDateTime(item.archivedSinceMillis())
                    }
                )
            }

            if (normalizedRemark != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StowSpacing.sm)
                ) {
                    MetaText(text = "备注")
                    RemarkBadge(remark = normalizedRemark)
                }
            }

            if (!copyable.isNullOrBlank()) {
                DetailField(
                    title = if (!item.useRawTextAsCopyTarget && !item.primaryValue.isNullOrBlank()) {
                        "复制内容"
                    } else {
                        "内容"
                    }
                ) {
                    Text(
                        text = copyable,
                        style = if (item.kind == ItemKind.PICKUP_CODE || item.kind == ItemKind.PARKING) {
                            StowType.numericAnchorLarge()
                        } else {
                            MaterialTheme.typography.bodyLarge
                        },
                        color = colors.textPrimary
                    )
                }
            }

            if (item.rawText.isNotBlank() && item.rawText != copyable) {
                DetailField(title = "原文") {
                    Surface(
                        shape = StowShape.fieldShape,
                        color = colors.subtleSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = item.rawText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(StowSpacing.lg)
                        )
                    }
                }
            }

            if (item.imageFileName != null) {
                LocalImagePreview(
                    file = attachmentFile,
                    contentDescription = "暂放图片",
                    maxEdgePx = 1024,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(StowShape.fieldShape)
                        .clickable(onClick = onViewImage)
                )
            }

            if (item.isEncrypted || item.status == ItemStatus.ACTIVE) {
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = StowSpacing.minTouch)
                ) {
                    Text("编辑内容与备注")
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StowSpacing.md)
            ) {
                val siblingHeightModifier = if (!copyable.isNullOrBlank()) {
                    Modifier
                        .weight(1f)
                        .heightIn(min = StowSpacing.primaryButtonHeight)
                } else {
                    Modifier.weight(1f)
                }

                if (!copyable.isNullOrBlank()) {
                    StowPrimaryButton(
                        text = "复制",
                        onClick = onCopy,
                        modifier = Modifier.weight(1f)
                    )
                }

                when {
                    item.isEncrypted -> StowDangerButton(
                        text = "删除",
                        onClick = onRequestDelete,
                        modifier = siblingHeightModifier
                    )

                    item.status == ItemStatus.ACTIVE -> StowSecondaryButton(
                        text = "收走",
                        onClick = onComplete,
                        modifier = siblingHeightModifier
                    )

                    else -> StowSecondaryButton(
                        text = "恢复待用",
                        onClick = onRestore,
                        modifier = siblingHeightModifier
                    )
                }
            }
        }
    }
}
