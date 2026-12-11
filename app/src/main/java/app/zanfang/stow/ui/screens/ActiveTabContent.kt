package app.zanfang.stow.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.domain.RemarkFilter
import app.zanfang.stow.ui.components.ActiveItemCard
import app.zanfang.stow.ui.components.EmptyStateView
import app.zanfang.stow.ui.components.ItemActions
import app.zanfang.stow.ui.components.RemarkFilterAndGroupBar
import app.zanfang.stow.ui.components.RemarkGroupHeader
import app.zanfang.stow.ui.state.ActiveSection
import app.zanfang.stow.ui.state.MainTab
import app.zanfang.stow.ui.theme.StowSpacing
import java.io.File

/**
 * 待用分区：备注筛选 + 可折叠分组 + 左图右文卡片。
 */
@Composable
fun ActiveTabContent(
    section: ActiveSection,
    query: String,
    isGrouped: Boolean,
    collapsedGroups: Set<String>,
    nowMillis: Long,
    widgetShortcutId: String?,
    listState: LazyListState,
    actions: ItemActions,
    attachmentFile: (StowItem) -> File?,
    onSelectFilter: (RemarkFilter) -> Unit,
    onToggleGrouped: () -> Unit,
    onToggleGroup: (String) -> Unit,
    onClearFilter: () -> Unit,
    onCreate: () -> Unit
) {
    if (section.showRemarkBar) {
        RemarkFilterAndGroupBar(
            model = section.categoryBar,
            selectedFilter = section.effectiveFilter,
            isGrouped = isGrouped,
            onSelectFilter = onSelectFilter,
            onToggleGrouped = onToggleGrouped
        )
        Spacer(modifier = Modifier.height(StowSpacing.md))
    }

    if (section.filtered.isEmpty()) {
        EmptyStateView(
            tab = MainTab.ACTIVE,
            hasSearchQuery = query.isNotEmpty(),
            hasRemarkFilter = section.effectiveFilter != RemarkFilter.All,
            onClearRemarkFilter = onClearFilter,
            onCreateClick = onCreate
        )
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = StowSpacing.listBottomInset),
        verticalArrangement = Arrangement.spacedBy(StowSpacing.listGap)
    ) {
        if (isGrouped) {
            section.groups.forEach { group ->
                item(key = "active_header_${group.key}") {
                    RemarkGroupHeader(
                        group = group,
                        collapsed = group.key in collapsedGroups,
                        onToggleCollapse = { onToggleGroup(group.key) }
                    )
                }
                if (group.key !in collapsedGroups) {
                    items(group.items, key = { it.id }) { item ->
                        ActiveItemCard(
                            item = item,
                            isWidgetShortcut = widgetShortcutId == item.id,
                            isEncryptedCard = false,
                            nowMillis = nowMillis,
                            attachmentFile = attachmentFile(item),
                            actions = actions,
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        } else {
            items(section.filtered, key = { it.id }) { item ->
                ActiveItemCard(
                    item = item,
                    isWidgetShortcut = widgetShortcutId == item.id,
                    isEncryptedCard = false,
                    nowMillis = nowMillis,
                    attachmentFile = attachmentFile(item),
                    actions = actions,
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}
