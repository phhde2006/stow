package app.zanfang.stow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing

/** 主操作：整行、52dp，保存中显示进度而不是再叠一个按钮。 */
@Composable
fun StowPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    busyText: String = "保存中…"
) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        shape = StowShape.fieldShape,
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = StowSpacing.primaryButtonHeight)
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(busyText)
        } else {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** 次操作：描边、48dp，可与主操作并排等宽。 */
@Composable
fun StowSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val colors = LocalStowColors.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = StowShape.fieldShape,
        border = BorderStroke(1.dp, colors.borderStrong),
        modifier = modifier.heightIn(min = StowSpacing.minTouch)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 破坏性次操作：只换描边与前景色，不整块铺红。 */
@Composable
fun StowDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val colors = LocalStowColors.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = StowShape.fieldShape,
        border = BorderStroke(1.dp, colors.dangerTint.copy(alpha = 0.45f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerTint),
        modifier = modifier.heightIn(min = StowSpacing.minTouch)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 筛选芯片：带数量时用等宽数字单独展示，避免长标签把芯片撑爆。 */
@Composable
fun StowChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingCount: Int? = null
) {
    val colors = LocalStowColors.current
    Surface(
        shape = StowShape.mediumShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else colors.cardSurface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else colors.cardBorder
        ),
        modifier = modifier
            .heightIn(min = StowSpacing.minTouch)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    colors.textPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingCount != null) {
                Text(
                    text = trailingCount.toString(),
                    style = app.zanfang.stow.ui.theme.StowType.meta,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        colors.textSecondary
                    },
                    maxLines = 1
                )
            }
        }
    }
}

/** 设置页与单选弹窗里的一行选项。 */
@Composable
fun StowSelectableRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null
) {
    val colors = LocalStowColors.current
    Surface(
        shape = StowShape.mediumShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else colors.subtleSurface,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = StowSpacing.minTouch)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        colors.textPrimary
                    }
                )
                if (supporting != null) {
                    Text(
                        text = supporting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        } else {
                            colors.textSecondary
                        }
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "已选中",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** 分区小标题。 */
@Composable
fun StowSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = LocalStowColors.current.textSecondary,
        modifier = modifier
    )
}

/** 浅色内嵌卡片，用于说明、识别预览、分组头等。 */
@Composable
fun StowInset(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = StowShape.mediumShape,
    content: @Composable () -> Unit
) {
    Surface(
        shape = shape,
        color = LocalStowColors.current.subtleSurface,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(contentAlignment = Alignment.TopStart) { content() }
    }
}
