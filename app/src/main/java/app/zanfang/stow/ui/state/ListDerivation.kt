package app.zanfang.stow.ui.state

import app.zanfang.stow.data.ItemStatus
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.domain.RemarkCategoryBarModel
import app.zanfang.stow.domain.RemarkFilter
import app.zanfang.stow.domain.RemarkGroup
import app.zanfang.stow.domain.RemarkOrganizer
import app.zanfang.stow.domain.normalizeRemark

/**
 * 列表派生逻辑全部是纯函数：
 * - 与界面无关，可以单测；
 * - 不缓存、不持状态，界面用 remember 包一层即可。
 */
data class ActiveSection(
    val baseItems: List<StowItem>,
    val searchMatched: List<StowItem>,
    val filtered: List<StowItem>,
    val groups: List<RemarkGroup>,
    val categoryBar: RemarkCategoryBarModel,
    val effectiveFilter: RemarkFilter,
    val showRemarkBar: Boolean
)

private val pinnedFirst = compareByDescending<StowItem> { it.isPinned }
    .thenByDescending { it.createdAt }

fun matchesQuery(item: StowItem, lowerQuery: String): Boolean {
    if (lowerQuery.isEmpty()) return true
    return item.rawText.lowercase().contains(lowerQuery) ||
        (item.primaryValue?.lowercase()?.contains(lowerQuery) == true) ||
        (item.secondaryHint?.lowercase()?.contains(lowerQuery) == true) ||
        (item.remark?.lowercase()?.contains(lowerQuery) == true) ||
        item.kind.label.contains(lowerQuery)
}

private fun deriveSection(
    baseItems: List<StowItem>,
    query: String,
    filterKey: String,
    grouped: Boolean
): ActiveSection {
    val searchMatched = baseItems.filter { matchesQuery(it, query) }
    val effectiveFilter = RemarkOrganizer.resolveEffectiveFilter(
        RemarkFilter.fromStateKey(filterKey),
        baseItems
    )
    val filtered = RemarkOrganizer.filterByRemark(searchMatched, effectiveFilter)
    return ActiveSection(
        baseItems = baseItems,
        searchMatched = searchMatched,
        filtered = filtered,
        groups = if (grouped) RemarkOrganizer.groupByRemark(filtered) else emptyList(),
        categoryBar = RemarkOrganizer.buildCategoryBar(searchMatched, effectiveFilter),
        effectiveFilter = effectiveFilter,
        showRemarkBar = baseItems.isNotEmpty() &&
            (baseItems.any { normalizeRemark(it.remark) != null } || grouped)
    )
}

fun activeBaseItems(items: List<StowItem>, nowMillis: Long): List<StowItem> =
    items
        .filter { !it.isEncrypted && it.status == ItemStatus.ACTIVE && !it.isExpiredAt(nowMillis) }
        .sortedWith(pinnedFirst)

fun vaultBaseItems(items: List<StowItem>, isVaultUnlocked: Boolean): List<StowItem> =
    if (!isVaultUnlocked) {
        emptyList()
    } else {
        items.filter { it.isEncrypted }.sortedWith(pinnedFirst)
    }

fun deriveActiveSection(
    items: List<StowItem>,
    query: String,
    nowMillis: Long,
    filterKey: String,
    grouped: Boolean
): ActiveSection = deriveSection(activeBaseItems(items, nowMillis), query, filterKey, grouped)

fun deriveVaultSection(
    items: List<StowItem>,
    query: String,
    isVaultUnlocked: Boolean,
    filterKey: String,
    grouped: Boolean
): ActiveSection = deriveSection(vaultBaseItems(items, isVaultUnlocked), query, filterKey, grouped)

/**
 * 已收走：纯时间线，不参与备注筛选与分组。
 * archiveRetentionMillis 为 null（冷启动尚未读到真实策略）时不隐藏任何条目。
 */
fun deriveArchiveItems(
    items: List<StowItem>,
    query: String,
    nowMillis: Long,
    archiveRetentionMillis: Long?
): List<StowItem> =
    items
        .filter {
            !it.isEncrypted &&
                (it.status != ItemStatus.ACTIVE || it.isExpiredAt(nowMillis)) &&
                !it.shouldPurgeArchivedAt(nowMillis, archiveRetentionMillis)
        }
        .filter { matchesQuery(it, query) }
        .sortedByDescending { it.completedAt ?: it.archivedAt ?: it.updatedAt }

/**
 * 顶部计数取「搜索命中总数」：点选备注筛选不会让计数骤减。
 */
data class TabCounts(
    val active: Int,
    val archive: Int,
    val vault: Int?
)

fun tabCounts(
    active: ActiveSection,
    archiveItems: List<StowItem>,
    vault: ActiveSection,
    isVaultUnlocked: Boolean
): TabCounts = TabCounts(
    active = active.searchMatched.size,
    archive = archiveItems.size,
    vault = if (isVaultUnlocked) vault.searchMatched.size else null
)

fun encryptedItemCount(items: List<StowItem>): Int = items.count { it.isEncrypted }
