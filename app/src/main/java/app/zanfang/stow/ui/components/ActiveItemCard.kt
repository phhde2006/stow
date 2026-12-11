package app.zanfang.stow.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.domain.normalizeRemark
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowMotion
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing
import app.zanfang.stow.ui.theme.motionMillis
import app.zanfang.stow.util.TimeFormatters
import kotlinx.coroutines.delay
import java.io.File

/**
 * 待用 / 加密区共用的条目卡片：
 * - 有图时统一「左图右文」，缩略图与卡片圆角同心；
 * - 复制在本地区给原位反馈，不打断操作；
 * - 按压缩放 0.985，用触觉确认关键动作。
 */
@Composable
fun ActiveItemCard(
    item: StowItem,
    isWidgetShortcut: Boolean,
    isEncryptedCard: Boolean,
    nowMillis: Long,
    attachmentFile: File?,
    actions: ItemActions,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current
    var menuExpanded by remember { mutableStateOf(false) }
    var copied by remember(item.id) { mutableStateOf(false) }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = tween(motionMillis(StowMotion.PRESS)),
        label = "cardPress"
    )

    LaunchedEffect(copied) {
        if (copied) {
            delay(1_200L)
            copied = false
        }
    }

    Surface(
        shape = StowShape.cardShape,
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = { actions.openDetail(item) }
            )
    ) {
        Column(
            modifier = Modifier.padding(
                start = 16.dp,
                end = 12.dp,
                top = 10.dp,
                bottom = 14.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KindPill(kind = item.kind)
                Spacer(modifier = Modifier.width(8.dp))
                MetaText(
                    text = TimeFormatters.formatRemaining(item.expiresAt, nowMillis),
                    modifier = Modifier.weight(1f)
                )
                if (item.isPinned) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = "已置顶",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(15.dp)
                    )
                }
                if (isWidgetShortcut) {
                    Icon(
                        imageVector = Icons.Outlined.Widgets,
                        contentDescription = "桌面快捷入口",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(15.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(StowSpacing.minTouch)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "更多操作",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (item.isPinned) "取消置顶" else "置顶") },
                            onClick = {
                                menuExpanded = false
                                actions.togglePin(item)
                            }
                        )
                        if (!isEncryptedCard) {
                            DropdownMenuItem(
                                text = { Text(if (isWidgetShortcut) "移出桌面卡片" else "放到桌面卡片") },
                                onClick = {
                                    menuExpanded = false
                                    actions.toggleWidgetShortcut(item)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("改保留时间") },
                            onClick = {
                                menuExpanded = false
                                actions.changeRetention(item)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("编辑内容与备注") },
                            onClick = {
                                menuExpanded = false
                                actions.editText(item)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("彻底删除", color = colors.dangerTint) },
                            onClick = {
                                menuExpanded = false
                                actions.requestDelete(item)
                            }
                        )
                    }
                }
            }

            val normalizedRemark = normalizeRemark(item.remark)
            val hasTextContent = item.rawText.isNotBlank() ||
                (!item.useRawTextAsCopyTarget && !item.primaryValue.isNullOrBlank())

            if (item.imageFileName != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    ItemThumbnail(
                        file = attachmentFile,
                        size = 92.dp,
                        contentDescription = "暂放图片缩略图",
                        onClick = { actions.viewImage(item) }
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (hasTextContent) {
                            StowCardTextContent(item = item, compactForThumbnail = true)
                        }
                        if (normalizedRemark != null) {
                            RemarkBadge(remark = normalizedRemark)
                        } else if (!hasTextContent) {
                            Text(
                                text = "图片暂放",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                StowCardTextContent(item = item, compactForThumbnail = false)
                if (normalizedRemark != null) {
                    RemarkBadge(remark = normalizedRemark)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasCopyable = item.copyableText() != null
                if (hasCopyable) {
                    Button(
                        onClick = {
                            actions.copy(item)
                            copied = true
                        },
                        shape = StowShape.fieldShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (copied) "已复制" else "复制", maxLines = 1)
                    }
                } else if (item.imageFileName != null) {
                    Button(
                        onClick = { actions.viewImage(item) },
                        shape = StowShape.fieldShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("查看大图", maxLines = 1)
                    }
                }

                if (isEncryptedCard) {
                    StowDangerButton(
                        text = "删除",
                        icon = Icons.Outlined.DeleteOutline,
                        onClick = { actions.requestDelete(item) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    StowSecondaryButton(
                        text = "收走",
                        icon = Icons.Outlined.Check,
                        onClick = { actions.complete(item) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
