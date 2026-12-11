package app.zanfang.stow.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.zanfang.stow.domain.MAX_REMARK_LENGTH
import app.zanfang.stow.domain.RemarkCategoryBarModel
import app.zanfang.stow.domain.RemarkFilter
import app.zanfang.stow.domain.RemarkGroup
import app.zanfang.stow.domain.normalizeRemark
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowMotion
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing
import app.zanfang.stow.ui.theme.StowType
import app.zanfang.stow.ui.theme.motionMillis

@Composable
fun RemarkBadge(
    remark: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current
    Surface(
        shape = StowShape.smallShape,
        color = colors.subtleSurface,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Label,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = remark,
                style = StowType.meta,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RemarkInputSection(
    remark: String,
    onRemarkChange: (String) -> Unit,
    existingRemarks: List<String>,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current
    val normalizedCurrent = normalizeRemark(remark)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StowSpacing.sm)
    ) {
        OutlinedTextField(
            value = remark,
            onValueChange = { input ->
                val sanitized = input.replace('\r', ' ').replace('\n', ' ').take(MAX_REMARK_LENGTH)
                onRemarkChange(sanitized)
            },
            label = { Text("备注（选填）") },
            placeholder = {
                Text(text = "比如：快递、公司、账单", color = colors.textSecondary)
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Label,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (remark.isNotEmpty()) {
                    IconButton(onClick = { onRemarkChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "清空备注",
                            tint = colors.textSecondary
                        )
                    }
                }
            },
            singleLine = true,
            shape = StowShape.fieldShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = colors.borderStrong,
                focusedContainerColor = colors.subtleSurface.copy(alpha = 0.45f),
                unfocusedContainerColor = colors.subtleSurface.copy(alpha = 0.45f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        if (existingRemarks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(StowSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                existingRemarks.forEach { suggestion ->
                    val selected = normalizedCurrent == suggestion
                    StowChip(
                        label = suggestion,
                        selected = selected,
                        onClick = { onRemarkChange(if (selected) "" else suggestion) }
                    )
                }
            }
        }
    }
}

@Composable
fun RemarkFilterAndGroupBar(
    model: RemarkCategoryBarModel,
    selectedFilter: RemarkFilter,
    isGrouped: Boolean,
    onSelectFilter: (RemarkFilter) -> Unit,
    onToggleGrouped: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StowSpacing.sm)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(StowSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StowChip(
                label = "全部",
                trailingCount = model.totalCount,
                selected = selectedFilter == RemarkFilter.All,
                onClick = { onSelectFilter(RemarkFilter.All) }
            )

            model.namedRemarks.forEach { summary ->
                val isSelected = selectedFilter == RemarkFilter.Named(summary.remark)
                StowChip(
                    label = summary.remark,
                    trailingCount = summary.count,
                    selected = isSelected,
                    onClick = {
                        onSelectFilter(
                            if (isSelected) RemarkFilter.All else RemarkFilter.Named(summary.remark)
                        )
                    }
                )
            }

            if (model.unremarkedCount > 0 || selectedFilter == RemarkFilter.Unremarked) {
                val isSelected = selectedFilter == RemarkFilter.Unremarked
                StowChip(
                    label = "未备注",
                    trailingCount = model.unremarkedCount,
                    selected = isSelected,
                    onClick = {
                        onSelectFilter(
                            if (isSelected) RemarkFilter.All else RemarkFilter.Unremarked
                        )
                    }
                )
            }
        }

        GroupToggle(isGrouped = isGrouped, onClick = onToggleGrouped)
    }
}

@Composable
private fun GroupToggle(isGrouped: Boolean, onClick: () -> Unit) {
    val colors = LocalStowColors.current
    Surface(
        shape = StowShape.mediumShape,
        color = if (isGrouped) MaterialTheme.colorScheme.primaryContainer else colors.cardSurface,
        border = BorderStroke(
            width = if (isGrouped) 1.5.dp else 1.dp,
            color = if (isGrouped) MaterialTheme.colorScheme.primary else colors.cardBorder
        ),
        modifier = Modifier
            .heightIn(min = StowSpacing.minTouch)
            .semantics {
                contentDescription = if (isGrouped) "取消按备注分组" else "按备注分组"
            }
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ViewAgenda,
                    contentDescription = null,
                    tint = if (isGrouped) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        colors.textSecondary
                    },
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "分组",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isGrouped) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (isGrouped) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        colors.textPrimary
                    },
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun RemarkGroupHeader(
    group: RemarkGroup,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current
    val rotation by animateFloatAsState(
        targetValue = if (collapsed) -90f else 0f,
        animationSpec = tween(motionMillis(StowMotion.STANDARD)),
        label = "groupChevron"
    )

    Surface(
        shape = StowShape.mediumShape,
        color = colors.subtleSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = StowSpacing.minTouch)
            .clickable(onClick = onToggleCollapse)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (group.isUnremarked) {
                    Icons.Outlined.FolderOpen
                } else {
                    Icons.AutoMirrored.Outlined.Label
                },
                contentDescription = null,
                tint = if (group.isUnremarked) colors.textSecondary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = group.label,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${group.items.size} 条",
                style = StowType.meta,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = if (collapsed) "展开分组" else "收起分组",
                tint = colors.textSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(rotation)
            )
        }
    }
}

