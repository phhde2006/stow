package app.zanfang.stow.ui.components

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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.zanfang.stow.domain.MAX_REMARK_LENGTH
import app.zanfang.stow.domain.RemarkCategoryBarModel
import app.zanfang.stow.domain.RemarkFilter
import app.zanfang.stow.domain.RemarkGroup
import app.zanfang.stow.domain.normalizeRemark
import app.zanfang.stow.ui.theme.LocalStowColors

@Composable
fun RemarkBadge(
    remark: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current
    Surface(
        shape = RoundedCornerShape(8.dp),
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
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = remark,
                style = MaterialTheme.typography.labelMedium,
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
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = remark,
            onValueChange = { input ->
                val sanitized = input.replace('\r', ' ').replace('\n', ' ').take(MAX_REMARK_LENGTH)
                onRemarkChange(sanitized)
            },
            label = { Text("备注（选填）") },
            placeholder = {
                Text(
                    text = "比如：快递、公司、账单",
                    color = colors.textSecondary
                )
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
                            contentDescription = "清空备注"
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = colors.cardBorder,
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                existingRemarks.forEach { suggestion ->
                    val selected = normalizedCurrent == suggestion
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            colors.subtleSurface
                        },
                        border = if (selected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clickable {
                                onRemarkChange(if (selected) "" else suggestion)
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    colors.textPrimary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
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
    val colors = LocalStowColors.current

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemarkFilterChip(
                label = "全部 (${model.totalCount})",
                selected = selectedFilter == RemarkFilter.All,
                onClick = { onSelectFilter(RemarkFilter.All) }
            )

            model.namedRemarks.forEach { summary ->
                val isSelected = selectedFilter == RemarkFilter.Named(summary.remark)
                RemarkFilterChip(
                    label = "${summary.remark} (${summary.count})",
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
                RemarkFilterChip(
                    label = "未备注 (${model.unremarkedCount})",
                    selected = isSelected,
                    onClick = {
                        onSelectFilter(
                            if (isSelected) RemarkFilter.All else RemarkFilter.Unremarked
                        )
                    }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isGrouped) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                colors.cardSurface
            },
            border = BorderStroke(
                width = if (isGrouped) 1.5.dp else 1.dp,
                color = if (isGrouped) MaterialTheme.colorScheme.primary else colors.cardBorder
            ),
            modifier = Modifier
                .heightIn(min = 42.dp)
                .semantics {
                    contentDescription = if (isGrouped) "取消按备注分组" else "按备注分组"
                }
                .clickable(onClick = onToggleGrouped)
        ) {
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
                Spacer(modifier = Modifier.width(4.dp))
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
private fun RemarkFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalStowColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            colors.cardSurface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else colors.cardBorder
        ),
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    colors.textPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.subtleSurface,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggleCollapse)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (group.isUnremarked) Icons.Outlined.FolderOpen else Icons.AutoMirrored.Outlined.Label,
                contentDescription = null,
                tint = if (group.isUnremarked) colors.textSecondary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = group.label,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${group.items.size} 条",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (collapsed) {
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight
                } else {
                    Icons.Outlined.KeyboardArrowDown
                },
                contentDescription = if (collapsed) "展开分组" else "收起分组",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
